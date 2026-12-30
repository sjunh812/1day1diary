package org.sjhstudio.diary.feature.export

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPeriod
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportRepository
import org.sjhstudio.diary.core.export.ExportRequest
import org.sjhstudio.diary.core.export.ExportSaveResult
import org.sjhstudio.diary.core.export.ExportSummary
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.period
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.platform.SaveTarget

/** 반쯤 만든 진행을 내고 [millis] 뒤에 [end] */
internal fun steps(millis: Long, end: ExportProgress): Flow<ExportProgress> = flow {
    emit(ExportProgress.Working(0, 2))
    emit(ExportProgress.Working(1, 2))
    delay(millis)
    emit(end)
}

internal class FakeExportRepository : ExportRepository {
    var progress: Flow<ExportProgress> = emptyFlow()
    var requested: ExportRequest? = null
    var exportedPeriod: ExportPeriod? = null
    var cover: ByteArray? = byteArrayOf(1)

    /** 열기 전까지 사진 줄이기가 끝나지 않음 */
    var coverGate: CompletableDeferred<Unit>? = null

    override suspend fun coverPhoto(picked: PickedImage): ByteArray? {
        coverGate?.await()
        return cover
    }
    private val counts = MutableStateFlow(mapOf<ExportRange, Int>(ExportRange.ThisMonth to 1, ExportRange.All to 30))

    override fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary> = counts.map {
        readFailure?.let { failure -> throw failure }
        ExportSummary(it[range] ?: 0, range.period(today))
    }

    var readFailure: Exception? = null

    override fun preview(range: ExportRange, today: LocalDate): Flow<List<ExportPreviewEntry>> = flowOf(emptyList())

    override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> {
        exportedPeriod = request.range.period(today)
        requested = request
        return progress
    }

    var saveResult: ExportSaveResult = ExportSaveResult.Saved(ExportPlace.Downloads)
    val saved = mutableListOf<String>()
    val discarded = mutableListOf<ExportProgress.Done>()
    val released = mutableListOf<ExportProgress.Done>()

    var saveCrash: Throwable? = null

    override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult {
        saveCrash?.let { throw it }
        saved += folder
        return saveResult
    }

    override suspend fun copy(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult = saveResult

    override fun close(file: ExportProgress.Done, shared: Boolean) {
        if (shared) released += file else discarded += file
    }
}

internal object FakeText : ExportText {
    override fun title(range: ExportRange, period: ExportPeriod) = ""

    override suspend fun count(count: Int) = ""

    override fun heading(entry: Entry) = ""

    override fun details(entry: Entry) = ""

    override fun plain(entry: Entry) = ""

    override val filePrefix = ""
    override val footer = ""
}

internal val PDF = ExportProgress.Done("/share/a.pdf", "a.pdf", ExportFormat.PDF, 2)

internal object FakeImage : ImageBitmap {
    override val width = 1
    override val height = 1
    override val colorSpace = ColorSpaces.Srgb
    override val hasAlpha = false
    override val config = ImageBitmapConfig.Argb8888

    override fun prepareToDraw() = Unit

    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
}
