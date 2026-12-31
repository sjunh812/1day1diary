package org.sjhstudio.diary.core.data.diary

import androidx.room3.withWriteTransaction
import kotlin.math.ceil
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import okio.Path
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.TRASH_KEEP_DAYS
import org.sjhstudio.diary.core.model.TrashedEntry

private val KEEP = TRASH_KEEP_DAYS.days

class DefaultTrashRepository(
    private val db: DiaryDatabase,
    private val mediaDir: Path,
    private val clock: Clock = Clock.System,
    private val photoRefreshEvery: Duration = PHOTO_REFRESH_EVERY,
    /** 미리보기 만들기. 화면 스레드 밖 */
    private val compute: CoroutineDispatcher = Dispatchers.Default
) : TrashRepository {
    private val entries get() = db.entryDao()
    private val drafts get() = db.draftDao()
    private val edits = DraftEntries(db, clock)

    // 읽지 못하면 개수를 비워 둠. 설정 줄 하나라 실패를 알리지 않음
    override fun count(): Flow<Int> = flow { emitAll(entries.trashedCount()) }.catch { }

    override fun items(): Flow<List<TrashedEntry>> = combine(
        entries.trashed(),
        db.mediaDao().photoStatusChanges(photoRefreshEvery).onStart { emit(Unit) }
    ) { rows, _ ->
        val photos = db.mediaDao().forRows(rows.map { it.row.id })
        val now = clock.now()
        rows.map { trashed ->
            val deletedAt = Instant.fromEpochMilliseconds(trashed.deletedAt)
            TrashedEntry(trashed.row.toRow(photos[trashed.row.id].orEmpty(), mediaDir), deletedAt, daysLeft(deletedAt, now))
        }
    }.flowOn(compute).rejoiningAfterFirst()

    override suspend fun restore(id: String) = entries.setDeletedAt(id, null, clock.now().toEpochMilliseconds())

    // 완전히 지운 일기의 글과 사진이 고치던 임시 저장본에 남으면 안 됨(헌법 II)
    // 임시 저장본이 사라지면 그 사진 파일도 다음 사진 정리에서 함께 지워짐
    override suspend fun deleteForever(ids: List<String>) = ids.chunked(CHUNK).forEach { chunk ->
        db.withWriteTransaction {
            forgetEdits { it in chunk }
            entries.deleteTrashed(chunk)
            db.backupDao().clearDanglingMarks()
        }
    }

    override suspend fun empty() = db.withWriteTransaction {
        forgetEdits()
        entries.deleteAllTrashed()
        db.backupDao().clearDanglingMarks()
    }

    override suspend fun purgeExpired(now: Instant) {
        val before = (now - KEEP).toEpochMilliseconds()
        db.withWriteTransaction {
            forgetEdits(before)
            entries.purgeBefore(before)
            db.backupDao().clearDanglingMarks()
        }
    }

    /**
     * 복원이 휴지통에 넣은 일기의 수정본은 새 일기로 이어 쓸 글이라 남김
     * 일기와 같은 저장본은 지금 지움. 일기가 사라지면 고친 글인지 가릴 수 없음
     */
    private suspend fun forgetEdits(before: Long = Long.MAX_VALUE, which: (entryId: String) -> Boolean = { true }) {
        val leaving = drafts.ofTrash(before).filter { which(it.key) && (!it.isLeftByRestore || edits.matchesEntry(DraftKey.Edit(it.key))) }
        drafts.deleteAll(leaving.map { it.key })
    }

    private companion object {
        const val CHUNK = 500
    }
}

/**
 * 남은 날을 올림해서 계산
 * 오늘 지웠으면 30일, 마지막 날은 1일
 */
internal fun daysLeft(deletedAt: Instant, now: Instant): Int {
    val left = (deletedAt + KEEP - now) / 1.days
    return ceil(left).toInt().coerceIn(1, KEEP.inWholeDays.toInt())
}
