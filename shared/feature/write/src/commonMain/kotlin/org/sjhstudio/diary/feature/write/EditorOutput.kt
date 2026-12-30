package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.AnnotatedString
import org.sjhstudio.diary.core.ui.MarkIndent
import org.sjhstudio.diary.core.ui.NO_WIDTH
import org.sjhstudio.diary.core.ui.withMarkIndent

/** 입력칸에 그릴 글. 키보드는 글을 바꾸자마자 이 글을 되읽으므로 화면을 다시 그리기 전에도 편집기와 같아야 함 */
internal class EditorOutput(private val input: EditorInput, private val indent: State<MarkIndent>) : OutputTransformation {
    private val text by derivedStateOf {
        input.hidden.shown(input.state.annotatedString.withoutBackgrounds().withMarkIndent(indent.value)).withSpaceFit()
    }

    /** 글 끝이 뺀 표시만 있는 줄인지 */
    private val endsWithMark by derivedStateOf { input.hidden.marks.lastOrNull()?.let { input.hidden.shown(it.min) } == text.length }

    /** 커서를 항목 맨 앞에 두면 넣는 공백도 글꼴에 없으면 줄 자리를 밂 */
    private fun AnnotatedString.withSpaceFit(): AnnotatedString {
        val at = input.hidden.space
        val fit = at?.let { indent.value.fit(NO_WIDTH.single()) }
        return if (fit == null) this else AnnotatedString.Builder(this).apply { addStyle(fit, at, at + 1) }.toAnnotatedString()
    }

    override fun TextFieldBuffer.transformOutput() {
        val entered = toString()
        input.lines?.drawnFrom(entered, selection)?.let { show(entered, it) }
        if (length == text.length) paint(text, endsWithMark)
    }
}

/**
 * 편집기의 줄과 서식을 입력칸에 그림. 문단은 스스로 줄이 나뉘어 줄 사이는 공백으로 둠. 줄바꿈이면 빈 줄이 하나 더 생김
 * 글 끝의 빈 줄은 글자가 없어 문단으로 그려지지 않으므로 윗줄 끝에 줄바꿈을 둠
 * 안드로이드 키보드는 그린 글을 읽어 글자 수를 바꾸지 않음. 글자를 모두 바꾼 뒤에 더한 서식만 남음
 * 뺀 표시만 있는 마지막 줄([endsWithMark])은 글자가 없으면 들여 쓸 수 없어 커서가 표시와 겹침. 커서 뒤에 공백을 둠
 */
private fun TextFieldBuffer.paint(text: AnnotatedString, endsWithMark: Boolean) {
    for (line in text.paragraphStyles) {
        val end = line.start - 1
        val separator = if (line.start == length && !endsWithMark) '\n' else ' '
        if (end >= 0 && charAt(end) != separator) replace(end, line.start, separator.toString())
    }
    if (endsWithMark) append(' ')
    text.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
    text.paragraphStyles.forEach { if (it.start < it.end) addStyle(it.item, it.start, it.end) }
    if (endsWithMark) addStyle(text.paragraphStyles.last().item, text.length, length)
}
