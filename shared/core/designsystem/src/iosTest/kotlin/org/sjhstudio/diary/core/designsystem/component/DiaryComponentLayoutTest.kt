package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter

// 공통 부품의 크기와 배치가 `docs/design.md` 규격을 지키는지 확인
@OptIn(ExperimentalTestApi::class)
class DiaryComponentLayoutTest {
    @Test
    fun range_starts_with_only_the_start_date_available() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(292.dp)) {
                    DiaryDateSlots("시작일", null, "종료일", null, "날짜 선택", DiaryDateSlot.Start, {}, null)
                }
            }
        }
        val slot = onNodeWithText("시작일").assertIsSelected().assertIsEnabled().getBoundsInRoot()
        val label = onNodeWithText("시작일", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(16.dp, label.left - slot.left)
        assertEquals(16.dp, label.top - slot.top)
        assertEquals(8.dp, onNodeWithText("종료일").getBoundsInRoot().left - slot.right)
        onNodeWithText("종료일").assertIsNotSelected().assertIsNotEnabled()
    }

    @Test
    fun search_clear_touch_is_48_without_growing_the_field() = runComposeUiTest {
        val text = TextFieldState("일기")
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) {
                    DiarySearchField(text, "찾기", "지우기", Modifier.fillMaxWidth().testTag("field"))
                }
            }
        }
        onNodeWithTag("field").assertHeightIsEqualTo(44.dp)
        onNodeWithContentDescription("지우기").assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).performClick()
        waitForIdle()
        assertEquals("", text.text.toString())
    }

    @Test
    fun toast_with_action_stays_52_tall_and_action_touch_is_48() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            DiaryTheme(darkTheme = false) {
                val state = remember { DiaryToastState() }
                LaunchedEffect(Unit) { state.show("휴지통으로 옮겼어요", actionLabel = "되돌리기") }
                Box(Modifier.width(360.dp)) { DiaryToastHost(state, Modifier.testTag("toast")) }
            }
        }
        mainClock.advanceTimeBy(500)
        onNodeWithTag("toast").assertHeightIsEqualTo(52.dp)
        onNodeWithText("되돌리기").assertHeightIsEqualTo(48.dp)
        assertTrue(onNodeWithText("되돌리기").getBoundsInRoot().let { it.right - it.left } >= 48.dp)
    }

    @Test
    fun short_settings_value_stays_at_the_end_of_the_row() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiarySettingsValueRow("언어", "한국어") }
            }
        }
        val value = onNodeWithText("한국어", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(340.dp, value.right)
    }

    @Test
    fun long_settings_value_moves_under_the_name() = runComposeUiTest {
        val long = "아주아주아주아주아주아주아주아주아주아주아주아주아주아주아주아주아주아주아주긴값"
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiarySettingsValueRow("계정", long) }
            }
        }
        val title = onNodeWithText("계정", useUnmergedTree = true).getBoundsInRoot()
        val value = onNodeWithText(long, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(title.right - title.left > 0.dp)
        assertTrue(value.top >= title.bottom)
        assertEquals(title.left, value.left)
        assertTrue(value.right <= 340.dp)
    }

    @Test
    fun short_value_sits_at_the_right_edge() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiaryValueRow("옮긴 일기", "1,284편") }
            }
        }
        val name = onNodeWithText("옮긴 일기", useUnmergedTree = true).getBoundsInRoot()
        val value = onNodeWithText("1,284편", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(name.top, value.top)
        assertEquals(340.dp, value.right)
    }

    @Test
    fun long_value_moves_under_the_name_instead_of_squeezing_it() = runComposeUiTest {
        val long = "2026년 11월 14일 오후 11시 59분에 받은 아주 긴 값"
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiaryValueRow("받은 날", long) }
            }
        }
        val name = onNodeWithText("받은 날", useUnmergedTree = true).getBoundsInRoot()
        val value = onNodeWithText(long, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(value.top >= name.bottom)
        assertEquals(name.left, value.left)
        assertTrue(value.right <= 340.dp)
    }

    // 큰 글자에서 값이 아랫줄로 내려가도 제 이름에 더 가까워야 짝이 헷갈리지 않음
    @Test
    fun a_value_under_its_name_stays_closer_to_it_than_to_the_next_name() = runComposeUiTest {
        val rows = listOf("Übertragene Einträge" to "1.284 Einträge", "Nicht gefundene Fotos" to "33 Fotos")
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(360.dp)) { rows.forEach { (name, value) -> DiaryValueRow(name, value) } }
                }
            }
        }
        val name = onNodeWithText(rows[0].first, useUnmergedTree = true).getBoundsInRoot()
        val value = onNodeWithText(rows[0].second, useUnmergedTree = true).getBoundsInRoot()
        val next = onNodeWithText(rows[1].first, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(value.top >= name.bottom)
        assertTrue(next.top - value.bottom > (value.top - name.bottom) * 2)
    }

    // "Stimmungst / hemen"처럼 쪼개지지 않고 글자를 줄여 한 줄
    @Test
    fun a_title_shrinks_when_one_word_is_wider_than_the_line() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                DiaryTheme(darkTheme = false) {
                    Column(Modifier.width(320.dp)) {
                        DiaryResultHeader(DiaryIcons.CircleCheck, "Stimmungsthemen")
                        DiaryResultHeader(DiaryIcons.CircleCheck, "Backup")
                    }
                }
            }
        }
        val long = onNodeWithText("Stimmungsthemen").getBoundsInRoot()
        val short = onNodeWithText("Backup").getBoundsInRoot()
        assertEquals(short.bottom - short.top, long.bottom - long.top)
    }

    // "ラベンダ / ー"처럼 쪼개지지 않고 글자를 줄여 한 줄
    @Test
    fun a_color_name_shrinks_when_it_is_wider_than_the_swatch() = runComposeUiTest {
        val names = listOf("プラム", "ラベンダー", "フォレスト")
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f)) {
                DiaryTheme(darkTheme = false) {
                    Row { names.forEach { DiaryThemeSwatch(it, it, Color.Magenta, Color.White, selected = false, onClick = {}) } }
                }
            }
        }
        val heights = names.map { name ->
            onNodeWithText(name, useUnmergedTree = true).getBoundsInRoot().let { it.bottom - it.top }
        }
        assertTrue(heights.all { it <= heights.first() }, "$heights")
    }

    @Test
    fun a_short_note_stays_above_the_button() = actionScroll(note = "앱을 켜두세요", fontScale = 1f) { note, button, _ ->
        assertEquals(DiarySpacing.x3, button.top - note.bottom)
    }

    // 큰 글자의 긴 안내 글이 버튼과 함께 고정되면 진행 상황을 다 덮음
    @Test
    fun a_long_note_scrolls_after_the_content() =
        actionScroll(note = "앱을 나가도 계속 받고, 끝나면 알림으로 알려드려요. ".repeat(3).trim(), fontScale = 2f) { note, _, content ->
            assertTrue(note.top >= content.bottom)
        }

    private fun actionScroll(note: String, fontScale: Float, check: (note: DpRect, button: DpRect, content: DpRect) -> Unit) =
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    DiaryTheme(darkTheme = false) {
                        Column(Modifier.requiredSize(360.dp, 600.dp)) {
                            DiaryActionScroll(bottom = { DiaryButton("일기 먼저 보기", {}, Modifier.testTag("button")) }, note = note) {
                                Box(Modifier.fillMaxWidth().height(400.dp).testTag("content"))
                            }
                        }
                    }
                }
            }
            check(
                onNodeWithText(note).getBoundsInRoot(),
                onNodeWithTag("button").getBoundsInRoot(),
                onNodeWithTag("content").getBoundsInRoot()
            )
        }

    @Test
    fun a_single_line_value_row_keeps_its_height() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiaryValueRow("옮긴 일기", "1,284편", Modifier.testTag("row")) }
            }
        }
        onNodeWithTag("row").assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun chip_keeps_its_text_in_a_lazy_row() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                LazyRow(Modifier.width(360.dp)) {
                    item { DiaryChip("기분", selected = false, onClick = {}, trailingIcon = DiaryIcons.ChevronDown) }
                }
            }
        }
        val chip = onNodeWithText("기분", useUnmergedTree = true).getBoundsInRoot()
        assertTrue(chip.right - chip.left > 0.dp)
    }

    @Test
    fun button_grows_with_two_lines_instead_of_clipping() = runComposeUiTest {
        val long = "두 줄이 되도록 일부러 아주 길게 적은 버튼 글이에요 정말 길어요"
        setContent {
            DiaryTheme(darkTheme = false) {
                Column(Modifier.width(240.dp)) {
                    DiaryButton("저장", {}, Modifier.fillMaxWidth().testTag("short"), size = DiaryButtonSize.XLarge)
                    DiaryButton(long, {}, Modifier.fillMaxWidth().testTag("long"), size = DiaryButtonSize.Medium)
                }
            }
        }
        onNodeWithTag("short").assertHeightIsEqualTo(56.dp)
        val tall = onNodeWithTag("long").getBoundsInRoot()
        assertTrue(tall.bottom - tall.top > 48.dp)
    }

    @Test
    fun tabs_are_48_tall_and_share_the_width() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.width(360.dp)) { DiarySegmentedTabs(listOf("주", "월", "년", "전체"), 0, {}, Modifier.testTag("tabs")) }
            }
        }
        onNodeWithTag("tabs").assertHeightIsEqualTo(48.dp)
        onNodeWithText("주").assertHeightIsEqualTo(48.dp).assertWidthIsEqualTo(88.dp)
        onNodeWithText("전체").assertHeightIsEqualTo(48.dp).assertWidthIsEqualTo(88.dp)
    }

    @Test
    fun rows_follow_the_screen_gutter() = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalScreenGutter provides DiarySpacing.x6) {
                    Column(Modifier.width(600.dp)) {
                        DiarySettingsHeader("머리")
                        DiaryValueRow("이름", "값")
                    }
                }
            }
        }
        assertEquals(24.dp, onNodeWithText("머리").getBoundsInRoot().left)
        assertEquals(24.dp, onNodeWithText("이름").getBoundsInRoot().left)
    }

    @Test
    fun text_size_step_has_room_around_the_label_and_selects_once() = runComposeUiTest {
        val choices = mutableListOf<Int>()
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryStepSlider(
                    labels = listOf("작게", "보통", "크게"),
                    selected = 1,
                    onSelect = { choices.add(it) },
                    preview = {},
                    modifier = Modifier.width(320.dp)
                ) { _, _ -> BasicText("가") }
            }
        }
        val step = onNodeWithText("크게")
        val label = onNodeWithText("크게", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(8.dp, step.getBoundsInRoot().bottom - label.bottom)
        assertTrue(label.left - step.getBoundsInRoot().left >= 8.dp)
        onNodeWithText("보통").assertIsSelected().performClick()
        step.performClick()
        runOnIdle { assertEquals(listOf(2), choices) }
    }

    @Test
    fun text_size_step_labels_never_break_inside_a_word() {
        listOf(
            listOf("Small", "Default", "Large", "Larger", "Largest"),
            listOf("Pequeño", "Normal", "Grande", "Más grande", "Muy grande"),
            listOf("Pequeno", "Padrão", "Grande", "Maior", "O maior"),
            listOf("Klein", "Normal", "Groß", "Größer", "Am größten"),
            listOf("Petit", "Par défaut", "Grand", "Plus grand", "Très grand")
        ).forEach { labels ->
            listOf(1f, 2f).forEach { scale -> assertStepLabelsWhole(labels, scale) }
        }
    }

    private fun assertStepLabelsWhole(labels: List<String>, scale: Float) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                DiaryTheme(darkTheme = false) {
                    DiaryStepSlider(labels, selected = 1, onSelect = {}, preview = {}, modifier = Modifier.width(320.dp)) { _, _ -> }
                }
            }
        }
        labels.forEach { label ->
            val results = mutableListOf<TextLayoutResult>()
            val node = onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            check(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) == true)
            assertFalse(results.single().splitsWord(), "$label $scale")
        }
    }

    @Test
    fun sheet_stops_at_90_percent_and_keeps_the_buttons_in_view() = runComposeUiTest {
        var dismissed = 0
        lateinit var label: String
        setContent {
            DiaryTheme(darkTheme = false) {
                label = stringResource(Res.string.ds_close)
                Box(Modifier.fillMaxSize().testTag("window")) {
                    DiaryBottomSheet(
                        onDismiss = { dismissed++ },
                        title = "제목",
                        description = "설명",
                        actions = { DiaryButtonPair("초기화", {}, "완료", {}) }
                    ) {
                        Box(Modifier.fillMaxWidth().height(3000.dp))
                        BasicText("마지막 줄")
                    }
                }
            }
        }
        waitForIdle()
        val windowHeight = onNodeWithTag("window").getBoundsInRoot().let { it.bottom - it.top }
        val close = onNodeWithContentDescription(label).assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        val before = close.getBoundsInRoot()
        val title = onNodeWithText("제목").getBoundsInRoot()
        val description = onNodeWithText("설명").getBoundsInRoot()
        assertTrue(windowHeight - (before.top - 12.dp) <= windowHeight * 0.9f + 11.dp)
        assertTrue(title.right <= before.left)
        assertEquals(title.left, description.left)
        assertEquals(before.bottom, description.top)
        // 스크롤 전에도 버튼이 보이고, 끝까지 내려도 닫기와 버튼은 제자리
        val done = onNodeWithText("완료").assertIsDisplayed().getBoundsInRoot()
        val last = onNodeWithText("마지막 줄").performScrollTo().assertIsDisplayed().getBoundsInRoot()
        assertEquals(done, onNodeWithText("완료").getBoundsInRoot())
        assertTrue(last.bottom <= done.top)
        assertEquals(before, close.getBoundsInRoot())
        close.performClick()
        runOnIdle { assertEquals(1, dismissed) }
    }

    @Test
    fun write_button_keeps_its_accessible_label_and_tap_target() = runComposeUiTest {
        var taps = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                DiaryWriteButton("일기 쓰기", { taps++ })
            }
        }
        onNodeWithContentDescription("일기 쓰기")
            .assertWidthIsEqualTo(56.dp)
            .assertHeightIsEqualTo(56.dp)
            .performClick()
        runOnIdle { assertEquals(1, taps) }
    }

    @Test
    fun choice_sheet_uses_the_first_row_padding_below_the_header() = runComposeUiTest {
        lateinit var close: String
        setContent {
            DiaryTheme(darkTheme = false) {
                close = stringResource(Res.string.ds_close)
                DiaryBottomSheet(onDismiss = {}, title = "기간", listContent = true) {
                    DiarySheetChoices {
                        DiarySheetChoiceRow("이번 주", selected = true, onClick = {}, modifier = Modifier.testTag("week"))
                        DiarySheetChoiceRow("이번 달", selected = false, onClick = {})
                    }
                }
            }
        }
        waitForIdle()
        val first = onNodeWithTag("week")
        first.assertIsSelected()
        assertEquals(onNodeWithContentDescription(close).getBoundsInRoot().bottom, first.getBoundsInRoot().top)
        onNodeWithText("이번 달").assertIsNotSelected()
    }

    /** 제목이 길거나 글자가 커져도 닫기 버튼은 첫 줄 옆 */
    @Test
    fun the_close_button_stays_beside_the_first_title_line() = runComposeUiTest {
        lateinit var close: String
        var scale by mutableFloatStateOf(1f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                DiaryTheme(darkTheme = false) {
                    close = stringResource(Res.string.ds_close)
                    DiaryBottomSheet(onDismiss = {}, title = "첫 줄\n둘째 줄\n셋째 줄") {}
                }
            }
        }
        for (next in listOf(1f, 2f)) {
            scale = next
            waitForIdle()
            val title = onNodeWithText("첫 줄", substring = true).getBoundsInRoot()
            val button = onNodeWithContentDescription(close).getBoundsInRoot()
            val firstLine = title.top + (title.bottom - title.top) / 6
            assertEquals(firstLine.value, (button.top + button.bottom).value / 2, 1f, "글자 $next")
        }
    }

    @Test
    fun sheet_puts_24_above_the_buttons_and_12_between_contents() = runComposeUiTest {
        lateinit var close: String
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    close = stringResource(Res.string.ds_close)
                    DiaryBottomSheet(onDismiss = {}, title = "직접 선택", actions = { DiaryButtonPair("닫기", {}, "완료", {}) }) {
                        BasicText("하나", Modifier.testTag("one"))
                        BasicText("둘", Modifier.testTag("two"))
                    }
                }
            }
        }
        waitForIdle()
        val one = onNodeWithTag("one").getBoundsInRoot()
        val two = onNodeWithTag("two").getBoundsInRoot()
        val button = onNodeWithText("닫기").getBoundsInRoot()
        assertEquals(10.dp, one.top - onNodeWithContentDescription(close).getBoundsInRoot().bottom)
        assertEquals(12.dp, two.top - one.bottom)
        assertEquals(24.dp, button.top - two.bottom)
    }
}
