package org.sjhstudio.diary.core.export

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.database.EntryDao
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaDao
import org.sjhstudio.diary.core.database.asModel
import org.sjhstudio.diary.core.database.hasReadableDate
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.RichText
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.platform.FreeSpace
import org.sjhstudio.diary.core.platform.LongWork
import org.sjhstudio.diary.core.platform.SaveTarget

/** 만드는 중 진행과 끝 */
sealed interface ExportProgress {
    data class Working(val done: Int, val total: Int) : ExportProgress

    /** 마지막 편까지 쓰고 파일을 닫는 중. PDF는 묶음을 합쳐 편 수보다 오래 걸릴 수 있음 */
    data object Finishing : ExportProgress

    /**
     * 앱 안 이번 내보내기 폴더에 다 만든 파일. 완료 화면을 닫으면 [ExportRepository.close]
     * [entries]는 실제로 담은 편 수, [skippedPhotos]는 읽지 못해 빼고 만든 사진 수
     */
    data class Done(val path: String, val name: String, val format: ExportFormat, val entries: Int, val skippedPhotos: Int = 0) :
        ExportProgress

    data class Failed(val reason: Reason) : ExportProgress

    /** [NoSpace]는 이 기기의 공간, [NoRoom]은 저장 창에서 고른 곳의 공간이 모자람 */
    enum class Reason { NoEntries, NoSpace, NoRoom, Other }
}

/** 고른 범위와 꼴. [decoration]이 있으면 꾸민 PDF */
data class ExportRequest(val range: ExportRange, val format: ExportFormat, val page: PageSize, val decoration: PdfDecoration? = null)

/**
 * 꾸민 PDF 재료(Plus). 표지와 기분 얼굴은 화면이 그려 넘김
 * [title]은 쪽 머리말. 비우면 기간
 */
class PdfDecoration(val title: String?, val dateColor: Long, val cover: ExportImage, val faces: Map<Mood, ExportImage>, val font: DiaryFont)

/** 화면이 그린 그림. 만드는 쪽 스레드에서 PNG로 바꿈 */
fun interface ExportImage {
    /** 바꾸지 못하면 null이고 그 그림은 빼고 그림 */
    fun png(): ByteArray?
}

/** 사진을 쪽 너비에 맞게 줄인 사본으로 만듦. 원본은 읽기만 함 */
interface ExportPhotos {
    val mediaDirectory: String

    /** [source]를 긴 변 [maxSide]로 줄여 [target]에 씀. 읽을 수 없는 그림이면 null */
    fun shrink(source: String, target: String, maxSide: Int = PdfMetrics.PHOTO_MAX_SIDE): String?
}

/** 기본 PDF 글꼴(Pretendard)과 앱 아이콘, 꾸민 PDF면 고른 글꼴을 [directory]에 파일로 준비 */
fun interface ExportAssets {
    suspend fun prepare(directory: String, chosen: DiaryFont?): PdfAssets
}

/** 고른 범위의 일기 수와 제목 기간. 전체는 실제 첫·마지막 일기 날짜 */
data class ExportSummary(val count: Int, val period: ExportPeriod)

/**
 * 미리보기 쪽에 그릴 한 편. 실제 파일과 같은 규칙으로 만든 본문
 * [body]는 서식을 남긴 본문(기본 PDF·텍스트는 [RichText.text]만 씀), [photos]는 앞 두 장의 원본 경로
 * 일기 내용이라 [toString]에 담지 않음
 */
class ExportPreviewEntry(val entry: Entry, val body: RichText, val photos: List<String>) {
    override fun toString(): String = "ExportPreviewEntry"
}

/** 일기를 기기 안에서 파일로 만듦 */
interface ExportRepository {
    /** 고른 범위의 일기 수와 표지·쪽 머리에 쓸 기간. 기간 칩을 바꿀 때마다 바로 보임 */
    fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary>

    /** 미리보기에 그릴 앞 두 편. 일기가 바뀌면 다시 냄 */
    fun preview(range: ExportRange, today: LocalDate): Flow<List<ExportPreviewEntry>>

    /** 고른 사진을 표지 크기로 줄인 JPEG. 원본을 통째로 풀지 않음. 읽을 수 없는 그림이면 null */
    suspend fun coverPhoto(picked: PickedImage): ByteArray?

