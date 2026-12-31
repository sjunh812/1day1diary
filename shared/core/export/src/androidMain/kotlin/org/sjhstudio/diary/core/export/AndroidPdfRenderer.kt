package org.sjhstudio.diary.core.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import java.io.File
import java.io.IOException
import org.sjhstudio.diary.core.export.PdfMetrics as M
import org.sjhstudio.diary.core.model.RichStyle
import org.sjhstudio.diary.core.model.RichText

/** `PdfDocument`와 `StaticLayout`으로 그림. 쪽은 묶음마다 파일로 써 메모리가 일정([PdfParts]) */
class AndroidPdfRenderer : PdfRenderer {
    override fun open(path: String, style: PdfStyle): PdfWriter = AndroidPdfWriter(File(path), style)
}

private class AndroidPdfWriter(file: File, private val style: PdfStyle) : PdfWriter {
    private val parts = PdfParts(file)
    private val width = style.page.width
    private val height = style.page.height
    private val contentWidth = width - 2 * M.MARGIN
    private val bottom = height - M.MARGIN_BOTTOM

    private val decorated = style.decorated

    // 꾸민 PDF는 고른 글꼴로 날짜·본문을 그림
    private val chosen = decorated?.font?.let(::typeface)
    private val chosenBold = decorated?.boldFont?.let(::typeface)
    private val regular = chosen ?: style.assets.regularFont?.let(::typeface) ?: Typeface.DEFAULT
    private val semiBold = chosenBold ?: chosen ?: style.assets.semiBoldFont?.let(::typeface) ?: Typeface.DEFAULT_BOLD
    private val bold = style.assets.boldFont?.let(::typeface) ?: Typeface.DEFAULT_BOLD
    private val bitmaps = PdfBitmaps(style.assets.icon)

    private val titlePaint = paint(bold, M.TITLE_SIZE, M.INK)
    private val headingBounds = Rect()
    private val headingPaint = paint(semiBold, M.HEADING_SIZE, decorated?.dateColor ?: M.INK).apply {
        isFakeBoldText = chosen != null && chosenBold == null
    }
    private val headerPaint = paint(regular, M.HEADER_SIZE, M.INK_SECONDARY)
    private val detailsPaint = paint(regular, M.DETAILS_SIZE, M.INK_SECONDARY)
    private val bodyPaint = paint(regular, M.BODY_SIZE, M.INK)
    private val footerPaint = paint(regular, M.FOOTER_SIZE, M.INK_SECONDARY)
    private val rulePaint = Paint().apply { color = M.INK_RULE.toInt() }
    private val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private var pageNumber = 0

    /** 꾸민 PDF 쪽 머리말. 표지 다음 쪽부터 */
    private var header: String? = null
    private var y = 0f
    private var firstOnPage = true

    private val canvas: Canvas get() = (parts.page ?: newPage()).canvas

    override fun title(title: String, count: String) {
        if (decorated != null) {
            drawCover()
            header = title
            return
        }
        drawBlock(layout(title, titlePaint, M.TITLE_LINE, contentWidth))
        y += M.COUNT_GAP
        drawBlock(layout(count, detailsPaint, M.DETAILS_LINE, contentWidth))
        y += M.AFTER_DETAILS
        canvas.drawRect(M.MARGIN, y, width - M.MARGIN, y + M.RULE, rulePaint)
        y += M.RULE + M.AFTER_RULE
        firstOnPage = true
    }

    override fun entry(entry: ExportEntry) {
        val face = entry.face?.let(bitmaps::face)
        val indent = M.headingIndent(face != null)
        val afterHeading = M.afterHeading(face != null)
        val heading = layout(entry.heading, headingPaint, M.HEADING_LINE, contentWidth - indent)
        val details = entry.details.takeIf { it.isNotEmpty() }?.let { layout(it, detailsPaint, M.DETAILS_LINE, contentWidth) }
        val body = entry.body.takeIf { it.text.isNotEmpty() }?.let { layout(spanned(it, chosenBold), bodyPaint, M.BODY_LINE, contentWidth) }
        if (!firstOnPage) y += M.ENTRY_GAP
        val head = heading.height + afterHeading + (details?.let { it.height + M.AFTER_DETAILS } ?: 0f)
        val kept = body?.let { it.linesHeight(minOf(M.KEEP_WITH_HEADING, it.lineCount)) } ?: 0f
        if (!firstOnPage && y + head + kept > bottom) newPage()
        face?.let { drawFace(it, heading, entry.heading) }
        drawBlock(heading, M.MARGIN + indent)
        y += afterHeading
        details?.let {
            drawBlock(it)
            y += M.AFTER_DETAILS
        }
        body?.let(::drawBlock)
        if (entry.photos.isNotEmpty()) drawPhotos(entry.photos)
        firstOnPage = false
    }

