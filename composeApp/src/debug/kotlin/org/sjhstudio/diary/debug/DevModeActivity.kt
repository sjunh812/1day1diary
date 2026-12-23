package org.sjhstudio.diary.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.get
import org.sjhstudio.diary.app.chosenTypeface
import org.sjhstudio.diary.app.dev.BaseDeveloperTools
import org.sjhstudio.diary.app.dev.DevTool
import org.sjhstudio.diary.app.dev.DeveloperScreen
import org.sjhstudio.diary.app.dev.ToolResult
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.designsystem.component.DiaryPresentationHost
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion
import org.sjhstudio.diary.core.designsystem.component.ProvideScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.ReminderText
import org.sjhstudio.diary.core.model.ThemeMode
import org.sjhstudio.diary.core.platform.AppFiles
import org.sjhstudio.diary.core.platform.BackupAlertPoster
import org.sjhstudio.diary.core.ui.observeReduceMotion
import org.sjhstudio.diary.core.ui.rememberThemeBrand
import org.sjhstudio.diary.helper.AlarmReceiver
import org.sjhstudio.diary.helper.StreakReminderReceiver

/**
 * 개발자 모드. 설정 맨 아래 줄로 들어오고 출시 빌드에는 없음
 * 앱과 같은 화면 모드를 따라 기기 설정과 달라도 앱과 같게 보임
 */
class DevModeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // adb로 --ez crash true를 넘기면 비정상 종료 보고가 콘솔에 닿는지 시험
        if (intent.getBooleanExtra(EXTRA_CRASH, false)) crash()
        // adb로 --es notify reminder|reminder_written|streak|backup을 넘기면 실제 알림을 띄우고 닫음. 알림으로 열 때 화면이 쌓이는지 시험
        intent.getStringExtra(EXTRA_NOTIFY)?.let {
            notify(it)
            finish()
            return
        }
        // adb로 이 화면부터 열면 앱의 화면 준비 단계를 거치지 않음
        lifecycleScope.launch {
            val (plans, updates) = withContext(Dispatchers.IO) { get<DevPlanRepository>() to get<DevStoreUpdates>() }
            showTools(plans, updates)
        }
    }

    private fun showTools(plans: DevPlanRepository, updates: DevStoreUpdates) {
        val tools = AndroidTools(plans, updates)
        val appSettings = get<SettingsRepository>().settings
        setContent {
            val settings by appSettings.collectAsStateWithLifecycle(AppSettings())
            val plan by plans.plan.collectAsStateWithLifecycle()
            val dark =
                when (settings.themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            DiaryTheme(
                darkTheme = dark,
                typeface = chosenTypeface(settings),
                brand = rememberThemeBrand(settings.theme, customAllowed = plan.customTheme)
            ) {
                DiaryPresentationHost(dark) {
                    CompositionLocalProvider(LocalReduceMotion provides observeReduceMotion()) {
                        ProvideScreenGutter { DeveloperScreen(tools, ::finish) }
                    }
                }
            }
        }
    }

    private inner class AndroidTools(plans: DevPlanRepository, updates: DevStoreUpdates) :
        BaseDeveloperTools(plans.plan, updates.mode, plans::choose, updates::choose, android = true) {
        override suspend fun send(tool: DevTool, title: String, body: String): ToolResult {
            notify(tool.name.lowercase())
            return ToolResult.SENT
        }

        override suspend fun execute(tool: DevTool, title: String, body: String): ToolResult = when (tool) {
            DevTool.SEED -> withContext(Dispatchers.IO) {
                val added = writeSample(get<DiaryDatabase>(), File(get<AppFiles>().mediaDirectory))
                if (added) ToolResult.DONE else ToolResult.ALREADY
            }

            DevTool.CRASH -> {
                crash()
                ToolResult.DONE
            }

            else -> super.execute(tool, title, body)
        }
    }

    private fun notify(kind: String) {
        when (kind) {
            "reminder" -> AlarmReceiver().showReminder(this, written = false)
            "reminder_written" -> AlarmReceiver().showReminder(this, written = true)
            "streak" -> StreakReminderReceiver().show(this, ReminderText("🔥 오늘 쓰면 3일째예요", "작심삼일 고비, 오늘만 넘기면 돼요."))
            "backup" -> BackupAlertPoster(this, "백업").show("백업 알림 시험", "누르면 앱이 열려요")
        }
    }

    private fun crash() {
        window.decorView.post { error("Crashlytics 시험") }
    }

    private companion object {
        const val EXTRA_CRASH = "crash"
        const val EXTRA_NOTIFY = "notify"
    }
}
