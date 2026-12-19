package org.sjhstudio.diary.feature.lock

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryNumberPad
import org.sjhstudio.diary.core.designsystem.component.DiaryPadKey
import org.sjhstudio.diary.core.designsystem.component.DiaryPinDotsState
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.rememberDiaryPinDotsState
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.platform.BiometricKind
import org.sjhstudio.diary.feature.lock.resources.Res
import org.sjhstudio.diary.feature.lock.resources.lock_biometric
import org.sjhstudio.diary.feature.lock.resources.lock_biometric_locked
import org.sjhstudio.diary.feature.lock.resources.lock_forgot
import org.sjhstudio.diary.feature.lock.resources.lock_key_unavailable
import org.sjhstudio.diary.feature.lock.resources.lock_off_failed
import org.sjhstudio.diary.feature.lock.resources.lock_title
import org.sjhstudio.diary.feature.lock.resources.lock_wait_body
import org.sjhstudio.diary.feature.lock.resources.lock_wait_title
import org.sjhstudio.diary.feature.lock.resources.lock_wrong

/**
 * 잠금 화면(Figma "잠금 (L1)")
 * 틀리면 점이 빨갛게 바뀌고 남은 횟수 표시. 흔들기는 부른 쪽이 [dots]로
 * 5번 틀리면 30초 동안 숫자판을 흐리게 막음
 * 뒤로 가기는 따로 받지 않아 앱을 닫음
 */
@Composable
fun LockScreen(
    state: LockUiState,
    showBiometric: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onBiometric: () -> Unit,
    onForgotPin: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    biometricKind: BiometricKind = BiometricKind.Fingerprint,
    dots: DiaryPinDotsState = rememberDiaryPinDotsState()
) {
    val waiting = state.message is LockMessage.Waiting
    PinEntryLayout(
        title = if (waiting) stringResource(Res.string.lock_wait_title) else title ?: stringResource(Res.string.lock_title),
        line = lockLine(state),
        entered = if (waiting) 0 else state.entered,
        dots = dots,
        // 확인하는 동안은 화면 모델이 입력을 받지 않음. 흐림은 기다릴 때만
        modifier = modifier.pinKeys(enabled = !waiting, onDigit = onDigit, onDelete = onDelete),
        top = {
            if (onBack != null) {
                DiaryTopBar(title = "", onBack = onBack)
                Spacer(Modifier.height(BadgeTop - DiarySpacing.x14))
            } else {
                Spacer(Modifier.height(BadgeTop))
            }
        }
    ) {
        DiaryNumberPad(
            onDigit = onDigit,
            onDelete = onDelete,
            enabled = !waiting,
            bottomStart = if (showBiometric && !state.biometricLocked) {
                DiaryPadKey(
                    if (biometricKind == BiometricKind.Face) DiaryIcons.ScanFace else DiaryIcons.Fingerprint,
                    stringResource(Res.string.lock_biometric),
                    onBiometric
                )
            } else {
                null
            }
        )
        if (onForgotPin != null) {
            // 버튼 안쪽 6을 더해 숫자판 → 글자 20, 글자 → 아래 24(Figma L1). 합이 아래 빈칸 64와 같음
            Spacer(Modifier.height(DiarySpacing.x1_5 + DiarySpacing.x2))
            DiaryButton(
                stringResource(Res.string.lock_forgot),
                onForgotPin,
                kind = DiaryButtonKind.QuietText,
                size = DiaryButtonSize.Header
            )
            Spacer(Modifier.height(DiarySpacing.x4 + DiarySpacing.x0_5))
        } else {
            Spacer(Modifier.height(DiarySpacing.x14 + DiarySpacing.x2))
        }
    }
}

/**
 * 제목 아래 한 줄. 없으면 생체 인증 잠김 알림
 * 문구 고르기를 따로 둬 문구가 바뀌어도 화면 틀이 새로 만들어지지 않음
 */
@Composable
private fun lockLine(state: LockUiState): PinLine? {
    val colors = DiaryTheme.colors
    return when (val message = state.message) {
        LockMessage.None ->
            if (state.biometricLocked) PinLine(stringResource(Res.string.lock_biometric_locked), colors.textSecondary) else null

        is LockMessage.Wrong ->
            PinLine(pluralStringResource(Res.plurals.lock_wrong, message.remaining, message.remaining), colors.danger)

        is LockMessage.Waiting ->
            PinLine(pluralStringResource(Res.plurals.lock_wait_body, message.seconds, message.seconds), colors.textSecondary)

        LockMessage.KeyUnavailable -> PinLine(stringResource(Res.string.lock_key_unavailable), colors.danger)

        LockMessage.NotSaved -> PinLine(stringResource(Res.string.lock_off_failed), colors.danger)
    }
}
