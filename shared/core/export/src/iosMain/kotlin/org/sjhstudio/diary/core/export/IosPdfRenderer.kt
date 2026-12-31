package org.sjhstudio.diary.core.export

import cnames.structs.__CTLine
import kotlinx.cinterop.CValue
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import okio.IOException
import org.sjhstudio.diary.core.export.PdfMetrics as M
import org.sjhstudio.diary.core.model.RichSpan
import org.sjhstudio.diary.core.model.RichStyle
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFArrayGetValueAtIndex
import platform.CoreFoundation.CFAttributedStringCreateMutable
import platform.CoreFoundation.CFAttributedStringGetLength
import platform.CoreFoundation.CFAttributedStringRef
import platform.CoreFoundation.CFAttributedStringReplaceString
import platform.CoreFoundation.CFAttributedStringSetAttribute
import platform.CoreFoundation.CFAttributedStringSetAttributes
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFMutableAttributedStringRef
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFRange
import platform.CoreFoundation.CFRangeMake
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFURLCreateWithFileSystemPath
import platform.CoreFoundation.CFURLRef
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberDoubleType
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreFoundation.kCFURLPOSIXPathStyle
import platform.CoreGraphics.CGAffineTransformMake
import platform.CoreGraphics.CGColorCreate
import platform.CoreGraphics.CGColorRef
import platform.CoreGraphics.CGColorRelease
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetFillColorWithColor
import platform.CoreGraphics.CGContextSetTextMatrix
import platform.CoreGraphics.CGContextSetTextPosition
import platform.CoreGraphics.CGDataProviderCreateWithFilename
import platform.CoreGraphics.CGDataProviderRelease
import platform.CoreGraphics.CGFloatVar
import platform.CoreGraphics.CGFontCreateWithDataProvider
import platform.CoreGraphics.CGFontRef
import platform.CoreGraphics.CGFontRelease
import platform.CoreGraphics.CGImageCreateWithImageInRect
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGPDFContextBeginPage
import platform.CoreGraphics.CGPDFContextClose
import platform.CoreGraphics.CGPDFContextCreateWithURL
import platform.CoreGraphics.CGPDFContextEndPage
import platform.CoreGraphics.CGPDFDocumentCreateWithURL
import platform.CoreGraphics.CGPDFDocumentGetNumberOfPages
import platform.CoreGraphics.CGPDFDocumentRelease
import platform.CoreGraphics.CGPathCreateWithRect
import platform.CoreGraphics.CGPathRelease
import platform.CoreGraphics.CGPoint
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.CoreText.CTFontCreateUIFontForLanguage
import platform.CoreText.CTFontCreateWithGraphicsFont
import platform.CoreText.CTFontRef
import platform.CoreText.CTFrameDraw
import platform.CoreText.CTFrameGetLineOrigins
import platform.CoreText.CTFrameGetLines
import platform.CoreText.CTFrameGetVisibleStringRange
import platform.CoreText.CTFrameRef
import platform.CoreText.CTFramesetterCreateFrame
import platform.CoreText.CTFramesetterCreateWithAttributedString
import platform.CoreText.CTFramesetterRef
import platform.CoreText.CTLineCreateWithAttributedString
import platform.CoreText.CTLineDraw
import platform.CoreText.CTLineGetBoundsWithOptions
import platform.CoreText.CTLineGetOffsetForStringIndex
import platform.CoreText.CTLineGetStringRange
import platform.CoreText.CTLineGetTypographicBounds
import platform.CoreText.CTParagraphStyleCreate
import platform.CoreText.CTParagraphStyleSetting
import platform.CoreText.kCTFontAttributeName
import platform.CoreText.kCTFontUIFontEmphasizedSystem
import platform.CoreText.kCTFontUIFontSystem
import platform.CoreText.kCTForegroundColorAttributeName
import platform.CoreText.kCTLineBoundsUseGlyphPathBounds
import platform.CoreText.kCTParagraphStyleAttributeName
import platform.CoreText.kCTParagraphStyleSpecifierMaximumLineHeight
import platform.CoreText.kCTParagraphStyleSpecifierMinimumLineHeight
import platform.CoreText.kCTStrokeWidthAttributeName
import platform.CoreText.kCTUnderlineStyleAttributeName
import platform.ImageIO.CGImageSourceCreateImageAtIndex
import platform.ImageIO.CGImageSourceCreateWithURL
import platform.ImageIO.kCGImageSourceShouldCacheImmediately

