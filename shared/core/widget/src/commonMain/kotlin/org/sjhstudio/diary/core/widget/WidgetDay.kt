@file:UseSerializers(MoodSerializer::class)

package org.sjhstudio.diary.core.widget

import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.sjhstudio.diary.core.model.Mood

/**
 * 그날 네 위젯이 보일 것. 문구는 앱 언어로 다 채운 글
 * `speech`는 화면 읽기가 한 번에 읽는 글
 */
@Serializable
data class WidgetDay(
    val date: LocalDate,
    val today: WidgetToday,
    val streak: WidgetStreak,
    val month: WidgetMonth,
    val memory: WidgetMemory
) {
    // 일기 글이 로그에 남지 않게
    override fun toString(): String = "WidgetDay($date)"

    /** 내용이 같으면 늘 같은 값. `hashCode`는 앱을 켤 때마다 달라짐 */
    fun fingerprint(): Int = SnapshotJson.encodeToString(serializer(), this).hashCode()
}

@Serializable
sealed interface WidgetToday {
    val date: String
    val speech: String

    /** 쓰기 전. [title]은 소, [question]은 얼굴을 고르는 중의 제목 */
    @Serializable
    @SerialName("before")
    data class Before(val title: String, override val date: String, val question: String, override val speech: String) : WidgetToday

    /** 쓴 뒤. 글과 사진은 담지 않음. 앱 잠금이거나 기분을 안 골랐으면 [mood]가 없음 */
    @Serializable
    @SerialName("written")
    data class Written(
        /** 기분 이름이나 "오늘 하루를 기록했어요" */
        val title: String,
        override val date: String,
        /** 자리가 좁을 때 쓰는 요일 없는 날짜 */
        val shortDate: String,
        val mood: Mood? = null,
        /** 중의 제목. "뿌듯한 하루였어요". 기분이 없으면 [title]과 같음 */
        val sentence: String,
        val days: List<WidgetCell>,
        override val speech: String
    ) : WidgetToday
}

@Serializable
data class WidgetStreak(
    /** "5일째"나 "12편". 셀 것이 없으면 null이고 [caption]이 안내 */
    val headline: String? = null,
    /** 불꽃. 오늘 썼으면 켜고 아직이면 흐리게. 연속 일수가 아니면 null */
    val lit: Boolean? = null,
    val caption: String,
    /** 오늘로 끝나는 7일 */
    val days: List<WidgetCell>,
    val speech: String
)

@Serializable
data class WidgetMonth(
    val title: String,
    /** 자리가 좁을 때 쓰는 줄인 이름 */
    val shortTitle: String,
    /** "21편". 한 편도 없으면 null이고 [note]가 있음 */
    val count: String? = null,
    val top: WidgetTopMood? = null,
    val note: String? = null,
    /** 일요일부터 */
    val weekdays: List<String>,
    /** 1일 앞 빈칸 */
    val leading: Int,
    val days: List<WidgetCell>,
    val speech: String
) {
    val weeks: Int get() = (leading + days.size + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
}

/** 가장 많은 기분. "좋음"과 "6편"을 나눠, 이름이 길면 편수만 보임 */
@Serializable
data class WidgetTopMood(val mood: Mood, val name: String, val count: String)

@Serializable
sealed interface WidgetMemory {
    val title: String
    val speech: String

    /** 가장 가까운 해의 오늘 쓴 일기 */
    @Serializable
    @SerialName("entry")
    data class Entry(
        override val title: String,
        val date: String,
        /** 자리가 좁을 때 쓰는 연도 없는 날짜 */
        val shortDate: String,
        val entry: String,
        val mood: Mood? = null,
        val text: String? = null,
        val photo: String? = null,
        override val speech: String
    ) : WidgetMemory {
        override fun toString(): String = "Entry"
    }

    /** 앱 잠금. 일기가 있다는 것만 */
    @Serializable
    @SerialName("hidden")
    data class Hidden(override val title: String, val note: String, override val speech: String) : WidgetMemory

    @Serializable
    @SerialName("none")
    data class None(override val title: String, val date: String, val note: String, override val speech: String) : WidgetMemory
}

/** 날 하나. [label]은 요일이나 날짜 */
@Serializable
data class WidgetCell(val label: String, val state: WidgetCellState, val mood: Mood? = null)

@Serializable
enum class WidgetCellState {
    /** 안 쓴 날과 아직 오지 않은 날 */
    @SerialName("empty")
    EMPTY,

    /** 오늘인데 아직 안 씀 */
    @SerialName("today")
    TODAY,

    @SerialName("mood")
    MOOD,

    /** 쓴 날. 기분을 안 골랐거나 앱 잠금으로 가림 */
    @SerialName("written")
    WRITTEN
}

/** 저장값과 같은 기분 이름으로 */
internal object MoodSerializer : KSerializer<Mood> {
    override val descriptor = PrimitiveSerialDescriptor("Mood", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Mood) = encoder.encodeString(value.id)

    override fun deserialize(decoder: Decoder): Mood =
        decoder.decodeString().let { id -> Mood.fromId(id) ?: throw SerializationException("모르는 기분: $id") }
}

internal const val DAYS_IN_WEEK = 7
