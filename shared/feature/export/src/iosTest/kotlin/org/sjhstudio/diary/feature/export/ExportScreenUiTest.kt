package org.sjhstudio.diary.feature.export

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.LocalTopBarBackHidden
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.ui.loadFailedRetryLabel
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_action
import org.sjhstudio.diary.feature.export.resources.export_action_one
import org.sjhstudio.diary.feature.export.resources.export_cancel
import org.sjhstudio.diary.feature.export.resources.export_cover
import org.sjhstudio.diary.feature.export.resources.export_cover_art
import org.sjhstudio.diary.feature.export.resources.export_cover_photo_failed
import org.sjhstudio.diary.feature.export.resources.export_decorate
import org.sjhstudio.diary.feature.export.resources.export_empty
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_make
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_title
import org.sjhstudio.diary.feature.export.resources.export_font_left_out
import org.sjhstudio.diary.feature.export.resources.export_last_month
import org.sjhstudio.diary.feature.export.resources.export_period
import org.sjhstudio.diary.feature.export.resources.export_plus
import org.sjhstudio.diary.feature.export.resources.export_progress_value
import org.sjhstudio.diary.feature.export.resources.export_save
import org.sjhstudio.diary.feature.export.resources.export_saved
import org.sjhstudio.diary.feature.export.resources.export_share
import org.sjhstudio.diary.feature.export.resources.export_skipped_photos
import org.sjhstudio.diary.feature.export.resources.export_text

/** 고른 기간의 실제 편 수를 말하고, 없으면 막는지 확인 */
@OptIn(ExperimentalTestApi::class)
class ExportScreenUiTest {
    @Composable
    private fun Screen(
        count: Int?,
        choice: ExportChoice = ExportChoice(LocalDate(2026, 11, 30)),
        plus: Boolean? = false,
        fontLeftOut: Boolean = false,
        loadFailed: Boolean = false,
        onRetry: () -> Unit = {},
        onFormat: (ExportFormat) -> Unit = {},
        onRange: (ExportRange) -> Unit = {},
        onDecorate: (Boolean) -> Unit = {},
        onExport: () -> Unit = {}
    ) = DiaryTheme(darkTheme = false) {
        ExportScreen(
            choice = choice,
            count = count,
            busy = false,
            text = rememberExportText(),
            today = LocalDate(2026, 11, 30),
            plus = plus,
            onFormat = onFormat,
            onRange = onRange,
            onDecorate = onDecorate,
            cover = ExportCoverActions({}, {}, {}, {}, {}, {}),
            onExport = onExport,
            onBack = {},
            loadFailed = loadFailed,
            onRetry = onRetry,
            fontLeftOut = fontLeftOut
        )
    }

    @Test
    fun button_names_the_count_and_exports() = runComposeUiTest {
        var action = ""
        var exported = 0
        setContent {
            action = pluralStringResource(Res.plurals.export_action, 12, "12")
            Screen(12, onExport = { exported++ })
        }

        onNodeWithText(action).assertIsEnabled().performClick()
        assertEquals(1, exported)
    }

