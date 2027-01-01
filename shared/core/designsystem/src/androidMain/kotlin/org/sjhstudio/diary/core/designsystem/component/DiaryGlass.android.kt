package org.sjhstudio.diary.core.designsystem.component

import android.app.ActivityManager
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

/** Settings.Global의 숨은 상수. 앱에서 읽을 수 있음 */
private const val DISABLE_WINDOW_BLURS = "disable_window_blurs"

/** 8GB로 파는 기기의 최소 메모리. Play Console의 RAM 구간과 같은 값 */
private const val GLASS_MIN_MEMORY = 6_800L * 1024 * 1024

/** Android 12 이하는 흐림이 없거나 원본 글자가 비쳐 보임. 그 위는 기기 메모리와 시스템의 흐림 효과 줄이기를 따름 */
@Composable
internal actual fun observeOpaqueGlass(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    val context = LocalContext.current
    val slow = remember(context) { context.totalMemory() < GLASS_MIN_MEMORY }
    return slow || observeBlursDisabled()
}

private fun Context.totalMemory(): Long {
    val memory = ActivityManager.MemoryInfo()
    getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    return memory.totalMem
}

// isCrossWindowBlurEnabled는 창 흐림을 지원하지 않는 갤럭시에서 늘 false라 쓰지 않음
@Composable
private fun observeBlursDisabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var disabled by remember(resolver) { mutableStateOf(resolver.blursDisabled()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    disabled = resolver.blursDisabled()
                }
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(DISABLE_WINDOW_BLURS), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return disabled
}

// 공개 API가 아니라 막는 기기가 있을 수 있음
private fun ContentResolver.blursDisabled(): Boolean = try {
    Settings.Global.getInt(this, DISABLE_WINDOW_BLURS, 0) == 1
} catch (_: SecurityException) {
    false
}

// 유리에 비치는 글과 그림을 다시 그리지 않도록 한 겹으로 합성
actual fun Modifier.glassContentLayer(enabled: () -> Boolean): Modifier = graphicsLayer {
    compositingStrategy = if (enabled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}

@Composable
internal actual fun ApplyDialogDim(amount: Float) {
    val window = (LocalView.current.parent as DialogWindowProvider).window
    DisposableEffect(window, amount) {
        val previous = window.attributes.dimAmount
        window.setDimAmount(amount)
        onDispose { window.setDimAmount(previous) }
    }
}
