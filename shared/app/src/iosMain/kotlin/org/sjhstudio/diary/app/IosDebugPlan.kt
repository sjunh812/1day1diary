package org.sjhstudio.diary.app

import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import org.sjhstudio.diary.app.dev.BaseDeveloperTools
import org.sjhstudio.diary.app.dev.DevTool
import org.sjhstudio.diary.app.dev.DeveloperTools
import org.sjhstudio.diary.app.dev.PreviewPlans
import org.sjhstudio.diary.app.dev.ToolResult
import org.sjhstudio.diary.app.di.APP_SCOPE
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.RemoteValues
import org.sjhstudio.diary.core.data.StoreUpdates
import org.sjhstudio.diary.core.model.Plan
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

private const val PLAN_ARGUMENT = "diaryPlan"

/** 실행 인자와 메뉴 선택은 이번 실행에만 적용. 선택 전에는 실제 결제 상태를 따름. */
internal fun applyDebugTools() {
    val koin = KoinPlatform.getKoin()
    val name = NSUserDefaults.standardUserDefaults.stringForKey(PLAN_ARGUMENT)
    val plans = PreviewPlans(koin.get(), koin.get(APP_SCOPE), Plan.entries.firstOrNull { it.name == name })
    val updates = IosDebugUpdate(koin.get())
    loadKoinModules(
        module {
            single<PlanRepository> { plans }
            single<StoreUpdates> { updates }
            single<RemoteValues> { updates.values }
            single<DeveloperTools> {
                object : BaseDeveloperTools(
                    plans.forPreview.plan,
                    updates.mode,
                    plans::choose,
                    {
                        updates.mode.value = it
                        true
                    },
                    android = false
                ) {
                    override suspend fun send(tool: DevTool, title: String, body: String): ToolResult =
                        suspendCancellableCoroutine { continuation ->
                            val content = UNMutableNotificationContent().apply {
                                setTitle(title)
                                setBody(body)
                            }
                            val request = UNNotificationRequest.requestWithIdentifier(tool.notificationId(), content, null)
                            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { error ->
                                continuation.resume(if (error == null) ToolResult.SENT else ToolResult.FAILED)
                            }
                        }
                }
            }
        }
    )
}

internal fun DevTool.notificationId(): String = "dev.$name"

internal fun isPreviewWriteReminder(identifier: String): Boolean = when (identifier) {
    DevTool.REMINDER.notificationId(), DevTool.REMINDER_WRITTEN.notificationId(), DevTool.STREAK.notificationId() -> true
    else -> false
}
