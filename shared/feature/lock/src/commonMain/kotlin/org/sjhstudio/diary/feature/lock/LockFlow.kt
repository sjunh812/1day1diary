package org.sjhstudio.diary.feature.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryBackHandler
import org.sjhstudio.diary.core.designsystem.component.rememberDiaryPinDotsState
import org.sjhstudio.diary.core.designsystem.resources.Res as DsRes
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.platform.AuthPrompt
import org.sjhstudio.diary.core.platform.AuthResult
import org.sjhstudio.diary.core.platform.BiometricStatus
import org.sjhstudio.diary.core.platform.DeviceAuthenticator
import org.sjhstudio.diary.feature.lock.resources.Res
import org.sjhstudio.diary.feature.lock.resources.forgot_prompt_title
import org.sjhstudio.diary.feature.lock.resources.lock_biometric_prompt_cancel
import org.sjhstudio.diary.feature.lock.resources.lock_biometric_prompt_reason
import org.sjhstudio.diary.feature.lock.resources.lock_biometric_prompt_title
import org.sjhstudio.diary.feature.lock.resources.lock_turned_off

/**
 * 잠금 관문 안쪽 흐름(contracts/lock.md)
 * 잠금 화면 → "비밀번호를 잊어버렸어요" → 폰 화면 잠금 확인 → 새 비밀번호 정하기
 * [needsNewPin](키 없음)이면 숫자판 없이 바로 폰 화면 잠금 확인
 * [resetting]: 주인을 확인해 새 비밀번호를 정하는 중. 관문이 정하고 이 화면은 들고 있지 않음(다시 잠그기, 앱 종료 뒤에 남지 않게)
 * 폰에 화면 잠금이 없으면 잠금을 끄고 알림
 * 잠금을 끄지 못하면 앱을 열지 않고 [onKeepLock]로 잠금 화면에 남음
 * [returnedLocked]: 잠긴 채 앱으로 돌아올 때마다 옴. 나갈 때 시스템이 닫은 생체 인증을 다시 띄움
 * [withoutRelock]: 폰 잠금 확인으로 앱이 잠깐 가려지는 동안 다시 잠그지 않게 감쌈
 * [authenticator]: 시험에서 시스템 인증 창 대신 대역을 넣는 자리
 */
@Composable
fun LockFlow(
    needsNewPin: Boolean,
    resetting: Boolean,
    biometricEnabled: Boolean,
    returnedLocked: SharedFlow<Unit>,
    onUnlock: () -> Unit,
    onKeyMissing: () -> Unit,
    onKeepLock: () -> Unit,
    onVerifyOwner: () -> Unit,
    onCancelReset: () -> Unit,
    onLockTurnedOff: (message: String) -> Unit,
    withoutRelock: suspend (suspend () -> AuthResult) -> AuthResult,
    authenticator: DeviceAuthenticator = rememberDeviceAuthenticator()
) {
    val lock = koinViewModel<LockViewModel>()
    val setup = koinViewModel<PinSetupViewModel>()
    val lockState by lock.state.collectAsStateWithLifecycle()
    val setupState by setup.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var asking by rememberSaveable { mutableStateOf(false) }
    val showBiometric = remember(authenticator, biometricEnabled, needsNewPin) {
        biometricEnabled && !needsNewPin && authenticator.biometricStatus() == BiometricStatus.Available
    }
    val biometricKind = remember(authenticator) { authenticator.biometricKind() }
    val biometricPrompt =
        AuthPrompt(
            stringResource(Res.string.lock_biometric_prompt_title),
            stringResource(Res.string.lock_biometric_prompt_cancel),
            reason = stringResource(Res.string.lock_biometric_prompt_reason)
        )
    val ownerPrompt = AuthPrompt(stringResource(Res.string.forgot_prompt_title), stringResource(DsRes.string.ds_close))
    val turnedOff = stringResource(Res.string.lock_turned_off)
    val unlock by rememberUpdatedState(onUnlock)
    val keyMissing by rememberUpdatedState(onKeyMissing)
    val lockTurnedOff by rememberUpdatedState(onLockTurnedOff)
    val keepLocked by rememberUpdatedState(onKeepLock)
    val lockDots = rememberDiaryPinDotsState()
    val setupDots = rememberDiaryPinDotsState()

    LaunchedEffect(lock) {
        lock.events.collect { event ->
            when (event) {
                is LockEvent.Unlocked -> unlock()
                LockEvent.Wrong -> launch { lockDots.shake() }
                LockEvent.KeyMissing -> keyMissing()
            }
        }
    }
    LaunchedEffect(setup) {
        setup.events.collect { event ->
            when (event) {
                PinSetupEvent.Saved -> unlock()
                PinSetupEvent.Mismatch -> launch { setupDots.shake() }
            }
        }
    }
    // 열자마자, 그리고 잠긴 채 돌아올 때마다 생체 인증 띄움
    // 취소·실패하면 숫자판이 그대로 남음
    // 지문 불일치는 시스템 창이 알림. 여러 번 틀려 잠긴 것은 iOS가 창 없이 돌아와 잠금 화면이 알림
    val unlockWithBiometric: suspend () -> Unit = {
        val result = authenticator.authenticateBiometric(biometricPrompt)
        if (result == AuthResult.LockedOut) lock.onBiometricLockedOut()
        if (result == AuthResult.Success || result == AuthResult.Canceled) lock.logBiometric(opened = result == AuthResult.Success)
        if (result == AuthResult.Success) {
            // 누르다 만 숫자가 다음 잠금에 남으면 틀린 번호로 처리
            lock.start(PinCheck.Verify)
            unlock()
        }
    }
    LaunchedEffect(showBiometric, returnedLocked) {
        if (!showBiometric) return@LaunchedEffect
        // 듣기 시작한 뒤에 띄워야 창이 떠 있는 동안 온 신호를 놓치지 않음
        returnedLocked.onSubscription { emit(Unit) }.collect { unlockWithBiometric() }
    }
    LaunchedEffect(needsNewPin) {
        if (!needsNewPin) return@LaunchedEffect
        if (authenticator.isDeviceSecure()) {
            asking = true
        } else if (lock.turnOffWithoutPin()) {
            lockTurnedOff(turnedOff)
        } else {
            keepLocked()
        }
    }

    if (resetting) {
        val back = { if (!setup.back()) onCancelReset() }
        DiaryBackHandler(onBack = back)
        // 휴대폰 잠금으로 확인한 뒤에만 오는 화면
        PinSetupScreen(
            setupState,
            onDigit = setup::onDigit,
            onDelete = setup::onDelete,
            onBack = back,
            deviceSecure = true,
            dots = setupDots
        )
    } else {
        LockScreen(
            state = lockState,
            showBiometric = showBiometric,
            biometricKind = biometricKind,
            onDigit = lock::onDigit,
            onDelete = lock::onDelete,
            onBiometric = { scope.launch { unlockWithBiometric() } },
            onForgotPin = { asking = true },
            dots = lockDots
        )
    }
    if (asking) {
        ForgotPinSheet(
            deviceSecure = remember(authenticator) { authenticator.isDeviceSecure() },
            onDismiss = { asking = false },
            onConfirm = {
                asking = false
                scope.launch {
                    if (withoutRelock { authenticator.authenticateDeviceOwner(ownerPrompt) } == AuthResult.Success) {
                        setup.reset()
                        onVerifyOwner()
                    }
                }
            }
        )
    }
}