    /** 큰 글자에서 한쪽 설명만 두 줄이 되어도 나란한 두 칸의 높이가 같음 */
    @Test
    fun both_format_cards_keep_the_same_height_at_double_text_size() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                Box(Modifier.size(360.dp, 3000.dp)) { Screen(12) }
            }
        }

        val cards = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        val pdf = cards[0].getUnclippedBoundsInRoot()
        val text = cards[1].getUnclippedBoundsInRoot()
        assertEquals(pdf.top, text.top)
        assertEquals(pdf.bottom, text.bottom)
    }

    /** "기간"에서 보이는 칩까지 8. 누르는 곳은 48 그대로 */
    @Test
    fun period_chips_sit_close_to_their_name() = runComposeUiTest {
        var period = ""
        var lastMonth = ""
        setContent {
            period = stringResource(Res.string.export_period)
            lastMonth = stringResource(Res.string.export_last_month)
            Box(Modifier.size(400.dp, 1200.dp)) { Screen(12) }
        }

        val chip = onNode(hasText(lastMonth) and hasClickAction()).getUnclippedBoundsInRoot()
        val height = chip.bottom - chip.top
        val gap = chip.top + (height - DiarySpacing.x8) / 2 - onNodeWithText(period).getUnclippedBoundsInRoot().bottom
        assertTrue(abs((height - DiarySpacing.minTouchTarget).value) < 1f, "누르는 곳 $height")
        assertTrue(abs((gap - DiarySpacing.x2).value) < 1f, "이름과 칩 사이 $gap")
    }

    /** 세기 전에는 0편으로 보이지 않게 편 수 없이 */
    @Test
    fun before_counting_no_number_is_shown() = runComposeUiTest {
        var zero = ""
        var plain = ""
        var empty = ""
        setContent {
            zero = pluralStringResource(Res.plurals.export_action, 0, "0")
            plain = stringResource(Res.string.export_action_one)
            empty = stringResource(Res.string.export_empty)
            Screen(null)
        }

        onNodeWithText(zero).assertDoesNotExist()
        onNodeWithText(empty).assertDoesNotExist()
        // 상단 바 제목과 같은 글이라 버튼만
        onNode(hasText(plain) and hasClickAction()).assertIsNotEnabled()
    }

    /** 요금제를 모르는 동안은 Plus 표시를 그리지 않음 */
    @Test
    fun no_plus_badge_until_the_plan_is_known() = runComposeUiTest {
        var badge = ""
        setContent {
            badge = stringResource(Res.string.export_plus)
            Screen(3, plus = null)
        }

        onNodeWithText(badge).assertDoesNotExist()
    }

    /** 꾸민 PDF에 넣지 못하는 글꼴이면 만들기 전에 확인 창으로 알리고, [만들기]를 눌러야 만듦 */
    @Test
    fun a_font_left_out_is_confirmed_before_making() = runComposeUiTest {
        var action = ""
        var title = ""
        var make = ""
        var exported = 0
        setContent {
            action = pluralStringResource(Res.plurals.export_action, 3, "3")
            title = stringResource(Res.string.export_font_confirm_title)
            make = stringResource(Res.string.export_font_confirm_make)
            Screen(3, choice = ExportChoice(LocalDate(2026, 11, 30), decorated = true), plus = true, fontLeftOut = true, onExport = {
                exported++
            })
        }

        onNode(hasText(action) and hasClickAction()).performClick()
        onNodeWithText(title).assertExists()
        assertEquals(0, exported)

        onNodeWithText(make).performClick()
        assertEquals(1, exported)
        onNodeWithText(title).assertDoesNotExist()
    }

    /** 꾸미기를 끈 PDF는 글꼴을 넣지 않아 묻지 않음 */
    @Test
    fun a_plain_pdf_does_not_ask_about_the_font() = runComposeUiTest {
        var action = ""
        var title = ""
        var exported = 0
        setContent {
            action = pluralStringResource(Res.plurals.export_action, 3, "3")
            title = stringResource(Res.string.export_font_confirm_title)
            Screen(3, plus = true, fontLeftOut = true, onExport = { exported++ })
        }

        onNode(hasText(action) and hasClickAction()).performClick()
        onNodeWithText(title).assertDoesNotExist()
        assertEquals(1, exported)
    }

    @Test
    fun empty_period_says_so_and_blocks_export() = runComposeUiTest {
        var action = ""
        var empty = ""
        setContent {
            action = pluralStringResource(Res.plurals.export_action, 0, "0")
            empty = stringResource(Res.string.export_empty)
            Screen(0)
        }

        onNodeWithText(empty).assertExists()
        onNodeWithText(action).assertIsNotEnabled()
    }

    /** 일기를 읽지 못하면 까닭과 [다시 시도]를 보임 */
    @Test
    fun a_failed_read_offers_a_retry() = runComposeUiTest {
        var retry = ""
        var retried = 0
        setContent {
            retry = loadFailedRetryLabel()
            Screen(null, loadFailed = true, onRetry = { retried++ })
        }

        // 떠 있는 아래 버튼에 가리지 않게 끝까지 내림
        onNode(keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).performTouchInput { swipeUp(startY = centerY) }
        onNodeWithText(retry).performClick()
        assertEquals(1, retried)
    }

    @Test
    fun format_and_period_choices_reach_the_screen_model() = runComposeUiTest {
        var text = ""
        var lastMonth = ""
        var format: ExportFormat? = null
        var range: ExportRange? = null
        setContent {
            text = stringResource(Res.string.export_text)
            lastMonth = stringResource(Res.string.export_last_month)
            Screen(3, onFormat = { format = it }, onRange = { range = it })
        }

        onNodeWithText(text).performClick()
        onNodeWithText(lastMonth).performClick()
        assertEquals(ExportFormat.TEXT, format)
        assertEquals(ExportRange.LastMonth, range)
    }

    @Test
    fun book_style_reaches_screen_model_and_cover_row_shows_only_for_plus() = runComposeUiTest {
        var decorate = ""
        var cover = ""
        var asked: Boolean? = null
        var plus by mutableStateOf(false)
        setContent {
            decorate = stringResource(Res.string.export_decorate)
            cover = stringResource(Res.string.export_cover)
            Screen(3, choice = ExportChoice(LocalDate(2026, 11, 30), decorated = true), plus = plus, onDecorate = { asked = it })
        }

        // 무료는 켜려는 뜻만 있어 꺼진 채
        onNodeWithText(cover).assertDoesNotExist()
        onNodeWithText(decorate).performClick()
        assertEquals(true, asked)
        plus = true
        onNodeWithText(cover).assertExists()
    }

    /** 파일에 넣지 못하는 글꼴은 꾸미기를 켰을 때 Pretendard로 만든다고 알림 */
    @Test
    fun book_style_tells_when_the_chosen_font_is_left_out() = runComposeUiTest {
        var notice = ""
        var decorated by mutableStateOf(false)
        setContent {
            notice = stringResource(Res.string.export_font_left_out)
            Screen(3, choice = ExportChoice(LocalDate(2026, 11, 30), decorated = decorated), plus = true, fontLeftOut = true)
        }

        onNodeWithText(notice).assertDoesNotExist()
        decorated = true
        onNodeWithText(notice).assertExists()
    }

    @Test
    fun book_style_is_hidden_for_text() = runComposeUiTest {
        var decorate = ""
        setContent {
            decorate = stringResource(Res.string.export_decorate)
            Screen(3, choice = ExportChoice(LocalDate(2026, 11, 30), format = ExportFormat.TEXT), plus = true)
        }

        onNodeWithText(decorate).assertDoesNotExist()
    }

    @Test
    fun progress_shows_entries_done_and_cancels() = runComposeUiTest {
        var value = ""
        var cancel = ""
        var cancelled = false
        setContent {
            value = pluralStringResource(Res.plurals.export_progress_value, 12, "5", "12")
            cancel = stringResource(Res.string.export_cancel)
            DiaryTheme(darkTheme = false) { ExportWorkingScreen(ExportStage.Working(ExportFormat.PDF, 5, 12), { cancelled = true }) }
        }

        onNodeWithText(value).assertExists()
        onNodeWithText(cancel).performClick()
        assertEquals(true, cancelled)
    }

    @Test
    fun done_saves_once_then_shares() = runComposeUiTest {
        var save = ""
        var saved = ""
        var share = ""
        var stage by mutableStateOf(ExportStage.Done(ExportProgress.Done("/s/a.pdf", "a.pdf", ExportFormat.PDF, 3)))
        var saves = 0
        var shares = 0
        setContent {
            save = stringResource(Res.string.export_save)
            saved = stringResource(Res.string.export_saved)
            share = stringResource(Res.string.export_share)
            DiaryTheme(darkTheme = false) {
                ExportDoneScreen(stage, busy = false, onSave = { saves++ }, onShare = { shares++ }, onBack = {})
            }
        }

        onNodeWithText("a.pdf").assertExists()
        onNodeWithText(save).performClick()
        assertEquals(1, saves)
        stage = stage.copy(saved = ExportPlace.Picked)
        onNodeWithText(saved).assertIsNotEnabled()
        onNodeWithText(share).performClick()
        assertEquals(1, shares)
    }

    /** 두 칸 오른쪽에서는 첫 화면의 뒤로 단추를 숨기지만, 완료에서 고르기로 돌아가는 단추는 남김 */
    @Test
    fun done_goes_back_to_choosing_beside_the_list() = runComposeUiTest {
        var backs = 0
        setContent {
            DiaryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalTopBarBackHidden provides true) {
                    val done = ExportStage.Done(ExportProgress.Done("/s/a.pdf", "a.pdf", ExportFormat.PDF, 3))
                    ExportDoneScreen(done, busy = false, onSave = {}, onShare = {}, onBack = { backs++ })
                }
            }
        }

        onNode(keyIsDefined(SemanticsProperties.ContentDescription) and hasClickAction()).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun done_tells_skipped_photos_only_when_any() = runComposeUiTest {
        var skipped = ""
        var stage by mutableStateOf(ExportStage.Done(ExportProgress.Done("/s/a.pdf", "a.pdf", ExportFormat.PDF, 3)))
        setContent {
            skipped = pluralStringResource(Res.plurals.export_skipped_photos, 2, "2")
            DiaryTheme(darkTheme = false) {
                ExportDoneScreen(stage, busy = false, onSave = {}, onShare = {}, onBack = {})
            }
        }

        onNodeWithText(skipped).assertDoesNotExist()
        stage = ExportStage.Done(ExportProgress.Done("/s/a.pdf", "a.pdf", ExportFormat.PDF, 3, skippedPhotos = 2))
        onNodeWithText(skipped).assertExists()
    }

    /** 휴대폰을 눕히면 시트가 낮아 안내가 버튼 아래로 숨음. 숨으면 왜 표지가 그대로인지 알 수 없음 */
    @Test
    fun an_unreadable_cover_photo_is_told_on_a_low_screen() = runComposeUiTest {
        var failed = ""
        var art = ""
        var draft by mutableStateOf(CoverDraft(ExportCover()))
        setContent {
            failed = stringResource(Res.string.export_cover_photo_failed)
            art = stringResource(Res.string.export_cover_art)
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                DiaryTheme(darkTheme = false) { ExportCoverSheet(draft, "2026", Color.Blue, {}, {}, {}, {}, {}) }
            }
        }
        onNodeWithText(art).performScrollTo()
        draft = draft.copy(photoFailed = true)
        waitForIdle()
        onNodeWithText(failed).assertIsDisplayed()
    }
}