    private fun drawFace(face: Bitmap, heading: StaticLayout, date: String) {
        val target = canvas
        // 글꼴마다 기준선 위아래 여백이 달라 첫 줄의 글자가 차지하는 높이로 맞춤
        headingPaint.getTextBounds(date, 0, heading.getLineEnd(0), headingBounds)
        val center = y + heading.getLineBaseline(0) + headingBounds.exactCenterY()
        val top = center - M.FACE / 2
        target.drawBitmap(face, null, RectF(M.MARGIN, top, M.MARGIN + M.FACE, top + M.FACE), photoPaint)
    }

    override fun finish() {
        try {
            // 마지막 쪽을 쓰다 실패해도(공간 부족) 열린 문서를 닫음. 합치기는 실패해도 스스로 닫음
            try {
                parts.page?.let(::closePage)
            } catch (e: IOException) {
                parts.close()
                throw e
            }
            parts.finish()
        } finally {
            bitmaps.recycle()
        }
    }

    override fun abort() {
        try {
            parts.close()
        } finally {
            bitmaps.recycle()
        }
    }

    /** 표지 한 쪽. 머리말·쪽 번호 없이 그림만 쪽 가득 */
    private fun drawCover() {
        parts.page?.let(::closePage)
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), pageNumber).create()
        val open = parts.startPage(info)
        // 표지는 한 번만 그려 첫 묶음과 함께 풀어 줌
        decorated?.cover?.let(::decode)?.let {
            open.canvas.drawBitmap(it, null, RectF(0f, 0f, width, height), photoPaint)
            parts.take(it)
        }
        parts.finishPage()
    }

    private fun newPage(): PdfDocument.Page {
        parts.page?.let(::closePage)
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), pageNumber).create()
        return parts.startPage(info).also {
            y = if (decorated != null) M.DECORATED_TOP else M.MARGIN
            firstOnPage = true
            header?.let { text -> drawHeader(it.canvas, text) }
        }
    }

    /** 쪽 머리말과 아래 선 */
    private fun drawHeader(canvas: Canvas, text: String) {
        val clipped = TextUtils.ellipsize(text, headerPaint, contentWidth, TextUtils.TruncateAt.END)
        val baseline = M.HEADER_TOP - headerPaint.fontMetrics.ascent
        canvas.drawText(clipped, 0, clipped.length, M.MARGIN, baseline, headerPaint)
        canvas.drawRect(M.MARGIN, M.HEADER_RULE, width - M.MARGIN, M.HEADER_RULE + M.RULE, rulePaint)
    }

    /** 기본 PDF는 아이콘과 앱 이름, 꾸민 PDF는 표지를 뺀 쪽 번호를 아래 가운데에 */
    private fun closePage(open: PdfDocument.Page) {
        if (decorated != null) {
            val number = (pageNumber - 1).toString()
            val baseline = height - M.FOOTER_BOTTOM - footerPaint.fontMetrics.descent
            open.canvas.drawText(number, (width - footerPaint.measureText(number)) / 2, baseline, footerPaint)
            parts.finishPage()
            return
        }
        val metrics = footerPaint.fontMetrics
        val baseline = height - M.FOOTER_BOTTOM - metrics.descent
        val textWidth = footerPaint.measureText(style.footer)
        val iconWidth = if (bitmaps.icon != null) M.FOOTER_ICON + M.FOOTER_ICON_GAP else 0f
        val left = (width - iconWidth - textWidth) / 2
        bitmaps.icon?.let {
            val top = baseline + (metrics.ascent + metrics.descent) / 2 - M.FOOTER_ICON / 2
            open.canvas.drawBitmap(it, null, RectF(left, top, left + M.FOOTER_ICON, top + M.FOOTER_ICON), photoPaint)
        }
        open.canvas.drawText(style.footer, left + iconWidth, baseline, footerPaint)
        parts.finishPage()
    }

    /** 쪽 끝에 닿으면 줄 단위로 나눠 다음 쪽에 이어 그림 */
    private fun drawBlock(layout: StaticLayout, left: Float = M.MARGIN) {
        var line = 0
        while (line < layout.lineCount) {
            // 빈 쪽에도 들어가지 않는 줄은 그대로 그림
            if (parts.page == null || (!firstOnPage && y + layout.lineHeightAt(line) > bottom)) newPage()
            var last = line
            while (last + 1 < layout.lineCount && y + (layout.getLineBottom(last + 1) - layout.getLineTop(line)) <= bottom) last++
            val top = layout.getLineTop(line).toFloat()
            val end = layout.getLineBottom(last).toFloat()
            canvas.save()
            canvas.translate(left, y - top)
            // 쪽이 갈리는 곳만 잘라야 줄 아래로 내려오는 손글씨 획이 남음
            if (line > 0 || last < layout.lineCount - 1) {
                val clipTop = if (line == 0) -y else top
                val clipEnd = if (last == layout.lineCount - 1) top + height - y else end
                canvas.clipRect(0f, clipTop, layout.width.toFloat(), clipEnd)
            }
            layout.draw(canvas)
            canvas.restore()
            y += end - top
            firstOnPage = false
            line = last + 1
        }
    }

    private fun drawPhotos(paths: List<String>) {
        val cell = (contentWidth - M.PHOTO_GAP * (M.PHOTOS_PER_ROW - 1)) / M.PHOTOS_PER_ROW
        val cellHeight = cell * M.PHOTO_RATIO
        for (row in paths.chunked(M.PHOTOS_PER_ROW)) {
            y += M.PHOTO_GAP
            if (y + cellHeight > bottom) newPage()
            row.forEachIndexed { index, path ->
                val bitmap = decode(path) ?: return@forEachIndexed
                val left = M.MARGIN + index * (cell + M.PHOTO_GAP)
                canvas.drawBitmap(
                    bitmap,
                    centerCrop(bitmap.width, bitmap.height, cell / cellHeight),
                    RectF(
                        left,
                        y,
                        left + cell,
                        y + cellHeight
                    ),
                    photoPaint
                )
                parts.take(bitmap)
            }
            y += cellHeight
            firstOnPage = false
        }
    }

    private companion object {
        fun layout(text: CharSequence, paint: TextPaint, lineHeight: Float, width: Float): StaticLayout {
            val natural = paint.fontMetrics.let { it.descent - it.ascent }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, lineHeight / natural)
                .setIncludePad(false)
                .build()
        }

        fun typeface(path: String): Typeface? = runCatching { Typeface.createFromFile(path) }.getOrNull()

        /** 쓴 서식을 글자 꾸밈으로. 기본 PDF는 서식이 비어 있어 글 그대로 */
        fun spanned(body: RichText, bold: Typeface?): CharSequence {
            if (body.spans.isEmpty()) return body.text
            return SpannableString(body.text).apply {
                body.spans.forEach { span ->
                    val what = when (val style = span.style) {
                        RichStyle.Bold -> bold?.let(::BoldFileSpan) ?: StyleSpan(Typeface.BOLD)
                        RichStyle.Underline -> UnderlineSpan()
                        is RichStyle.Ink -> ForegroundColorSpan(Color.parseColor(style.color.hex))
                        is RichStyle.Mark -> BackgroundColorSpan(Color.parseColor(style.color.hex))
                    }
                    setSpan(what, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        fun paint(typeface: Typeface, size: Float, color: Long) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color.toInt()
        }

        /** 칸 비율([ratio] = 폭/높이)에 맞게 가운데를 잘라 낸 원본 영역 */
        fun centerCrop(width: Int, height: Int, ratio: Float): Rect = if (width.toFloat() / height > ratio) {
            val cropped = (height * ratio).toInt()
            Rect((width - cropped) / 2, 0, (width + cropped) / 2, height)
        } else {
            val cropped = (width / ratio).toInt()
            Rect(0, (height - cropped) / 2, width, (height + cropped) / 2)
        }
    }
}

/** 굵은 글자를 고른 글꼴의 굵은 파일로. TypefaceSpan(Typeface)은 API 28부터라 따로 둠 */
private class BoldFileSpan(private val bold: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) = updateMeasureState(paint)

    override fun updateMeasureState(paint: TextPaint) {
        paint.typeface = bold
    }
}

/** 쓰는 동안 여러 쪽에 같이 그리는 그림. 기분 얼굴은 열다섯 장뿐이라 처음 쓸 때 한 번 읽음 */
private class PdfBitmaps(icon: String?) {
    val icon: Bitmap? = icon?.let(BitmapFactory::decodeFile)
    private val faces = mutableMapOf<String, Bitmap?>()

    fun face(path: String): Bitmap? = faces.getOrPut(path) { BitmapFactory.decodeFile(path) }

    fun recycle() {
        icon?.recycle()
        faces.values.forEach { it?.recycle() }
    }
}

// 메모리가 모자라면 이 파일을 만들 수 없어 쓰기 실패로 알림. Error라 바깥 안전망이 못 잡음
private fun decode(path: String): Bitmap? = try {
    BitmapFactory.decodeFile(path)
} catch (_: OutOfMemoryError) {
    throw IOException("그림을 풀 메모리가 모자람")
}

private fun StaticLayout.lineHeightAt(line: Int) = (getLineBottom(line) - getLineTop(line)).toFloat()

private fun StaticLayout.linesHeight(lines: Int) = if (lines == 0) 0f else getLineBottom(lines - 1).toFloat()
