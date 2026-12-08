package org.sjhstudio.diary.core.export

import kotlinx.cinterop.CValue
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import okio.IOException
import org.sjhstudio.diary.core.export.PdfMetrics as M
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFAttributedStringCreate
import platform.CoreFoundation.CFAttributedStringGetLength
import platform.CoreFoundation.CFAttributedStringRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRangeMake
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFURLCreateWithFileSystemPath
import platform.CoreFoundation.CFURLRef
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
import platform.CoreGraphics.CGPathCreateWithRect
import platform.CoreGraphics.CGPathRelease
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.CoreText.CTFontCreateUIFontForLanguage
import platform.CoreText.CTFontCreateWithGraphicsFont
import platform.CoreText.CTFontRef
import platform.CoreText.CTFrameDraw
import platform.CoreText.CTFrameGetLines
import platform.CoreText.CTFrameGetVisibleStringRange
import platform.CoreText.CTFrameRef
import platform.CoreText.CTFramesetterCreateFrame
import platform.CoreText.CTFramesetterCreateWithAttributedString
import platform.CoreText.CTFramesetterRef
import platform.CoreText.CTLineCreateWithAttributedString
import platform.CoreText.CTLineDraw
import platform.CoreText.CTLineGetTypographicBounds
import platform.CoreText.CTParagraphStyleCreate
import platform.CoreText.CTParagraphStyleSetting
import platform.CoreText.kCTFontAttributeName
import platform.CoreText.kCTFontUIFontEmphasizedSystem
import platform.CoreText.kCTFontUIFontSystem
import platform.CoreText.kCTForegroundColorAttributeName
import platform.CoreText.kCTParagraphStyleAttributeName
import platform.CoreText.kCTParagraphStyleSpecifierMaximumLineHeight
import platform.CoreText.kCTParagraphStyleSpecifierMinimumLineHeight
import platform.ImageIO.CGImageSourceCreateImageAtIndex
import platform.ImageIO.CGImageSourceCreateWithURL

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
private class IosPdfWriter(path: String, private val style: PdfStyle) : PdfWriter {
    private val width = style.page.width.toDouble()
    private val height = style.page.height.toDouble()
    private val contentWidth = width - 2 * M.MARGIN
    private val bottom = height - M.MARGIN_BOTTOM

    private val context: CGContextRef = createContext(path) ?: throw IOException("PDF 파일을 열지 못함")

    private val ink = color(M.INK)
    private val inkSecondary = color(M.INK_SECONDARY)
    private val inkRule = color(M.INK_RULE)

    private val regularFont = style.assets.regularFont?.let(::graphicsFont)
    private val semiBoldFont = style.assets.semiBoldFont?.let(::graphicsFont)
    private val boldFont = style.assets.boldFont?.let(::graphicsFont)

    private val title = TextStyle(font(boldFont, M.TITLE_SIZE, bold = true), M.TITLE_LINE, ink)
    private val heading = TextStyle(font(semiBoldFont, M.HEADING_SIZE, bold = true), M.HEADING_LINE, ink)
    private val details = TextStyle(font(regularFont, M.DETAILS_SIZE, bold = false), M.DETAILS_LINE, inkSecondary)
    private val body = TextStyle(font(regularFont, M.BODY_SIZE, bold = false), M.BODY_LINE, ink)
    private val footer = TextStyle(font(regularFont, M.FOOTER_SIZE, bold = false), M.FOOTER_SIZE, inkSecondary)
    private val icon = style.assets.icon?.let(::image)

    private var pageOpen = false
    private var y = 0.0
    private var firstOnPage = true

    override fun title(title: String, count: String) {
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
        val head = lines(entry.heading, heading) * heading.lineHeight + M.AFTER_HEADING +
            if (entry.details.isEmpty()) 0.0 else lines(entry.details, details) * details.lineHeight + M.AFTER_DETAILS
        val kept = minOf(M.KEEP_WITH_HEADING, lines(entry.body.text, body)) * body.lineHeight
        if (pageOpen && !firstOnPage && y + head + kept > bottom) newPage()
        drawBlock(entry.heading, heading)
        y += M.AFTER_HEADING
        if (entry.details.isNotEmpty()) {
            drawBlock(entry.details, details)
            y += M.AFTER_DETAILS
        }
        drawBlock(entry.body.text, body)
        if (entry.photos.isNotEmpty()) drawPhotos(entry.photos)
        firstOnPage = false
    }

    override fun finish() {
        if (!pageOpen) newPage()
        closePage()
        release()
    }

    override fun abort() {
        if (pageOpen) CGPDFContextEndPage(context)
        release()
    }

    private fun release() {
        CGPDFContextClose(context)
        CGContextRelease(context)
        listOf(title, heading, details, body, footer).forEach(TextStyle::release)
        listOfNotNull(regularFont, semiBoldFont, boldFont).forEach(::CGFontRelease)
        listOf(ink, inkSecondary, inkRule).forEach(::CGColorRelease)
        icon?.let(::CGImageRelease)
    }