/**
 * Core Graphics PDF와 Core Text로 그림. 쪽을 닫을 때마다 파일에 씀
 * UIGraphics 문맥 묶음은 스레드에 묶여 있어 쓰지 않음. 코루틴이 쉬었다 다른 스레드에서 이어도 됨
 * 좌표는 PDF 기본(왼쪽 아래 원점)이라 위에서 잰 [y]를 바꿔 씀
 */
@OptIn(ExperimentalForeignApi::class)
class IosPdfRenderer : PdfRenderer {
    override fun open(path: String, style: PdfStyle): PdfWriter = IosPdfWriter(path, style)
}

// 쪽 나눔·글줄·사진·꼬리가 같은 그리기 문맥과 쪽 상태를 함께 씀
@Suppress("TooManyFunctions")
@OptIn(ExperimentalForeignApi::class)
private class IosPdfWriter(private val path: String, private val style: PdfStyle) : PdfWriter {
    private val width = style.page.width.toDouble()
    private val height = style.page.height.toDouble()
    private val contentWidth = width - 2 * M.MARGIN
    private val bottom = height - M.MARGIN_BOTTOM

    private val context: CGContextRef = createContext(path) ?: throw IOException("PDF 파일을 열지 못함")

    private val decorated = style.decorated

    private val ink = color(M.INK)
    private val inkSecondary = color(M.INK_SECONDARY)
    private val inkRule = color(M.INK_RULE)
    private val dateColor = decorated?.let { color(it.dateColor) }

    /** 쓴 서식의 글자 색·형광펜. 같은 색은 한 번만 만듦 */
    private val markColors = mutableMapOf<String, CGColorRef?>()

    // 꾸민 PDF는 고른 글꼴로 날짜·본문을 그림
    private val chosenFont = decorated?.font?.let(::graphicsFont)
    private val chosenBoldFont = decorated?.boldFont?.let(::graphicsFont)
    private val regularFont = chosenFont ?: style.assets.regularFont?.let(::graphicsFont)
    private val semiBoldFont = chosenBoldFont ?: chosenFont ?: style.assets.semiBoldFont?.let(::graphicsFont)
    private val boldFont = style.assets.boldFont?.let(::graphicsFont)

    private val title = TextStyle(font(boldFont, M.TITLE_SIZE, bold = true), M.TITLE_LINE, ink)
    private val heading = TextStyle(
        font(semiBoldFont, M.HEADING_SIZE, bold = true),
        M.HEADING_LINE,
        dateColor ?: ink,
        fauxBold = chosenFont != null && chosenBoldFont == null
    )
    private val details = TextStyle(font(regularFont, M.DETAILS_SIZE, bold = false), M.DETAILS_LINE, inkSecondary)
    private val body = TextStyle(font(regularFont, M.BODY_SIZE, bold = false), M.BODY_LINE, ink)

    /** 본문의 굵은 글자. 고른 글꼴에 굵은 파일이 없으면 null */
    private val bodyBold = chosenBoldFont?.let { font(it, M.BODY_SIZE, bold = true) }
    private val footer = TextStyle(font(regularFont, M.FOOTER_SIZE, bold = false), M.FOOTER_SIZE, inkSecondary)
    private val headerStyle = TextStyle(font(regularFont, M.HEADER_SIZE, bold = false), M.HEADER_LINE, inkSecondary)
    private val icon = style.assets.icon?.let(::image)

    // 기분 얼굴은 열다섯 장뿐이라 처음 쓸 때 한 번 읽음
    private val faces = mutableMapOf<String, CGImageRef?>()

    /** 꾸민 PDF 쪽 머리말. 표지 다음 쪽부터 */
    private var header: String? = null
    private var pageNumber = 0

    private var pageOpen = false
    private var y = 0.0
    private var firstOnPage = true

