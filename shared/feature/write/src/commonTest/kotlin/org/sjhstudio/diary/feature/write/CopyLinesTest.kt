package org.sjhstudio.diary.feature.write

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.model.richtext.bodyToEditor
import org.sjhstudio.diary.core.model.richtext.editorToBody
import org.sjhstudio.diary.core.model.richtext.toPlainText

/**
 * 복사한 일기를 다른 앱에 붙여넣어도 줄마다 빈 줄이 더 생기지 않음
 * 다른 앱은 `br`만 줄바꿈 하나로 읽으니, 복사용 HTML을 서식 없이 읽으면 에디터 글과 같아야 함
 */
class CopyLinesTest {
    private val bodies =
        listOf(
            "<p>첫 줄</p><p>둘째 줄</p>",
            "<p>첫 줄</p><br><p>빈 줄 뒤</p>",
            "<p><b>굵게</b> 글</p><p><span style=\"color: rgba(185, 28, 28, 1.0);\">빨강</span></p>",
            "<p>앞</p><ul><li>가</li><li>나</li></ul><p>뒤</p>",
            "<ul><li>가</li><li></li><li>나</li></ul>",
            "<br><p>가운데</p><br><br><p>끝</p>",
            "<p>☐ 우유</p><p>☑ 빵</p>"
        )

    private fun state(html: String) = RichTextState().apply { setHtml(html) }

    /** 입력칸처럼 클립보드를 읽은 뒤 글을 끼운 값을 넘김 */
    private fun RichTextState.paste(copied: ClipboardText, at: Int, end: Int = at) {
        selection = TextRange(at, end)
        val input = EditorInput(this, fixKeyboard = false)
        input.clipboard.preparePaste(copied)
        input.replace(selection, copied.plain)
    }

    private fun copied(state: RichTextState, range: TextRange) = state.textIn(range).html

    @Test
    fun cutKeepsTheStyleOfTheRemovedTextOnlyOnce() {
        val state = state("<p>첫 <b>줄</b></p>")
        val input = EditorInput(state)
        state.selection = TextRange(2, 3)
        input.apply(TextFieldValue("첫 ", TextRange(2)))
        assertEquals(ClipboardText("줄", "<b>줄</b>"), input.clipboard.copy("줄"))
        assertNull(input.clipboard.copy("줄"))
    }

    /** 안드로이드 입력칸은 둘째 줄부터 표시가 없는 글을 복사함 */
    @Test
    fun copiedLinesKeepTheirMarks() {
        for ((body, expected) in listOf(
            "<ul><li>가</li><li><b>나</b></li></ul>" to ClipboardText("• 가\n• 나", "• 가<br>• <b>나</b>"),
            "<p>☐ 우유</p><p>☑ 빵</p>" to ClipboardText("☐ 우유\n☑ 빵", "☐ 우유<br>☑ 빵"),
            "<ul><li>가</li><li></li></ul>" to ClipboardText("• 가\n• ", "• 가<br>• ")
        )) {
            val state = state(body)
            val input = EditorInput(state, fixKeyboard = false)
            val shown = input.draw(state)
            input.apply(shown.copy(selection = TextRange(0, shown.text.length)))
            assertEquals(expected, input.clipboard.copy(shown.text), body)
        }
    }

    @Test
    fun aDifferentCopyDoesNotPickUpTheLastSelection() {
        val state = state("<p>첫 <b>줄</b></p>")
        val input = EditorInput(state)
        state.selection = TextRange(2, 3)
        input.apply(state.keyboardValue.copy(selection = TextRange(3)))
        assertNull(input.clipboard.copy("첫"))
    }

    @Test
    fun pasteKeepsNumbersAndStylesWithoutStartingAnOrderedList() {
        val state = RichTextState()
        val input = EditorInput(state)
        val text = "1. 가\n2. 나"
        input.clipboard.preparePaste(ClipboardText(text, "<ol><li><b>가</b></li><li>나</li></ol>"))
        input.apply(TextFieldValue(text, TextRange(text.length)))
        assertEquals(text, state.toText())
        assertTrue("<b>가</b>" in state.toHtml())
        assertEquals(false, state.isOrderedList)
    }

    @Test
    fun anotherAppReadsTheSameLines() {
        for (body in bodies) {
            val state = state(body)
            val all = TextRange(0, state.annotatedString.text.length)
            assertEquals(state.toText(all), toPlainText(copied(state, all)), body)
        }
    }

