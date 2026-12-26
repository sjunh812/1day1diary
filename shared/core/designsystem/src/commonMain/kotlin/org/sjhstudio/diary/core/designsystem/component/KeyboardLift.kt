package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.focus.FocusTargetModifierNode
import androidx.compose.ui.focus.Focusability
import androidx.compose.ui.focus.getFocusedRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints

/**
 * [keyboard]가 올라와 [scroll] 칸이 줄면 가려진 만큼 같은 프레임에 밀어 올림. `verticalScroll` 바로 바깥에 둠
 * 키보드가 그대로인데 다른 것이 붙어 줄 때는 움직이지 않음
 * 스크롤 칸도 초점 받은 칸을 따라가지만 애니메이션이라 키보드보다 늦음
 * [pushed]는 스크롤 칸 안에서 글을 밀어 내리는 위쪽 자리의 높이. 늘어나면 글이 아래로 가려지므로 그만큼도 밀어 올림
 * [hidden]은 스크롤 칸에서 초점 받은 자리와 키보드가 올라오는 중인지를 받아 아래로 가려진 거리를 돌려줌
 */
fun Modifier.liftAboveKeyboard(
    scroll: ScrollState,
    keyboard: WindowInsets,
    pushed: () -> Float = { 0f },
    hidden: (focused: Rect, rising: Boolean) -> Float = { focused, _ -> focused.bottom - scroll.viewportSize }
): Modifier = this then KeyboardLift(scroll, keyboard, pushed, hidden)

private data class KeyboardLift(
    private val scroll: ScrollState,
    private val keyboard: WindowInsets,
    private val pushed: () -> Float,
    private val hidden: (Rect, Boolean) -> Float
) : ModifierNodeElement<KeyboardLiftNode>() {
    override fun create() = KeyboardLiftNode(scroll, keyboard, pushed, hidden)

    override fun update(node: KeyboardLiftNode) {
        node.scroll = scroll
        node.keyboard = keyboard
        node.pushed = pushed
        node.hidden = hidden
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liftAboveKeyboard"
    }
}

private class KeyboardLiftNode(
    var scroll: ScrollState,
    var keyboard: WindowInsets,
    var pushed: () -> Float,
    var hidden: (Rect, Boolean) -> Float
) : DelegatingNode(),
    LayoutModifierNode {
    // 스크롤 칸이 쓰는 것과 같은 방법으로 초점 받은 자리를 찾음
    private val focus = delegate(FocusTargetModifierNode(Focusability.Never))
    private var height = 0
    private var keyboardHeight = 0
    private var push = 0f

    // 기기에서 애니메이션을 끄면 스크롤 칸이 가려진 만큼 한 번에 옮겨, 여기서도 밀면 두 번 움직임
    private val animated get() = coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor != 0f

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val area = measurable.measure(constraints)
        val shrunk = height - area.height
        val top = pushed()
        val down = top - push
        height = area.height
        push = top
        Snapshot.withoutReadObservation {
            val risen = keyboard.getBottom(this).let { now -> (now > keyboardHeight).also { keyboardHeight = now } }
            val rising = shrunk > 0 && risen
            val lost = if (rising && animated) shrunk + down else down
            if (lost > 0f) lift(lost, rising)
        }
        return layout(area.width, area.height) { area.place(0, 0) }
    }

    // 원래 가려져 있던 거리까지 한 번에 옮기면 글이 튀어, 이번에 가려진 만큼만 옮김
    private fun lift(lost: Float, rising: Boolean) {
        val distance = focus.getFocusedRect()?.let { hidden(it, rising) } ?: return
        if (distance > 0f) scroll.dispatchRawDelta(minOf(distance, lost))
    }
}
