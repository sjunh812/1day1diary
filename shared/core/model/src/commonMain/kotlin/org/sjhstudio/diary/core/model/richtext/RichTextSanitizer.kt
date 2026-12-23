package org.sjhstudio.diary.core.model.richtext

/**
 * 본문 HTML을 허용 목록만 남기고 정리(contracts/rich-text-html.md)
 *
 * - `p`, `br`, `b`(`strong`도 `b`로), `u`, `ul`, `li`만 남기고 속성은 모두 버림
 * - `span`은 팔레트 안의 `color`, `background-color`만 남김. 남길 것이 없으면 태그를 버리고 글은 남김
 * - 그 밖의 태그는 태그만 버림. `script`, `style`, `iframe`은 안의 글까지 버림
 * - 목록은 한 단계만. 안쪽 `ul`은 태그만 버림
 * - 짝이 맞지 않는 닫는 태그는 버리고, 닫히지 않은 태그는 끝에서 닫음
 * - 태그가 아닌 꺾쇠는 `&lt;`로 바꿈. 글자와 공백은 그대로
 */
object RichTextSanitizer {
    /** 라이트 hex 팔레트(소문자). 저장은 이 값만 씀 */
    val INK: Set<String> = setOf("#b91c1c", "#c2410c", "#15803d", "#1d4ed8", "#6b7280", "#6d28d9", "#be185d")
    val MARK: Set<String> = setOf("#fef08a", "#bbf7d0", "#bfdbfe", "#ddd6fe", "#fbcfe8")

