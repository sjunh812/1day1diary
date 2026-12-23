package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing

/**
 * 아래 고정 버튼이 차지한 높이. 화면 끝부터 맨 위 버튼까지
 * [DiaryActionBar]가 적고, 토스트는 [diaryToastBottom]으로 그 위에 뜸
 */
@Stable
class DiaryActionArea {
    private val heights = mutableStateMapOf<Any, Dp>()

    /** 화면이 바뀌는 동안 둘이 겹치면 높은 쪽 */
    val height: Dp get() = heights.values.maxOrNull() ?: Dp.Hairline

    internal fun put(owner: Any, height: Dp) {
        heights[owner] = height
    }

    internal fun remove(owner: Any) {
        heights.remove(owner)
    }
}

/** 앱 뿌리에서 하나를 내려줌 */
val LocalDiaryActionArea = staticCompositionLocalOf { DiaryActionArea() }

/** 화면 끝에서 토스트까지. 아래 고정 버튼 위 16, 없으면 [tabBar]나 내비게이션 막대 위 16 */
@Composable
fun diaryToastBottom(tabBar: Dp = Dp.Hairline): Dp {
    val actions = LocalDiaryActionArea.current.height
    val system = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return DiarySpacing.x4 + if (actions > Dp.Hairline) actions else maxOf(tabBar, system)
}

/** 이 자리의 높이를 [DiaryActionArea]에 적음. 화면을 떠나면 지움 */
internal fun Modifier.reportActionArea(): Modifier = this then ActionAreaElement

private object ActionAreaElement : ModifierNodeElement<ActionAreaNode>() {
    override fun create(): ActionAreaNode = ActionAreaNode()

    override fun update(node: ActionAreaNode) = Unit

    override fun hashCode(): Int = "reportActionArea".hashCode()

    override fun equals(other: Any?): Boolean = other === this

    override fun InspectorInfo.inspectableProperties() {
        name = "reportActionArea"
    }
}

private class ActionAreaNode :
    Modifier.Node(),
    LayoutAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var area: DiaryActionArea? = null

    override fun onRemeasured(size: IntSize) {
        val current = currentValueOf(LocalDiaryActionArea)
        if (area !== current) area?.remove(this)
        area = current
        current.put(this, with(requireDensity()) { size.height.toDp() })
    }

    override fun onDetach() {
        area?.remove(this)
        area = null
    }
}
