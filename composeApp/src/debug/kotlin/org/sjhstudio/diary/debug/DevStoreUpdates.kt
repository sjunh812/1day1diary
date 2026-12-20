package org.sjhstudio.diary.debug

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Process
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.app.dev.DevUpdate
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.data.RemoteValues
import org.sjhstudio.diary.core.data.StoreUpdates
import org.sjhstudio.diary.core.model.InstallStep
import org.sjhstudio.diary.core.model.StoreCheck
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.ui.launchSafely

/**
 * 개발 빌드에서 Play 없이 새 버전 흐름을 끝까지 돌아 봄
 * 받기는 3초 동안 진행을 흉내 내고, 다시 시작하면 흉내를 끄고 앱을 다시 켬
 */
class DevStoreUpdates(private val context: Context, private val real: StoreUpdates, private val scope: CoroutineScope) : StoreUpdates {
    private val prefs = context.getSharedPreferences("dev_mode", Context.MODE_PRIVATE)
    private val chosen = MutableStateFlow(prefs.getString(KEY, null)?.let(DevUpdate::valueOf) ?: DevUpdate.REAL)

    // 고를 때마다 새 버전 번호. 하나로 두면 카드에서 [나중에]로 닫은 번호라 다시 골라도 안 뜸
    private var fakeCode = prefs.getInt(KEY_CODE, FAKE_VERSION_CODE_START).toString()
    val mode: StateFlow<DevUpdate> = chosen.asStateFlow()
    private val changing = Mutex()
    private var download: Job? = null
    private var steps = MutableSharedFlow<InstallStep>(extraBufferCapacity = 16)
    override val previewInstalls get() = steps.takeUnless { chosen.value == DevUpdate.REAL }

    // 흉내 받기 상태. 실제 Play처럼 받는 동안 물으면 받는 중, 다 받으면 받음
    private var faked: StoreCheck? = null

    suspend fun choose(mode: DevUpdate): Boolean = changing.withLock { saveSelection(mode) }

    // 저장과 메모리 반영 사이에 화면이 닫혀도 두 값이 일치해야 한다.
    private suspend fun saveSelection(mode: DevUpdate): Boolean = withContext(NonCancellable) {
        val next = fakeCode.toInt() + 1
        if (!persistNext(mode, next)) return@withContext false
        download?.cancelAndJoin()
        download = null
        steps = MutableSharedFlow(extraBufferCapacity = 16)
        fakeCode = next.toString()
        faked = null
        chosen.value = mode
        true
    }

    // 저장에 실패해도 SharedPreferences의 메모리 값은 바뀔 수 있어 이전 선택을 다시 쓴다.
    private suspend fun persistNext(mode: DevUpdate, code: Int, afterSave: () -> Unit = {}): Boolean = withContext(Dispatchers.IO) {
        val saved = orElseOnFailure(false) {
            persist(mode, code).also { if (it) afterSave() }
        }
        if (!saved) orElseOnFailure(false) { persist(chosen.value, fakeCode.toInt()) }
        saved
    }

    // KTX의 edit(commit = true)는 commit()의 성공 여부를 돌려주지 않는다.
    @SuppressLint("UseKtx")
    private fun persist(mode: DevUpdate, code: Int): Boolean = prefs.edit().putString(KEY, mode.name).putInt(KEY_CODE, code).commit()

    override val installed: String get() = real.installed

    override val checkEvery: Duration get() = real.checkEvery

    override suspend fun check(): StoreCheck = when {
        chosen.value == DevUpdate.REAL -> real.check()
        else -> faked ?: StoreCheck.Available(fakeCode)
    }

    override val installs: Flow<InstallStep> = real.installs

    override suspend fun start(): Boolean = changing.withLock {
        val mode = chosen.value
        if (mode == DevUpdate.REAL) return@withLock real.start()
        // 첫 진행 알림 전에 다시 눌러도 받기는 한 번만 시작한다.
        if (download?.isActive != true && faked == null) fakeDownload(mode)
        true
    }

    private fun fakeDownload(mode: DevUpdate) {
        download = scope.launch {
            for (percent in 0..100 step STEP_PERCENT) {
                if (mode == DevUpdate.FAIL && percent > FAIL_PERCENT) {
                    faked = null
                    steps.emit(InstallStep.Failed)
                    return@launch
                }
                faked = StoreCheck.Downloading(fakeCode, percent / 100f)
                steps.emit(InstallStep.Downloading(percent / 100f))
                delay(STEP_MILLIS)
            }
            faked = StoreCheck.Downloaded(fakeCode)
            steps.emit(InstallStep.Downloaded)
        }
    }

    override fun restart() {
        if (chosen.value == DevUpdate.REAL) return real.restart()
        // 새 버전으로 바뀐 것처럼 흉내를 끄고 다시 켬
        val restarting = fakeCode
        scope.launchSafely {
            changing.withLock {
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return@withLock
                if (fakeCode != restarting) return@withLock
                // 실제 Play는 새 프로세스에서만 선택한다. 재실행이 실패하면 현재 예시와 받기 상태를 유지한다.
                persistNext(DevUpdate.REAL, restarting.toInt() + 1) {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    Process.killProcess(Process.myPid())
                }
            }
        }
    }

    override fun openStorePage() = real.openStorePage()

    /** 흉내에 맞춘 원격 값. 실제면 그대로 */
    fun remote(real: RemoteValues) = RemoteValues { key ->
        when (chosen.value) {
            DevUpdate.REQUIRED -> if (key == AppUpdateRepository.KEY_MIN_VERSION) FAKE_VERSION_NAME else note(key) ?: real.string(key)
            DevUpdate.NOTE -> note(key) ?: real.string(key)
            else -> real.string(key)
        }
    }

    // 목록 두 줄. 실제로 올리는 요약과 같은 꼴
    private fun note(key: String): String? = when (key) {
        AppUpdateRepository.KEY_NOTE_VERSION -> FAKE_VERSION_NAME
        AppUpdateRepository.KEY_NOTE_PREFIX + "ko" -> "• 배지가 생겼어요🏅 일기를 쓰며 하나씩 모아보세요.\n• 앱 안정성을 개선했어요."
        AppUpdateRepository.KEY_NOTE_PREFIX + "en" -> "• Badges are here🏅 Collect them as you write.\n• Improved app stability."
        AppUpdateRepository.KEY_NOTE_PREFIX + "ja" -> "• バッジが登場🏅 日記を書いて集めましょう。\n• アプリの安定性を改善しました。"
        else -> null
    }

    private companion object {
        const val KEY = "update"
        const val KEY_CODE = "update_code"
        const val FAKE_VERSION_CODE_START = 9999
        const val FAKE_VERSION_NAME = "99.0"
        const val STEP_PERCENT = 10
        const val STEP_MILLIS = 300L
        const val FAIL_PERCENT = 40
    }
}
