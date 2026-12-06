package org.sjhstudio.diary.feature.write

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.data.autofill.AutoField
import org.sjhstudio.diary.core.data.autofill.AutoFillFailure
import org.sjhstudio.diary.core.designsystem.component.DiaryLoadingDots
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteLine
import org.sjhstudio.diary.core.designsystem.component.DiaryTip
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.ui.ContextTipBar
import org.sjhstudio.diary.core.ui.LocationAccess
import org.sjhstudio.diary.core.ui.LocationAnswer
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.tip_auto_fill
import org.sjhstudio.diary.feature.write.resources.tip_auto_fill_on
import org.sjhstudio.diary.feature.write.resources.tip_location_needed
import org.sjhstudio.diary.feature.write.resources.tip_location_off
import org.sjhstudio.diary.feature.write.resources.write_auto_allow
import org.sjhstudio.diary.feature.write.resources.write_auto_finding
import org.sjhstudio.diary.feature.write.resources.write_auto_location_off
import org.sjhstudio.diary.feature.write.resources.write_auto_offline
import org.sjhstudio.diary.feature.write.resources.write_auto_permission_needed
import org.sjhstudio.diary.feature.write.resources.write_auto_permission_off
import org.sjhstudio.diary.feature.write.resources.write_auto_retry
import org.sjhstudio.diary.feature.write.resources.write_close
import org.sjhstudio.diary.feature.write.resources.write_place_settings
import org.sjhstudio.diary.feature.write.resources.write_weather_auto
import org.sjhstudio.diary.feature.write.resources.write_weather_failed
import org.sjhstudio.diary.feature.write.resources.write_weather_fetching

/** 찾는 중인 칩 뒤의 점 세 개. 화면 읽기에는 "가져오는 중" */
@Composable
internal fun AutoFindingDots() {
    val finding = stringResource(Res.string.write_auto_finding)
    DiaryLoadingDots(
        DiaryTheme.colors.textSecondary,
        Modifier.semantics { stateDescription = finding },
        animated = !rememberReduceMotion()
    )
}

/**
 * 자동으로 [field]를 채울 때 칩이 톡 하고 들어오게 하는 크기 값
 * 동작 줄이기에서는 움직임 없이 바뀜
 */
@Composable
internal fun rememberAutoPop(field: AutoField, autoFilled: Flow<AutoField>): Animatable<Float, AnimationVector1D> {
    val scale = remember { Animatable(1f) }
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(autoFilled, reduceMotion) {
        autoFilled.collect { filled ->
            if (filled != field || reduceMotion) return@collect
            scale.snapTo(DiaryMotion.POP_FROM)
            scale.animateTo(1f, DiaryMotion.pop())
        }
    }
    return scale
}

/** [rememberAutoPop] 값으로 칩 크기를 바꿈. 그리기 단계에서만 읽어 칩을 다시 구성하지 않음 */
internal fun Modifier.popScale(scale: Animatable<Float, AnimationVector1D>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}

/**
 * 칩 줄 아래 자동 입력 팁
 * 처음 알리기는 앱의 맥락 팁 규칙(한 번, 하루 하나)을 따르고, 권한 꺼짐은 고칠 때까지 하루 한 번 먼저 띄움
 */
@Composable
internal fun AutoTipRow(tip: AutoTip?, location: LocationFix, onTurnOn: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    when (tip) {
        AutoTip.INTRO ->
            ContextTipBar(
                ContextTip.AUTO_FILL,
                stringResource(Res.string.tip_auto_fill),
                modifier,
                action = stringResource(Res.string.tip_auto_fill_on),
                onAction = onTurnOn
            )

        AutoTip.PERMISSION_OFF ->
            DiaryTip(
                stringResource(if (location.canAsk) Res.string.tip_location_needed else Res.string.tip_location_off),
                stringResource(Res.string.write_close),
                onClose = onClose,
                modifier = modifier,
                action = stringResource(if (location.canAsk) Res.string.write_auto_allow else Res.string.write_place_settings),
                onAction = {
                    onClose()
                    if (location.canAsk) location.allow() else location.openSettings(false)
                }
            )

        null -> Unit
    }
}

/**
 * 날씨 시트·옆 칸의 자동 입력 한 줄
 * 가져오는 중, 자동으로 넣은 값, 못 가져온 까닭 가운데 하나
 */
@Composable
internal fun WeatherAutoLine(
    slot: AutoSlot,
    weatherAuto: Boolean,
    onRetry: () -> Unit,
    location: LocationFix,
    modifier: Modifier = Modifier
) {
    when (slot) {
        AutoSlot.Finding ->
            DiaryNoteLine(stringResource(Res.string.write_weather_fetching), modifier, loading = true, animated = !rememberReduceMotion())

        is AutoSlot.Failed -> {
            val fix =
                when (slot.reason) {
                    AutoFillFailure.OFFLINE -> FailureFix(Res.string.write_auto_offline, Res.string.write_auto_retry, onRetry)

                    AutoFillFailure.LOCATION_OFF -> FailureFix(Res.string.write_auto_location_off, Res.string.write_place_settings) {
                        location.openSettings(true)
                    }

                    AutoFillFailure.PERMISSION -> location.permissionFix()

                    AutoFillFailure.NOT_FOUND, AutoFillFailure.FAILED -> FailureFix(
                        Res.string.write_weather_failed,
                        Res.string.write_auto_retry,
                        onRetry
                    )
                }
            DiaryNoteLine(stringResource(fix.text), modifier, action = stringResource(fix.action), onAction = fix.onAction)
        }

        AutoSlot.Idle -> if (weatherAuto) DiaryNoteLine(stringResource(Res.string.write_weather_auto), modifier)
    }
}

/**
 * 위치 권한이 없을 때 고치는 길
 * "이번만 허용"·"한 번 허용"이 끝난 권한은 꺼진 게 아니라 다시 물을 수 있어 앱 안에서 바로 허용함
 * 다시 물을 수 없으면 설정을 엶
 */
@Immutable
internal class LocationFix(val canAsk: Boolean, val allow: () -> Unit, val openSettings: (locationOff: Boolean) -> Unit) {
    fun permissionFix(): FailureFix = if (canAsk) {
        FailureFix(Res.string.write_auto_permission_needed, Res.string.write_auto_allow, allow)
    } else {
        FailureFix(Res.string.write_auto_permission_off, Res.string.write_place_settings) { openSettings(false) }
    }
}

/**
 * [LocationFix]를 만듦. 허용 창의 답이 오면 [onAnswer]로 팁과 빈 칸을 다시 맞춤
 * 창을 띄울 수 없었으면 설정을 엶
 */
@Composable
internal fun rememberLocationFix(access: LocationAccess, onAnswer: () -> Unit): LocationFix {
    val canAsk = !access.cannotAsk()
    val notify by rememberUpdatedState(onAnswer)
    return remember(access, canAsk) {
        LocationFix(
            canAsk,
            allow = {
                access.request { result ->
                    if (result == LocationAnswer.BLOCKED) access.openSettings(false)
                    notify()
                }
            },
            openSettings = access::openSettings
        )
    }
}

/** 못 가져온 까닭 한 줄과 그 뒤 버튼 */
internal class FailureFix(val text: StringResource, val action: StringResource, val onAction: () -> Unit)
