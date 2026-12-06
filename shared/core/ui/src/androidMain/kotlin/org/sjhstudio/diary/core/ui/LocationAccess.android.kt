package org.sjhstudio.diary.core.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import org.sjhstudio.diary.core.platform.LOCATION_PERMISSIONS
import org.sjhstudio.diary.core.platform.locationGranted

@Composable
actual fun rememberLocationAccess(onResult: (LocationAnswer) -> Unit): LocationAccess {
    val context = LocalContext.current
    val answer by rememberUpdatedState(onResult)
    // 창이 떠 있는 동안 화면을 돌려도 답을 가를 수 있게 저장
    var asking by rememberSaveable { mutableStateOf(false) }
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    var settingsIfBlocked by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            asking = false
            // 대략 위치만 허용해도 씀
            val granted = results.values.any { it } || context.locationGranted()
            val result = locationAnswer(granted, rationaleBefore, context.locationRationale())
            if (result == LocationAnswer.BLOCKED && settingsIfBlocked) context.openAppInfo()
            answer(result)
        }
    return remember(context, launcher) {
        object : LocationAccess {
            override fun request(openSettingsIfBlocked: Boolean) {
                if (context.locationGranted()) {
                    answer(LocationAnswer.GRANTED)
                    return
                }
                // 겹친 요청은 안드로이드가 빈 답으로 끝내 막힘으로 읽힘
                if (asking) return
                asking = true
                rationaleBefore = context.locationRationale()
                settingsIfBlocked = openSettingsIfBlocked
                // 정확한 위치만 물으면 안드로이드 12 일부 버전이 무시해 둘을 함께 물음
                launcher.launch(LOCATION_PERMISSIONS.toTypedArray())
            }

            override fun cannotAsk(): Boolean = false

            override fun openSettings(locationOff: Boolean) {
                if (locationOff) context.openSystemSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) else context.openAppInfo()
            }
        }
    }
}

private fun Context.locationRationale(): Boolean {
    val activity = findActivity() ?: return false
    return LOCATION_PERMISSIONS.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
}
