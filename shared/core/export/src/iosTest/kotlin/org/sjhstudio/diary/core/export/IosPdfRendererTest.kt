package org.sjhstudio.diary.core.export

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.get
import kotlinx.cinterop.reinterpret
import org.sjhstudio.diary.core.model.RichText
import platform.CoreFoundation.CFURLRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGBitmapContextGetData
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawPDFPage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGPDFDocumentCreateWithURL
import platform.CoreGraphics.CGPDFDocumentGetPage
import platform.CoreGraphics.CGPDFDocumentRelease
import platform.CoreGraphics.CGRectMake
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.writeToFile
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePNGRepresentation

@OptIn(ExperimentalForeignApi::class)
class IosPdfRendererTest {
    private val directory = NSTemporaryDirectory() + "pdf-${Random.nextLong()}"
    private val files = NSFileManager.defaultManager

    init {
        files.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
    }

    @AfterTest
    fun cleanUp() {
        files.removeItemAtPath(directory, error = null)
    }

    // 내보내기는 한 편을 그린 뒤 쪽을 닫기 전에 줄인 사진을 지움
    @Test
    fun photo_stays_when_file_is_deleted_before_page_closes() {
        val photo = "$directory/photo-0.jpg"
        writeRedJpeg(photo)
        val pdf = "$directory/out.pdf"
        val writer = IosPdfRenderer().open(pdf, PdfStyle(PageSize.A4, PdfAssets(), "footer"))
        writer.title("title", "1")
        writer.entry(ExportEntry("heading", "details", RichText("body", emptyList()), listOf(photo)))
        files.removeItemAtPath(photo, error = null)
        writer.finish()

        assertTrue(redPixels(pdf) > MIN_PHOTO_PIXELS)
    }

    // 같은 기분 얼굴은 PDF에 한 번만 들어감
    @Test
    fun same_face_is_stored_once() {
        val face = "$directory/face.png"
        writeNoisePng(face)
        val size = { entries: Int ->
            val pdf = "$directory/out-$entries.pdf"
            val writer = IosPdfRenderer().open(pdf, PdfStyle(PageSize.A4, PdfAssets(), "footer"))
            writer.title("title", "$entries")
            repeat(entries) { writer.entry(ExportEntry("heading", "", RichText("body", emptyList()), emptyList(), face)) }
            writer.finish()
            (files.attributesOfItemAtPath(pdf, error = null)!![NSFileSize] as NSNumber).longValue
        }
        val one = size(1)
        val many = size(FACE_ENTRIES)

        assertTrue(many < one * 2, "one=$one many=$many")
    }

    private fun writeNoisePng(path: String) {
        val space = CGColorSpaceCreateDeviceRGB()
        val context = CGBitmapContextCreate(null, FACE_SIDE, FACE_SIDE, 8u, 0u, space, CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value)
        CGColorSpaceRelease(space)
        val random = Random(1)
        for (x in 0 until FACE_SIDE.toInt()) {
            for (y in 0 until FACE_SIDE.toInt()) {
                CGContextSetRGBFillColor(context, random.nextDouble(), random.nextDouble(), random.nextDouble(), 1.0)
                CGContextFillRect(context, CGRectMake(x.toDouble(), y.toDouble(), 1.0, 1.0))
            }
        }
        val image = CGBitmapContextCreateImage(context)
        CGContextRelease(context)
        UIImagePNGRepresentation(UIImage(cGImage = image))!!.writeToFile(path, atomically = true)
        CGImageRelease(image)
    }

    private fun writeRedJpeg(path: String) {
        val space = CGColorSpaceCreateDeviceRGB()
        val context = CGBitmapContextCreate(null, PHOTO_W, PHOTO_H, 8u, 0u, space, CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value)
        CGColorSpaceRelease(space)
        CGContextSetRGBFillColor(context, 1.0, 0.0, 0.0, 1.0)
        CGContextFillRect(context, CGRectMake(0.0, 0.0, PHOTO_W.toDouble(), PHOTO_H.toDouble()))
        val image = CGBitmapContextCreateImage(context)
        CGContextRelease(context)
        UIImageJPEGRepresentation(UIImage(cGImage = image), JPEG_QUALITY)!!.writeToFile(path, atomically = true)
        CGImageRelease(image)
    }

    /** 첫 쪽(본문)을 그려 빨간 점 수를 셈 */
    private fun redPixels(path: String): Int {
        val url: CFURLRef? = CFBridgingRetain(NSURL.fileURLWithPath(path))?.reinterpret()
        val document = CGPDFDocumentCreateWithURL(url)
        CFBridgingRelease(url)
        val space = CGColorSpaceCreateDeviceRGB()
        val context = CGBitmapContextCreate(null, PAGE_W, PAGE_H, 8u, 0u, space, CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value)
        CGColorSpaceRelease(space)
        CGContextSetRGBFillColor(context, 1.0, 1.0, 1.0, 1.0)
        CGContextFillRect(context, CGRectMake(0.0, 0.0, PAGE_W.toDouble(), PAGE_H.toDouble()))
        CGContextDrawPDFPage(context, CGPDFDocumentGetPage(document, 1u))
        CGPDFDocumentRelease(document)
        val pixels = CGBitmapContextGetData(context)!!.reinterpret<UByteVar>()
        var count = 0
        for (i in 0 until (PAGE_W * PAGE_H).toInt()) {
            val r = pixels[i * 4].toInt()
            val g = pixels[i * 4 + 1].toInt()
            val b = pixels[i * 4 + 2].toInt()
            if (r > RED && g < OTHER && b < OTHER) count++
        }
        CGContextRelease(context)
        return count
    }

    private companion object {
        const val PHOTO_W = 200uL
        const val PHOTO_H = 150uL
        const val PAGE_W = 595uL
        const val PAGE_H = 842uL
        const val JPEG_QUALITY = 0.9
        const val RED = 200
        const val OTHER = 60
        const val MIN_PHOTO_PIXELS = 1_000
        const val FACE_SIDE = 192uL
        const val FACE_ENTRIES = 30
    }
}
