package org.sjhstudio.diary.app

import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.suspendCancellableCoroutine
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import org.sjhstudio.diary.app.dev.BaseDeveloperTools
import org.sjhstudio.diary.app.dev.DevTool
import org.sjhstudio.diary.app.dev.DeveloperTools
import org.sjhstudio.diary.app.dev.ToolResult
import org.sjhstudio.diary.app.di.APP_SCOPE
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.RemoteValues
import org.sjhstudio.diary.core.data.StoreUpdates
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.ui.stateInSafely
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

private const val PLAN_ARGUMENT = "diaryPlan"

/** 실행 인자와 메뉴 선택은 이번 실행에만 적용. 선택 전에는 실제 결제 상태를 따름. */
internal fun applyDebugTools() {
    val koin = KoinPlatform.getKoin()
    val real = koin.get<PlanRepository>()
    val name = NSUserDefaults.standardUserDefaults.stringForKey(PLAN_ARGUMENT)
    val selected = MutableStateFlow(Plan.entries.firstOrNull { it.name == name })
    val plans = object : PlanRepository {
        override val plan = combine(real.plan, selected) { original, forced -> forced ?: original }
            .stateInSafely(koin.get(APP_SCOPE), SharingStarted.Eagerly, selected.value ?: real.plan.value)
    }
    val updates = IosDebugUpdate(koin.get())
    loadKoinModules(
        module {
            single<PlanRepository> { plans }
            single<StoreUpdates> { updates }
            single<RemoteValues> { updates.values }
            single<DeveloperTools> {
                object : BaseDeveloperTools(
                    plans.plan,
                    updates.mode,
                    { selected.value = it },
                    { updates.mode.value = it },
                    android = false
                ) {
                    override suspend fun send(tool: DevTool, title: String, body: String): ToolResult =
                        suspendCancellableCoroutine { continuation ->
                            val content = UNMutableNotificationContent().apply {
                                setTitle(title)
                                setBody(body)
                            }
                            val request = UNNotificationRequest.requestWithIdentifier("dev." + tool.name, content, null)
                            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { error ->
                                continuation.resume(if (error == null) ToolResult.SENT else ToolResult.FAILED)
                            }
                        }
                }
            }
        }
    )
}
