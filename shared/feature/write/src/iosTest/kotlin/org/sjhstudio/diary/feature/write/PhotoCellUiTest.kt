package org.sjhstudio.diary.feature.write

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DraftPhoto

@OptIn(ExperimentalTestApi::class)
class PhotoCellUiTest {
    /** 끌 수 없는 화면 읽기에서도 사진 순서를 바꿈. 끝에 있는 사진에는 갈 수 있는 쪽만 */
    @Test
    fun photo_order_can_be_changed_without_dragging() = runComposeUiTest {
        var moved = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                PhotoCell(
                    photo = DraftPhoto("a.jpg", "a", width = null, height = null, byteSize = null),
                    number = 1,
                    mediaPath = { it },
                    dragging = false,
                    onRemove = {},
                    onMoveAfter = { moved++ }
                )
            }
        }

        val actions = onNode(hasClickAction()).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(1, actions.size)
        runOnIdle { actions.single().action() }
        assertEquals(1, moved)
    }
}
