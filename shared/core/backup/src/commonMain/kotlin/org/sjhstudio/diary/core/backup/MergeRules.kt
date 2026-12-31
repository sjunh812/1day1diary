package org.sjhstudio.diary.core.backup

import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity

/** 일기 하나와 그 사진 줄 */
data class MergeEntry(val entry: EntryEntity, val media: List<MediaEntity>)

/** 합치기 결과(contracts/merge-rules.md 표의 결과 칸) */
enum class MergeAction { ADD, KEEP, REPLACE, KEEP_BOTH }

/**
 * 드라이브·묶음 파일 합치기 규칙
 * 쓰기 없이 돌려 미리보기 숫자도 여기서 냄
 * 지금 기기의 일기는 지우지 않음
 */
object MergeRules {
    /**
     * [base]는 이 일기의 `sync_base` 값
     * 기준값이 없으면 어느 쪽이 먼저인지 알 수 없음
     * 이 기기가 만든 백업이면 한 줄기 기록이라 늦은 쪽이 맞고,
     * 다른 기기 백업([fromOtherDevice])이면 한쪽 수정을 잃지 않게 둘 다 남김(헌법 I)
     */
    fun decide(backup: MergeEntry, local: MergeEntry?, base: Long?, fromOtherDevice: Boolean = false): MergeAction {
        if (local == null) return MergeAction.ADD
        val b = backup.entry.updatedAt
        val l = local.entry.updatedAt
        return when {
            l == b -> if (sameContent(backup, local)) MergeAction.KEEP else MergeAction.KEEP_BOTH

            base == null && !fromOtherDevice -> if (b > l) MergeAction.REPLACE else MergeAction.KEEP

            base != null && b <= base -> MergeAction.KEEP

            // 시계가 뒤로 간 뒤에 고치면 L이 S보다 작음
            // S와 다르면 이 기기에서 고친 것
            // S는 이 기기가 내보낸 값이라, 다른 기기가 그 판을 보고 고쳤는지는 알 수 없음. 그때는 둘 다 남겨 고르게 함
            l == base && !fromOtherDevice -> MergeAction.REPLACE

            sameContent(backup, local) -> MergeAction.KEEP

            else -> MergeAction.KEEP_BOTH
        }
    }

    /**
     * 둘 다 휴지통이면 날짜는 견주지 않음
     * 복원이 휴지통 날짜를 늦추기도 해 날짜까지 견주면 같은 백업을 다시 합칠 때 일기가 하나 더 생김
     */
    fun sameContent(a: MergeEntry, b: MergeEntry): Boolean {
        val x = a.entry
        val y = b.entry
        return x.date == y.date && x.time == y.time && x.bodyHtml == y.bodyHtml && x.mood == y.mood && x.weather == y.weather &&
            x.placeName == y.placeName && x.isFavorite == y.isFavorite && (x.deletedAt == null) == (y.deletedAt == null) &&
            samePhotos(a.media, b.media)
    }

    /**
     * [copy]가 [of]와 둘 다 남기며 만든 사본인지. 사본은 ID만 새로 받고 만든 때를 그대로 이음
     * 시각과 글이 같은 다른 일기를 사본으로 보면 다른 일기의 사진이 채워짐
     */
    fun isKeptCopy(copy: MergeEntry, of: MergeEntry): Boolean = copy.entry.id != of.entry.id && copy.entry.legacyId == null &&
        copy.entry.createdAt == of.entry.createdAt && copy.entry.legacyCreateDate == of.entry.legacyCreateDate && sameContent(of, copy)

    /** 사진을 받는 중이어도 같은 사진이라 상태는 견주지 않음 */
    private fun samePhotos(a: List<MediaEntity>, b: List<MediaEntity>): Boolean = a.size == b.size &&
        a.sortedBy { it.sortOrder }.zip(b.sortedBy { it.sortOrder }).all { (x, y) -> x.sortOrder == y.sortOrder && x.isSamePhoto(y) }

    /** 찾을 수 없던 옛 사진은 해시가 없음. 그 뒤 한쪽만 다시 찾았어도 옛 경로가 같으면 같은 사진 */
    private fun MediaEntity.isSamePhoto(other: MediaEntity): Boolean = when {
        sha256 != null && other.sha256 != null -> sha256 == other.sha256
        sha256 == null && other.sha256 == null -> legacyPath == other.legacyPath
        else -> legacyPath != null && legacyPath == other.legacyPath
    }
}

/** 찾을 수 없던 옛 사진을 같은 일기의 다른 판([photos])이 갖고 있으면 그 파일을 가리킴 */
internal fun MediaEntity.foundIn(photos: List<MediaEntity>): MediaEntity {
    val missing = sha256 == null && legacyPath != null
    val found = photos.firstOrNull { missing && it.sha256 != null && it.legacyPath == legacyPath } ?: return this
    return copy(
        status = found.status,
        fileName = found.fileName,
        sha256 = found.sha256,
        width = found.width,
        height = found.height,
        byteSize = found.byteSize
    )
}
