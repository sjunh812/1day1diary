package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.designsystem.component.liftAboveKeyboard
import org.sjhstudio.diary.core.ui.HiddenMarks

/**
 * 본문 스크롤 칸에서 글이 보이는 자리. 편집기는 스스로 스크롤하지 않고 바깥 칸이 스크롤함
 * [top]·[bottom]은 떠 있는 바와 도구 줄에 가려지는 높이, [margin]은 글을 쓰는 줄을 가장자리에서 띄우는 거리
 * [top]은 바가 다 접히거나 펴진 뒤의 높이. 화면 구성은 키보드보다 한 프레임 늦어, 스크롤할 때 바로 읽음
 * [bar]는 접히거나 펴지는 바의 지금 높이. 글이 바와 함께 움직여, 지금 바 아래에 맞춘 줄은 다 접힌 뒤에도 바 아래에 있음
 */
@OptIn(ExperimentalFoundationApi::class)
internal class EditorViewport(
    val scroll: ScrollState,
    private val margin: Float,
    private val top: () -> Float,
    private val bottom: Float,
    val bar: () -> Float
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        bar().let { scrollDistance(offset - it, size, containerSize - it - bottom) }

    fun withRoom(line: Rect): Rect = line.withRoom(margin, visible)

    fun withoutRoom(line: Rect): Rect = line.withRoom(0f, visible)

    /** 여백까지 보이려면 [line]을 옮길 거리 */
    fun distanceTo(line: Rect): Float = withRoom(line).let { calculateScrollDistance(it.top, it.height, scroll.viewportSize.toFloat()) }

    /** [line]이 도구 줄 위로 조금이라도 보이는지. 도구 줄에 붙은 줄은 반올림으로 1px쯤 걸치기도 함 */
    fun shows(line: Rect): Boolean = line.top < scroll.viewportSize - bottom

    private val visible get() = scroll.viewportSize - top() - bottom
}

@Composable
internal fun rememberEditorViewport(scroll: ScrollState, margin: Dp, top: () -> Dp, bottom: Dp, bar: () -> Dp): EditorViewport {
    val density = LocalDensity.current
    return remember(scroll, density, margin, top, bottom, bar) {
        with(density) { EditorViewport(scroll, margin.toPx(), { top().toPx() }, bottom.toPx()) { bar().toPx() } }
    }
}

/** [viewport]는 바깥 스크롤에만 줌. 입력칸과 사진 줄의 스크롤에도 주면 이미 보이는 줄을 가려진 것으로 보고 본문을 밂 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditorScrollArea(
    viewport: EditorViewport,
    geometry: EditorGeometry,
    modifier: Modifier = Modifier,
    keyboard: WindowInsets = WindowInsets.ime,
    content: @Composable ColumnScope.() -> Unit
) {
    val inner = LocalBringIntoViewSpec.current
    CompositionLocalProvider(LocalBringIntoViewSpec provides viewport) {
        Column(
            modifier
                .onGloballyPositioned { geometry.viewport = it }
                // 여백이 모자라 남은 거리는 followCaret이 채움
                .liftAboveKeyboard(viewport.scroll, keyboard, viewport.bar) { _, rising ->
                    // 바가 펴지며 글을 밀어 내릴 때는 보이던 줄만 따라감
                    val line = geometry.caretLine()?.takeIf { rising || viewport.shows(it) }
                    line?.let(viewport::distanceTo) ?: 0f
                }
                .verticalScroll(viewport.scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides inner) { content() }
        }
    }
}

/**
 * 줄 위아래에 [margin]을 붙인 자리. 보이는 높이 [visible]이 모자라면 남는 만큼만 붙임
 * 가로 화면에서 키보드를 열어 줄보다도 낮으면 줄 가운데만 남김. 줄이 한쪽으로 치우쳐 가려지지 않음
 */
internal fun Rect.withRoom(margin: Float, visible: Float): Rect {
    val room = ((visible - height) / 2).coerceIn(-height / 2, margin)
    return Rect(left, top - room, right, bottom + room)
}

/**
 * 시작 [offset]과 크기 [size]인 곳을 화면 높이 [containerSize] 안에 넣는 데 필요한 스크롤 거리
 * 이미 보이면 0, 위로 넘치면 음수, 아래로 넘치면 양수
 * 화면보다 크면 덜 움직이는 쪽에 맞춤(Compose 기본 규칙과 같음)
 * 키보드가 올라와 본문 칸 전체를 보이게 할 때 글 끝으로 내려가지 않음
 */
