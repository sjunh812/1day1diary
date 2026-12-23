@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.mohamedrejeb.richeditor.clipboard.ClipboardEventEffect
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.adjustTextIndicatorOffset
import com.mohamedrejeb.richeditor.ui.drawRichSpanStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.ui.rememberChecklistIndent
import org.sjhstudio.diary.core.ui.withChecklistIndent

/**
 * 일기 본문 편집기
 * 라이브러리의 `BasicRichTextEditor`와 같고, 키보드 입력은 [EditorInput], 복사는 [diaryClipboard]를 거침
 * [readOnly]면 글이 바뀌지 않고 초점과 고른 범위는 남음
 * 라이브러리를 올릴 때 이 파일을 원본과 견줌(compose-rich-editor 1.2.1)
 */
@Composable
internal fun DiaryRichEditor(
    state: RichTextState,
    readOnly: Boolean,
    textStyle: TextStyle,
    cursorBrush: Brush,
    onTextLayout: (TextLayoutResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val clipboard = LocalClipboard.current
    val interactionSource = remember { MutableInteractionSource() }
    val noPadding = remember { PaddingValues() }
    val scope = rememberCoroutineScope()
    // 키보드는 키 한 번의 입력을 한 차례에 모두 넘김. 메인 큐의 다음 차례면 그 키가 끝난 뒤임
    val input = remember(state) { EditorInput(state) { endKey -> scope.launch(Dispatchers.Main) { endKey() } } }
    val richClipboard = remember(state, clipboard, input) { diaryClipboard(state, clipboard, input::copied) }
    if (!readOnly) ClipboardEventEffect(richTextState = state)
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    state.onSelectionGestureStart()
                    adjustTextIndicatorOffset(interaction.pressPosition, state, 0f, 0f)
                }

                is PressInteraction.Release, is PressInteraction.Cancel -> state.onSelectionGestureEnd()
            }
        }
    }
    val indent = rememberChecklistIndent(textStyle)
    val marks = remember(state.annotatedString) { state.annotatedString.marks() }
    val plain = remember(state.annotatedString) { state.annotatedString.withoutBackgrounds() }
    val shown = remember(plain, indent) { plain.withChecklistIndent(indent) }
    val transformation = remember(shown) { VisualTransformation { TransformedText(shown, OffsetMapping.Identity) } }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val value = remember(state.textFieldValue, state.annotatedString) { input.shown(state.textFieldValue) }
    // 입력칸은 다시 그릴 때 든 글을 넘긴 글로 바꿈
    input.lines?.let { if (it.held != value) SideEffect { it.drawn(value) } }
    CompositionLocalProvider(LocalClipboard provides richClipboard) {
        BasicTextField(
            readOnly = readOnly,
            value = value,
            onValueChange = input::apply,
            modifier = modifier
                .typingArrows()
                .onFocusChanged { state.isFocused = it.isFocused }
                .onPreviewKeyEvent { !readOnly && input.key(it) }
                .drawRichSpanStyle(richTextState = state, topPadding = 0f, startPadding = 0f)
                .drawMarks(marks, { state.selection }, { layout })
                .pointerInput(input) {
                    awaitPointerEventScope {
                        while (true) {
                            // 입력칸이 커서를 놓기 전에 손가락 자리를 알리고, 뗀 이벤트까지 처리한 뒤 비움
                            val touch = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                            input.finger = touch.position
                            if (touch.pressed) state.onSelectionGesturePointerMove(touch.position)
                            awaitPointerEvent(PointerEventPass.Final)
                            if (!touch.pressed) input.finger = null
                        }
                    }
                }
                .adjustTextIndicatorOffset(
                    state = state,
                    contentPadding = noPadding,
                    density = density,
                    layoutDirection = layoutDirection,
                    scope = scope
                ),
            textStyle = textStyle,
            visualTransformation = transformation,
            onTextLayout = {
                layout = it
                state.onTextLayout(textLayoutResult = it, density = density)
                onTextLayout(it)
            },
            interactionSource = interactionSource,
            cursorBrush = cursorBrush
        )
    }
}

