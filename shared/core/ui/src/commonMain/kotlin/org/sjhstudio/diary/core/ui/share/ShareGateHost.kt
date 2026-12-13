package org.sjhstudio.diary.core.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiarySheetTextButton
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.rememberShareImage
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.share_failed
import org.sjhstudio.diary.core.ui.resources.share_remove_ads
import org.sjhstudio.diary.core.ui.resources.share_reward_body
import org.sjhstudio.diary.core.ui.resources.share_reward_cancel
import org.sjhstudio.diary.core.ui.resources.share_reward_title
import org.sjhstudio.diary.core.ui.resources.share_reward_watch

/**
 * [gate]의 차례를 화면에 그림. 공유 차례면 [layer]를 그림으로 담아 공유 창을 엶
 * [adFreeSheet]는 앱 틀이 넘기는 광고 제거 시트("영상 보고 하루만 없애기" 없이)
 * [askConsent]는 광고 동의 창 자리. 광고를 받는 동안만 원함
 * 그림을 못 만들면 [showText]로 알림
 */
@Composable
fun ShareGateHost(
    gate: ShareGate,
    layer: GraphicsLayer,
    adFreeSheet: @Composable (onDismiss: () -> Unit) -> Unit,
    askConsent: @Composable () -> Unit,
    showText: (String) -> Unit
) {
    val state by gate.state.collectAsStateWithLifecycle()
    val shareImage = rememberShareImage()
    val notify by rememberUpdatedState(showText)
    val failed = stringResource(Res.string.share_failed)
    // 공유 요청이 상태라 그림을 담는 중 화면이 다시 만들어져도 새 화면이 이어서 엶
    LaunchedEffect(state.sharing, layer) {
        if (!state.sharing) return@LaunchedEffect
        // 그림을 담지 못해도(메모리 부족 등) 앱을 끄지 않고 알림
        var opened = false
        launchSafely(onFailure = { notify(failed) }) {
            opened = shareImage(layer.toImageBitmap())
            if (!opened) notify(failed)
        }.join()
        gate.shareOpened(opened)
    }
    ShareGateSheets(gate, adFreeSheet, askConsent)
}

/** 광고를 받는 동안의 동의 창, 광고 안내 시트, 광고 제거 시트 */
@Composable
internal fun ShareGateSheets(
    gate: ShareGate,
    adFreeSheet: @Composable (onDismiss: () -> Unit) -> Unit,
    askConsent: @Composable () -> Unit
) {
    val state by gate.state.collectAsStateWithLifecycle()
    if (state.preparing) askConsent()
    if (state.rewardSheet) RewardSheet(state.watching, gate::cancelReward, gate::watch, gate::removeAds)
    if (state.adFreeSheet) adFreeSheet(gate::adFreeClosed)
}

/** 무료 사용자의 광고 안내 시트(Figma "광고 안내 시트") */
@Composable
internal fun RewardSheet(watching: Boolean, onCancel: () -> Unit, onWatch: () -> Unit, onRemoveAds: () -> Unit) {
    DiaryBottomSheet(
        onCancel,
        title = stringResource(Res.string.share_reward_title),
        description = stringResource(Res.string.share_reward_body)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
            DiaryButtonPair(
                secondary = stringResource(Res.string.share_reward_cancel),
                onSecondary = onCancel,
                primary = stringResource(Res.string.share_reward_watch),
                onPrimary = onWatch,
                size = DiaryButtonSize.XLarge,
                primaryLoading = watching
            )
            DiarySheetTextButton(
                stringResource(Res.string.share_remove_ads),
                onRemoveAds,
                Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