internal fun scrollDistance(offset: Float, size: Float, containerSize: Float): Float {
    val end = offset + size
    return when {
        offset >= 0f && end <= containerSize -> 0f
        offset < 0f && end > containerSize -> 0f
        abs(offset) < abs(end - containerSize) -> offset
        else -> end - containerSize
    }
}

/** 글을 쓰거나 커서·선택을 옮기면 그 자리가 보이게 본문을 스크롤 */
@Composable
internal fun Modifier.followCaret(
    viewport: EditorViewport,
    geometry: EditorGeometry,
    input: EditorInput,
    reveal: BringIntoViewRequester,
    keyboard: WindowInsets = WindowInsets.ime
): Modifier {
    val visible by rememberUpdatedState(viewport)
    val ime by rememberUpdatedState(keyboard)
    val density = LocalDensity.current
    // 스크롤 칸이 겹친 요청을 한 애니메이션으로 합치게 앞 요청을 취소하지 않음. 취소하면 매번 다시 시작해 끊김
    LaunchedEffect(input, geometry) {
        var before: EditorSpot? = null
        snapshotFlow { input.drawn.spot }.collect { spot ->
            val last = before
            before = spot
            if (!geometry.focused || last == null || spot == null) return@collect
            visible.toShow(last, spot)?.let { launch { reveal.bringIntoView(it) } }
        }
    }
    // 키보드가 올라와 본문 칸이 줄면 커서를 보여줌. 스크롤 칸은 여백 없이 맞추고, 화면 밖에 있던 커서는 따라가지 않음
    // 키보드 높이는 본문 칸보다 먼저 바뀌어 그때 맞추면 마지막에 줄어든 만큼 가려짐
    // 저장 실패 안내가 붙어 줄 때는 키보드가 그대로라, 위쪽을 읽던 자리에 둠
    LaunchedEffect(input, geometry, density) {
        var before: Int? = null
        var keyboardHeight = 0
        snapshotFlow { if (geometry.focused) visible.scroll.viewportSize else null }.collect { height ->
            val shrunk = before.let { it != null && height != null && height < it }
            val risen = ime.getBottom(density).let { now -> (now > keyboardHeight).also { keyboardHeight = now } }
            before = height
            if (shrunk && risen) launch { reveal.showCaret(input, visible) }
        }
    }
    return onGloballyPositioned { geometry.placed(it, input) }
        .bringIntoViewRequester(reveal)
        .ignoreOwnScroll()
        .onFocusChanged { geometry.focused = it.isFocused }
}

/**
 * 쓰는 줄을 보여줌. 글을 아직 그리지 않았으면 기다림
 * 초점을 받는 것만으로 부르면 안 됨. iOS는 누른 자리로 커서를 옮기기 전에 초점부터 받아, 옛 커서로 갔다가 돌아옴
 */
internal suspend fun BringIntoViewRequester.showCaret(input: EditorInput, viewport: EditorViewport) {
    val spot = snapshotFlow { input.drawn.spot }.filterNotNull().first()
    spot.caret?.let { bringIntoView(viewport.withRoom(it)) }
}

/**
 * 입력칸이 스스로 보내는 스크롤 요청을 막음. 보일 곳은 [toShow]만 정함
 * 입력칸은 선택이 바뀔 때마다 글 끝쪽을 보이려 해 [모두 선택]을 누르면 글 끝으로 튐
 */
private fun Modifier.ignoreOwnScroll(): Modifier = this then IgnoreOwnScroll

private data object IgnoreOwnScroll : ModifierNodeElement<IgnoreOwnScrollNode>() {
    override fun create() = IgnoreOwnScrollNode()

    override fun update(node: IgnoreOwnScrollNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "ignoreOwnScroll"
    }
}

private class IgnoreOwnScrollNode :
    Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}

/**
 * 마지막으로 그린 글과 그때 고른 자리
 * 둘을 따로 읽으면 글이 바뀔 때 새 커서를 앞 배치에 대어 엉뚱한 줄을 찾음
 */
internal class DrawnText(private val state: RichTextState, private val hidden: () -> HiddenMarks) {
    var spot by mutableStateOf<EditorSpot?>(null)
        private set

    /** 입력칸이 글을 배치할 때마다 부름. 고른 자리만 바뀌면 [layout]은 전과 같은 배치임 */
    fun update(layout: TextLayoutResult) = Snapshot.withoutReadObservation {
        val marks = hidden()
        val selection = marks.shown(state.selection)
        val last = spot
        if (last == null || last.layout !== layout || last.selection != selection) {
            val text = state.annotatedString.text
            spot = EditorSpot(text, selection, marks.shown(text.length), layout)
        }
    }
}

