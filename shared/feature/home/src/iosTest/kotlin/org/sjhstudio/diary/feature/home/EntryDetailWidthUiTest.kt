package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.EntryDetail
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import platform.UIKit.UIViewController

private object NoDetailFonts : FontInstaller {
    override fun installedPath(id: String): String? = null

    override fun install(id: String) = emptyFlow<FontInstallState>()
}

private class OneEntry(line: String) : EntryRepository by FakeEntryRepository() {
    private val detail =
        EntryDetail(
            Entry(
                id = "a",
                date = LocalDate(2026, 12, 23),
                time = LocalTime(21, 40),
                bodyHtml = "<p>$line</p>",
                plainText = line,
                mood = null,
                weather = null,
                placeName = null,
                isFavorite = false,
                createdAt = Instant.fromEpochSeconds(0),
                updatedAt = Instant.fromEpochSeconds(0)
            ),
            emptyList()
        )

    override fun entry(id: String): Flow<EntryDetail?> = flowOf(detail)
}

/** 목록 옆 상세는 칸을 채우고, 한 화면 상세는 가운데 읽기 칸에 섬. 뒤로 버튼이 있는지와 상관없음 */
@OptIn(ExperimentalTestApi::class)
class EntryDetailWidthUiTest {
    private val line = "폭을 재는 일기"

    @AfterTest
    fun tearDown() = stopKoin()

    /** 화면 왼쪽 끝에서 본문까지의 거리와 좌우 여백 */
    private fun ComposeUiTest.bodyStart(besideList: Boolean): Pair<Dp, Dp> {
        startKoin {
            modules(
                module {
                    viewModel { (id: String) ->
                        EntryDetailViewModel(id, OneEntry(line), FakeSettingsRepository(), NoDetailFonts)
                    }
                }
            )
        }
        var gutter = 0.dp
        setContent {
            CompositionLocalProvider(LocalUIViewController provides UIViewController(null, null)) {
                DiaryTheme(darkTheme = false) {
                    gutter = LocalScreenGutter.current
                    Box(Modifier.requiredSize(WIDTH, 700.dp).testTag(SCREEN)) {
                        EntryDetailRoute("a", {}, {}, {}, {}, {}, besideList = besideList)
                    }
                }
            }
        }
        waitForIdle()
        val left = onNodeWithTag(SCREEN).getUnclippedBoundsInRoot().left
        return onNode(hasText(line, substring = true)).getUnclippedBoundsInRoot().left - left to gutter
    }

    @Test
    fun a_detail_beside_a_list_fills_its_pane() = runComposeUiTest {
        val (start, gutter) = bodyStart(besideList = true)

        assertTrue(abs((start - gutter).value) < 1f, "본문 $start, 여백 $gutter")
    }

    @Test
    fun a_detail_on_its_own_stays_in_the_reading_column() = runComposeUiTest {
        val (start, gutter) = bodyStart(besideList = false)

        val expected = (WIDTH - DiaryWriteSize.bodyMax) / 2 + gutter
        assertTrue(abs((start - expected).value) < 1f, "본문 $start, 읽기 칸 $expected")
    }

    private companion object {
        val WIDTH = 800.dp
        const val SCREEN = "screen"
    }
}
