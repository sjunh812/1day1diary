package org.sjhstudio.diary.core.widget

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cValue
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import platform.Foundation.NSProcessInfo

/** iOS는 앱이 위젯을 추가할 수 없음 */
object IosWidgetAdder : WidgetAdder {
    override val style = if (hasEditMenu()) HomeScreenStyle.IOS else HomeScreenStyle.IOS_17
    override val canAdd = false

    override suspend fun add(kind: WidgetKind, size: WidgetSize): Boolean = false
}

private const val FIRST_EDIT_MENU_IOS = 18L

/** 홈 화면의 편집 메뉴는 iOS 18부터 있음 */
@OptIn(ExperimentalForeignApi::class)
private fun hasEditMenu(): Boolean = NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(
    cValue {
        majorVersion = FIRST_EDIT_MENU_IOS
        minorVersion = 0
        patchVersion = 0
    }
)