    override fun title(title: String, count: String) {
        if (decorated != null) {
            drawCover()
            header = title
            return
        }
        drawBlock(title, this.title)
        y += M.COUNT_GAP
        drawBlock(count, details)
        y += M.AFTER_DETAILS
        CGContextSetFillColorWithColor(context, inkRule)
        CGContextFillRect(context, rect(M.MARGIN.toDouble(), y, contentWidth, M.RULE.toDouble()))
        y += M.RULE + M.AFTER_RULE
        firstOnPage = true
    }

    override fun entry(entry: ExportEntry) {
        if (!firstOnPage) y += M.ENTRY_GAP
        val face = entry.face?.let { faces.getOrPut(it) { image(it) } }
        val indent = M.headingIndent(face != null).toDouble()
        val afterHeading = M.afterHeading(face != null)
        val head = lines(entry.heading, heading, contentWidth - indent) * heading.lineHeight + afterHeading +
            if (entry.details.isEmpty()) 0.0 else lines(entry.details, details) * details.lineHeight + M.AFTER_DETAILS
        val kept = lines(entry.body.text, body, maxLines = M.KEEP_WITH_HEADING) * body.lineHeight
        if (pageOpen && !firstOnPage && y + head + kept > bottom) newPage()
        drawBlock(entry.heading, heading, left = M.MARGIN + indent, face = face)
        y += afterHeading
        if (entry.details.isNotEmpty()) {
            drawBlock(entry.details, details)
            y += M.AFTER_DETAILS
        }
        drawBlock(entry.body.text, body, entry.body.spans)
        if (entry.photos.isNotEmpty()) drawPhotos(entry.photos)
        firstOnPage = false
    }

    override fun finish() {
        try {
            if (!pageOpen) newPage()
            closePage()
        } finally {
            release()
        }
        verify()
    }

    override fun abort() {
        if (pageOpen) CGPDFContextEndPage(context)
        release()
    }

    private fun release() {
        CGPDFContextClose(context)
        CGContextRelease(context)
        listOf(title, heading, details, body, footer, headerStyle).forEach(TextStyle::release)
        bodyBold?.let(::CFRelease)
        listOfNotNull(regularFont, semiBoldFont, boldFont).distinct().forEach(::CGFontRelease)
        (listOf(ink, inkSecondary, inkRule, dateColor) + markColors.values).forEach(::CGColorRelease)
        (listOf(icon) + faces.values).filterNotNull().forEach(::CGImageRelease)
    }

    /** Core Graphics는 쓰기 실패(공간 부족 등)를 알리지 않아 다시 열어 쪽 수를 셈 */
    private fun verify() {
        val url = fileUrl(path)
        val document = url?.let(::CGPDFDocumentCreateWithURL)
        url?.let(::CFRelease)
        val pages = document?.let(::CGPDFDocumentGetNumberOfPages)?.toInt()
        CGPDFDocumentRelease(document)
        if (pages != pageNumber) throw IOException("PDF를 다 쓰지 못함")
    }

    /** 표지 한 쪽. 머리말·쪽 번호 없이 그림만 쪽 가득 */
    private fun drawCover() {
        if (pageOpen) closePage()
        CGPDFContextBeginPage(context, null)
        // 표지는 한 번만 그려 바로 놓음
        decorated?.cover?.let(::image)?.let {
            CGContextDrawImage(context, CGRectMake(0.0, 0.0, width, height), it)
            CGImageRelease(it)
        }
        CGPDFContextEndPage(context)
        pageNumber++
    }

    private fun newPage() {
        if (pageOpen) closePage()
        CGPDFContextBeginPage(context, null)
        // 그림 좌표는 PDF 기본 그대로. 글자 행렬만 처음 값으로
        CGContextSetTextMatrix(context, CGAffineTransformMake(1.0, 0.0, 0.0, 1.0, 0.0, 0.0))
        pageOpen = true
        pageNumber++
        y = (if (decorated != null) M.DECORATED_TOP else M.MARGIN).toDouble()
        firstOnPage = true
        header?.let(::drawHeader)
    }

    /** 쪽 머리말 한 줄과 아래 선 */
    private fun drawHeader(text: String) {
        withSetter(text, headerStyle) { setter, _ ->
            val path =
                CGPathCreateWithRect(rect(M.MARGIN.toDouble(), M.HEADER_TOP.toDouble(), contentWidth, M.HEADER_LINE.toDouble()), null)
            val frame = CTFramesetterCreateFrame(setter, CFRangeMake(0, 0), path, null)
            CGPathRelease(path)
            frame?.let {
                CTFrameDraw(it, context)
                CFRelease(it)
            }
        }
        CGContextSetFillColorWithColor(context, inkRule)
        CGContextFillRect(context, rect(M.MARGIN.toDouble(), M.HEADER_RULE.toDouble(), contentWidth, M.RULE.toDouble()))
    }

