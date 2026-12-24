package org.sjhstudio.diary.app.gate

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.write_saved
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.migration.FollowUpResult
import org.sjhstudio.diary.core.migration.LegacyMigration
import org.sjhstudio.diary.core.migration.MigrationResult
import org.sjhstudio.diary.core.migration.NoLegacyMigration
import org.sjhstudio.diary.core.model.MigrationOutcome
import org.sjhstudio.diary.core.model.MigrationReport
import org.sjhstudio.diary.feature.migration.MigrationUiState
import org.sjhstudio.diary.feature.migration.MigrationViewModel
import org.sjhstudio.diary.feature.migration.OriginalExportNews

/** 이전 화면에서 시작한 원본 내보내기의 결과 알림 */
@OptIn(ExperimentalTestApi::class)
class MigrationGateUiTest {
    private val news = OriginalExportNews()

    // 알림 글로 쓸 아무 문구. 실제 문구는 이전 모듈 안에만 보임
    private val result = Res.string.write_saved
    private val message = runBlocking { getString(result) }

    private fun start(migration: LegacyMigration): MigrationViewModel {
        val viewModel = MigrationViewModel(migration, followUp = { FollowUpResult() })
        startKoin {
            modules(
                module {
                    single { news }
                    viewModel { viewModel }
                }
            )
        }
        return viewModel
    }

    @AfterTest
    fun tearDown() = stopKoin()

    /** 쓰다 만 파일이 남았다는 안내를 읽는 중에 시작하기를 눌러도 그대로 보여야 함 */
    @Test
    fun a_shown_result_stays_when_the_app_opens() = runComposeUiTest {
        val viewModel = start(Moved)
        setContent { DiaryTheme(darkTheme = false) { MigrationGate(onFirstScreen = {}) { BasicText(APP) } } }
        waitUntil(timeoutMillis = 5_000) { viewModel.state.value is MigrationUiState.Result }
        news.tell(result)
        waitUntilExactlyOneExists(hasText(message), timeoutMillis = 5_000)

        viewModel.acknowledgeResult()
        waitUntilExactlyOneExists(hasText(APP), timeoutMillis = 5_000)

        onNode(hasText(message)).assertExists()
    }

    /** 관문을 지난 뒤에는 쓰기 화면을 아는 앱 틀이 알림 */
    @Test
    fun a_result_after_the_app_opened_is_left_to_the_app_frame() = runComposeUiTest {
        start(NoLegacyMigration)
        setContent { DiaryTheme(darkTheme = false) { MigrationGate(onFirstScreen = {}) { BasicText(APP) } } }
        waitUntilExactlyOneExists(hasText(APP), timeoutMillis = 5_000)

        news.tell(result)
        waitForIdle()

        onNode(hasText(message)).assertDoesNotExist()
    }

    private object Moved : LegacyMigration by NoLegacyMigration {
        override suspend fun needsMigration() = true

        override suspend fun run() = MigrationResult.Finished(
            MigrationReport(
                entriesTotal = 4, entriesMigrated = 4, entriesUnreadable = 0, photosFound = 3, photosMissing = 1, dateDiffers = 0,
                dateUnparsed = 0, thumbnailsFailed = 0, settingsMigrated = emptyList(), finishedAt = Instant.fromEpochMilliseconds(0),
                outcome = MigrationOutcome.DONE
            ),
            showResult = true
        )
    }

    private companion object {
        const val APP = "앱"
    }
}
