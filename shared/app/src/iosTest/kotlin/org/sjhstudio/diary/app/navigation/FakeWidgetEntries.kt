package org.sjhstudio.diary.app.navigation

import org.sjhstudio.diary.core.widget.WidgetEntries

/** 위젯을 누른 때 남아 있는 일기 */
class FakeWidgetEntries(private val today: String? = null, private val memory: String? = null, private val left: Set<String> = emptySet()) :
    WidgetEntries {
    override suspend fun today(): String? = today

    override suspend fun memory(): String? = memory

    override suspend fun exists(id: String): Boolean = id in left
}
