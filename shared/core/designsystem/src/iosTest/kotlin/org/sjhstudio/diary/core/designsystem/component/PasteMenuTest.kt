package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// 입력칸 메뉴에서 항목을 고른 뒤 메뉴가 정리되는지 확인
@OptIn(ExperimentalTestApi::class)
class PasteMenuTest {
    @Test
    fun picking_an_item_clears_the_menu() = runComposeUiTest {
        val menu = SystemMenu()
        val text = TextFieldState("하루")
        setContent {
            CompositionLocalProvider(LocalTextToolbar provides menu) {
                PasteMenu { BasicTextField(text, it.testTag("field")) }
            }
        }
        onNodeWithTag("field").performTouchInput { doubleClick() }
        waitForIdle()
        assertTrue(menu.kept, "메뉴가 열림")

        runOnIdle { menu.pickCut() }
        waitForIdle()

        assertEquals("", text.text.toString())
        assertFalse(menu.kept, "메뉴가 정리됨")
    }
}

/** 항목을 고르면 앱에 알리기 전에 스스로 닫히는 iOS 메뉴 */
private class SystemMenu : TextToolbar {
    private var cut: (() -> Unit)? = null

    /** 정리하지 않으면 글이 바뀔 때 다시 열림 */
    var kept = false
        private set

    override var status = TextToolbarStatus.Hidden
        private set

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        cut = onCutRequested
        kept = true
        status = TextToolbarStatus.Shown
    }

    override fun hide() {
        kept = false
        status = TextToolbarStatus.Hidden
    }

    fun pickCut() {
        status = TextToolbarStatus.Hidden
        checkNotNull(cut)()
    }
}
