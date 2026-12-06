package org.sjhstudio.diary.core.ui.streak

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryShareBackground
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.YearWritten

// 공유 이미지 그림: 넓고 낮은 1:1에서는 해 줄을 열로 나누고, 자리가 넉넉한 스토리는 한 열 그대로
@OptIn(ExperimentalTestApi::class)
class StreakArtFitUiTest {
    private fun years(count: Int) = (2027 - count..2026).map { YearWritten(it, days = 200, length = 365) }

    // 열 수를 고르며 재 본 배치도 그려 두므로 놓인 것만
    private fun ComposeUiTest.placed(text: String): Rect =
        onAllNodesWithText(text).fetchSemanticsNodes().single { it.layoutInfo.isPlaced }.boundsInRoot

    private fun share(years: Int, ratio: ShareRatio, check: (first: Rect, middle: Rect) -> Unit) = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                StreakShareImage(Anniversary.WrittenDays(1000), StreakArt.Written(years(years)), DiaryShareBackground.Lavender, ratio)
            }
        }
        // 첫 해와 가운데 다음 해
        check(placed("${2027 - years}"), placed("${2027 - years + (years + 1) / 2}"))
    }

    @Test
    fun square_splits_years_into_columns() = share(10, ShareRatio.Square) { first, middle ->
        assertTrue(middle.left > first.right, "가운데 다음 해가 다음 열에 있어야 함")
        assertTrue(abs(middle.top - first.top) < 1f, "다음 열은 위에서부터 시작")
    }

    @Test
    fun story_keeps_one_column_when_the_years_fit() = share(6, ShareRatio.Story) { first, middle ->
        assertTrue(abs(middle.left - first.left) < 1f, "한 열 그대로")
        assertTrue(middle.top > first.bottom)
    }
}
