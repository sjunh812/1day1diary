package org.sjhstudio.diary.app.widget

import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.widget.PlacedWidget
import org.sjhstudio.diary.core.widget.PlacedWidgets

/** Swift의 WidgetCenter. WidgetKit은 Kotlin에서 바로 부를 수 없음 */
interface IosWidgetBridge {
    fun reload()

    /** 놓인 위젯마다 `종류/크기` */
    fun placed(done: (List<String>) -> Unit)
}

internal class IosPlacedWidgets(private val bridge: () -> IosWidgetBridge?) : PlacedWidgets {
    override suspend fun read(): Set<PlacedWidget> {
        val bridge = bridge() ?: return emptySet()
        val names = suspendCancellableCoroutine { waiting -> bridge.placed { waiting.resume(it) } }
        return names.mapNotNullTo(HashSet(), ::placedWidget)
    }
}

internal fun placedWidget(name: String): PlacedWidget? {
    val kind = WidgetKind.entries.firstOrNull { it.id == name.substringBefore('/') }
    val size = WidgetSize.entries.firstOrNull { it.id == name.substringAfter('/') }
    return if (kind == null || size == null) null else PlacedWidget(kind, size)
}
