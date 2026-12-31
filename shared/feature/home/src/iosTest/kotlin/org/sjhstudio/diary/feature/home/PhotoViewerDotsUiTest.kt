package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.EntryDetail
import org.sjhstudio.diary.core.model.EntryPhoto
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository

private class ManyPhotos(count: Int) : EntryRepository by FakeEntryRepository() {
    private val detail =
        EntryDetail(
            Entry(
                id = "a",
                date = LocalDate(2026, 12, 24),
                time = LocalTime(9, 0),
                bodyHtml = "",
                plainText = "",
                mood = null,
                weather = null,
                placeName = null,
                isFavorite = false,
                createdAt = Instant.fromEpochSeconds(0),
                updatedAt = Instant.fromEpochSeconds(0)
            ),
            List(count) { EntryPhoto("p$it", null, 2000, 1000) }
        )

    override fun entry(id: String): Flow<EntryDetail?> = flowOf(detail)
}

/** 사진 크게 보기의 쪽 점 */
@OptIn(ExperimentalTestApi::class)
class PhotoViewerDotsUiTest {
    @AfterTest
    fun tearDown() = stopKoin()

    @Test
    fun ten_photos_show_dots() = runComposeUiTest {
        open(10)

        onNodeWithTag(PAGE_DOTS).assertExists()
    }

    /** 점이 화면 밖으로 잘리지 않음 */
    @Test
    fun thirty_photos_on_a_phone_show_only_the_number() = runComposeUiTest {
        open(30)

        onNodeWithTag(PAGE_DOTS).assertDoesNotExist()
    }

    private fun ComposeUiTest.open(count: Int) {
        startKoin {
            modules(
                module {
                    viewModel { (id: String) -> EntryDetailViewModel(id, ManyPhotos(count), FakeSettingsRepository(), NoViewerFonts) }
                }
            )
        }
        setContent {
            DiaryTheme(darkTheme = false) {
                Box(Modifier.size(375.dp, 800.dp)) { PhotoViewerRoute("a", 0, onClose = {}) }
            }
        }
        waitUntil(timeoutMillis = 5_000L) { onAllNodes(hasText("1 / $count")).fetchSemanticsNodes().isNotEmpty() }
    }
}
