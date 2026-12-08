package org.sjhstudio.diary.core.export

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.datetime.LocalDate
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import org.sjhstudio.diary.core.database.EntryDao
import org.sjhstudio.diary.core.database.MediaDao
import org.sjhstudio.diary.core.database.asModel
import org.sjhstudio.diary.core.database.hasReadableDate
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.LongWork

/** 만드는 중 진행과 끝 */
sealed interface ExportProgress {
    data class Working(val done: Int, val total: Int) : ExportProgress

    /** 공유 창에 넘길 파일 */
    data class Done(val path: String, val name: String, val format: ExportFormat) : ExportProgress

    data class Failed(val reason: Reason) : ExportProgress

    enum class Reason { NoEntries, NoSpace, Other }
}

/** 고른 범위와 꼴 */
data class ExportRequest(val range: ExportRange, val format: ExportFormat, val page: PageSize)

/** 사진을 쪽 너비에 맞게 줄인 사본으로 만듦. 원본은 읽기만 함 */
interface ExportPhotos {
    val mediaDirectory: String

    /** [source]를 줄여 [target]에 씀. 읽을 수 없는 그림이면 null */
    fun shrink(source: String, target: String): String?
}

/** 기본 PDF 글꼴(Pretendard)과 앱 아이콘을 파일로 준비 */
fun interface ExportAssets {
    suspend fun prepare(): PdfAssets
}

/** 일기를 기기 안에서 파일로 만듦(스펙 017) */
interface ExportRepository {
    /** 고른 범위의 일기 수. 기간 칩을 바꿀 때마다 바로 보임 */
    fun count(range: ExportRange, today: LocalDate): Flow<Int>

    /** 파일을 만들며 편 단위 진행을 냄. 받는 쪽이 모으기를 그만두면 멈추고 만들던 파일을 지움 */
    fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress>
}

/**
 * 읽기만 하고 원본은 건드리지 않음
 * 임시 파일에 쓴 뒤 이름을 바꾸고, 취소·실패면 바로 지움(조사 R5)
 * 앱을 나가도 시스템 시간을 받아 이어 만듦(파일로 백업하기와 같음)
 */
