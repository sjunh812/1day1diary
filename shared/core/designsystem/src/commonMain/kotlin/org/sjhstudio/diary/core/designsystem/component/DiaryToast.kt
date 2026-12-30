package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

enum class DiaryToastResult { Dismissed, ActionPerformed }

/** 토스트 하나. 앞의 것이 사라져야 다음 것이 뜸 */
class DiaryToastData internal constructor(
    val message: String,
    val actionLabel: String?,
    /** 글 앞 그림(배지 28). 없으면 글만 */
    val leading: (@Composable () -> Unit)?,
    private val continuation: CancellableContinuation<DiaryToastResult>
) {
    internal fun finish(result: DiaryToastResult) {
        if (continuation.isActive) continuation.resume(result)
    }
}

/** 화면 모델이 아니라 화면에서 만들어 [DiaryToastHost]에 넘김 */
@Stable
class DiaryToastState {
    private val mutex = Mutex()

    var current: DiaryToastData? by mutableStateOf(null)
        private set

    suspend fun show(message: String, actionLabel: String? = null, leading: (@Composable () -> Unit)? = null): DiaryToastResult =
        mutex.withLock {
            try {
                suspendCancellableCoroutine { continuation -> current = DiaryToastData(message, actionLabel, leading, continuation) }
            } finally {
                current = null
            }
        }
}

/**
 * 토스트가 뜰 때 낭독기가 읽게 표시할 곳이 글과 버튼 묶음인지, 글인지
 * 안드로이드는 묶음에 달아야 버튼까지 읽고, iOS는 글을 가진 곳에 달아야 읽음. 둘 다 달면 두 번 읽음
 */
internal expect val ANNOUNCES_GROUP: Boolean

/**
 * 토스트(`docs/design.md` 토스트, TDS Toast, SEED Snackbar)
 * 폭 화면 - 40, 최대 400 · 높이 52 · 한 줄 full, 여러 줄 20 · bodyStrong.
 * 버튼이 있으면 5초, 없으면 3초 보이고(TDS Toast), 누르는 동안은 사라지지 않음
 * 기기 접근성의 작업 시간 설정이 더 길면 그만큼 보임(M3 스낵바)
 * 탭과 쓰기 버튼 위에 오도록 부르는 쪽이 자리를 잡음
 */