    private fun ensurePage() {
        if (!pageOpen) newPage()
    }

    /** 기본 PDF는 아이콘과 앱 이름, 꾸민 PDF는 표지를 뺀 쪽 번호를 아래 가운데에 */
    private fun closePage() {
        val text = if (decorated != null) (pageNumber - 1).toString() else style.footer
        val drawIcon = icon.takeIf { decorated == null }
        val line = attributed(text, footer).let { text ->
            CTLineCreateWithAttributedString(text).also { CFRelease(text) }
        }
        if (line != null) {
            memScoped {
                val ascent = alloc<CGFloatVar>()
                val descent = alloc<CGFloatVar>()
                val textWidth = CTLineGetTypographicBounds(line, ascent.ptr, descent.ptr, null)
                val iconWidth = if (drawIcon != null) (M.FOOTER_ICON + M.FOOTER_ICON_GAP).toDouble() else 0.0
                val left = (width - iconWidth - textWidth) / 2
                val baseline = M.FOOTER_BOTTOM + descent.value
                drawIcon?.let {
                    val middle = baseline + (ascent.value - descent.value) / 2
                    val side = M.FOOTER_ICON.toDouble()
                    CGContextDrawImage(context, CGRectMake(left, middle - side / 2, side, side), it)
                }
                CGContextSetTextPosition(context, left + iconWidth, baseline)
                CTLineDraw(line, context)
            }
            CFRelease(line)
        }
        CGPDFContextEndPage(context)
        pageOpen = false
    }

    /** 남은 높이에 들어가는 줄까지 그리고 나머지는 다음 쪽에 이어 그림 */
    private fun drawBlock(
        text: String,
        style: TextStyle,
        spans: List<RichSpan> = emptyList(),
        left: Double = M.MARGIN.toDouble(),
        face: CGImageRef? = null
    ) {
        if (text.isEmpty()) return
        val blockWidth = width - M.MARGIN - left
        withSetter(text, style, spans) { setter, length ->
            var start = 0L
            while (start < length) {
                ensurePage()
                var frame = frame(setter, start, bottom - y, left, blockWidth)
                if (lineCount(frame) == 0L && !firstOnPage) {
                    CFRelease(frame)
                    newPage()
                    frame = frame(setter, start, bottom - y, left, blockWidth)
                }
                val count = lineCount(frame)
                // 빈 쪽에도 한 줄이 들어가지 않으면 멈춤(쪽보다 큰 줄 높이는 없음)
                if (count == 0L) {
                    CFRelease(frame)
                    break
                }
                frame?.let {
                    if (face != null && start == 0L) drawFace(it, face)
                    drawMarks(it, spans, left, bottom - y)
                }
                CTFrameDraw(frame, context)
                start += CTFrameGetVisibleStringRange(frame).useContents { this.length }
                y += count * style.lineHeight
                firstOnPage = false
                CFRelease(frame)
                if (start < length) newPage()
            }
        }
    }

    private fun drawFace(frame: CTFrameRef, face: CGImageRef) = memScoped {
        val line = CFArrayGetValueAtIndex(CTFrameGetLines(frame), 0)?.reinterpret<__CTLine>() ?: return@memScoped
        val baseline = alloc<CGPoint>()
        CTFrameGetLineOrigins(frame, CFRangeMake(0, 1), baseline.ptr)
        // Core Text의 기준선은 프레임 아래에서 위로 재는 값
        val bounds = CTLineGetBoundsWithOptions(line, kCTLineBoundsUseGlyphPathBounds)
        val center = height - bottom + baseline.y + bounds.useContents { origin.y + size.height / 2 }
        val side = M.FACE.toDouble()
        CGContextDrawImage(context, CGRectMake(M.MARGIN.toDouble(), center - side / 2, side, side), face)
    }

