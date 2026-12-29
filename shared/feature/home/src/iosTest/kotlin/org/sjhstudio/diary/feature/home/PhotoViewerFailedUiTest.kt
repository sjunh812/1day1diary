package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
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
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.ui.loadFailedRetryLabel

internal object NoViewerFonts : FontInstaller {
    override fun installedPath(id: String): String? = null

    override fun install(id: String) = emptyFlow<FontInstallState>()
}

/** 처음 한 번은 읽지 못하고 다시 시도하면 읽히는 일기 */
private class ReadsOnRetry : EntryRepository by FakeEntryRepository() {
    private var reads = 0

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
            listOf(EntryPhoto("p0", null, 2000, 1000), EntryPhoto("p1", null, 2000, 1000))
        )

    override fun entry(id: String): Flow<EntryDetail?> = flow {
        if (reads++ == 0) error("읽지 못함")
        emit(detail)
    }
}

/** 사진 크게 보기에서 일기를 읽지 못한 때 */
@OptIn(ExperimentalTestApi::class)
class PhotoViewerFailedUiTest {
    @AfterTest
    fun tearDown() = stopKoin()

    /** 검은 화면만 남지 않고 다시 시도할 수 있음 */
    @Test
    fun a_failed_read_can_be_tried_again() = runComposeUiTest {
        startKoin {
            modules(
                module {
                    viewModel { (id: String) -> EntryDetailViewModel(id, ReadsOnRetry(), FakeSettingsRepository(), NoViewerFonts) }
                }
            )
        }
        var retry = ""
        setContent {
            retry = loadFailedRetryLabel()
            DiaryTheme(darkTheme = false) {
                Box(Modifier.size(400.dp, 800.dp)) { PhotoViewerRoute("a", 0, onClose = {}) }
            }
        }
        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText(retry)).fetchSemanticsNodes().isNotEmpty() }

        onNode(hasText(retry)).performClick()

        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText("1 / 2")).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(retry)).assertDoesNotExist()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