/**
 * 그린 글 [layout]에서 고른 자리 [selection]. [length]는 그리려고 덧붙인 글자를 뺀 글의 길이
 * 글을 썼는지는 편집기의 글 [text]로 견줌. 한글 조합이 끝나거나 커서가 목록 항목 맨 앞에 오면 글은 그대로여도 배치를 새로 만듦
 */
internal class EditorSpot(val text: String, val selection: TextRange, val length: Int, val layout: TextLayoutResult) {
    /** 커서가 있는 줄. 입력칸이 아직 편집기의 글을 받지 못했으면 null */
    val caret: Rect? get() = lineAt(selection.max)

    fun lineAt(offset: Int): Rect? = if (offset > layout.layoutInput.text.length) null else layout.getCursorRect(offset)
}

/**
 * [before]에서 [after]로 바뀌었을 때 화면에 보일 곳. 옮기지 않으면 null
 * 글을 쓰면 쓰는 줄이 도구 줄에 붙지 않게 띄움
 * 커서나 선택 끝만 옮기면 띄우지 않음. 이미 보이는 줄에서 손잡이를 옆으로 끄는데 본문이 움직이면
 * 손가락 아래 줄이 바뀌어 선택이 다른 줄로 가고, 본문이 또 움직임
 */
internal fun EditorViewport.toShow(before: EditorSpot, after: EditorSpot): Rect? {
    if (!after.selection.collapsed) {
        return movingEdge(
            before.selection,
            after.selection,
            after.length
        )?.let(after::lineAt)?.let(::withoutRoom)
    }
    val caret = after.caret
    return when {
        caret == null || caret == before.caret -> null
        after.text == before.text -> withoutRoom(caret)
        else -> withRoom(caret)
    }
}

/**
 * 선택에서 움직인 끝의 위치
 * 핸들 하나를 끌면 한쪽 끝만 바뀜
 * 커서에서 새로 고른 낱말(길게 누르기)이면 끝 쪽을 봄
 * 글 전체([length])를 고르거나 두 끝이 함께 바뀌면 보던 자리에 둠
 */
internal fun movingEdge(before: TextRange, after: TextRange, length: Int): Int? = when {
    after == before || after.collapsed || after == TextRange(0, length) -> null
    after.start != before.start && after.end == before.end -> after.start
    after.end != before.end && after.start == before.start -> after.end
    before.collapsed -> after.end
    else -> null
}

/**
 * 본문 칸을 누른 자리를 글자 위치로, 쓰는 줄을 본문 칸의 자리로 바꾸는 데 쓰는 배치 정보
 * [viewport]는 누름을 받는 스크롤 칸, [field]는 입력칸, [layout]은 그 글 배치
 */
internal class EditorGeometry {
    var viewport: LayoutCoordinates? = null
    var layout: TextLayoutResult? = null
    var focused by mutableStateOf(false)
    private var field: LayoutCoordinates? = null
    private var input: EditorInput? = null

    fun placed(field: LayoutCoordinates, input: EditorInput) {
        this.field = field
        this.input = input
    }

    /** 스크롤 칸에서 쓰는 줄이 있는 자리. 쓰고 있지 않으면 null */
    fun caretLine(): Rect? {
        val viewport = viewport?.takeIf { it.isAttached }
        val field = field?.takeIf { it.isAttached }
        val line = input?.drawn?.spot?.caret?.takeIf { focused }
        if (viewport == null || field == null || line == null) return null
        return line.translate(viewport.localPositionOf(field, Offset.Zero))
    }

    /**
     * 스크롤 칸에서 누른 [tap]에 가장 가까운 편집기 글의 자리
     * 글 아래 빈 곳이면 null이라 부르는 쪽이 글 끝에 둠
     */
    fun offsetAt(tap: Offset): Int? {
        val viewport = viewport?.takeIf { it.isAttached }
        val field = field?.takeIf { it.isAttached }
        val layout = layout
        if (viewport == null || field == null || layout == null) return null
        val local = field.localPositionOf(viewport, tap)
        val width = layout.size.width.toFloat()
        val height = layout.size.height.toFloat()
        return if (local.y >
            height
        ) {
            null
        } else {
            input?.heldAt(layout.getOffsetForPosition(Offset(local.x.coerceIn(0f, width), local.y.coerceIn(0f, height))))
        }
    }
}
