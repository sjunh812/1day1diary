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
    private val setUpdate: suspend (DevUpdate) -> Boolean,
    override val android: Boolean,
    private val updates: () -> AppUpdateRepository = { KoinPlatform.getKoin().get() }
) : DeveloperTools {
    private val koin get() = KoinPlatform.getKoin()
    override fun choosePlan(value: Plan) = setPlan(value)

    override suspend fun chooseUpdate(value: DevUpdate): ToolResult {
        val checked = updates().switchSource(real = value == DevUpdate.REAL) { setUpdate(value) }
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