@Composable
fun DiaryToastHost(state: DiaryToastState, modifier: Modifier = Modifier, reduceMotion: Boolean = LocalReduceMotion.current) {
    val data = state.current
    // 사라지는 동안에도 마지막 글을 그려 페이드가 보이게. 비자마자 그리기를 멈추면 뚝 끊김
    var last by remember { mutableStateOf<DiaryToastData?>(null) }
    SideEffect { if (data != null) last = data }
    // 누름은 그 토스트의 것. 누르던 토스트가 사라지는 사이 다음 것이 와도 넘어가지 않게
    var pressed by remember(data) { mutableStateOf(false) }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data, pressed) {
        if (data == null || pressed) return@LaunchedEffect
        val action = data.actionLabel != null
        val millis = if (action) ACTION_MILLIS else PLAIN_MILLIS
        delay(accessibility?.calculateRecommendedTimeoutMillis(millis, containsText = true, containsControls = action) ?: millis)
        data.finish(DiaryToastResult.Dismissed)
    }
    AnimatedVisibility(
        visible = data != null,
        // 아래에서 조금 올라오며 나타나고, 더 짧게 내려가며 사라짐(iOS·TDS 토스트, M3 스낵바)
        enter =
            if (reduceMotion) {
                EnterTransition.None
            } else {
                fadeIn(tween(DiaryMotion.QUICK_MILLIS, easing = DiaryMotion.decelerate)) +
                    slideInVertically(tween(DiaryMotion.QUICK_MILLIS, easing = DiaryMotion.decelerate)) { it / ENTER_RISE }
            },
        exit =
            if (reduceMotion) {
                ExitTransition.None
            } else {
                fadeOut(tween(DiaryMotion.EXIT_MILLIS)) + slideOutVertically(tween(DiaryMotion.EXIT_MILLIS)) { it / EXIT_DROP }
            },
        modifier = modifier
    ) {
        val shown = data ?: last ?: return@AnimatedVisibility
        val colors = DiaryTheme.colors
        var multiline by remember(shown) { mutableStateOf(false) }
        // 버튼 옆이 좁아 글이 세 줄이 되거나 낱말이 쪼개지면 버튼을 아랫줄로(M3 스낵바)
        var stacked by remember(shown) { mutableStateOf(false) }
        val action = shown.actionLabel
        ToastFrame(
            stacked,
            modifier =
                Modifier
                    .padding(horizontal = DiarySpacing.x5)
                    .widthIn(max = MaxWidth)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(if (multiline || stacked) DiaryShapes.r20 else DiaryShapes.full)
                    .background(if (rememberOpaqueGlass()) colors.toast else colors.toast.copy(alpha = TOAST_OPACITY))
                    .pointerInput(shown) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            pressed = true
                            waitForUpOrCancellation()
                            pressed = false
                        }
                    }
                    .semantics { if (ANNOUNCES_GROUP) liveRegion = LiveRegionMode.Polite }
                    // 버튼은 토스트 높이를 다 써 누르는 곳이 48.
                    // 그래서 위아래 여백은 글에만 주고, 오른쪽은 버튼 안쪽 8만큼 줄임
                    // 앞 그림이 있으면 왼쪽 안쪽 14(TDS Toast 앞 그림 자리)
                    .padding(
                        start = if (shown.leading != null) DiarySpacing.x3_5 else DiarySpacing.x5,
                        end = if (action != null) DiarySpacing.x3 else DiarySpacing.x5
                    )
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2), verticalAlignment = Alignment.CenterVertically) {
                shown.leading?.invoke()
                PhraseText(
                    text = shown.message,
                    semantics = { if (!ANNOUNCES_GROUP) liveRegion = LiveRegionMode.Polite },
                    style = DiaryTheme.typography.bodyStrong.copy(color = colors.onToast),
                    onTextLayout = {
                        multiline = it.lineCount > 1
                        if (action != null && (it.lineCount > MAX_LINES_BESIDE_ACTION || it.splitsWord())) stacked = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = DiarySpacing.x3, bottom = if (stacked) DiarySpacing.x1 else DiarySpacing.x3)
                )
            }
            if (action != null) {
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .heightIn(min = DiarySpacing.minTouchTarget)
                        .widthIn(min = DiarySpacing.minTouchTarget)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                            shown.finish(DiaryToastResult.ActionPerformed)
                        }
                        // 누름 면이 토스트 끝에 닿지 않게 위아래를 조금 안으로
                        .padding(vertical = DiarySpacing.x1_5)
                        .diaryPress(interaction, colors.onToast, DiaryShapes.r10)
                        .padding(horizontal = DiarySpacing.x2),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(text = action, style = DiaryTheme.typography.bodyStrong.copy(color = colors.toastAction))
                }
            }
        }
    }
}

/** 첫째 글, 둘째 버튼(없을 수 있음). 나란히 두고, [stacked]면 버튼을 글 아래 오른쪽에 */
@Composable
private fun ToastFrame(stacked: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Layout(content, modifier) { measurables, constraints ->
        // 글과 버튼 글 사이 16(Figma 토스트): 사이 8 + 버튼 누름 면 안쪽 8
        val gap = DiarySpacing.x2.roundToPx()
        val action = measurables.getOrNull(1)?.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val beside = if (action != null && !stacked) action.width + gap else 0
        val below = if (action != null && stacked) action.height else 0
        val width = constraints.maxWidth
        // 버튼이 아랫줄이면 글 끝도 버튼 글 끝에 맞춤
        val message = measurables[0].measure(Constraints.fixedWidth((width - if (below > 0) gap else beside).coerceAtLeast(0)))
        val height = maxOf(constraints.minHeight, message.height + below, action?.height ?: 0)
        layout(width, height) {
            message.placeRelative(0, (height - below - message.height) / 2)
            action?.placeRelative(width - action.width, if (stacked) height - action.height else (height - action.height) / 2)
        }
    }

private const val MAX_LINES_BESIDE_ACTION = 2

// 태블릿에서도 폰과 같은 크기로 보이게 막음(M3 스낵바 344~672, 안드로이드 태블릿 스낵바 576 안쪽)
private val MaxWidth = 400.dp

// 흰 사진 위에서도 토스트의 동작 글자와 바탕의 명암비가 4.5 이상이어야 함
internal const val TOAST_OPACITY = 0.96f
private const val ACTION_MILLIS = 5_000L
private const val PLAIN_MILLIS = 3_000L

/** 나타날 때 토스트 높이의 1/3만큼 아래에서 올라옴 */
private const val ENTER_RISE = 3

/** 사라질 때 높이의 1/6만큼 내려감 */
private const val EXIT_DROP = 6
