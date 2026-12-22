package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryPhoto
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.detail_elsewhere_photo
import org.sjhstudio.diary.feature.home.resources.detail_missing_photo
import org.sjhstudio.diary.feature.home.resources.detail_photo_label

@OptIn(ExperimentalTestApi::class)
class GalleryLabelUiTest {
    /** 이름이 없으면 화면 읽기가 "이미지"로만 읽어 몇 번째 사진인지, 왜 안 보이는지 알 수 없음 */
    @Test
    fun screen_readers_hear_which_photo_it_is() = runComposeUiTest {
        val photos = listOf(
            EntryPhoto("a", "/a.jpg", 400, 300),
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
                name(1),
                "${name(2)}, ${text(Res.string.detail_elsewhere_photo)}",
                "${name(3)}, ${text(Res.string.detail_missing_photo)}"
            ),
            read
        )
    }

    private fun name(number: Int) = runBlocking { getString(Res.string.detail_photo_label, number) }

    private fun text(resource: StringResource) = runBlocking { getString(resource) }
}
