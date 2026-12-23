package org.sjhstudio.diary.feature.write

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_place_recent

@OptIn(ExperimentalTestApi::class)
class PlaceSheetUiTest {
    /** "최근 장소"가 위 입력 칸보다 자기 칩에 더 가까움. 보이는 칩까지 8 */
    @Test
    fun recent_places_sit_close_to_their_name() = runComposeUiTest {
        var recent = ""
        setContent {
            recent = stringResource(Res.string.write_place_recent)
            DiaryTheme(darkTheme = false) {
                PlaceSheet(
                    initial = "",
                    recent = listOf("망원동"),
                    locating = PlaceLocating.Idle,
                    found = emptyFlow(),
                    auto = AutoSlot.Idle,
                    autoName = "",
                    onType = {},
                    onLocate = {},
                    location = LocationFix(canAsk = false, allow = {}, openSettings = {}),
                    onDone = {},
                    onDismiss = {}
                )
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
}
