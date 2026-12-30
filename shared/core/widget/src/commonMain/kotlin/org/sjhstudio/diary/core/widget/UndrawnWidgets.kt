package org.sjhstudio.diary.core.widget

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** 내용을 그리지 못한 위젯. 그리다 멈춘 것은 결과가 없어 앞 기록을 그대로 둠 */
class UndrawnWidgets {
    private val ids = MutableStateFlow(emptySet<Int>())

    val any: Boolean get() = ids.value.isNotEmpty()

    fun drawn(id: Int, complete: Boolean) = ids.update { if (complete) it - id else it + id }

    /** 홈 화면에서 지운 위젯은 잊음 */
    fun keepOnly(placed: Set<Int>) = ids.update { it intersect placed }
}
