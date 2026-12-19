package org.sjhstudio.diary.core.model

import org.sjhstudio.diary.core.model.richtext.BodyReader

/** 글자색 팔레트(contracts/rich-text-html.md). [hex]는 저장 값, 그릴 때는 테마 토큰을 씀 */
enum class InkColor(val hex: String) {
    GRAY("#6b7280"),
    RED("#b91c1c"),
    ORANGE("#c2410c"),
    GREEN("#15803d"),
    BLUE("#1d4ed8"),
    PURPLE("#6d28d9"),
    PINK("#be185d");

    companion object {
        fun fromHex(hex: String): InkColor? = entries.firstOrNull { it.hex.equals(hex, ignoreCase = true) }
    }
}

/** 형광펜 팔레트 */
enum class MarkColor(val hex: String) {
    YELLOW("#fef08a"),
    GREEN("#bbf7d0"),
    BLUE("#bfdbfe"),
    PURPLE("#ddd6fe"),
    PINK("#fbcfe8");

    companion object {
        fun fromHex(hex: String): MarkColor? = entries.firstOrNull { it.hex.equals(hex, ignoreCase = true) }
    }
}

sealed interface RichStyle {
    data object Bold : RichStyle

    data object Underline : RichStyle

    data class Ink(val color: InkColor) : RichStyle

    data class Mark(val color: MarkColor) : RichStyle
}

/** [start]부터 [end] 앞까지의 서식 */
data class RichSpan(val start: Int, val end: Int, val style: RichStyle)

/** 본문을 그리려고 푼 값. [text]는 서식 없는 글과 같음. 일기 내용이라 [toString]에 담지 않음 */
data class RichText(val text: String, val spans: List<RichSpan>) {
    override fun toString(): String = "RichText"
}

/**
 * 정리된 본문 HTML을 글과 서식으로 분리
 * 줄바꿈 규칙은 서식 없는 글(contracts/rich-text-html.md)과 같고, 모르는 태그는 글만 남김
 * 그리는 쪽은 이 값만 쓰고 HTML을 직접 다루지 않음
 */
fun parseRichText(html: String): RichText {
    val styles = BodyStyles()
    val text = BodyReader(html, styles).read()
    return RichText(text, styles.finish(text.length))
}

internal class BodyStyles {
    private val spans = ArrayList<RichSpan>()
    private val open = ArrayList<Open>()

    fun start(name: String, body: String, offset: Int) {
        when (name) {
            "b", "strong" -> open += Open(name, offset, listOf(RichStyle.Bold))
            "u" -> open += Open(name, offset, listOf(RichStyle.Underline))
            "span" -> open += Open(name, offset, spanStyles(body))
        }
    }

    fun close(name: String, offset: Int) {
        val at = open.indexOfLast { it.name == name }
        if (at >= 0) record(open.removeAt(at), offset)
    }

    private fun record(tag: Open, end: Int) {
        if (end > tag.start) for (style in tag.styles) spans += RichSpan(tag.start, end, style)
    }

    fun finish(end: Int): List<RichSpan> {
        // 미리보기에서 잘린 서식은 글 끝까지 이음
        for (tag in open) record(tag, end)
        return spans.sortedBy { it.start }
    }
}

private class Open(val name: String, val start: Int, val styles: List<RichStyle>)

private val HEX = Regex("#[0-9a-fA-F]{6}")

private fun spanStyles(tag: String): List<RichStyle> {
    val styles = ArrayList<RichStyle>(2)
    for (part in tag.substringAfter("style=", "").trim('"', '\'').split(';')) {
        val hex = HEX.find(part)?.value ?: continue
        if (part.trimStart('"', '\'', ' ').startsWith("background")) {
            MarkColor.fromHex(hex)?.let { styles += RichStyle.Mark(it) }
        } else {
            InkColor.fromHex(hex)?.let { styles += RichStyle.Ink(it) }
        }
    }
    return styles
}

/** `&...;`를 풀어 (글자, 다음 위치)를 돌려줌. 모르는 엔티티면 null */
fun decodeHtmlEntity(html: String, start: Int): Pair<String, Int>? {
    val semi = html.indexOf(';', start)
    if (semi < 0 || semi - start > MAX_ENTITY_DISTANCE) return null
    val name = html.substring(start + 1, semi)
    val text =
        when {
            name == "amp" -> "&"
            name == "lt" -> "<"
            name == "gt" -> ">"
            name == "quot" -> "\""
            name == "#39" || name == "apos" -> "'"
            name == "nbsp" -> "\u00A0"
            name.startsWith("#x") || name.startsWith("#X") -> name.drop(2).toIntOrNull(16)?.let(::codePointToString)
            name.startsWith("#") -> name.drop(1).toIntOrNull()?.let(::codePointToString)
            else -> null
        }
    return text?.let { it to semi + 1 }
}

private fun codePointToString(codePoint: Int): String? {
    if (codePoint < 0 || codePoint > MAX_CODE_POINT || codePoint in HIGH_SURROGATE_START..LOW_SURROGATE_END) return null
    return if (codePoint < FIRST_SUPPLEMENTARY) {
        codePoint.toChar().toString()
    } else {
        val v = codePoint - FIRST_SUPPLEMENTARY
        charArrayOf(
            (HIGH_SURROGATE_START + (v shr SURROGATE_BITS)).toChar(),
            (LOW_SURROGATE_START + (v and SURROGATE_MASK)).toChar()
        ).concatToString()
    }
}

private const val MAX_CODE_POINT = 0x10FFFF
private const val HIGH_SURROGATE_START = 0xD800
private const val LOW_SURROGATE_END = 0xDFFF
private const val FIRST_SUPPLEMENTARY = 0x10000
private const val LOW_SURROGATE_START = 0xDC00
private const val SURROGATE_MASK = 0x3FF
private const val SURROGATE_BITS = 10
private const val MAX_ENTITY_DISTANCE = 12
