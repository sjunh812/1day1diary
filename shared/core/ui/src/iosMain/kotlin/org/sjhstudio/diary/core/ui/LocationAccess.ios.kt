package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import org.sjhstudio.diary.core.platform.SystemPrompt
import org.sjhstudio.diary.core.platform.locationGranted
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject

@Composable
actual fun rememberLocationAccess(onResult: (LocationAnswer) -> Unit): LocationAccess {
    val answer by rememberUpdatedState(onResult)
    return remember { IosLocationAccess { answer(it) } }
}

private class IosLocationAccess(private val onResult: (LocationAnswer) -> Unit) : LocationAccess {
    private val manager = CLLocationManager()

    // 관리자는 대리자를 약하게 잡아 여기서 들고 있음
    private var waiter: AuthorizationWaiter? = null

    override fun request(openSettingsIfBlocked: Boolean) {
        if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) {
            val granted = manager.locationGranted()
            if (!granted && openSettingsIfBlocked) openSettings(false)
            onResult(if (granted) LocationAnswer.GRANTED else LocationAnswer.BLOCKED)
            return
        }
        // 창이 뜨기 전에 다시 누르면 같은 창의 답 하나만 받음. 창 열림 수가 어긋나면 잠금 가림막이 안 뜸
        if (waiter != null) return
        SystemPrompt.started()
        waiter =
            AuthorizationWaiter {
                waiter = null
                manager.delegate = null
                SystemPrompt.ended()
                onResult(if (manager.locationGranted()) LocationAnswer.GRANTED else LocationAnswer.DENIED)
            }
        manager.delegate = waiter
        manager.requestWhenInUseAuthorization()
    }

    // "한 번 허용"이 끝나면 아직 묻지 않음으로 돌아가 다시 물을 수 있음
    override fun cannotAsk(): Boolean =
        manager.authorizationStatus == kCLAuthorizationStatusDenied || manager.authorizationStatus == kCLAuthorizationStatusRestricted

    override fun openSettings(locationOff: Boolean) {
        // iOS는 앱 설정만 바로 열 수 있어 위치 서비스도 그 안내를 따라감
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}

private class AuthorizationWaiter(private val onDecided: () -> Unit) :
    NSObject(),
    CLLocationManagerDelegateProtocol {
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        // 대리자를 달자마자 지금 상태로 한 번 불림
        // 고른 뒤에만 넘어감
        if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) onDecided()
    }
}
