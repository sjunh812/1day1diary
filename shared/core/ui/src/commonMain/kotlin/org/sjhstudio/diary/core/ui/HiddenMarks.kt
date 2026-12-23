package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextIndent

/** 폭이 없는 공백 */
const val NO_WIDTH = "\u200B"

/**
 * 글에서 빼고 그림으로 그리는 줄 앞 표시. 표시가 든 글과 뺀 글의 자리를 서로 바꿈
 * [marks]는 표시가 든 글에서 표시가 있는 자리. 앞에서부터 있고 서로 겹치지 않음
 * [spaced]는 뺀 자리에 [NO_WIDTH]를 넣을 표시. 공백의 앞뒤는 같은 자리임
 */
@Immutable
data class HiddenMarks(val marks: List<TextRange>, val spaced: TextRange? = null) {
    /** 앞에서부터 몇 개를 뺐을 때 줄어든 글자 수 */
    private val removed = marks.runningFold(0) { sum, mark -> sum + mark.length }

    /** 뺀 글에서 표시가 있던 자리 */
    private val places = marks.mapIndexed { index, mark -> mark.min - removed[index] }

    /** [at]에서 표시가 시작하는지 */
    fun startsAt(at: Int): Boolean = marks.getOrNull(countBefore(at))?.min == at

    /** 뺀 글에서 [NO_WIDTH]의 자리 */
    val space = spaced?.let { placeOf(it.min) }

    /** 뺀 글의 자리. 표시 안은 표시 바로 뒤로 봄 */
    fun shown(at: Int): Int = if (spaced != null && at > spaced.min) placeOf(at) + 1 else placeOf(at)

    private fun placeOf(at: Int): Int {
        val count = countBefore(at)
        val inside = if (count == 0) 0 else (marks[count - 1].max - at).coerceAtLeast(0)
        return at - removed[count] + inside
    }

    /** [at]보다 앞에서 시작하는 표시의 수 */
    private fun countBefore(at: Int): Int = marks.binarySearch { if (it.min < at) -1 else 1 }.inv()

    /** 커서는 표시 바로 앞에 있어도 표시 뒤로 보고 [NO_WIDTH] 뒤에 둠 */
    fun shown(range: TextRange): TextRange = when {
        range.collapsed && range.min == spaced?.min -> TextRange(shown(spaced.max))
        else -> TextRange(shown(range.start), shown(range.end))
    }

    fun shown(text: String): String = if (marks.isEmpty()) {
        text
    } else {
        buildString(text.length) {
            var from = 0
            for (mark in marks) {
                append(text, from, mark.min)
                from = mark.max
            }
            append(text, from, text.length)
            if (space != null) insert(space, NO_WIDTH)
        }
    }

    /** 표시가 있던 문단은 첫 줄도 둘째 줄처럼 표시 폭만큼 들여 써 글이 제자리에 있음 */
    fun shown(text: AnnotatedString): AnnotatedString {
        if (marks.isEmpty()) return text
        val starts = marks.mapTo(HashSet()) { it.min }
        return AnnotatedString(
            text = shown(text.text),
            spanStyles = text.spanStyles.mapNotNull { it.moved() },
            paragraphStyles = text.paragraphStyles.map { paragraph ->
                val rest = paragraph.item.textIndent?.restLine?.takeIf { paragraph.start in starts }
                val style = if (rest == null) paragraph.item else paragraph.item.merge(ParagraphStyle(textIndent = TextIndent(rest, rest)))
                AnnotatedString.Range(style, shown(paragraph.start), shown(paragraph.end), paragraph.tag)
            }
        )
    }

    private fun <T> AnnotatedString.Range<T>.moved(): AnnotatedString.Range<T>? {
        val from = shown(start)
        val to = shown(end)
        return if (from < to) copy(start = from, end = to) else null
    }

    /** 표시가 든 글의 자리. 표시가 있던 자리는 표시 바로 뒤이고, [beforeMark]면 바로 앞 */
    fun held(at: Int, beforeMark: Boolean = false): Int {
        val place = if (space != null && at > space) at - 1 else at
        val last = if (beforeMark) place - 1 else place
        val count = places.binarySearch { if (it <= last) -1 else 1 }.inv()
        return place + removed[count]
    }

    /** 다른 줄 맨 앞에서 끝난 범위에는 그 줄의 표시를 넣지 않되 글 끝([toEnd])이면 넣음. [wholeLines]면 첫 줄의 표시도 넣음 */
    fun held(range: TextRange, wholeLines: Boolean = false, toEnd: Boolean = false): TextRange {
        if (range.collapsed) return TextRange(held(range.start))
        val start = held(range.min, beforeMark = wholeLines)
        val end = held(range.max, beforeMark = !toEnd)
        return if (range.reversed) TextRange(end, start) else TextRange(start, end)
    }

    companion object {
        val None = HiddenMarks(emptyList())
    }
}
