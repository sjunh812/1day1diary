package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryPhoto
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.detail_elsewhere_photo
import org.sjhstudio.diary.feature.home.resources.detail_missing_photo
import org.sjhstudio.diary.feature.home.resources.detail_photo_label
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create

@OptIn(ExperimentalTestApi::class, ExperimentalForeignApi::class, BetaInteropApi::class)
class GalleryLabelUiTest {
    private val path = NSTemporaryDirectory() + "gallery-label.png"

    /** 열리지 않는 파일이면 까닭까지 읽으므로 실제 그림을 둠 */
    @BeforeTest
    fun writePhoto() {
        NSFileManager.defaultManager.createFileAtPath(path, NSData.create(base64EncodedString = PIXEL, options = 0u), null)
    }

    @AfterTest
    fun removePhoto() {
        NSFileManager.defaultManager.removeItemAtPath(path, null)
    }

    /** 이름이 없으면 화면 읽기가 "이미지"로만 읽어 몇 번째 사진인지, 왜 안 보이는지 알 수 없음 */
    @Test
    fun screen_readers_hear_which_photo_it_is() = runComposeUiTest {
        val photos = listOf(
            EntryPhoto("a", path, 400, 300),
            EntryPhoto("b", null, null, null, pending = true),
            EntryPhoto("c", null, null, null)
        )
        setContent {
            DiaryTheme(darkTheme = false) { GalleryCells(photos, onPhoto = {}, Modifier.size(300.dp, 200.dp)) }
        }

        val read = onAllNodes(hasClickAction()).fetchSemanticsNodes().map {
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.single()
        }

        assertEquals(
            listOf(
                name(1, photos.size),
                "${name(2, photos.size)}, ${text(Res.string.detail_elsewhere_photo)}",
                "${name(3, photos.size)}, ${text(Res.string.detail_missing_photo)}"
            ),
            read
        )
    }

    @Test
    fun gallery_counts_all_photos_and_opens_the_announced_one() = runComposeUiTest {
        val photos = List(5) { EntryPhoto("p$it", path, 2000, 1000) }
        val opened = mutableListOf<Int>()
        setContent {
            DiaryTheme(darkTheme = false) {
                GalleryCells(photos, { opened.add(it) }, Modifier.size(320.dp, 240.dp))
            }
        }
        for (position in 1..3) {
            onNodeWithContentDescription(name(position, photos.size)).performClick()
        }
        runOnIdle { assertEquals(listOf(0, 1, 2), opened) }
    }

    private fun name(number: Int, count: Int) = runBlocking { getString(Res.string.detail_photo_label, number, count) }

    private fun text(resource: StringResource) = runBlocking { getString(resource) }

    private companion object {
        const val PIXEL = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
    }
}
