package org.sjhstudio.diary.feature.write

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.data.autofill.AutoFillFailure
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.DraftPhoto
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.platform.PlaceLookup

/** 쓰기를 어디로 여는가 */
sealed interface WriteTarget {
    /**
     * [date]가 없으면 오늘, 달력 빈 날에서 오면 그 날. [mood]는 [moodDay]에 위젯에서 고른 기분
     * [moodPresses]는 쓰기를 열어 둔 채 위젯에서 기분을 다시 누른 횟수. 같은 기분을 또 눌러도 앎
     */
    data class New(val date: LocalDate? = null, val mood: Mood? = null, val moodDay: LocalDate? = null, val moodPresses: Int = 0) :
        WriteTarget {
        override fun toString(): String = "New($date)"
    }

    data class Edit(val entryId: String) : WriteTarget
}

/**
 * "쓰던 일기가 있어요" 시트에 보일 것
 * [date]·[time]은 마지막으로 고친 때이고 일기 날짜가 아님
 * [mood]·[photos]는 글 없이 남긴 저장본을 알아보게 함
 * [failed]는 시트에서 고른 일이 실패해 다시 보일 때의 안내. 토스트는 시트에 가림
 */
data class ResumeOffer(
    val key: DraftKey,
    val date: LocalDate,
    val time: LocalTime,
    val preview: String,
    val mood: Mood? = null,
    val photos: Int = 0,
    val failed: WriteFailure? = null
) {
    override fun toString(): String = "ResumeOffer"
}

/** 사진을 추가한 뒤 한 번 알릴 일 */
sealed interface PhotoNotice {
    data class Limit(val limit: Int, val canUpgrade: Boolean) : PhotoNotice

    data object NoSpace : PhotoNotice

    data object Unreadable : PhotoNotice

    /** 까닭을 모르는 실패 */
    data object Failed : PhotoNotice

    /** 까닭을 모르지만 나머지는 추가함 */
    data object SomeFailed : PhotoNotice
}

/** 저장이 아닌 일이 실패해 한 번 알릴 것 */
enum class WriteFailure { PHOTO_REMOVE, PHOTO_UNDO, PHOTO_MOVE, CONTINUE, DISCARD, CLOSE }

/** 사진을 어디서 고르는지 */
enum class PhotoSource { LIBRARY, CAMERA }

/**
 * 사진 추가를 누른 뒤의 단계
 * 재설치 직후 요금제를 모르면 [Waiting]으로 잠깐 기다리고, 칸이 남으면 [Open]의 장수로 고르기 화면을 한 번 엶
 */
sealed interface PhotoPick {
    data class Waiting(val source: PhotoSource) : PhotoPick

    data class Open(val source: PhotoSource, val limit: Int) : PhotoPick
}

/** 체크리스트 도구를 누른 순간의 글과 고른 자리. 기다리는 사이 글이 바뀌면 엉뚱한 줄에 걸지 않게 견줌 */
data class ChecklistTarget(val text: String, val start: Int, val end: Int)

/**
 * 체크리스트 도구로 새 표시를 넣는 단계
 * 재설치 직후 요금제를 모르면 [Waiting]으로 확정을 기다리고, Plus면 [Allowed], 아니면 [Locked]로 Plus 시트를 엶
 * 화면 모델이 기다려 화면 구성이 바뀌어도(회전, 넓은 화면 전환) 누름이 이어짐
 */
sealed interface ChecklistPick {
    data class Waiting(val target: ChecklistTarget) : ChecklistPick

    /** 바로 넣음. 이미 Plus였거나, 잠김 시트가 떠 있는 동안 Plus가 되면 시트를 닫고 넣음 */
    data class Allowed(val target: ChecklistTarget) : ChecklistPick

    data class Locked(val target: ChecklistTarget) : ChecklistPick
}

/** 장소 이름 길이 */
internal const val MAX_PLACE = 30

