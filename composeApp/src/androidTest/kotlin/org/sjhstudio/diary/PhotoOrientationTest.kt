package org.sjhstudio.diary

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.migration.AndroidImageSizeReader
import org.sjhstudio.diary.core.platform.ImageDecoder
import org.sjhstudio.diary.core.platform.ImageSize

@RunWith(AndroidJUnit4::class)
class PhotoOrientationTest {
    @get:Rule
    val folder = TemporaryFolder(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)

    @Test
    fun imported_dimensions_match_the_thumbnail_for_all_exif_orientations() {
        val original = folder.newFile("original.jpg")
        writeImage(original, Bitmap.CompressFormat.JPEG)
        val preview = folder.newFile("preview.jpg")
        val exif = ExifInterface(original)
        val rotated = setOf(
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE
        )
        for (orientation in ExifInterface.ORIENTATION_NORMAL..ExifInterface.ORIENTATION_ROTATE_270) {
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            exif.saveAttributes()
            val expected = if (orientation in rotated) ImageSize(32, 64) else ImageSize(64, 32)
            assertEquals(expected.width to expected.height, AndroidImageSizeReader.read(original.path))
            assertTrue(ImageDecoder.writeThumbnail(original.path, preview.path, 64, 90))
            assertEquals(expected, ImageDecoder.size(preview.path))
        }
    }

    @Test
    fun transparent_pixels_are_white_in_the_jpeg_thumbnail() {
        val original = folder.newFile("transparent.png")
        writeImage(original, Bitmap.CompressFormat.PNG)
        val preview = folder.newFile("preview.jpg")
        assertTrue(ImageDecoder.writeThumbnail(original.path, preview.path, 64, 90))
        val result = android.graphics.BitmapFactory.decodeFile(preview.path)
        assertEquals(Color.WHITE, result.getPixel(0, 0))
        result.recycle()
    }

    private fun writeImage(file: File, format: Bitmap.CompressFormat) {
        val bitmap = createBitmap(64, 32)
        file.outputStream().use { assertTrue(bitmap.compress(format, 100, it)) }
        bitmap.recycle()
    }
}