    /** 파일을 만들며 편 단위 진행을 냄. 받는 쪽이 모으기를 그만두면 멈추고 만들던 파일을 지움 */
    fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress>

    /** 다 만든 파일을 묻지 않고 기기에 둠 */
    suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult

    /** 저장 창에서 고른 [target]에 복사. 끝까지 쓰지 못한 파일은 지움 */
    suspend fun copy(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult

    /**
     * 앱 안 사본을 놓음. 화면이 사라져도 이어지도록 저장소 범위에서 지움
     * 공유한 사본은 받는 앱이 아직 읽을 수 있어 다음 내보내기 때 지움
     */
    fun close(file: ExportProgress.Done, shared: Boolean)
}

/** 기기에 두기 결과 */
sealed interface ExportSaveResult {
    data class Saved(val place: ExportPlace) : ExportSaveResult

    /** 권한 없이 둘 수 없는 기기(Android 9 이하). 저장 창으로 고름 */
    data object NeedsPicker : ExportSaveResult

    /** [left]는 저장 창으로 고른 곳에 쓰다 만 파일이 남았는지 */
    data class Failed(val reason: ExportProgress.Reason, val left: Boolean = false) : ExportSaveResult
}

/**
 * 읽기만 하고 원본은 건드리지 않음
 * 내보내기마다 공유 폴더 안에 자기 폴더를 두고 임시 파일에 쓴 뒤 이름을 바꿈. 취소·실패면 그 폴더를 바로 지움
 * 완료 화면이 둘 떠 있어도(태블릿 두 칸) 서로의 파일을 지우지 않음
 * iOS는 앱을 나가도 시스템 시간을 받아 이어 만듦(파일로 백업하기와 같음, [LongWork])
 */
@Suppress("TooManyFunctions") // 저장소 약속 여섯과 쓰기 단계가 같은 요청·폴더를 함께 봄
class ExportController(
    private val entries: EntryDao,
    private val media: MediaDao,
    private val renderer: PdfRenderer,
    private val photos: ExportPhotos,
    private val assets: ExportAssets,
    private val saver: ExportSaver,
    private val longWork: LongWork,
    private val freeSpace: FreeSpace,
    shareDirectory: String,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val fileSystem: FileSystem
) : ExportRepository {
    private val folders = ExportFolders(shareDirectory, fileSystem)

    // 옮기는 중인 사본은 다 옮긴 뒤 지움
    private val copying = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary> {
        val period = range.period(today)
        return when (range) {
            is ExportRange.Single -> entries.observeVisible(range.entryId).map { ExportSummary(if (it == null) 0 else 1, period) }

            // 전체의 실제 기간은 일기가 바뀔 때만 달라져 수가 바뀔 때 다시 읽음
            else -> entries.countBetween(period.from.toString(), period.to.toString()).mapLatest {
                ExportSummary(it, titlePeriod(range, period))
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun preview(range: ExportRange, today: LocalDate): Flow<List<ExportPreviewEntry>> {
        val period = range.period(today)
        // 수 쿼리는 entry 표가 바뀔 때마다 다시 내보내 글만 고쳐도 다시 읽음
        val changes = when (range) {
            is ExportRange.Single -> entries.observeVisible(range.entryId).map { it?.updatedAt }
            else -> entries.countBetween(period.from.toString(), period.to.toString())
        }
        return changes.mapLatest { previewEntries(range, period) }.flowOn(io)
    }

    private suspend fun previewEntries(range: ExportRange, period: ExportPeriod): List<ExportPreviewEntry> {
        val rows = rows(range, period, after = null, limit = PREVIEW_ENTRIES).filter { it.hasReadableDate() }
        val mediaOf = media.forEntries(rows.map { it.id }).groupBy { it.entryId }
        return rows.map { row ->
            val entry = row.asModel()
            val sources = ExportBuilder.photoSources(mediaOf[row.id].orEmpty().map { it.asModel() }, photos.mediaDirectory)
            ExportPreviewEntry(
                entry,
                ExportBuilder.body(entry, keepStyles = true),
                sources.filter { fileSystem.exists(it.toPath()) }.take(PREVIEW_PHOTOS)
            )
        }
    }

    // 어떤 실패든 이번 폴더를 지우고 알림. 원인은 남은 공간으로만 가름
    // 예외 글에 일기 내용이 섞일 수 있어 남기지 않음
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    override fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress> = flow {
        val result = longWork.holding {
            val work = folders.open()
            try {
                when (val written = write(request, today, text, work) { emit(it) }) {
                    null -> {
                        folders.delete(work)
                        ExportProgress.Failed(ExportProgress.Reason.NoEntries)
                    }

                    else -> {
                        // 닫는 일은 멈출 수 없어 끝난 뒤 취소를 확인
                        currentCoroutineContext().ensureActive()
                        val name = exportFileName(text.filePrefix, request.range, today, written.period, request.format.extension)
                        val target = work / name
                        fileSystem.atomicMove(work / TEMP_NAME, target)
                        ExportProgress.Done(target.toString(), name, request.format, written.entries, written.skippedPhotos)
                    }
                }
            } catch (e: CancellationException) {
                folders.delete(work)
                throw e
            } catch (e: Exception) {
                // 만들던 파일을 지우면 공간이 다시 생겨 까닭부터 정함
                val reason = freeSpace.writeFailure()
                folders.delete(work)
                ExportProgress.Failed(reason)
            }
        }
        emit(result)
    }.flowOn(io)

    // 읽거나 쓰지 못한 사진은 결과로 알림. 고른 사진은 플랫폼마다 다른 예외를 던져 모두 받음(PhotoStore와 같음)
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    override suspend fun coverPhoto(picked: PickedImage): ByteArray? = withContext(io) {
        try {
            val work = folders.scratch()
            try {
                val source = work / PICKED_NAME
                fileSystem.sink(source).buffer().use { sink -> picked.copy { bytes, count -> sink.write(bytes, 0, count) } }
                photos.shrink(source.toString(), (work / COVER_PHOTO_NAME).toString(), COVER_PHOTO_SIDE)?.let {
                    fileSystem.read(it.toPath()) { readByteArray() }
                }
            } finally {
                folders.delete(work)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult = saving { place(file, folder) }

    // 고른 자리에 둘 파일이라 화면을 떠나도 끝까지 씀. 순서를 기다리는 동안 떠나도 같음
    override suspend fun copy(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult = withContext(NonCancellable) {
        saving { copyTo(file, target) }
    }

    /** 한 번에 하나씩. 앱을 나가도 이어 쓰게 시간을 받아 둠 */
    private suspend fun <T> saving(block: suspend () -> T): T = copying.withLock { longWork.holding { withContext(io) { block() } } }

    override fun close(file: ExportProgress.Done, shared: Boolean) {
        val work = folders.of(file)
        if (shared) {
            folders.release(work)
            return
        }
        scope.launch(io) { copying.withLock { folders.delete(work) } }
    }

    private suspend fun place(file: ExportProgress.Done, folder: String): ExportSaveResult = try {
        saver.save(file.path, file.name, file.format.mimeType, folder)?.let(ExportSaveResult::Saved) ?: ExportSaveResult.NeedsPicker
    } catch (e: ExportSaveException) {
        ExportSaveResult.Failed(e.reason)
    }

    private suspend fun copyTo(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult {
        val source = file.path.toPath()
        quietly {
            target.requireRoom(fileSystem.metadata(source).size ?: 0)
            fileSystem.source(source).use { from -> target.write { it.writeAll(from) } }
        }
        if (target.saved) return ExportSaveResult.Saved(ExportPlace.Picked)
        // 쓰다 만 파일을 지우면 공간이 다시 생겨 까닭부터 정함
        val reason = if (target.noRoom) ExportProgress.Reason.NoRoom else freeSpace.writeFailure()
        target.discard()
        return ExportSaveResult.Failed(reason, target.left)
    }

    /** 다 쓰면 실제로 담은 첫·마지막 날짜. 일기가 없으면 null */
    private suspend fun write(
        request: ExportRequest,
        today: LocalDate,
        text: ExportText,
        work: Path,
        progress: suspend (ExportProgress) -> Unit
    ): Written? {
        val temp = work / TEMP_NAME
        val period = request.range.period(today)
        val summary = summary(request.range, today).first()
        val total = summary.count
        if (total == 0) return null
        progress(ExportProgress.Working(0, total))
        val sink = when (request.format) {
            ExportFormat.PDF -> {
                val art = request.decoration?.let { PdfArt(it, work) }
                val style = pdfStyle(work, request.page, text, art)
                PdfSink(renderer.open(temp.toString(), style), work, text, art)
            }

            ExportFormat.TEXT -> TextSink(fileSystem.sink(temp).buffer(), text)
        }

        // 쓰는 중 어떤 실패든 열린 문서를 닫고 그대로 다시 던짐. 닫기([EntrySink.finish])는 실패해도 스스로 정리
        @Suppress("TooGenericExceptionCaught")
        val filled =
            try {
                if (sink is PdfSink) {
                    val title = request.decoration?.title?.takeIf { it.isNotBlank() }
                    sink.title(title ?: text.title(request.range, summary.period), text.count(total))
                }
                fill(sink, request.range, period, total, progress).also { progress(ExportProgress.Finishing) }
            } catch (e: Throwable) {
                sink.abort()
                throw e
            }
        sink.finish()
        return Written(filled.period ?: period, filled.entries, sink.skippedPhotos)
    }

    /** 실제로 담은 기간과 편 수, 빼고 만든 사진 수 */
    private class Written(val period: ExportPeriod, val entries: Int, val skippedPhotos: Int)

    /** 실제로 담은 첫·마지막 날짜와 편 수. 담은 일기가 없으면 기간은 null */
    private class Filled(val period: ExportPeriod?, val entries: Int)

    /** [PAGE]편씩 읽어 [sink]에 씀 */
    private suspend fun fill(
        sink: EntrySink,
        range: ExportRange,
        period: ExportPeriod,
        total: Int,
        progress: suspend (ExportProgress) -> Unit
    ): Filled {
        var done = 0
        var added = 0
        var first: LocalDate? = null
        var last: LocalDate? = null
        var after: EntryEntity? = null
        while (true) {
            val rows = rows(range, period, after)
            if (rows.isEmpty()) break
            after = rows.last()
            val mediaOf = if (sink.needsPhotos) media.forEntries(rows.map { it.id }).groupBy { it.entryId } else emptyMap()
            for (row in rows) {
                currentCoroutineContext().ensureActive()
                // 날짜를 읽을 수 없는 줄은 목록에도 보이지 않아 건너뜀
                if (row.hasReadableDate()) {
                    val entry = row.asModel()
                    first = first ?: entry.date
                    last = entry.date
                    sink.add(entry, mediaOf[row.id].orEmpty().map { it.asModel() })
                    added++
                }
                done++
                // 만드는 중에 새로 쓴 일기도 담음
                progress(ExportProgress.Working(done, maxOf(done, total)))
            }
        }
        return Filled(first?.let { ExportPeriod(it, last ?: it) }, added)
    }

    /** [after] 다음 [PAGE]편. 한 편은 날짜가 같은 다른 일기와 섞이지 않게 id로 읽음 */
    private suspend fun rows(range: ExportRange, period: ExportPeriod, after: EntryEntity?, limit: Int = PAGE): List<EntryEntity> =
        when (range) {
            is ExportRange.Single -> if (after == null) listOfNotNull(entries.observeVisible(range.entryId).first()) else emptyList()

            else ->
                entries.entriesAfter(
                    period.from.toString(),
                    period.to.toString(),
                    afterDate = after?.date.orEmpty(),
                    afterTime = after?.time.orEmpty(),
                    afterCreatedAt = after?.createdAt ?: Long.MIN_VALUE,
                    afterId = after?.id.orEmpty(),
                    limit = limit
                )
        }

    /** 전체는 실제 첫·마지막 일기 날짜를 쪽 머리에 씀 */
    private suspend fun titlePeriod(range: ExportRange, period: ExportPeriod): ExportPeriod {
        if (range != ExportRange.All) return period
        val span = entries.spanBetween(period.from.toString(), period.to.toString())
        val first = span.first?.let(LocalDate.Formats.ISO::parseOrNull)
        val last = span.last?.let(LocalDate.Formats.ISO::parseOrNull)
        return if (first != null && last != null) ExportPeriod(first, last) else period
    }

    private suspend fun pdfStyle(work: Path, page: PageSize, text: ExportText, art: PdfArt?): PdfStyle {
        // 파일에 넣지 못하는 글꼴은 기본 글꼴로
        val prepared = assets.prepare((work / ASSETS_FOLDER).toString(), art?.decoration?.font?.takeIf { it.exportable })
        return PdfStyle(
            page = page,
            assets = prepared,
            footer = text.footer,
            decorated = art?.let { PdfDecorated(it.decoration.dateColor, it.cover, prepared.chosenFont, prepared.chosenBoldFont) }
        )
    }

    /** 꾸민 PDF 그림을 파일로. 기분 얼굴은 처음 쓸 때 한 번만 */
    private inner class PdfArt(val decoration: PdfDecoration, private val directory: Path) {
        private val faces = mutableMapOf<Mood, String?>()
        val cover: String? = write(decoration.cover, COVER_NAME)

        fun face(mood: Mood?): String? = mood?.let {
            faces.getOrPut(it) { decoration.faces[it]?.let { image -> write(image, "mood-${it.name}.png") } }
        }

        private fun write(image: ExportImage, name: String): String? {
            val bytes = image.png() ?: return null
            val path = directory / name
            fileSystem.write(path) { write(bytes) }
            return path.toString()
        }
    }

    private interface EntrySink {
        val needsPhotos: Boolean

        /** 읽지 못해 뺀 사진 수 */
        val skippedPhotos: Int

        fun add(entry: Entry, media: List<Media>)

        /** 다 쓰고 닫음. 실패해도 자원은 스스로 풂 */
        fun finish()

        /** [finish] 전에 멈출 때만 */
        fun abort()
    }

    private inner class PdfSink(
        private val writer: PdfWriter,
        private val work: Path,
        private val text: ExportText,
        private val art: PdfArt?
    ) : EntrySink {
        override val needsPhotos = true
        override var skippedPhotos = 0
            private set

        fun title(title: String, count: String) = writer.title(title, count)

        override fun add(entry: Entry, media: List<Media>) {
            val sources = ExportBuilder.photoSources(media, photos.mediaDirectory)
            val shrunk = sources.mapIndexedNotNull { index, source ->
                source.takeIf { fileSystem.exists(it.toPath()) }?.let { photos.shrink(it, (work / "photo-$index.jpg").toString()) }
            }
            // 찾을 수 없거나 아직 받지 않은 사진도 PDF에 없기는 같아 함께 셈
            skippedPhotos += media.size - shrunk.size
            try {
                val body = ExportBuilder.body(entry, keepStyles = art != null)
                writer.entry(ExportEntry(text.heading(entry), text.details(entry), body, shrunk, art?.face(entry.mood)))
            } finally {
                shrunk.forEach { fileSystem.delete(it.toPath()) }
            }
        }

        override fun finish() = writer.finish()

        override fun abort() = writer.abort()
    }

    /** UTF-8 글 파일. 한 편은 글 공유와 같은 글이고 사이는 빈 줄 둘 */
    private class TextSink(private val out: BufferedSink, private val text: ExportText) : EntrySink {
        override val needsPhotos = false
        override val skippedPhotos = 0
        private var written = false

        override fun add(entry: Entry, media: List<Media>) {
            if (written) out.writeUtf8(ENTRY_GAP)
            out.writeUtf8(text.plain(entry))
            written = true
        }

        override fun finish() {
            out.use { it.writeUtf8("\n") }
        }

        override fun abort() = out.close()
    }

    private companion object {
        const val PAGE = 200

        // 미리보기 쪽 한 장에 들어가는 만큼
        const val PREVIEW_ENTRIES = 2
        const val PREVIEW_PHOTOS = 2
        const val ASSETS_FOLDER = "assets"
        const val TEMP_NAME = "export.tmp"
        const val COVER_NAME = "cover.png"
        const val PICKED_NAME = "picked"
        const val COVER_PHOTO_NAME = "cover.jpg"

        // 표지 쪽을 그리기에 넉넉한 긴 변
        const val COVER_PHOTO_SIDE = 1600
        const val ENTRY_GAP = "\n\n\n"
    }
}
