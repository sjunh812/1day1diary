package org.sjhstudio.diary.feature.write

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.InkColor
import org.sjhstudio.diary.core.model.MarkColor
import org.sjhstudio.diary.core.model.richtext.bodyToEditor
import org.sjhstudio.diary.core.model.richtext.editorToBody

/**
 * 저장 값은 라이트 hex 하나지만 편집기는 지금 테마의 토큰 색으로 보여야 함(contracts/rich-text-html.md)
 * 편집기에 넣을 때와 꺼낼 때 팔레트 색을 서로 바꿈
 */
internal class EditorColors(colors: DiaryColors) {
    val ink: Map<InkColor, Color> = colors.inks()
    val mark: Map<MarkColor, Color> = colors.marks()

    private val pairs: List<Pair<String, String>> =
        ink.map { (key, color) -> key.hex to color.toHex() } + mark.map { (key, color) -> key.hex to color.toHex() }

    /** 저장된 라이트 hex를 지금 테마 색으로, 문단 안 줄바꿈을 에디터의 줄로 */
    fun toEditor(html: String): String = inStyles(bodyToEditor(html)) { style ->
        pairs.fold(style) { text, (stored, shown) -> text.replace(stored, shown, ignoreCase = true) }
    }

    /**
     * 편집기가 낸 `rgba()`나 hex를 저장 값으로
     * 정리기가 팔레트 밖 색을 버리므로 여기서 꼭 돌려놓음
     */
    fun fromEditor(html: String): String {
        val stored =
            inStyles(html) { style ->
                HEX.replace(RGB.replace(style) { match -> rgbToHex(match) ?: match.value }) { match ->
                    INKS[match.value.lowercase()]?.hex ?: MARKS[match.value.lowercase()]?.hex ?: match.value
                }
            }
        return editorToBody(stored)
    }

    /** 어느 테마에서 복사했든 지금 테마의 같은 글자색. 일기에 없는 색이면 null */
    fun inkOf(argb: Int): Color? = INKS[argb.toHex()]?.let(ink::get)

    /** 어느 테마에서 복사했든 지금 테마의 같은 형광펜. 일기에 없는 색이면 null */
    fun markOf(argb: Int): Color? = MARKS[argb.toHex()]?.let(mark::get)

    /** 색은 `style` 값 안에서만 바꿈. 본문에 쓴 `#b91c1c` 같은 글자는 사용자의 글 */
    private fun inStyles(html: String, change: (String) -> String): String = STYLE.replace(html) { match -> change(match.value) }

    private fun rgbToHex(match: MatchResult): String? {
        val channels = match.groupValues[1].split(',').take(RGB_CHANNELS).mapNotNull { it.trim().toFloatOrNull()?.toInt() }
        if (channels.size < RGB_CHANNELS) return null
        return "#" + channels.joinToString("") { it.coerceIn(0, CHANNEL_MAX).toString(HEX_RADIX).padStart(CHANNEL_DIGITS, '0') }
    }

    private companion object {
        val STYLE = Regex("""\bstyle\s*=\s*("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE)
        val RGB = Regex("""rgba?\(([^)]*)\)""")
        val HEX = Regex("#[0-9a-fA-F]{6}")
    }
}

private const val RGB_CHANNELS = 3
private const val CHANNEL_MAX = 255
private const val HEX_RADIX = 16
private const val CHANNEL_DIGITS = 2
private const val RGB_MASK = 0xFFFFFF

private fun DiaryColors.inks(): Map<InkColor, Color> = mapOf(
    InkColor.RED to ink.red,
    InkColor.ORANGE to ink.orange,
    InkColor.GREEN to ink.green,
    InkColor.BLUE to ink.blue,
    InkColor.GRAY to ink.gray,
    InkColor.PURPLE to ink.purple,
    InkColor.PINK to ink.pink
)

private fun DiaryColors.marks(): Map<MarkColor, Color> = mapOf(
    MarkColor.YELLOW to mark.yellow,
    MarkColor.GREEN to mark.green,
    MarkColor.BLUE to mark.blue,
    MarkColor.PURPLE to mark.purple,
    MarkColor.PINK to mark.pink
)

// 다크에서 복사한 글을 라이트에서 붙여넣어도 색을 잃지 않게 두 테마의 색을 모두 앎
private val THEMES = listOf(diaryColors(dark = true), diaryColors(dark = false))
private val INKS: Map<String, InkColor> = THEMES.flatMap { it.inks().entries }.associate { (key, color) -> color.toHex() to key }
private val MARKS: Map<String, MarkColor> = THEMES.flatMap { it.marks().entries }.associate { (key, color) -> color.toHex() to key }

private fun Color.toHex(): String = toArgb().toHex()

private fun Int.toHex(): String = "#" + (this and RGB_MASK).toString(HEX_RADIX).padStart(RGB_CHANNELS * CHANNEL_DIGITS, '0')