/** 형광펜 한 구간. [end]는 들어가지 않음 */
internal data class Mark(val start: Int, val end: Int, val color: Color)

/**
 * 형광펜 구간. 라이브러리가 고른 글 아래에 넣는 투명 바탕(선택 가림)은 형광펜이 아니라 뺌
 * 굵은 글이 섞이면 서식이 나뉘므로, 맞닿은 같은 색은 이어 실금이 보이지 않게 함
 */
internal fun AnnotatedString.marks(): List<Mark> {
    val marks = mutableListOf<Mark>()
    for (span in spanStyles) {
        val color = span.item.background
        if (!color.isSpecified || color.alpha == 0f || span.start >= span.end) continue
        val last = marks.lastOrNull()
        if (last != null && last.color == color && last.end == span.start) {
            marks[marks.lastIndex] = last.copy(end = span.end)
        } else {
            marks += Mark(span.start, span.end, color)
        }
    }
    return marks
}

/**
 * 바탕색을 뺀 글. 형광펜은 [drawMarks]가 글 뒤에 따로 그림
 * 고르는 범위나 형광펜이 바뀌어도 그릴 글이 같아 다시 배치하지 않음. 끌던 핸들이 멈추지 않음(라이브러리 #730·#731)
 */
internal fun AnnotatedString.withoutBackgrounds(): AnnotatedString = if (spanStyles.none { it.item.background.isSpecified }) {
    this
} else {
    flatMapAnnotations { range ->
        val style = range.item as? SpanStyle
        when {
            style == null || !style.background.isSpecified -> listOf(range)
            style == SpanStyle(background = style.background) -> emptyList()
            else -> listOf(AnnotatedString.Range(style.copy(background = Color.Unspecified), range.start, range.end, range.tag))
        }
    }
}

/**
 * 형광펜을 글 뒤에 그림. 고른 구간은 비워 입력란의 선택 색이 다른 글과 똑같이 보이게 함
 * 안드로이드 `Layout.draw`처럼 바탕, 선택, 글자 순서. 줄 끝 공백은 칠하지 않음(글자 바탕색과 같게)
 */
private fun Modifier.drawMarks(marks: List<Mark>, selection: () -> TextRange, layout: () -> TextLayoutResult?): Modifier =
    if (marks.isEmpty()) {
        this
    } else {
        // 고른 범위나 배치가 바뀔 때만 경로를 다시 만듦. 커서가 깜빡여 다시 그릴 때는 만든 경로를 씀
        drawWithCache {
            val result = layout()
            val picked = selection()
            val paths = if (result == null) emptyList() else marks.paths(result, picked)
            onDrawBehind { paths.forEach { (path, color) -> drawPath(path, color) } }
        }
    }

private fun List<Mark>.paths(result: TextLayoutResult, picked: TextRange): List<Pair<Path, Color>> {
    val length = result.layoutInput.text.length
    val paths = ArrayList<Pair<Path, Color>>()
    for (mark in this) {
        for ((from, to) in mark.outside(picked)) {
            result.paintLines(from.coerceAtMost(length), to.coerceAtMost(length)) { paths += it to mark.color }
        }
    }
    return paths
}

/** 고른 범위 밖 조각. 고르지 않았으면 구간 그대로 */
internal fun Mark.outside(picked: TextRange): List<Pair<Int, Int>> {
    if (picked.collapsed || picked.max <= start || picked.min >= end) return listOf(start to end)
    return listOfNotNull((start to picked.min).takeIf { picked.min > start }, (picked.max to end).takeIf { picked.max < end })
}

/** 줄마다 보이는 글자까지만 칠함 */
private inline fun TextLayoutResult.paintLines(from: Int, to: Int, paint: (Path) -> Unit) {
    if (from >= to) return
    for (line in getLineForOffset(from)..getLineForOffset(to - 1)) {
        val start = maxOf(from, getLineStart(line))
        val end = minOf(to, getLineEnd(line, visibleEnd = true))
        if (start < end) paint(getPathForRange(start, end))
    }
}