class ExportController(
    private val entries: EntryDao,
    private val media: MediaDao,
    private val renderer: PdfRenderer,
    private val photos: ExportPhotos,
    private val assets: ExportAssets,
    private val longWork: LongWork,
    private val freeSpace: FreeSpace,
    private val shareDirectory: String,
    private val io: CoroutineDispatcher,
    private val fileSystem: FileSystem
) : ExportRepository {
    override fun count(range: ExportRange, today: LocalDate): Flow<Int> {
        val period = range.period(today)
        return entries.countBetween(period.from.toString(), period.to.toString())
    }

    // 쓰기 실패는 남은 공간으로만 가름. 예외 글에 일기 내용이 섞일 수 있어 남기지 않음
    @Suppress("SwallowedException")
    override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> = flow {
        val result = longWork.holding {
            val directory = shareDirectory.toPath()
            // 지난 공유 파일은 받는 앱이 이미 읽었을 때라 이번에 비움
            fileSystem.deleteRecursively(directory)
            fileSystem.createDirectories(directory)
            val temp = directory / TEMP_NAME
            try {
                when (val written = write(request, today, text, temp) { emit(it) }) {
                    null -> ExportProgress.Failed(ExportProgress.Reason.NoEntries)

                    else -> {
                        val name = exportFileName(text.filePrefix, request.range, today, written, request.format.extension)
                        val target = directory / name
                        fileSystem.atomicMove(temp, target)
                        ExportProgress.Done(target.toString(), name, request.format)
                    }
                }
            } catch (e: CancellationException) {
                fileSystem.delete(temp)
                throw e
            } catch (e: IOException) {
                fileSystem.delete(temp)
                // 저장 공간이 모자라 쓰지 못했을 때만 원인을 알림(`failure-copy-only-known-cause`)
                val noSpace = freeSpace.bytes() < ROOM_MARGIN
                ExportProgress.Failed(if (noSpace) ExportProgress.Reason.NoSpace else ExportProgress.Reason.Other)
            }
        }
        emit(result)
    }.flowOn(io)

    /** 다 쓰면 실제로 담은 첫·마지막 날짜. 일기가 없으면 null */
    private suspend fun write(
        request: ExportRequest,
        today: LocalDate,
        text: ExportText,
        temp: Path,
        progress: suspend (ExportProgress) -> Unit
    ): ExportPeriod? {
        val period = request.range.period(today)
        val from = period.from.toString()
        val to = period.to.toString()
        val total = entries.countBetween(from, to).first()
        if (total == 0) return null
        progress(ExportProgress.Working(0, total))
        val sink = when (request.format) {
            ExportFormat.PDF -> PdfSink(renderer.open(temp.toString(), pdfStyle(request.page, text)), text).also {
                it.title(text.title(request.range, titlePeriod(request.range, period)), text.count(total))
            }

            ExportFormat.TEXT -> TextSink(fileSystem.sink(temp).buffer(), text)
        }

        // 어떤 실패든 열린 문서를 닫고 그대로 다시 던짐
        @Suppress("TooGenericExceptionCaught")
        val written =
            try {
                fill(sink, from, to, total, progress).also { sink.finish() }
            } catch (e: Throwable) {
                sink.abort()
                throw e
            }
        return written ?: period
    }

    /** [PAGE]편씩 읽어 [sink]에 씀. 실제로 담은 첫·마지막 날짜 */
    private suspend fun fill(sink: Sink, from: String, to: String, total: Int, progress: suspend (ExportProgress) -> Unit): ExportPeriod? {
        var done = 0
        var first: LocalDate? = null
        var last: LocalDate? = null
        while (done < total) {
            val rows = entries.entriesBetween(from, to, PAGE, done)
            if (rows.isEmpty()) break
            val mediaOf = if (sink.needsPhotos) media.forEntries(rows.map { it.id }).groupBy { it.entryId } else emptyMap()
            for (row in rows) {
                currentCoroutineContext().ensureActive()
                // 날짜를 읽을 수 없는 줄은 목록에도 보이지 않아 건너뜀
                if (row.hasReadableDate()) {
                    val entry = row.asModel()
                    first = first ?: entry.date
                    last = entry.date
                    sink.add(entry, mediaOf[row.id].orEmpty().map { it.asModel() })
                }
                done++
                progress(ExportProgress.Working(done, total))
            }
        }
        return first?.let { ExportPeriod(it, last ?: it) }
    }

    /** 전체는 실제 첫·마지막 일기 날짜를 쪽 머리에 씀 */
    private suspend fun titlePeriod(range: ExportRange, period: ExportPeriod): ExportPeriod {
        if (range != ExportRange.All) return period
        val span = entries.spanBetween(period.from.toString(), period.to.toString())
        val first = span.first?.let(LocalDate.Formats.ISO::parseOrNull)
        val last = span.last?.let(LocalDate.Formats.ISO::parseOrNull)
        return if (first != null && last != null) ExportPeriod(first, last) else period
    }

    private suspend fun pdfStyle(page: PageSize, text: ExportText) = PdfStyle(page = page, assets = assets.prepare(), footer = text.footer)

    private interface Sink {
        val needsPhotos: Boolean

        fun add(entry: Entry, media: List<Media>)

        fun finish()

        fun abort()
    }

    private inner class PdfSink(private val writer: PdfWriter, private val text: ExportText) : Sink {
        override val needsPhotos = true

        fun title(title: String, count: String) = writer.title(title, count)

        override fun add(entry: Entry, media: List<Media>) {
            val sources = ExportBuilder.photoSources(media, photos.mediaDirectory) { fileSystem.exists(it.toPath()) }
            val shrunk = sources.mapIndexedNotNull { index, source -> photos.shrink(source, "$shareDirectory/photo-$index.jpg") }
            try {
                writer.entry(ExportEntry(text.heading(entry), text.details(entry), ExportBuilder.body(entry, keepStyles = false), shrunk))
            } finally {
                shrunk.forEach { fileSystem.delete(it.toPath()) }
            }
        }

        override fun finish() = writer.finish()

        override fun abort() = writer.abort()
    }

    /** UTF-8 글 파일. 한 편은 글 공유와 같은 글이고 사이는 빈 줄 둘(FR-008) */
    private class TextSink(private val out: BufferedSink, private val text: ExportText) : Sink {
        override val needsPhotos = false
        private var written = false

        override fun add(entry: Entry, media: List<Media>) {
            if (written) out.writeUtf8(ENTRY_GAP)
            out.writeUtf8(text.plain(entry))
            written = true
        }

        override fun finish() {
            out.writeUtf8("\n")
            out.close()
        }

        override fun abort() = out.close()
    }

    private companion object {
        const val PAGE = 200
        const val TEMP_NAME = "export.tmp"
        const val ENTRY_GAP = "\n\n\n"

        // 복원 준비와 같은 여유(RestoreController)
        const val ROOM_MARGIN = 10L * 1024 * 1024
    }
}
