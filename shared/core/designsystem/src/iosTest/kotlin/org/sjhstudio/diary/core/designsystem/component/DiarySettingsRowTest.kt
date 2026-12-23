package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 설정 줄 값이 화살표 옆에 들어가지 않거나 이름을 낱말 중간에서 끊으면 이름 아래로 내려감
@OptIn(ExperimentalTestApi::class)
class DiarySettingsRowTest {
    private val width = 360.dp

    @Test
    fun version_and_download_progress_are_read_with_the_setting_name() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Column {
                    DiarySettingsValueRow("App version", "2.8.0")
                    DiarySettingsValueRow("Version", "2.8.1", valueNote = "Downloading 42%")
                }
            }
        }
        onNode(hasText("App version") and hasText("2.8.0")).assertExists()
        onNode(hasText("Version") and hasText("2.8.1 · Downloading 42%")).assertExists()
    }

    @Test
    fun setting_button_has_its_own_title_and_value() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                DiarySettingsRow("Theme", onClick = {}, value = "Lavender")
            }
        }
        onNode(hasText("Theme") and hasClickAction(), useUnmergedTree = true).assertExists()
        onNode(hasText("Theme") and hasText("Lavender")).assertHasClickAction()
    }

    /** 스위치(32)가 이름 한 줄(28)보다 높아도 옆에 놓인 다른 설정 줄과 높이가 같음 */
    @Test
    fun a_switch_row_is_as_tall_as_the_rows_around_it() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(width)) {
                    DiarySettingsRow("Lock method", onClick = {}, modifier = Modifier.testTag("row"))
                    DiarySettingsSwitchRow("Use lock", checked = true, onCheckedChange = {}, modifier = Modifier.testTag("switch"))
                }
            }
        }
        onNodeWithTag("row").assertHeightIsEqualTo(56.dp)
        onNodeWithTag("switch").assertHeightIsEqualTo(56.dp)
    }

    @Test
    fun long_value_moves_under_the_title_at_double_text_size() = runComposeUiTest {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(width)) {
                        DiarySettingsRow("Theme", onClick = {}, value = "Lavender · System default")
                        DiarySettingsValueRow("Version", "2.2.1", valueNote = "Downloading 42%")
                    }
                }
            }
        }
        for (text in listOf("Lavender · System default", "2.2.1 · Downloading 42%")) {
            val value = drawnText(text)
            assertFalse(value.layout().hasVisualOverflow, text)
            assertTrue(value.getUnclippedBoundsInRoot().right <= width + 0.5.dp, text)
        }
        val title = drawnText("Theme").getUnclippedBoundsInRoot()
        val value = drawnText("Lavender · System default").getUnclippedBoundsInRoot()
        assertTrue(value.top >= title.bottom, "값이 이름 아래에 있어야 함")
        assertTrue(value.left == title.left, "값이 이름과 같은 선에서 시작해야 함")
    }

    /** 이름을 그림으로 그린 줄도 오른쪽 상태를 이름과 함께 읽음 */
    @Test
    fun a_choice_row_reads_its_name_and_status() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                DiarySettingsChoiceRow("고운바탕", selected = false, onClick = {}, title = {}, status = "받기 · 2MB") {
                    BasicText("받기 · 2MB")
                }
            }
        }

        onNodeWithContentDescription("고운바탕").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "받기 · 2MB")
        )
    }

    @Test
    fun short_value_moves_under_a_long_word_title_instead_of_splitting_it() = runComposeUiTest {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(width)) { DiarySettingsRow("Stimmungsthema", onClick = {}, value = "Klassisch") }
                }
            }
        }
        val title = drawnText("Stimmungsthema")
        val value = drawnText("Klassisch").getUnclippedBoundsInRoot()
        assertEquals(1, title.layout().lineCount, "이름이 낱말 중간에서 끊기면 안 됨")
        assertTrue(value.top >= title.getUnclippedBoundsInRoot().bottom, "값이 이름 아래에 있어야 함")
    }

    @Test
    fun value_moves_under_the_title_instead_of_splitting_a_word() = runComposeUiTest {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(width)) { DiarySettingsRow("Font", onClick = {}, value = "Nanum Himnaeraneun") }
                }
            }
        }
        val title = drawnText("Font").getUnclippedBoundsInRoot()
        val value = drawnText("Nanum Himnaeraneun")
        assertFalse(value.layout().splitsWord(), "값이 낱말 중간에서 끊기면 안 됨")
        assertTrue(value.getUnclippedBoundsInRoot().top >= title.bottom, "값이 이름 아래에 있어야 함")
    }

    @Test
    fun unspaced_value_moves_under_the_title_instead_of_wrapping() = runComposeUiTest {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(width)) { DiarySettingsRow("フォント", onClick = {}, value = "システムフォント") }
                }
            }
        }
        val title = drawnText("フォント").getUnclippedBoundsInRoot()
        val value = drawnText("システムフォント")
        assertEquals(1, value.layout().lineCount, "띄어쓰기 없는 값이 꺾이면 안 됨")
        assertTrue(value.getUnclippedBoundsInRoot().top >= title.bottom, "값이 이름 아래에 있어야 함")
    }

    @Test
    fun short_value_stays_beside_the_chevron() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(width)) { DiarySettingsRow("Theme", onClick = {}, value = "Lavender · System default") }
            }
        }
        val title = drawnText("Theme").getUnclippedBoundsInRoot()
        val value = drawnText("Lavender · System default").getUnclippedBoundsInRoot()
        assertTrue(value.left > title.right, "값이 이름 오른쪽에 있어야 함")
        assertTrue(value.top < title.bottom, "값이 이름과 같은 줄에 있어야 함")
    }

    @Test
    fun value_stays_on_one_line_when_it_fits_beside_the_title() = runComposeUiTest {
        val rows =
            listOf(
                "Design" to "Lavendel · Systemstandard",
                "Theme" to "Lavender · System default",
                "テーマ" to "ラベンダー · システム設定"
            )
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(width)) { rows.forEach { (title, value) -> DiarySettingsRow(title, onClick = {}, value = value) } }
            }
        }
        for ((title, value) in rows) {
            val name = drawnText(title)
            val side = drawnText(value)
            assertEquals(1, side.layout().lineCount, "$value: 빈자리가 있으면 꺾이면 안 됨")
            assertEquals(1, name.layout().lineCount, "$title: 값에 밀려 꺾이면 안 됨")
            assertTrue(side.getUnclippedBoundsInRoot().left >= name.getUnclippedBoundsInRoot().right + 12.dp, "$title: 이름과 값 사이 12")
        }
    }

    // 폭을 조금씩 줄여 옆 한 줄에서 두 줄, 이름 아래로 바뀌는 경계를 모두 지나감
    @Test
    fun title_and_value_never_clip_or_split_at_any_width() = runComposeUiTest {
        val rowWidth = mutableStateOf(width)
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(rowWidth.value)) { DiarySettingsRow("Design", onClick = {}, value = "Lavendel · Systemstandard") }
            }
        }
        val title = drawnText("Design")
        val value = drawnText("Lavendel · Systemstandard")
        for (step in 360 downTo 200 step 2) {
            rowWidth.value = step.dp
            waitForIdle()
            assertEquals(1, title.layout().lineCount, "폭 $step")
            assertFalse(value.layout().hasVisualOverflow || value.layout().splitsWord(), "폭 $step")
            val name = title.getUnclippedBoundsInRoot()
            val side = value.getUnclippedBoundsInRoot()
            assertTrue(side.left >= name.right || side.top >= name.bottom, "폭 $step: 이름과 값이 겹치면 안 됨")
        }
    }

    // iOS는 화면을 다시 만들지 않고 글자 배율만 바꿈
    @Test
    fun row_follows_text_size_changed_while_open() = runComposeUiTest {
        val fontScale = mutableFloatStateOf(1f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale.floatValue)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(width)) { DiarySettingsRow("Theme", onClick = {}, value = "Lavender · System default") }
                }
            }
        }
        val title = drawnText("Theme")
        val value = drawnText("Lavender · System default")
        val before = title.getUnclippedBoundsInRoot() to value.getUnclippedBoundsInRoot()

        fontScale.floatValue = 2f
        waitForIdle()
        assertTrue(value.getUnclippedBoundsInRoot().top >= title.getUnclippedBoundsInRoot().bottom, "커지면 값이 이름 아래로 내려가야 함")
        assertFalse(value.layout().hasVisualOverflow, "커진 값이 잘리면 안 됨")

        fontScale.floatValue = 1f
        waitForIdle()
        assertEquals(before, title.getUnclippedBoundsInRoot() to value.getUnclippedBoundsInRoot(), "되돌리면 처음 배치로 돌아와야 함")
    }

    // 줄 전체에 붙은 설명과 구별해 실제 글자 크기와 위치를 잰다.
    private fun ComposeUiTest.drawnText(text: String) =
        onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        check(fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        return layouts.single()
    }
}
