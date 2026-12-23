package org.sjhstudio.diary.feature.lock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiarySheetButton
import org.sjhstudio.diary.core.designsystem.resources.Res as DsRes
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.feature.lock.resources.Res
import org.sjhstudio.diary.feature.lock.resources.forgot_body
import org.sjhstudio.diary.feature.lock.resources.forgot_confirm
import org.sjhstudio.diary.feature.lock.resources.forgot_no_device_lock_body
import org.sjhstudio.diary.feature.lock.resources.forgot_no_device_lock_title
import org.sjhstudio.diary.feature.lock.resources.forgot_title

/**
 * 비밀번호를 잊어버렸을 때(Figma "비밀번호를 잊었을 때 (L3)")
 * 서버·계정·이메일 없이 휴대폰 화면 잠금으로만 본인 확인
 * 화면 잠금이 없으면 다시 정할 수 없다고 알림
 * 잠긴 동안에는 백업 화면으로 갈 수 없어 문구로만 안내
 */
@Composable
fun ForgotPinSheet(deviceSecure: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    DiaryBottomSheet(
        modifier = modifier,
        onDismiss = onDismiss,
        title = stringResource(if (deviceSecure) Res.string.forgot_title else Res.string.forgot_no_device_lock_title),
        description = stringResource(if (deviceSecure) Res.string.forgot_body else Res.string.forgot_no_device_lock_body),
        actions = {
            if (deviceSecure) {
                DiaryButtonPair(
                    stringResource(DsRes.string.ds_close),
                    onDismiss,
                    stringResource(Res.string.forgot_confirm),
                    onConfirm,
                    size = DiaryButtonSize.XLarge
                )
            } else {
                DiarySheetButton(stringResource(DsRes.string.ds_close), onDismiss, kind = DiaryButtonKind.Secondary)
            }
        }
    )
}
