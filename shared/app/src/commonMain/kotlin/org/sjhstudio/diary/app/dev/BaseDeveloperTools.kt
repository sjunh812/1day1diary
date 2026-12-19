package org.sjhstudio.diary.app.dev

import kotlin.time.Clock
import kotlinx.coroutines.flow.StateFlow
import org.koin.mp.KoinPlatform
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.datastore.AdStore
import org.sjhstudio.diary.core.datastore.SettingsStore
import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.ThemeChoice
import org.sjhstudio.diary.core.platform.NotificationPermission

abstract class BaseDeveloperTools(
    override val plan: StateFlow<Plan>,
    override val update: StateFlow<DevUpdate>,
    private val setPlan: (Plan) -> Unit,
    private val setUpdate: (DevUpdate) -> Unit,
    override val android: Boolean
) : DeveloperTools {
    private val koin get() = KoinPlatform.getKoin()
    override fun choosePlan(value: Plan) = setPlan(value)

    override suspend fun chooseUpdate(value: DevUpdate): ToolResult {
        // 같은 스토어를 다시 골라도 이미 받은 업데이트와 재시작 안내를 유지
        if (value == DevUpdate.REAL && update.value == value) return ToolResult.DONE
        val checked = koin.get<AppUpdateRepository>().switchSource { setUpdate(value) }
        return if (checked) ToolResult.DONE else ToolResult.FAILED
    }

    protected abstract suspend fun send(tool: DevTool, title: String, body: String): ToolResult

    override suspend fun execute(tool: DevTool, title: String, body: String): ToolResult {
        if (tool == DevTool.SEED || tool == DevTool.CRASH) return ToolResult.FAILED
        return when (tool) {
            DevTool.INTERSTITIAL -> koin.get<AdStore>().interstitialShown("").let { ToolResult.DONE }
            DevTool.REWARD -> koin.get<AdStore>().rewardUntil(Clock.System.now()).let { ToolResult.DONE }
            DevTool.INTROS -> koin.get<WelcomeStore>().clearIntrosSeen().let { ToolResult.DONE }
            DevTool.THEME -> koin.get<SettingsStore>().update { it.copy(theme = ThemeChoice()) }.let { ToolResult.DONE }
            else -> if (koin.get<NotificationPermission>().isGranted()) send(tool, title, body) else ToolResult.DENIED
        }
    }
}
