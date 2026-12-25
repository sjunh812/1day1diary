package org.sjhstudio.diary.feature.write

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_place
import org.sjhstudio.diary.feature.write.resources.write_place_current
import org.sjhstudio.diary.feature.write.resources.write_place_hint
import org.sjhstudio.diary.feature.write.resources.write_place_recent

private val SMALL_PHONE = Size(360f, 640f)

@OptIn(ExperimentalTestApi::class)
class PlaceSheetUiTest {
    /** "최근 장소"가 위 입력 칸보다 자기 칩에 더 가까움. 보이는 칩까지 8 */
    @Test
    fun recent_places_sit_close_to_their_name() = runComposeUiTest {
        var recent = ""
        setContent {
            recent = stringResource(Res.string.write_place_recent)
            DiaryTheme(darkTheme = false) {
                Sheet()
            }
        }
        waitForIdle()

        val name = onNodeWithText(recent).getUnclippedBoundsInRoot()
        val chip = onNode(hasText("망원동") and hasClickAction()).getUnclippedBoundsInRoot()
        // 누르는 곳 48의 가운데에 보이는 칩 32
        val visibleTop = chip.top + (chip.bottom - chip.top - DiarySpacing.x8) / 2
        val gap = visibleTop - name.bottom
        assertTrue(abs((gap - DiarySpacing.x2).value) < 1f, "이름과 칩 사이 $gap")
    }

    /** 안내는 글을 적으면 사라져 낭독기가 읽을 칸 이름이 따로 있어야 함 */
    @Test
    fun the_field_has_a_name() = runComposeUiTest {
        var name = ""
        setContent {
            name = stringResource(Res.string.write_place)
            DiaryTheme(darkTheme = false) { Sheet() }
        }
        waitForIdle()
        onNode(hasSetTextAction() and hasContentDescription(name)).assertExists()
    }

    @Test
    fun my_location_button_sits_beside_the_hint() {
        val (hint, button) = hintAndButton(fontScale = 1f)
        assertTrue(button.left >= hint.right && button.top < hint.bottom, "안내 $hint 버튼 $button")
    }

    /** 작은 폰에서 글자를 200%로 키우면 버튼을 아랫줄로 내려 적을 자리를 남김 */
    @Test
    fun my_location_button_moves_below_the_hint_with_large_type() {
        val (hint, button) = hintAndButton(fontScale = 2f)
        assertTrue(button.top >= hint.bottom, "안내 $hint 버튼 $button")
    }

    /** 찾은 이름이 한도에서 이모지에 걸리면 그 이모지를 통째로 뺌 */
    @Test
    fun a_found_name_drops_the_emoji_on_the_limit() = runComposeUiTest {
        val kept = "가".repeat(MAX_PLACE - 1)
        setContent { DiaryTheme(darkTheme = false) { Sheet(found = flowOf("$kept😀")) } }
        waitForIdle()

        onNode(hasSetTextAction()).assertTextEquals(kept)
    }

    private fun hintAndButton(fontScale: Float): Pair<DpRect, DpRect> {
        var bounds: Pair<DpRect, DpRect>? = null
        runSkikoComposeUiTest(SMALL_PHONE, Density(1f, fontScale)) {
            var hint = ""
            var locate = ""
            setContent {
                hint = stringResource(Res.string.write_place_hint)
                locate = stringResource(Res.string.write_place_current)
                DiaryTheme(darkTheme = false) {
                    Sheet()
                }
            }
            waitForIdle()
            bounds = onNodeWithText(hint).getUnclippedBoundsInRoot() to onNodeWithContentDescription(locate).getUnclippedBoundsInRoot()
        }
        return checkNotNull(bounds)
    }

    @Composable
    private fun Sheet(found: Flow<String> = emptyFlow()) = PlaceSheet(
        initial = "",
        recent = listOf("망원동"),
        locating = PlaceLocating.Idle,
        found = found,
        auto = AutoSlot.Idle,
        autoName = "",
        onType = {},
        onLocate = {},
        location = LocationFix(canAsk = false, allow = {}, openSettings = {}),
        onDone = {},
        onDismiss = {}
    )
}
