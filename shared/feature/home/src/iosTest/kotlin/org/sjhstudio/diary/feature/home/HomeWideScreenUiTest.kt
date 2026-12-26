package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.ListStyle

@OptIn(ExperimentalTestApi::class)
class HomeWideScreenUiTest {
    @Test
    fun top_bar_starts_where_the_list_starts_on_a_tablet() = runComposeUiTest {
        var gutter = 0.dp
        setContent {
            DiaryTheme(darkTheme = false) {
                gutter = LocalScreenGutter.current
                Box(Modifier.requiredSize(WIDTH, 900.dp).testTag(SCREEN)) {
                    HomeScreen(
                        title = "2026년 10월",
                        rows = flowOf(PagingData.empty<EntryRow>().toHomeItems(false)).collectAsLazyPagingItems(),
                        list = rememberLazyListState(),
                        grid = rememberLazyGridState(),
                        style = ListStyle.FEED,
                        favoritesOnly = false,
                        selectedId = null,
                        today = LocalDate(2026, 10, 31),
                        previewStyle = DiaryTheme.typography.body,
                        onToggleFavorites = {},
                        onPickMonth = {},
                        onOpen = {},
                        menu = { _, _ -> },
                        onWrite = {},
                        onSearch = {},
                        streakChip = { Box(Modifier.size(44.dp).testTag(CHIP)) }
                    )
                }
            }
        }
        waitForIdle()

        val start = onNodeWithTag(CHIP).getUnclippedBoundsInRoot().left - onNodeWithTag(SCREEN).getUnclippedBoundsInRoot().left
        val expected = (WIDTH - DiaryWriteSize.bodyMax) / 2 + gutter
        assertTrue(abs((start - expected).value) < 1f, "상단 바 $start, 목록 $expected")
    }

    private companion object {
        val WIDTH = 800.dp
        const val SCREEN = "screen"
        const val CHIP = "chip"
    }
}