    fun sanitize(html: String): String {
        if (html.isEmpty()) return ""
        val out = StringBuilder(html.length)
        // 열린 태그. 버린 태그는 null로 넣어 닫는 태그와 짝을 맞춤
        val open = ArrayList<OpenTag>()
        var i = 0
        while (i < html.length) {
            when (val c = html[i]) {
                '<' -> i = readTag(html, i, open, out)

                '>' -> {
                    out.append("&gt;")
                    i++
                }

                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        for (k in open.indices.reversed()) open[k].written?.let { out.append("</").append(it).append('>') }
        return out.toString()
    }

    private fun readTag(html: String, start: Int, open: MutableList<OpenTag>, out: StringBuilder): Int {
        if (html.startsWith(COMMENT_OPEN, start)) {
            val end = html.indexOf(COMMENT_CLOSE, start + COMMENT_OPEN.length)
            return if (end < 0) html.length else end + COMMENT_CLOSE.length
        }
        val end = tagEnd(html, start)
        val first = html.getOrElse(start + 1) { ' ' }
        return if (end < 0 || !(first.isLetter() || first == '/')) {
            out.append("&lt;")
            start + 1
        } else {
            processTag(html, start, end, open, out)
        }
    }

    private fun processTag(html: String, start: Int, end: Int, open: MutableList<OpenTag>, out: StringBuilder): Int {
        val inside = html.substring(start + 1, end).trimStart()
        val closing = inside.startsWith('/')
        val body = inside.removePrefix("/").trimStart()
        val name = body.takeWhile { it.isLetterOrDigit() }.lowercase()
        when {
            name in SKIP_CONTENT -> if (!closing) return skipContent(html, name, end + 1)
            closing -> closeTag(name, open, out)
            else -> openTag(name, body, open, out)
        }
        return end + 1
    }

    /** `span` 스타일에서 팔레트 값만 뽑음. 편집기가 쓰는 `rgb()`와 `background`도 받음 */
    internal fun spanStyle(attributes: String): String? {
        val style = styleAttribute(attributes) ?: return null
        var color: String? = null
        var background: String? = null
        for (part in style.split(';')) {
            val colon = part.indexOf(':')
            if (colon < 0) continue
            val property = part.substring(0, colon).trim().lowercase()
            val value = hexOf(part.substring(colon + 1).trim())
            when (property) {
                "color" -> if (color == null && value != null && value in INK) color = value
                "background-color", "background" -> if (background == null && value != null && value in MARK) background = value
            }
        }
        val parts = listOfNotNull(color?.let { "color:$it" }, background?.let { "background-color:$it" })
        return parts.takeIf { it.isNotEmpty() }?.joinToString(";")
    }

    private fun openTag(name: String, body: String, open: MutableList<OpenTag>, out: StringBuilder) {
        when (name) {
            "br" -> out.append("<br>")

            "p", "u" -> push(name, name, open, out)

            "li" -> {
                // 앞 항목의 닫는 태그를 생략한 목록도 한 항목씩 남김
                closeTag(name, open, out)
                push(name, name, open, out)
            }

            "b", "strong" -> push(name, "b", open, out)

            "ul" -> if (open.any { it.written == "ul" }) {
                // 상위 항목을 먼저 닫아야 안쪽 목록의 닫는 태그가 바깥 목록까지 닫지 않음
                closeTag("li", open, out)
                open += OpenTag(name, null)
            } else {
                push(name, name, open, out)
            }

            "span" -> {
                val style = spanStyle(body.drop(name.length))
                if (style == null) {
                    open += OpenTag(name, null)
                } else {
                    out.append("<span style=\"").append(style).append("\">")
                    open += OpenTag(name, "span")
                }
            }

            else -> Unit
        }
    }

    private fun push(name: String, written: String, open: MutableList<OpenTag>, out: StringBuilder) {
        out.append('<').append(written).append('>')
        open += OpenTag(name, written)
    }

    private fun closeTag(name: String, open: MutableList<OpenTag>, out: StringBuilder) {
        val at = open.indexOfLast { it.name == name || (name == "strong" && it.name == "b") || (name == "b" && it.name == "strong") }
        if (at < 0) return
        // 안쪽에 닫히지 않은 태그가 있으면 함께 닫음
        for (k in open.lastIndex downTo at) {
            open[k].written?.let { out.append("</").append(it).append('>') }
            open.removeAt(k)
        }
    }

    /** 따옴표 안의 `>`는 건너뛰고 태그 끝을 찾음 */
    private fun tagEnd(html: String, start: Int): Int {
        var quote: Char? = null
        var i = start + 1
        while (i < html.length) {
            val c = html[i]
            when {
                quote != null -> if (c == quote) quote = null
                c == '"' || c == '\'' -> quote = c
                c == '>' -> return i
                c == '<' -> break
            }
            i++
        }
        return -1
    }

    private fun styleAttribute(attributes: String): String? {
        val match = STYLE.find(attributes) ?: return null
        return match.groupValues[1].ifEmpty { match.groupValues[2] }
    }

    /** `#RRGGBB`, `#RGB`, `rgb(r, g, b)`, `rgba(r, g, b, 1)`을 소문자 `#rrggbb`로 바꿈 */
    private fun hexOf(value: String): String? {
        val lower = value.lowercase().removeSuffix("!important").trim()
        return when {
            !lower.startsWith('#') -> rgbHex(lower)
            lower.length == HEX_LENGTH -> lower
            lower.length == SHORT_HEX_LENGTH -> "#" + lower.drop(1).map { "$it$it" }.joinToString("")
            else -> null
        }
    }

    private fun rgbHex(lower: String): String? {
        val numbers = RGB.matchEntire(lower)?.groupValues?.get(1)?.split(',') ?: return null
        val channels = numbers.take(RGB_CHANNELS).mapNotNull { it.trim().toFloatOrNull()?.toInt() }
        return channels.takeIf { it.size == RGB_CHANNELS }?.joinToString("", prefix = "#") {
            it.coerceIn(0, MAX_CHANNEL).toString(HEX_RADIX).padStart(2, '0')
        }
    }

    private class OpenTag(val name: String, val written: String?)

    private const val COMMENT_OPEN = "<!--"
    private const val COMMENT_CLOSE = "-->"
    private const val HEX_LENGTH = 7
    private const val SHORT_HEX_LENGTH = 4
    private const val RGB_CHANNELS = 3
    private const val MAX_CHANNEL = 255
    private const val HEX_RADIX = 16
    private val STYLE = Regex("""style\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    private val RGB = Regex("""rgba?\(([^)]*)\)""")
}
