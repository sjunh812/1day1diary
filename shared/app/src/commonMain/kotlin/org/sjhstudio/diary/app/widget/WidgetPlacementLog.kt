package org.sjhstudio.diary.app.widget

import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.widget.PlacedWidgets

/** 앱을 열 때 처음 보는 종류와 크기의 위젯만 한 번 셈. 지운 것은 세지 않음 */
class WidgetPlacementLog(private val store: WelcomeStore, private val placed: PlacedWidgets, private val telemetry: Telemetry) {
    suspend fun update() {
        val now = placed.read()
        val seen = store.current().widgetsSeen
        val new = now.filter { "${it.kind.id}/${it.size.id}" !in seen }
        if (new.isEmpty()) return
        store.widgetsSeen(new.map { "${it.kind.id}/${it.size.id}" }.toSet())
        new.forEach { telemetry.log(AnalyticsEvents.WIDGET_PLACED, mapOf("widget" to it.kind.id, "size" to it.size.id)) }
    }
}