    private fun drawPhotos(paths: List<String>) {
        val gap = M.PHOTO_GAP.toDouble()
        val cell = (contentWidth - gap * (M.PHOTOS_PER_ROW - 1)) / M.PHOTOS_PER_ROW
        val cellHeight = cell * M.PHOTO_RATIO
        for (row in paths.chunked(M.PHOTOS_PER_ROW)) {
            ensurePage()
            y += gap
            if (y + cellHeight > bottom) newPage()
            row.forEachIndexed { index, path ->
                val source = image(path) ?: return@forEachIndexed
                val cropped = CGImageCreateWithImageInRect(source, centerCrop(source, cell / cellHeight))
                CGImageRelease(source)
                if (cropped != null) {
                    val left = M.MARGIN + index * (cell + gap)
                    CGContextDrawImage(context, rect(left, y, cell, cellHeight), cropped)
                    CGImageRelease(cropped)
                }
            }
            y += cellHeight
            firstOnPage = false
        }
    }

    /**
     * 형광펜은 Core Text에 바탕색이 없어 줄마다 글자 자리를 재 직접 칠함
     * 줄 원점은 칸 왼쪽 아래 기준
     */
    private fun drawMarks(frame: CTFrameRef, spans: List<RichSpan>, left: Double, available: Double) {
        val marks = spans.filter { it.style is RichStyle.Mark }
        if (marks.isEmpty()) return
        val lines = CTFrameGetLines(frame)
        val count = CFArrayGetCount(lines)
        val frameBottom = height - y - available
        memScoped {
            val origins = allocArray<CGPoint>(count)
            CTFrameGetLineOrigins(frame, CFRangeMake(0, 0), origins)
            for (index in 0 until count) {
                val line = CFArrayGetValueAtIndex(lines, index)?.reinterpret<__CTLine>() ?: continue
                val (from, until) = CTLineGetStringRange(line).useContents { location to location + length }
                val ascent = alloc<CGFloatVar>()
                val descent = alloc<CGFloatVar>()
                CTLineGetTypographicBounds(line, ascent.ptr, descent.ptr, null)
                val baseline = frameBottom + origins[index].y
                for (mark in marks) {
                    val start = maxOf(mark.start.toLong(), from)
                    val end = minOf(mark.end.toLong(), until)
                    if (start >= end) continue
                    val x1 = CTLineGetOffsetForStringIndex(line, start, null)
                    val x2 = CTLineGetOffsetForStringIndex(line, end, null)
                    CGContextSetFillColorWithColor(context, markColor((mark.style as RichStyle.Mark).color.hex))
                    CGContextFillRect(context, CGRectMake(left + x1, baseline - descent.value, x2 - x1, ascent.value + descent.value))
                }
            }
        }
    }

    private fun markColor(hex: String): CGColorRef? = markColors.getOrPut(hex) { color(OPAQUE or hex.removePrefix("#").toLong(HEX)) }

    /** [width] 폭에 놓았을 때 줄 수. 칸 높이를 [maxLines]줄로 막아 긴 본문도 그만큼만 배치 */
    private fun lines(text: String, style: TextStyle, width: Double = contentWidth, maxLines: Int? = null): Int {
        if (text.isEmpty()) return 0
        var count = 0
        withSetter(text, style) { setter, _ ->
            val available = maxLines?.let { (it + HALF_LINE) * style.lineHeight } ?: (Double.MAX_VALUE / 2)
            val frame = frame(setter, 0, available, M.MARGIN.toDouble(), width)
            count = lineCount(frame).toInt()
            CFRelease(frame)
        }
        return count
    }

    private inline fun withSetter(
        text: String,
        style: TextStyle,
        spans: List<RichSpan> = emptyList(),
        block: (CTFramesetterRef, Long) -> Unit
    ) {
        val attributed = attributed(text, style, spans) ?: return
        val setter = CTFramesetterCreateWithAttributedString(attributed)
        try {
            if (setter != null) block(setter, CFAttributedStringGetLength(attributed))
        } finally {
            setter?.let(::CFRelease)
            CFRelease(attributed)
        }
    }

    /** 위에서 [y]부터 [available] 높이, [left]부터 [width] 폭의 칸 */
    private fun frame(setter: CTFramesetterRef, start: Long, available: Double, left: Double, width: Double): CTFrameRef? {
        val path = CGPathCreateWithRect(rect(left, y, width, available), null)
        return CTFramesetterCreateFrame(setter, CFRangeMake(start, 0), path, null).also { CGPathRelease(path) }
    }