    @Test
    fun pastingBackKeepsTheLines() {
        for (body in bodies) {
            val state = state(body)
            val all = TextRange(0, state.annotatedString.text.length)
            assertEquals(state.toText(all), state(copied(state, all)).toText(), body)
        }
    }

    @Test
    fun pastingBackKeepsStyles() {
        val state = state("<p><b>굵게</b> 글</p><p><u>밑줄</u></p>")
        val html = state(copied(state, TextRange(0, state.annotatedString.text.length))).toHtml()
        assertTrue("<b>굵게</b>" in html && "<u>밑줄</u>" in html, html)
    }

    @Test
    fun aPartCopiesOnlyThoseLines() {
        val state = state("<p>하나</p><p>둘</p><br><p>셋</p><p>넷</p>")
        val text = state.annotatedString.text
        val range = TextRange(text.indexOf("둘"), text.indexOf("셋") + 1)
        assertEquals("둘\n\n셋", toPlainText(copied(state, range)))
    }

    /** 목록 칸 안의 낱말을 옮겨도 글머리가 딸려 오지 않음 */
    @Test
    fun aPartOfOneListItemCopiesWithoutTheBullet() {
        val state = state("<p>앞</p><ul><li>가나<b>다라</b></li><li>마바</li></ul>")
        val text = state.annotatedString.text
        for ((picked, html) in listOf("나다" to "나<b>다</b>", "가나다라" to "가나<b>다라</b>", "마바" to "마바")) {
            val start = text.indexOf(picked)
            val copied = state.textIn(TextRange(start, start + picked.length))
            assertEquals(picked, copied.plain)
            assertEquals(html, copied.html)
        }
    }

    /** 여러 칸을 고르거나 글머리까지 고르면 목록을 옮기는 것 */
    @Test
    fun wholeListItemsCopyWithTheirBullets() {
        val state = state("<ul><li>가나</li><li>다라</li></ul>")
        val text = state.annotatedString.text
        val across = state.textIn(TextRange(text.indexOf("나"), text.indexOf("다") + 1))
        assertEquals("• 나\n• 다", across.plain)
        assertEquals("• 나<br>• 다", across.html)
        assertEquals("• 가나", state.textIn(TextRange(0, text.indexOf("나") + 1)).plain)
        // 줄 끝의 줄바꿈까지 고르면 한 칸을 통째로 옮기는 것
        val withBreak = state.textIn(TextRange(text.indexOf("가"), text.indexOf("나") + 2))
        assertEquals("• 가나", withBreak.plain.trimEnd('\n'))
        assertEquals("• 가나", withBreak.html.removeSuffix("<br>"))
    }

