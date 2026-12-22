package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_format_bold
import org.sjhstudio.diary.feature.write.resources.write_format_color
import org.sjhstudio.diary.feature.write.resources.write_format_mark

// 색을 고르다 뒤로 가면 쓰기 화면이 닫히지 않고 도구로 먼저 돌아가야 함
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PaletteBackUiTest {
    private val back = DirectNavigationEventInput()
    private val owner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(back) }
    }

    @Test
    fun back_closes_the_palette_before_the_screen() = runComposeUiTest {
        var closed = 0
        var bold = ""
        val rich = RichTextState()
        val palettes = mutableListOf<String>()
        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                DiaryTheme(darkTheme = false) {
                    bold = stringResource(Res.string.write_format_bold)
                    palettes += listOf(stringResource(Res.string.write_format_color), stringResource(Res.string.write_format_mark))
                    BackHandler { closed++ }
                    val colors = DiaryTheme.colors
                    remember { WriteTools(rich, { EditorColors(colors) }) { _, _, _ -> } }.Toolbar(onPhoto = null, onCamera = null)
                }
            }
        }
        for (palette in palettes.distinct()) {
            onNodeWithContentDescription(palette).performClick()
            waitForIdle()
            onNodeWithContentDescription(bold).assertDoesNotExist()

            runOnIdle { back.backCompleted() }
            waitForIdle()
            onNodeWithContentDescription(bold).assertIsDisplayed()
            assertEquals(0, closed)
        }
        runOnIdle { back.backCompleted() }
        assertEquals(1, closed)
    }
}
