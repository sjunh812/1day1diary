package org.sjhstudio.diary.core.export

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import org.sjhstudio.diary.core.export.PdfMetrics as M

/** `PdfDocument`와 `StaticLayout`으로 그림. 쪽을 닫을 때마다 스트림에 써 메모리가 일정(조사 R4) */
class AndroidPdfRenderer : PdfRenderer {
    override fun open(path: String, style: PdfStyle): PdfWriter = AndroidPdfWriter(File(path), style)
}

private class AndroidPdfWriter(private val file: File, private val style: PdfStyle) : PdfWriter {
    private val document = PdfDocument()
    private val width = style.page.width
    private val height = style.page.height
    private val contentWidth = width - 2 * M.MARGIN
    private val bottom = height - M.MARGIN_BOTTOM

    private val regular = style.assets.regularFont?.let(::typeface) ?: Typeface.DEFAULT
    private val semiBold = style.assets.semiBoldFont?.let(::typeface) ?: Typeface.DEFAULT_BOLD
    private val bold = style.assets.boldFont?.let(::typeface) ?: Typeface.DEFAULT_BOLD
    private val icon = style.assets.icon?.let(BitmapFactory::decodeFile)

    private val titlePaint = paint(bold, M.TITLE_SIZE, M.INK)
    private val headingPaint = paint(semiBold, M.HEADING_SIZE, M.INK)
    private val detailsPaint = paint(regular, M.DETAILS_SIZE, M.INK_SECONDARY)
    private val bodyPaint = paint(regular, M.BODY_SIZE, M.INK)
    private val footerPaint = paint(regular, M.FOOTER_SIZE, M.INK_SECONDARY)
    private val rulePaint = Paint().apply { color = M.INK_RULE.toInt() }
    private val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private var page: PdfDocument.Page? = null
    private var pageNumber = 0
    private var y = 0f
    private var firstOnPage = true

    private val canvas: Canvas get() = (page ?: newPage()).canvas

    override fun title(title: String, count: String) {
        drawBlock(layout(title, titlePaint, M.TITLE_LINE))
        y += M.COUNT_GAP
        drawBlock(layout(count, detailsPaint, M.DETAILS_LINE))
        y += M.AFTER_DETAILS
        canvas.drawRect(M.MARGIN, y, width - M.MARGIN, y + M.RULE, rulePaint)
        y += M.RULE + M.AFTER_RULE
        firstOnPage = true
    }

    override fun entry(entry: ExportEntry) {
        val heading = layout(entry.heading, headingPaint, M.HEADING_LINE)
        val details = entry.details.takeIf { it.isNotEmpty() }?.let { layout(it, detailsPaint, M.DETAILS_LINE) }
        val body = entry.body.text.takeIf { it.isNotEmpty() }?.let { layout(it, bodyPaint, M.BODY_LINE) }
        if (!firstOnPage) y += M.ENTRY_GAP
        val head = heading.height + M.AFTER_HEADING + (details?.let { it.height + M.AFTER_DETAILS } ?: 0f)
        val kept = body?.let { it.linesHeight(minOf(M.KEEP_WITH_HEADING, it.lineCount)) } ?: 0f
        if (!firstOnPage && y + head + kept > bottom) newPage()
        drawBlock(heading)
        y += M.AFTER_HEADING
        details?.let {
            drawBlock(it)
            y += M.AFTER_DETAILS
        }
        body?.let(::drawBlock)
        if (entry.photos.isNotEmpty()) drawPhotos(entry.photos)
        firstOnPage = false
    }

    override fun finish() {
        page?.let(::closePage)
        try {
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            close()
        }
    }

    override fun abort() {
        page?.let(document::finishPage)
        close()
    }

    private fun close() {
        document.close()
        icon?.recycle()
    }

    private fun newPage(): PdfDocument.Page {
        page?.let(::closePage)
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), pageNumber).create()
        return document.startPage(info).also {
            page = it
            y = M.MARGIN
            firstOnPage = true
        }
    }

    /** 아이콘과 앱 이름을 한 묶음으로 아래 가운데에 */
    private fun closePage(open: PdfDocument.Page) {
        val metrics = footerPaint.fontMetrics
        val baseline = height - M.FOOTER_BOTTOM - metrics.descent
        val textWidth = footerPaint.measureText(style.footer)
        val iconWidth = if (icon != null) M.FOOTER_ICON + M.FOOTER_ICON_GAP else 0f
        val left = (width - iconWidth - textWidth) / 2
        icon?.let {
            val top = baseline + (metrics.ascent + metrics.descent) / 2 - M.FOOTER_ICON / 2
            open.canvas.drawBitmap(it, null, RectF(left, top, left + M.FOOTER_ICON, top + M.FOOTER_ICON), photoPaint)
        }
        open.canvas.drawText(style.footer, left + iconWidth, baseline, footerPaint)
        document.finishPage(open)
        page = null
    }

    /** 쪽 끝에 닿으면 줄 단위로 나눠 다음 쪽에 이어 그림 */
    private fun drawBlock(layout: StaticLayout) {
        var line = 0
        while (line < layout.lineCount) {
            // 빈 쪽에도 들어가지 않는 줄은 그대로 그림
            if (page == null || (!firstOnPage && y + layout.lineHeightAt(line) > bottom)) newPage()
            var last = line
            while (last + 1 < layout.lineCount && y + (layout.getLineBottom(last + 1) - layout.getLineTop(line)) <= bottom) last++
            val top = layout.getLineTop(line).toFloat()
            val end = layout.getLineBottom(last).toFloat()
            canvas.save()
            canvas.translate(M.MARGIN, y - top)
            canvas.clipRect(0f, top, contentWidth, end)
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
                val bitmap = BitmapFactory.decodeFile(path) ?: return@forEachIndexed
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
                bitmap.recycle()
            }
            y += cellHeight
            firstOnPage = false
        }
    }

    private fun layout(text: CharSequence, paint: TextPaint, lineHeight: Float): StaticLayout {
        val natural = paint.fontMetrics.let { it.descent - it.ascent }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, lineHeight / natural)
            .setIncludePad(false)
            .build()
    }

    private companion object {
        fun typeface(path: String): Typeface? = runCatching { Typeface.createFromFile(path) }.getOrNull()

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

private fun StaticLayout.lineHeightAt(line: Int) = (getLineBottom(line) - getLineTop(line)).toFloat()

private fun StaticLayout.linesHeight(lines: Int) = if (lines == 0) 0f else getLineBottom(lines - 1).toFloat()

private val StaticLayout.height: Float get() = getLineBottom(lineCount - 1).toFloat()
