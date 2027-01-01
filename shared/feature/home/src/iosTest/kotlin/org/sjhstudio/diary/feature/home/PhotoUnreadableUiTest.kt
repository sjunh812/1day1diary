package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryPhoto
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.detail_unreadable_photo
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.dataUsingEncoding

/** 파일은 있는데 손상된 사진. 검은 바탕만 남기지 않고 까닭을 알림 */
@OptIn(ExperimentalTestApi::class, ExperimentalForeignApi::class)
class PhotoUnreadableUiTest {
    private val path = NSTemporaryDirectory() + "unreadable-photo.jpg"

    @BeforeTest
    fun writeDamagedFile() {
        @Suppress("CAST_NEVER_SUCCEEDS") // Kotlin 글과 NSString은 서로 바뀜
        val damaged = ("not a photo" as NSString).dataUsingEncoding(NSUTF8StringEncoding)
        NSFileManager.defaultManager.createFileAtPath(path, damaged, null)
    }

    @AfterTest
    fun removeDamagedFile() {
        NSFileManager.defaultManager.removeItemAtPath(path, null)
    }

    @Test
    fun a_damaged_photo_says_it_cannot_be_opened() = runComposeUiTest {
        var message = ""
        setContent {
            DiaryTheme(darkTheme = false) {
                message = stringResource(Res.string.detail_unreadable_photo)
                Box(Modifier.size(400.dp, 800.dp)) { ZoomablePhoto(EntryPhoto("p", path, 2000, 1000), "사진 1장") }
            }
        }

        waitUntil(timeoutMillis = 5_000) { message.isNotEmpty() && onAllNodes(hasText(message)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("사진 1장, $message").assertExists()
    }
}