    private fun lineCount(frame: CTFrameRef?): Long = frame?.let { CFArrayGetCount(CTFrameGetLines(it)) } ?: 0L

    /** 위에서 잰 칸을 PDF 좌표로 */
    private fun rect(x: Double, top: Double, width: Double, height: Double): CValue<CGRect> =
        CGRectMake(x, this.height - top - height, width, height)

    /** 글 전체에 [style], 그 위에 쓴 서식 */
    private fun attributed(text: String, style: TextStyle, spans: List<RichSpan> = emptyList()): CFAttributedStringRef? {
        val attributed = CFAttributedStringCreateMutable(null, 0) ?: return null
        cfString(text)?.let {
            CFAttributedStringReplaceString(attributed, CFRangeMake(0, 0), it)
            CFRelease(it)
        }
        val length = CFAttributedStringGetLength(attributed)
        CFAttributedStringSetAttributes(attributed, CFRangeMake(0, length), style.attributes, false)
        spans.forEach { span ->
            val range = CFRangeMake(span.start.toLong(), (span.end - span.start).toLong())
            when (val rich = span.style) {
                RichStyle.Bold -> if (bodyBold != null) {
                    CFAttributedStringSetAttribute(attributed, range, kCTFontAttributeName, bodyBold)
                } else {
                    // 선 색을 두지 않아 글자 색(쓴 색 포함)을 따름
                    setNumber(attributed, range, kCTStrokeWidthAttributeName, M.FAUX_BOLD)
                }

                RichStyle.Underline -> setNumber(attributed, range, kCTUnderlineStyleAttributeName, UNDERLINE_SINGLE)

                is RichStyle.Ink -> CFAttributedStringSetAttribute(
                    attributed,
                    range,
                    kCTForegroundColorAttributeName,
                    markColor(rich.color.hex)
                )

                // 바탕은 drawMarks가 칠함
                is RichStyle.Mark -> Unit
            }
        }
        return attributed
    }

    private fun createContext(path: String): CGContextRef? = memScoped {
        val url = fileUrl(path) ?: return@memScoped null
        val box = alloc<CGRect>().apply {
            origin.x = 0.0
            origin.y = 0.0
            size.width = width
            size.height = height
        }
        CGPDFContextCreateWithURL(url, box.ptr, null).also { CFRelease(url) }
    }

    private fun font(file: CGFontRef?, size: Float, bold: Boolean): CTFontRef? = file
        ?.let { CTFontCreateWithGraphicsFont(it, size.toDouble(), null, null) }
        ?: CTFontCreateUIFontForLanguage(if (bold) kCTFontUIFontEmphasizedSystem else kCTFontUIFontSystem, size.toDouble(), null)

    /** 글꼴, 색, 고정 줄 높이. [fauxBold]는 굵은 파일이 없는 고른 글꼴의 날짜 */
    private class TextStyle(private val font: CTFontRef?, lineHeight: Float, color: CGColorRef?, fauxBold: Boolean = false) {
        val lineHeight = lineHeight.toDouble()
        val attributes: CFDictionaryRef? = CFDictionaryCreateMutable(
            null,
            5,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )
            .also { dictionary ->
                font?.let { CFDictionaryAddValue(dictionary, kCTFontAttributeName, it) }
                color?.let { CFDictionaryAddValue(dictionary, kCTForegroundColorAttributeName, it) }
                val paragraph = paragraph(this.lineHeight)
                CFDictionaryAddValue(dictionary, kCTParagraphStyleAttributeName, paragraph)
                paragraph?.let(::CFRelease)
                if (fauxBold) {
                    val stroke = number(M.FAUX_BOLD)
                    CFDictionaryAddValue(dictionary, kCTStrokeWidthAttributeName, stroke)
                    stroke?.let(::CFRelease)
                }
            }

        fun release() {
            attributes?.let(::CFRelease)
            font?.let(::CFRelease)
        }

