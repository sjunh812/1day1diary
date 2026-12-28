package org.sjhstudio.diary.core.widget

import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/** iOS는 앱이 위젯을 추가할 수 없음 */
object IosWidgetAdder : WidgetAdder {
    override val style = HomeScreenStyle.IOS
    override val canAdd = false

    override suspend fun add(kind: WidgetKind, size: WidgetSize): Boolean = false
}
