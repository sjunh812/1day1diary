package org.sjhstudio.diary.app.lock

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.model.ExpectedLeave
import org.sjhstudio.diary.core.model.LockSettings
import org.sjhstudio.diary.core.platform.AppForeground
import org.sjhstudio.diary.core.platform.elapsedTimeSource

/**
 * 앱이 잠겼는지 정함(contracts/lock.md)
 * 프로세스와 함께 사는 하나뿐인 객체라, 프로세스가 새로 시작하면 늘 잠긴 채로 시작
 * 다시 잠그기는 기기가 잠든 시간까지 세는 단조 시계로 측정
 * 기기 시각을 바꿔도 피할 수 없음
 */
class LockController(
    private val repository: LockRepository,
    private val scope: CoroutineScope,
    private val timeSource: TimeSource.WithComparableMarks = elapsedTimeSource,
    private val pickerGrace: Duration = systemScreenGrace,
    private val observeForeground: (onBackground: () -> Unit, onForeground: () -> Unit) -> Unit = { background, foreground ->
        AppForeground.observe(background, foreground)
    }
) {
    private val _state = MutableStateFlow<LockState>(LockState.Starting)
    val state: StateFlow<LockState> = _state.asStateFlow()

    private val _returnedLocked = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** 잠긴 채 앱으로 돌아옴. 잠금 화면이 생체 인증을 다시 띄움. 듣는 화면이 없으면 남지 않음 */
    val returnedLocked: SharedFlow<Unit> = _returnedLocked.asSharedFlow()

    private var lock = LockSettings()
    private var leftAt: ComparableTimeMark? = null
    private var holds = 0
    private var watching = false

    /**
     * 잠금이 켜져 있는지
     * 최근 앱 가림이 봄
     */
    val lockEnabled: Boolean
        get() = lock.enabled

    init {
        // 다시 잠그기 시간과 켜짐만 따라감
        // 잠금 열기는 [onUnlocked]로만
        scope.launch { repository.settings.collect { lock = it } }
    }

    /**
     * 시작 단계가 읽은 잠금으로 첫 상태를 정함
     * 한 번만 씀
     */
    fun onColdStart(initial: LockSettings) {
        if (_state.value != LockState.Starting) return
        lock = initial
        if (!initial.enabled) {
            _state.value = LockState.Unlocked
            return
        }
        _state.value = if (initial.hasPin) LockState.Locked else LockState.NeedsNewPin
        if (initial.hasPin) scope.launch { if (repository.needsNewPin()) onKeyMissing() }
    }

    /**
     * 앱이 뒤로 가고 돌아오는 때를 듣기 시작. 메인 스레드에서 부름
     * 프로세스가 끝날 때까지 계속 들음
     * Android 11까지는 맨 앞 화면에서 뒤로 가면 화면이 먼저 사라지고 프로세스는 남음
     * 화면이 살아 있는 동안만 들으면 앱이 뒤로 간 것을 놓쳐, 다시 열 때 잠기지 않음(헌법 II)
     */
    fun watchForeground() {
        if (watching) return
        watching = true
        observeForeground(::onBackground, ::onForeground)
    }

    fun onBackground() {
        if (holds == 0) leftAt = timeSource.markNow()
    }

    fun onForeground() {
        val left = leftAt ?: return
        leftAt = null
        val picked = ExpectedLeave.marked
        ExpectedLeave.clear()
        when (val state = _state.value) {
            // 나갈 때 시스템이 생체 인증 창을 닫아 다시 띄우게 알림
            LockState.Locked -> _returnedLocked.tryEmit(Unit)

            LockState.Unlocked -> if (relockDue(left, picked)) _state.value = LockState.Locked

            is LockState.Resetting -> if (relockDue(left, picked)) _state.value = state.relocked

            else -> Unit
        }
    }

    // 사진을 고르고 돌아온 길이면 결과를 받을 시간을 줌
    private fun relockDue(left: ComparableTimeMark, picked: Boolean): Boolean {
        val after = lock.relockAfter.duration ?: return false
        return lock.enabled && left.elapsedNow() >= if (picked) maxOf(after, pickerGrace) else after
    }

    fun onUnlocked() {
        _state.value = LockState.Unlocked
    }

    /**
     * 비밀번호를 대어 볼 수 없음(키 없음)
     * 폰 화면 잠금 확인 뒤 새 비밀번호를 정함
     */
    fun onKeyMissing() {
        if (_state.value == LockState.Locked) _state.value = LockState.NeedsNewPin
    }

    /**
     * 폰 화면 잠금으로 주인을 확인함. 이제 새 비밀번호를 정함
     * 화면이 아니라 여기서 들어, 다시 잠그기가 열린 앱과 같고 앱이 새로 뜨면 늘 잠긴 채로 시작
     */
    fun onOwnerVerified() {
        _state.value =
            when (_state.value) {
                LockState.Locked -> LockState.Resetting(keyMissing = false)
                LockState.NeedsNewPin -> LockState.Resetting(keyMissing = true)
                else -> return
            }
    }

    /** 새 비밀번호 정하기를 그만둠. 확인하기 전으로 */
    fun onResetCanceled() {
        (_state.value as? LockState.Resetting)?.let { _state.value = it.relocked }
    }

    /**
     * 폰에 화면 잠금이 없는데 키도 잠깐 쓸 수 없어 잠금을 끄지 못함
     * 열지 않고 잠금 화면으로 돌아감
     * 다음에 비밀번호를 대어 볼 때 다시 봄
     */
    fun onKeepLocked() {
        if (_state.value == LockState.NeedsNewPin) _state.value = LockState.Locked
    }

    /**
     * 폰 화면 잠금 확인처럼 앱이 잠시 뒤로 가는 동안 다시 잠그지 않음
     * Android의 폰 잠금 확인은 다른 앱 화면이라 앱이 백그라운드로 간 것으로 잡힘
     */
    suspend fun <T> withoutRelock(block: suspend () -> T): T {
        holds++
        return try {
            block()
        } finally {
            holds--
            leftAt = null
        }
    }
}

/**
 * 사진 고르기·카메라에 머물 수 있는 시간. 이보다 오래 비우면 평소대로 잠금
 * Android는 고르기가 다른 앱 화면이라 앱이 뒤로 감
 * iOS는 앱 안에 떠서 뒤로 가지 않아 유예가 없음. 있으면 고른 뒤 홈으로 나간 것까지 덜 잠김
 */
internal expect val systemScreenGrace: Duration

sealed interface LockState {
    /** 잠금 화면이 앱을 가림 */
    val covered: Boolean get() = this == Locked || this == NeedsNewPin || this is Resetting

    /** 비밀번호를 대어 볼 수 없음. 숫자판 대신 폰 화면 잠금 확인으로 감 */
    val keyMissing: Boolean get() = this == NeedsNewPin

    /**
     * 시작 단계가 아직 잠금을 읽지 않음
     * 아무것도 그리지 않음
     */
    data object Starting : LockState

    data object Unlocked : LockState

    data object Locked : LockState

    /**
     * 비밀번호를 대어 볼 수 없음
     * 폰 화면 잠금 확인 뒤 새 비밀번호를 정함
     */
    data object NeedsNewPin : LockState

    /**
     * 폰 화면 잠금으로 주인을 확인하고 새 비밀번호를 정하는 중
     * [keyMissing]: 비밀번호를 대어 볼 수 없어 들어옴. 그만두거나 다시 잠기면 [NeedsNewPin]으로
     */
    data class Resetting(override val keyMissing: Boolean) : LockState {
        val relocked: LockState get() = if (keyMissing) NeedsNewPin else Locked
    }
}
