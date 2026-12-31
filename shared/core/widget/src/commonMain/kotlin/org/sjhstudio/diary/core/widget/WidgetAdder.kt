package org.sjhstudio.diary.core.widget

import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/** 위젯을 놓는 홈 화면. 앱 자리 모양과 직접 추가하는 순서가 다름 */
enum class HomeScreenStyle {
    ANDROID,
    IOS,

    /** 편집 메뉴가 없어 위젯 추가 버튼을 바로 누름 */
    IOS_17
}

/** 앱에서 홈 화면에 위젯을 추가함 */
interface WidgetAdder {
    val style: HomeScreenStyle

    /** 추가 창을 띄울 수 있는지. 아이폰과 일부 안드로이드 홈 화면은 직접 추가해야 함 */
    val canAdd: Boolean

    /** 운영체제의 추가 창을 띄움. 띄우지 못했으면 false */
    suspend fun add(kind: WidgetKind, size: WidgetSize): Boolean
}