    /** 앞뒤 띄어쓰기와 직접 쓴 `• `도 고른 그대로 옮겨짐 */
    @Test
    fun aPartOfAListItemPastesExactlyAsPicked() {
        val source = state("<ul><li>하나 <b>둘</b> 셋 • 넷</li><li>끝</li></ul>")
        val text = source.annotatedString.text
        for (picked in listOf("둘 ", " 둘", " 둘 ", " ", "셋 • 넷", "• 넷")) {
            val start = text.indexOf(picked, startIndex = text.indexOf("하나"))
            val copied = source.textIn(TextRange(start, start + picked.length))
            assertEquals(picked, copied.plain)
            for (body in listOf("<p>가나</p>", "<ul><li>가나</li></ul>")) {
                val target = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = true) }
                target.paste(copied, target.annotatedString.text.indexOf("나"))
                assertEquals("가${picked}나", target.toText().removePrefix("• "), "[$picked] $body")
            }
        }
    }

    /** 칸 끝에 붙인 목록 줄은 저장하고 다시 열 때 칸이 됨. 붙어 온 글머리가 칸의 글머리와 겹치지 않아야 함 */
    @Test
    fun listLinesPastedIntoAListItemKeepOneBullet() {
        val source = state("<ul><li>둘</li><li><b>셋</b></li></ul>")
        val copied = source.textIn(TextRange(0, source.annotatedString.text.length))
        val state = RichTextState().apply { loadBody(bodyToEditor("<ul><li>하나</li><li>끝</li></ul>"), 0, writing = true) }
        state.paste(copied, state.annotatedString.text.indexOf("하나") + 2)

        val body = editorToBody(state.toHtml())
        state.loadBody(bodyToEditor(body), 0, writing = true)

        assertEquals("• 하나둘\n• 셋\n• 끝", state.toText())
        assertEquals(toPlainText(body), state.toText())
    }

    /** 목록 칸에 붙여넣은 줄은 바로 목록 칸이 되고, 저장하고 다시 열거나 되돌려도 어긋나지 않음 */
    @Test
    fun linesPastedIntoAListItemBecomeItems() {
        val word = ClipboardText("가", "<b>가</b>")
        val lines = ClipboardText("가\n나", "가<br>나")
        val bullets = ClipboardText("• 가\n• 나", "• 가<br>• 나")
        val page = ClipboardText("가\n나", "<p>가</p>\n<p>나</p>")
        val empty = "<ul><li>하</li><li></li></ul>"
        val filled = "<ul><li>하호</li><li>둘</li></ul>"
        for ((body, at, expected) in listOf(
            Triple(empty, 6..6, listOf(word to "<li>하</li><li><b>가</b></li>", lines to "<li>하</li><li>가</li><li>나</li>")),
            Triple(empty, 6..6, listOf(bullets to "<li>하</li><li>가</li><li>나</li>", page to "<li>하</li><li>가</li><li>나</li>")),
            // 칸의 글을 모두 골라 바꿔도 목록이 풀리지 않음
            Triple(filled, 7..8, listOf(word to "<li>하호</li><li><b>가</b></li>", bullets to "<li>하호</li><li>가</li><li>나</li>")),
            // 칸 중간에서 나뉜 뒷글은 마지막 줄에 이어짐
            Triple(filled, 3..3, listOf(word to "<li>하<b>가</b>호</li><li>둘</li>", lines to "<li>하가</li><li>나호</li><li>둘</li>")),
            Triple(filled, 4..4, listOf(bullets to "<li>하호가</li><li>나</li><li>둘</li>"))
        )) {
            for ((copied, items) in expected) {
                val state = RichTextState().apply { loadBody(bodyToEditor(body), 0, writing = true) }
                state.paste(copied, at.first, at.last)

                assertEquals("<ul>$items</ul>", editorToBody(state.toHtml()), "$body $at ${copied.html}")
                val reopened = RichTextState().apply { loadBody(bodyToEditor("<ul>$items</ul>"), 0, writing = true) }
                assertEquals(state.toText(), reopened.toText())

                state.history.undo()
                assertEquals(body, editorToBody(state.toHtml()))
            }
        }
    }

    /** 목록에서 복사한 줄은 일반 글에 붙여도 목록 칸으로 남음. 글머리가 글자로 들어가면 줄을 바꿔도 목록이 이어지지 않음 */
    @Test
    fun itemsPastedIntoPlainTextStayItems() {
        val list = "<ul><li>가</li><li><b>나</b>라</li></ul>"
        for ((source, target, expected) in listOf(
            Triple(list, "" to 0, list),
            Triple("<ul><li>가</li></ul>", "" to 0, "<ul><li>가</li></ul>"),
            Triple("<p>앞</p>$list<p>뒤</p>", "" to 0, "<p>앞</p>$list<p>뒤</p>"),
            // 글과 끝 사이의 빈 줄
            Triple(list, "<p>글</p><p>끝</p>" to 2, "<p>글</p>$list<p>끝</p>"),
            // 줄 가운데에 붙인 첫 줄은 고른 글 그대로 이어짐
            Triple(list, "<p>글</p>" to 1, "<p>글• 가</p><ul><li><b>나</b>라</li></ul>")
        )) {
            for (fixKeyboard in listOf(false, true)) {
                val from = state(source)
                val copied = from.textIn(TextRange(0, from.annotatedString.length))
                val state = RichTextState().apply { loadBody(bodyToEditor(target.first), 0, writing = true) }
                val before = editorToBody(state.toHtml())
                state.selection = TextRange(target.second)
                val input = EditorInput(state, fixKeyboard)
                input.clipboard.preparePaste(copied)
                input.replace(state.selection, copied.plain)

                val name = "$source → $target iOS $fixKeyboard"
                assertEquals(expected, editorToBody(state.toHtml()), name)
                assertEquals(state.annotatedString.length, if (target.second == 2) state.selection.max + 2 else state.selection.max, name)
                state.history.undo()
                assertEquals(before, editorToBody(state.toHtml()), name)
            }
        }
    }
}
