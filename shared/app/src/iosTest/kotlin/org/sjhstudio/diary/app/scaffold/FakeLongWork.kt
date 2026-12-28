package org.sjhstudio.diary.app.scaffold

import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportSummary
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeBackupRepository
import org.sjhstudio.diary.core.testing.FakeRestoreRepository
import org.sjhstudio.diary.core.testing.TestTelemetry
import org.sjhstudio.diary.feature.backup.FileBackupWriter
import org.sjhstudio.diary.feature.export.ExportWork
import org.sjhstudio.diary.feature.migration.OriginalExportNews

/** 내보내기를 열지 않는 앱 틀 시험용 */
private object NoExports : ExportRepository {
    private val failed = ExportSaveResult.Failed(ExportProgress.Reason.Other)

    override fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary> = emptyFlow()

    override fun preview(range: ExportRange, today: LocalDate): Flow<List<ExportPreviewEntry>> = emptyFlow()

    override suspend fun coverPhoto(picked: PickedImage): ByteArray? = null

    override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> = emptyFlow()

    override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult = failed

    override suspend fun copy(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult = failed

    override fun close(file: ExportProgress.Done, shared: Boolean) = Unit
}

/** 화면을 떠나도 이어지는 일. 앱 틀이 결과를 알리려고 찾음 */
internal val fakeLongWorkModule =
    module {
        single<BackupRepository> { FakeBackupRepository() }
        single<RestoreRepository> { FakeRestoreRepository() }
        single { FileBackupWriter(get(), get(), TestTelemetry, MainScope()) }
        single { ExportWork(NoExports, get(), MainScope()) }
        single { OriginalExportNews() }
    }
