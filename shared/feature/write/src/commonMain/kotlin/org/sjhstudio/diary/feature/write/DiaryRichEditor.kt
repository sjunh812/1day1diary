package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import org.sjhstudio.diary.core.designsystem.component.PasteMenu
import org.sjhstudio.diary.core.designsystem.component.SteadyMenu
import org.sjhstudio.diary.core.ui.MarkIndent
import org.sjhstudio.diary.core.ui.bulletMarks
import org.sjhstudio.diary.core.ui.rememberMarkIndent

@Composable
private fun rememberDiaryClipboard(input: EditorInput): Clipboard {
    val platform = LocalClipboard.current
    return remember(input, platform) { diaryClipboard(input.clipboard, platform) }
}

/** 서식과 본문은 편집기가, 조합 중인 글자와 키보드 연결은 입력칸이 관리 */
@Composable
internal fun DiaryRichEditor(
    input: EditorInput,
    readOnly: Boolean,
    textStyle: TextStyle,
    cursorBrush: Brush,
    onTextLayout: (TextLayoutResult) -> Unit,
    modifier: Modifier = Modifier,
    clipboard: Clipboard = rememberDiaryClipboard(input)
) {
    val state = input.state
    val indent = rememberUpdatedState(rememberMarkIndent(textStyle))
    val marks = remember(state.annotatedString, input.hidden) { input.hidden.shown(state.annotatedString).marks() }
    val output = remember(input) { EditorOutput(input, indent) }
    var layout by remember(input) { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(input) {
        snapshotFlow { Triple(state.keyboardValue, input.field.selection, input.field.composition) }.collect { input.show(it.first) }
    }
    CompositionLocalProvider(LocalClipboard provides clipboard) {
        PasteMenu { menu ->
            KeyboardReading(input) {
                BasicTextField(
                    readOnly = readOnly,
                    state = input.field,
                    inputTransformation = remember(input) { InputTransformation { input.accept(this) } },
                    outputTransformation = output,
                    modifier = modifier
                        .then(menu)
                        .onPreviewKeyEvent { !readOnly && input.key(it) }
                        .pointerInput(input) {
                            awaitPointerEventScope {
                                while (true) {
                                    val touch = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                                    input.fingerY = touch.position.y
                                    awaitPointerEvent(PointerEventPass.Final)
                                    if (!touch.pressed) input.fingerY = null
                                }
                            }
                        }
                        .drawMarks(marks, { input.hidden.shown(state.selection) }, { layout })
                        .drawHiddenBullets(input, { indent.value }, { layout })
                        .bulletMarks(textStyle.color) { layout },
                    textStyle = textStyle,
                    onTextLayout = { getLayout ->
                        // 입력칸은 선택만 바뀌어도 이전 배치 결과로 다시 호출함
                        val result = getLayout()
                        if (result != null && result !== layout) {
                            layout = result
                            input.layout = getLayout
                            onTextLayout(result)
                        }
                        result?.let(input.drawn::update)
                    },
                    cursorBrush = cursorBrush,
                    decorator = { SteadyMenu(it) }
                )
            }
        }
    }
}

/** 입력칸의 글에서 뺀 글머리를 제자리에 그림. 고르면 글에 있는 글머리처럼 선택 색도 칠함. 체크리스트 표시는 `checklistMarks`가 그림 */
@Composable
private fun Modifier.drawHiddenBullets(input: EditorInput, indent: () -> MarkIndent, layout: () -> TextLayoutResult?): Modifier {
    if (input.lines == null) return this
    val measurer = rememberTextMeasurer()
    val pick = LocalTextSelectionColors.current.backgroundColor
    return drawWithCache {
        val result = layout()
        val text = input.state.annotatedString.text
        val bullets = if (result == null) {
            emptyList()
        } else {
            input.hidden.marks.mapNotNull { mark ->
                val at = input.hidden.shown(mark.min)
                val width = indent().bulletAt(text, mark.min)
                if (width == null || at > result.layoutInput.text.length) return@mapNotNull null
                val line = result.getLineForOffset(at)
                val right = result.getHorizontalPosition(at, usePrimaryDirection = true)
                val bullet = measurer.measure(text.substring(mark.min, mark.max), result.layoutInput.style)
                HiddenBullet(
                    mark,
                    Rect(right - width.toPx(), result.getLineTop(line), right, result.getLineBottom(line)),
                    bullet,
                    result.getLineBaseline(line) - bullet.firstBaseline
                )
            }
        }
        onDrawBehind {
            val picked = input.state.selection
            for (bullet in bullets) {
                if (bullet.mark in picked) drawRect(pick, bullet.place.topLeft, bullet.place.size)
                drawText(bullet.letters, topLeft = Offset(bullet.place.left, bullet.top))
            }
        }
    }
}

/** 뺀 글머리 [letters]를 그릴 자리. [place]는 글 앞에 비워 둔 칸, [top]은 글과 기준선이 맞는 위쪽 */
private class HiddenBullet(val mark: TextRange, val place: Rect, val letters: TextLayoutResult, val top: Float)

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
