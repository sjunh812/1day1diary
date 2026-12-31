package org.sjhstudio.diary.app.widget

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.RecordingTelemetrySink
import org.sjhstudio.diary.core.widget.PlacedWidget

class WidgetPlacementLogTest {
    private val sink = RecordingTelemetrySink()
    private var placed = emptySet<PlacedWidget>()
    private val log = WidgetPlacementLog(WelcomeStore(InMemoryDataStore(emptyPreferences())), { placed }, Telemetry(sink, strict = true))

    @Test
    fun each_kind_and_size_is_counted_once() = runTest {
        placed = setOf(PlacedWidget(WidgetKind.TODAY, WidgetSize.MEDIUM))
        log.update()
        log.update()
        placed = placed + PlacedWidget(WidgetKind.TODAY, WidgetSize.SMALL)
        log.update()

        assertEquals(
            listOf(
                "widget_placed" to mapOf("widget" to "today", "size" to "medium"),
                "widget_placed" to mapOf("widget" to "today", "size" to "small")
            ),
            sink.events
        )
    }

    @Test
    fun removing_and_adding_again_is_not_counted() = runTest {
        placed = setOf(PlacedWidget(WidgetKind.MONTH, WidgetSize.LARGE))
        log.update()
        placed = emptySet()
        log.update()
        placed = setOf(PlacedWidget(WidgetKind.MONTH, WidgetSize.LARGE))
        log.update()

        assertEquals(1, sink.events.size)
    }
}
