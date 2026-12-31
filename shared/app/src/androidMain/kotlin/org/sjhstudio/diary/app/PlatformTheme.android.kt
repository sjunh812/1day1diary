package org.sjhstudio.diary.app

import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.ThemeMode

// 버튼을 검게 못 바꾸는 Android 7에서만 깔림
private val OldButtonScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/**
 * 상태·내비게이션 막대 글자색과 창 바탕을 앱 화면 모드에 맞춤
 * 창은 화면 모드가 바뀌어도 다시 만들지 않음(매니페스트 `uiMode`). 다시 만들면 화면이 한 번 더 깜빡였음
 */
@Composable
internal actual fun ApplyPlatformTheme(mode: ThemeMode, dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val canvas = DiaryTheme.colors.canvas
    LaunchedEffect(activity, dark) {
        val status = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        val navigation = if (dark) status else SystemBarStyle.light(Color.TRANSPARENT, OldButtonScrim)
        activity.enableEdgeToEdge(statusBarStyle = status, navigationBarStyle = navigation)
    }
    // 키보드가 오르내리는 틈처럼 앱 화면이 덮지 않는 순간에 보이는 바탕
    LaunchedEffect(activity, canvas) { activity.window.setBackgroundDrawable(canvas.toArgb().toDrawable()) }
    // 시작 화면은 앱 코드보다 먼저 시스템이 그려 앱 모드를 모름. Android 12부터 앱 모드를 넘겨 다음 시작부터 맞춤
    val currentMode by rememberUpdatedState(mode)
    LaunchedEffect(activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        val system = activity.getSystemService(UiModeManager::class.java) ?: return@LaunchedEffect
        // 시스템이 모드를 저장하면서 따로 고른 앱 언어를 빼먹어, 휴대폰을 껐다 켜면 언어가 풀림. 기본 모드는 알리지 않아도 같음
        val untold = currentMode == ThemeMode.SYSTEM && withContext(Dispatchers.IO) { activity.hasOwnLanguage() }
        snapshotFlow { currentMode }.drop(if (untold) 1 else 0).collect { system.setApplicationNightMode(it.night) }
    }
}

private val ThemeMode.night: Int
    get() =
        when (this) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }

/** 휴대폰 설정에서 이 앱의 언어를 따로 고름 */
private fun Context.hasOwnLanguage(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    getSystemService(LocaleManager::class.java)?.applicationLocales?.isEmpty == false
