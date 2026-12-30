package org.sjhstudio.diary.core.model.richtext

private val ITEM_BREAK = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val NESTED_LIST = Regex("""</?(?:ul|ol)\b[^>]*>""", RegexOption.IGNORE_CASE)
private val TAG = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9]*)\b[^>]*>""")
private val LIST_ITEM_BODY = Regex("""(<li\b[^>]*>)([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
private val OWN_BULLET = Regex("""^((?:<[^>]*>)*)•((?:</[^>]*>)*)(?:\s|&nbsp;|$)""")
private val VOID_TAGS = setOf("br", "img", "hr", "wbr")

/**
 * 목록 칸 안의 `br`을 칸 나눔으로. 에디터는 줄마다 문단 하나여야 함
 * 칸 안 줄바꿈을 그대로 넣으면 라이브러리 문단이 꼬여 그 줄에서 줄을 바꿀 때 앱이 꺼짐
 * 붙여넣은 목록 줄은 글머리를 글자로 달고 와, 칸이 되면 그 글자를 뺌
 * 안쪽 목록이 든 칸은 칸 경계를 알 수 없어 그대로 둠
 */
internal fun itemsPerLine(list: String): String = LIST_ITEM_BODY.replace(list) { item ->
    val (open, body) = item.destructured
    if (!ITEM_BREAK.containsMatchIn(body) ||
        NESTED_LIST.containsMatchIn(body)
    ) {
        item.value
    } else {
        val lines = splitAtBreaks(body)
        (lines.take(1) + lines.drop(1).map { it.replace(OWN_BULLET, "$1$2") }).joinToString("") { "$open$it</li>" }
    }
}

/** `br`마다 자름. 줄을 건너 열린 서식 태그는 줄 끝에서 닫고 다음 줄에서 다시 엶 */
private fun splitAtBreaks(html: String): List<String> {
    val lines = ArrayList<String>()
    val open = ArrayList<MatchResult>()
    val line = StringBuilder()
    var at = 0
    for (tag in TAG.findAll(html)) {
        line.append(html, at, tag.range.first)
        at = tag.range.last + 1
        val name = tag.groupValues[2].lowercase()
        when {
            name == "br" -> {
                open.asReversed().forEach { line.append("</").append(it.groupValues[2]).append('>') }
                lines += line.toString()
                line.clear()
                open.forEach { line.append(it.value) }
            }

            tag.groupValues[1] == "/" -> {
                open.indexOfLast { it.groupValues[2].equals(name, ignoreCase = true) }.takeIf { it >= 0 }?.let(open::removeAt)
                line.append(tag.value)
            }

            name !in VOID_TAGS && !tag.value.endsWith("/>") -> {
                open += tag
                line.append(tag.value)
            }

            else -> line.append(tag.value)
        }
    }
    line.append(html, at, html.length)
    lines += line.toString()
    return lines
}
