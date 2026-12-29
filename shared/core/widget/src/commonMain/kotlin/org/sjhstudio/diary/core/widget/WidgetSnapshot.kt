package org.sjhstudio.diary.core.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.ShownMoodLook

/**
 * 아이폰 위젯 확장이 읽는 요약(specs/024-home-widgets/contracts/widget-snapshot.md)
 * 확장은 일기 DB와 공유 코드를 쓸 수 없어 32일치를 미리 적어 둠
 * 꼴을 바꾸면 [VERSION]을 올리고 `iosApp/DiaryWidgets`의 읽는 쪽도 함께 고침
 */
@Serializable
internal data class WidgetSnapshot(
    val version: Int,
    val locked: Boolean,
    /** 얼굴 그림 폴더 */
    val faces: String,
    /** 폴더에 있는 얼굴 크기 */
    val faceSizes: List<Int>,
    val moods: List<Choice>,
    val more: String,
    /** 기기가 잠겨 오늘 기분을 가릴 때의 제목 */
    val written: String,
    val light: Palette,
    val dark: Palette,
    val days: List<WidgetDay>,
    val sample: WidgetDay
) {
    @Serializable
    data class Choice(val id: String, val label: String)

    /** `#RRGGBB` */
    @Serializable
    data class Palette(
        val background: String,
        val text: String,
        val secondary: String,
        val accent: String,
        val accentSoft: String,
        val empty: String,
        val ring: String,
        val moods: Map<String, OnMood>
    )

    /** 기분 색과 그 위의 글자색 */
    @Serializable
    data class OnMood(val background: String, val content: String)

    companion object {
        const val VERSION = 1

        fun of(content: WidgetContent, faces: String): WidgetSnapshot = WidgetSnapshot(
            version = VERSION,
            locked = content.setup.locked,
            faces = faces,
            faceSizes = WidgetFaceSize.all.map { it.value.toInt() },
            moods = content.moods.map { Choice(it.mood.id, it.name) },
            more = content.more,
            written = content.written,
            light = diaryColors(dark = false, content.setup.brand).toPalette(content.setup.look),
            dark = diaryColors(dark = true, content.setup.brand).toPalette(content.setup.look),
            days = content.days,
            sample = content.sample
        )
    }
}

internal val SnapshotJson = Json {
    explicitNulls = false
    classDiscriminator = "kind"
}

private fun DiaryColors.toPalette(look: ShownMoodLook) = WidgetSnapshot.Palette(
    background = surface.hex(),
    text = textPrimary.hex(),
    secondary = textSecondary.hex(),
    accent = accentText.hex(),
    accentSoft = WidgetMark.circle(this).hex(),
    empty = sunken.hex(),
    ring = lineStrong.hex(),
    moods = Mood.entries.associate {
        it.id to WidgetSnapshot.OnMood(WidgetMoodCard.background(this, look, it).hex(), WidgetMoodCard.content(this, look, it).hex())
    }
)

private fun Color.hex(): String = "#" + (toArgb() and RGB_MASK).toString(HEX).uppercase().padStart(HEX_DIGITS, '0')

private const val RGB_MASK = 0xFFFFFF
private const val HEX = 16
private const val HEX_DIGITS = 6