        private fun paragraph(lineHeight: Double) = memScoped {
            val value = alloc<CGFloatVar>().apply { this.value = lineHeight }
            val settings = allocArray<CTParagraphStyleSetting>(2)
            listOf(kCTParagraphStyleSpecifierMinimumLineHeight, kCTParagraphStyleSpecifierMaximumLineHeight).forEachIndexed { index, spec ->
                settings[index].spec = spec
                settings[index].valueSize = sizeOf<CGFloatVar>().convert()
                settings[index].value = value.ptr
            }
            CTParagraphStyleCreate(settings, 2u)
        }
    }

    private companion object {
        fun number(value: Double) = memScoped {
            val cell = alloc<DoubleVar>().apply { this.value = value }
            CFNumberCreate(null, kCFNumberDoubleType, cell.ptr)
        }

        fun number(value: Int) = memScoped {
            val cell = alloc<IntVar>().apply { this.value = value }
            CFNumberCreate(null, kCFNumberIntType, cell.ptr)
        }

        fun setNumber(target: CFMutableAttributedStringRef?, range: CValue<CFRange>, key: CFStringRef?, value: Double) {
            val cell = number(value)
            CFAttributedStringSetAttribute(target, range, key, cell)
            cell?.let(::CFRelease)
        }

        fun setNumber(target: CFMutableAttributedStringRef?, range: CValue<CFRange>, key: CFStringRef?, value: Int) {
            val cell = number(value)
            CFAttributedStringSetAttribute(target, range, key, cell)
            cell?.let(::CFRelease)
        }

        fun cfString(text: String): CFStringRef? = CFStringCreateWithCString(null, text, kCFStringEncodingUTF8)

        fun fileUrl(path: String): CFURLRef? {
            val string = cfString(path) ?: return null
            return CFURLCreateWithFileSystemPath(null, string, kCFURLPOSIXPathStyle, false).also { CFRelease(string) }
        }

        fun graphicsFont(path: String): CGFontRef? {
            val provider = CGDataProviderCreateWithFilename(path) ?: return null
            return CGFontCreateWithDataProvider(provider).also { CGDataProviderRelease(provider) }
        }

        /** 만들 때 바로 풀어 둠. 그린 뒤 파일을 지워도 쪽을 닫을 때 그림이 남음 */
        fun image(path: String): CGImageRef? {
            val url = fileUrl(path) ?: return null
            val source = CGImageSourceCreateWithURL(url, null)
            CFRelease(url)
            val options = CFDictionaryCreateMutable(null, 1, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
            CFDictionaryAddValue(options, kCGImageSourceShouldCacheImmediately, kCFBooleanTrue)
            return source?.let { CGImageSourceCreateImageAtIndex(it, 0u, options).also { _ -> CFRelease(it) } }
                .also { options?.let(::CFRelease) }
        }

        /** 0xAARRGGBB를 기기 RGB 색으로 */
        fun color(argb: Long): CGColorRef? = memScoped {
            val components = allocArray<DoubleVar>(RGBA_SHIFTS.size)
            RGBA_SHIFTS.forEachIndexed { index, shift -> components[index] = (argb shr shift and CHANNEL).toDouble() / CHANNEL }
            val space = CGColorSpaceCreateDeviceRGB()
            CGColorCreate(space, components).also { CGColorSpaceRelease(space) }
        }

        /** 칸 비율([ratio] = 폭/높이)에 맞게 가운데를 잘라 낸 원본 영역 */
        fun centerCrop(image: CGImageRef, ratio: Double): CValue<CGRect> {
            val width = CGImageGetWidth(image).toDouble()
            val height = CGImageGetHeight(image).toDouble()
            return if (width / height > ratio) {
                val cropped = height * ratio
                CGRectMake((width - cropped) / 2, 0.0, cropped, height)
            } else {
                val cropped = width / ratio
                CGRectMake(0.0, (height - cropped) / 2, width, cropped)
            }
        }
    }
}

// 0xAARRGGBB에서 빨강·초록·파랑·투명도 자리
private val RGBA_SHIFTS = intArrayOf(16, 8, 0, 24)
private const val CHANNEL = 0xFFL
private const val OPAQUE = 0xFF000000L
private const val HEX = 16
private const val UNDERLINE_SINGLE = 1

// 줄 수를 셀 칸에 반 줄 여유. 줄 높이 반올림에 마지막 줄이 빠지지 않게
private const val HALF_LINE = 0.5
