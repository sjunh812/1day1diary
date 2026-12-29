package org.sjhstudio.diary.app.navigation

import org.sjhstudio.diary.core.widget.WidgetEntries

/** 위젯을 누른 때 남아 있는 일기. 오늘 일기를 찾는 동안 [whileLooking] */
class FakeWidgetEntries(
    private val today: String? = null,
    private val memory: String? = null,
    private val left: Set<String> = emptySet(),
    private val whileLooking: suspend () -> Unit = {}
) : WidgetEntries {
    override suspend fun today(): String? {
        whileLooking()
        return today
    }

    override suspend fun memory(): String? = memory

    override suspend fun exists(id: String): Boolean = id in left
}