    private fun newPage() {
        if (pageOpen) closePage()
        CGPDFContextBeginPage(context, null)
        // 그림 좌표는 PDF 기본 그대로. 글자 행렬만 처음 값으로
        CGContextSetTextMatrix(context, CGAffineTransformMake(1.0, 0.0, 0.0, 1.0, 0.0, 0.0))
        pageOpen = true
        y = M.MARGIN.toDouble()
        firstOnPage = true
    }

    private fun ensurePage() {
        if (!pageOpen) newPage()
    }

    /** 아이콘과 앱 이름을 한 묶음으로 아래 가운데에 */
    private fun closePage() {
        val line = attributed(style.footer, footer).let { text ->
            CTLineCreateWithAttributedString(text).also { CFRelease(text) }
        }
        if (line != null) {
            memScoped {
                val ascent = alloc<CGFloatVar>()
                val descent = alloc<CGFloatVar>()
                val textWidth = CTLineGetTypographicBounds(line, ascent.ptr, descent.ptr, null)
                val iconWidth = if (icon != null) (M.FOOTER_ICON + M.FOOTER_ICON_GAP).toDouble() else 0.0
                val left = (width - iconWidth - textWidth) / 2
                val baseline = M.FOOTER_BOTTOM + descent.value
                icon?.let {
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
    private fun drawBlock(text: String, style: TextStyle) {
        if (text.isEmpty()) return
        withSetter(text, style) { setter, length ->
            var start = 0L
            while (start < length) {
                ensurePage()
                var frame = frame(setter, start, bottom - y)
                if (lineCount(frame) == 0L && !firstOnPage) {
                    CFRelease(frame)
                    newPage()
                    frame = frame(setter, start, bottom - y)
                }
                val count = lineCount(frame)
                // 빈 쪽에도 한 줄이 들어가지 않으면 멈춤(쪽보다 큰 줄 높이는 없음)
                if (count == 0L) {
                    CFRelease(frame)
                    break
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

    /** 쪽 너비에 놓았을 때 줄 수 */
    private fun lines(text: String, style: TextStyle): Int {
        if (text.isEmpty()) return 0
        var count = 0
        withSetter(text, style) { setter, _ ->
            val frame = frame(setter, 0, Double.MAX_VALUE / 2)
            count = lineCount(frame).toInt()
            CFRelease(frame)
        }
        return count
    }

    private inline fun withSetter(text: String, style: TextStyle, block: (CTFramesetterRef, Long) -> Unit) {
        val attributed = attributed(text, style) ?: return
        val setter = CTFramesetterCreateWithAttributedString(attributed)
        try {
            if (setter != null) block(setter, CFAttributedStringGetLength(attributed))
        } finally {
            setter?.let(::CFRelease)
            CFRelease(attributed)
        }
    }

    /** 위에서 [y]부터 [available] 높이의 칸 */
    private fun frame(setter: CTFramesetterRef, start: Long, available: Double): CTFrameRef? {
        val path = CGPathCreateWithRect(rect(M.MARGIN.toDouble(), y, contentWidth, available), null)
        return CTFramesetterCreateFrame(setter, CFRangeMake(start, 0), path, null).also { CGPathRelease(path) }
    }

    private fun lineCount(frame: CTFrameRef?): Long = frame?.let { CFArrayGetCount(CTFrameGetLines(it)) } ?: 0L

    /** 위에서 잰 칸을 PDF 좌표로 */
    private fun rect(x: Double, top: Double, width: Double, height: Double): CValue<CGRect> =
        CGRectMake(x, this.height - top - height, width, height)

    private fun attributed(text: String, style: TextStyle): CFAttributedStringRef? {
        val string = cfString(text) ?: return null
        return CFAttributedStringCreate(null, string, style.attributes).also { CFRelease(string) }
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

    /** 글꼴, 색, 고정 줄 높이 */
    private class TextStyle(private val font: CTFontRef?, lineHeight: Float, color: CGColorRef?) {
        val lineHeight = lineHeight.toDouble()
        val attributes: CFDictionaryRef? = CFDictionaryCreateMutable(
            null,
            3,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )
            .also { dictionary ->
                font?.let { CFDictionaryAddValue(dictionary, kCTFontAttributeName, it) }
                color?.let { CFDictionaryAddValue(dictionary, kCTForegroundColorAttributeName, it) }
                val paragraph = paragraph(this.lineHeight)
                CFDictionaryAddValue(dictionary, kCTParagraphStyleAttributeName, paragraph)
                paragraph?.let(::CFRelease)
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
        fun cfString(text: String): CFStringRef? = CFStringCreateWithCString(null, text, kCFStringEncodingUTF8)

        fun fileUrl(path: String): CFURLRef? {
            val string = cfString(path) ?: return null
            return CFURLCreateWithFileSystemPath(null, string, kCFURLPOSIXPathStyle, false).also { CFRelease(string) }
        }

        fun graphicsFont(path: String): CGFontRef? {
            val provider = CGDataProviderCreateWithFilename(path) ?: return null
            return CGFontCreateWithDataProvider(provider).also { CGDataProviderRelease(provider) }
        }

        fun image(path: String): CGImageRef? {
            val url = fileUrl(path) ?: return null
            val source = CGImageSourceCreateWithURL(url, null)
            CFRelease(url)
            return source?.let { CGImageSourceCreateImageAtIndex(it, 0u, null).also { _ -> CFRelease(it) } }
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