data class WriteUiState(
    val loading: Boolean = true,
    val isEdit: Boolean = false,
    val date: LocalDate = LocalDate.fromEpochDays(0),
    val time: LocalTime = LocalTime(0, 0),
    val mood: Mood? = null,
    val weather: Weather? = null,
    val placeName: String = "",
    /** 저장본에서 본문을 불러올 때마다 오름. 바뀌면 편집기가 [WriteEditor.currentBody]를 넣음 */
    val bodyVersion: Int = 0,
    val photos: List<DraftPhoto> = emptyList(),
    val canSave: Boolean = false,
    val locating: PlaceLocating = PlaceLocating.Idle,
    val resume: ResumeOffer? = null,
    val photoNotice: PhotoNotice? = null,
    val photoPick: PhotoPick? = null,
    val checklistPick: ChecklistPick? = null,
    val saveFailed: Boolean = false,
    /** 수정할 일기를 불러오지 못함. 빈 글로 덮어쓰지 않게 저장도 막음 */
    val openFailed: Boolean = false,
    /** 남겨 둔 뒤에 일기가 바뀜. 저장하면 두 가지로 남는다고 미리 알림 */
    val entryChanged: Boolean = false,
    /** 고른 사진을 넣는 중 */
    val addingPhotos: Boolean = false,
    /** 남겨 둔 임시 저장본을 이어 열기. 그때만 버리는 길을 보임 */
    val resumed: Boolean = false,
    /**
     * 쓰고 있는 새 일기 임시 저장본의 키
     * 화면이 저장해 두었다가 화면 모델이 다시 만들어져도 같은 글을 이음
     */
    val draftKey: String? = null,
    /** 저장을 누름. 끝나고 화면이 닫힐 때까지 다시 누를 수 없음 */
    val saving: Boolean = false,
    /** 저장·닫기·버리기 중에는 마지막으로 읽은 내용이 바뀌지 않게 편집을 멈춤 */
    val leaving: Boolean = false,
    /** 자동 입력의 날씨 칸 */
    val autoWeather: AutoSlot = AutoSlot.Idle,
    /** 자동 입력의 장소 칸 */
    val autoPlace: AutoSlot = AutoSlot.Idle,
    /** 지금 날씨가 자동으로 넣은 값. 날씨 시트에 한 줄로 알림 */
    val weatherAuto: Boolean = false,
    /** 칩 줄 아래 자동 입력 팁 */
    val autoTip: AutoTip? = null
) {
    /** 새 글만 바로 입력하고, 이어 쓰기와 수정은 본문을 먼저 보여줌 */
    val startsWriting: Boolean get() = !loading && !openFailed && !isEdit && !resumed
    val canDiscard: Boolean get() = resumed

    override fun toString(): String = "WriteUiState"
}

/** 장소 시트의 내 위치 가져오기 상태 */
sealed interface PlaceLocating {
    data object Idle : PlaceLocating

    /** 권한 창의 답을 기다림. 답이 오면 찾음 */
    data object Asking : PlaceLocating

    data object Finding : PlaceLocating

    data class Done(val result: PlaceLookup) : PlaceLocating
}

/**
 * 자동 입력 칸 하나의 상태
 * [Finding]은 늦게 보이기가 지난 뒤에만. [Failed]는 시트를 열었을 때만 까닭을 보임
 */
sealed interface AutoSlot {
    data object Idle : AutoSlot

    data object Finding : AutoSlot

    data class Failed(val reason: AutoFillFailure) : AutoSlot
}

/** 칩 줄 아래 팁. 처음 알리기는 켠 적 없을 때만, 권한 꺼짐은 켜 둔 뒤 권한을 껐을 때만이라 함께 뜨지 않음 */
enum class AutoTip { INTRO, PERMISSION_OFF }

/** 화면을 닫을 때 한 번 */
sealed interface WriteEvent {
    data class Saved(val entryId: String) : WriteEvent

    /** [keptDraft]면 "임시 저장했어요"를 알림 */
    data class Closed(val keptDraft: Boolean) : WriteEvent

    data object Discarded : WriteEvent
}
