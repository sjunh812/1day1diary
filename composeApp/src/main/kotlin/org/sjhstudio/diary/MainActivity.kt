package org.sjhstudio.diary

import android.content.Intent
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.sjhstudio.diary.app.DiaryApp
import org.sjhstudio.diary.app.Startup
import org.sjhstudio.diary.app.navigation.AppLaunch
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.platform.AndroidDriveAuthorizer
import org.sjhstudio.diary.core.platform.DriveConsentLauncher

// 잠금 화면의 생체 인증 창(BiometricPrompt)이 FragmentActivity를 요구함
class MainActivity : FragmentActivity() {
    private val recents = RecentsGuard(this)

    // 구글 드라이브 동의 창
    // 돌아온 결과를 기다리는 쪽에 넘김
    // 창을 보는 동안 화면을 돌리면 결과는 새 화면으로 오니 기다림은 앱과 함께 사는 곳에 둠
    // 실패도 취소 코드로 오고 까닭은 결과에 담겨 와 코드와 관계없이 넘김
    private val consent =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            get<AndroidDriveAuthorizer>().consent.result.finish(result.data)
        }
    private val driveConsent =
        DriveConsentLauncher { intent ->
            get<AndroidDriveAuthorizer>().consent.result.await { consent.launch(IntentSenderRequest.Builder(intent).build()) }
        }

    @Volatile private var insetsKnown = false

    // 화면마다 따로 둠. 뒤로 가기로 나갔다 다시 켜도 새 화면은 관문부터 그림
    private var firstScreenShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // 시작 화면은 설정과 잠금을 읽고 첫 화면(앱 틀, 잠금, 이전, 편지)이 그려질 때까지 둠(contracts/app-shell.md 시작 순서 2)
        // 그 사이 관문은 바탕뿐이라 빈 화면이 스침. 일기 목록은 기다리지 않음(첫 목록은 뼈대가 맡음)
        // 막대 높이를 받기 전 첫 그림은 화면이 위로 붙었다가 내려앉아 큰 제목이 위에서 떨어지는 것처럼 보여 그것도 기다림
        val startup = get<Startup>()
        // 결제·글꼴 받기·광고 준비는 화면이 열릴 때만. 알림·부팅으로 깬 프로세스는 하지 않음
        // 놓인 위젯을 그릴 때는 요금제를 읽느라 결제만 먼저 켜짐
        startup.open()
        installSplashScreen().setKeepOnScreenCondition {
            !startup.ready || !insetsKnown || !firstScreenShown
        }
        lifecycleScope.launch {
            // 막대가 없는 창에서도 시작 화면에 갇히지 않게 짧게만 기다림
            delay(INSETS_WAIT_MILLIS)
            insetsKnown = true
        }
        super.onCreate(savedInstanceState)
        // 공유 문구는 프로세스 언어를 읽음
        // 화면이 닫힌 사이 앱 언어를 바꾸면 프로세스에는 옛 언어가 남아 화면 언어로 맞춤
        LocaleList.setDefault(resources.configuration.locales)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                get<LockRepository>().settings.map { it.enabled }.distinctUntilChanged().collect(recents::setEnabled)
            }
        }
        get<AndroidDriveAuthorizer>().consent.attach(driveConsent)
        lifecycleScope.launch {
            // 첫 화면이 요금제와 글꼴을 먼저 꺼내 디스크를 읽지 않게 함
            startup.awaitScreenReady()
            setContent {
                InterceptPlatformTextInput(KeysInOrder) { DiaryApp(onFirstScreen = { firstScreenShown = true }) }
                InsetsProbe { insetsKnown = true }
            }
        }
        // 화면을 돌려 다시 만들어질 때는 쌓인 화면이 이미 복원됨
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * 알림과 홈 화면 위젯이 보낸 요청만 받음
     * 이 화면은 밖에 열려 있지 않아, 이름을 곧바로 가리킨 인텐트는 앱이 만든 것
     * 런처는 옛 이름(.SplashActivity)으로 들어옴
     * 최근 앱에서 다시 열면 시스템이 처음 인텐트를 또 주니 건너뜀
     */
    private fun handleIntent(intent: Intent) {
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val ours = intent.component?.className == MainActivity::class.java.name
        if (!ours || fromRecents) return
        val launch = get<AppLaunch>()
        if (intent.action == ACTION_WRITE) launch.requestWrite()
        intent.dataString?.let(launch::requestWidget)
    }

    override fun onDestroy() {
        get<AndroidDriveAuthorizer>().consent.detach(driveConsent)
        super.onDestroy()
    }

    override fun onPause() {
        recents.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        recents.onResume()
    }

    companion object {
        /** 매일 알림을 눌렀을 때 */
        const val ACTION_WRITE = "org.sjhstudio.diary.action.WRITE"
    }
}

/** 앱 화면이 시스템 막대 높이를 받으면 [onKnow] 호출 */
@Composable
private fun InsetsProbe(onKnow: () -> Unit) {
    val density = LocalDensity.current
    val bars = WindowInsets.systemBars
    val known = bars.getTop(density) > 0 || bars.getBottom(density) > 0
    val latest by rememberUpdatedState(onKnow)
    LaunchedEffect(known) { if (known) latest() }
}

private const val INSETS_WAIT_MILLIS = 300L
