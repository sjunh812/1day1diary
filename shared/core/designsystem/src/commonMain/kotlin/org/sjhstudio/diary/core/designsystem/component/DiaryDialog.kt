package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.ds_cancel
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryRadius
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LightDialogButton
import org.sjhstudio.diary.core.designsystem.theme.LightDialogTint
import org.sjhstudio.diary.core.designsystem.theme.LightSheetPanel
import org.sjhstudio.diary.core.designsystem.theme.LocalDiaryColors

/**
 * 대화상자(`docs/design.md` 대화상자, M3 Dialog, 토스 UX 가이드)
 * 폭 290 · 모서리 28 · 제목과 본문은 글이 시작되는 쪽에 맞춘다.
 * 왼쪽 버튼은 기본 "닫기", 오른쪽이 하려는 일
 * 왼쪽에 다른 일을 두면 [secondaryLabel]·[onSecondary]. 바깥을 누르거나 뒤로 가면 [onDismiss]
 * 큰 글자나 낮은 화면에서 넘치면 스크롤해 버튼에 닿음
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    destructive: Boolean = false,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = onDismiss
) {
    DismissBehindKeyboard()
    val secondary = secondaryLabel ?: stringResource(if (destructive) Res.string.ds_cancel else Res.string.ds_close)
    val present = LocalConfirmation.current
    // 광고 안내처럼 왼쪽 버튼과 바깥을 누른 결과가 다르면 취소 버튼으로 바꿀 수 없다.
    if (present != null && secondaryLabel == null) {
        present(Confirmation(title, message, confirmLabel, secondary, destructive, onConfirm, onSecondary))
        return
    }
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
        DialogSurface { surface ->
            val colors = DiaryTheme.colors
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 290.dp).fillMaxWidth()
                        .then(surface)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = DiarySpacing.x4).padding(top = DiarySpacing.x6, bottom = DiarySpacing.x4),
                verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
            ) {
                PhraseText(
                    text = title,
                    style = DiaryTheme.typography.headline.copy(color = colors.textPrimary, textAlign = TextAlign.Start),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = DiarySpacing.x3)
                )
                if (message != null) {
                    PhraseText(
                        text = message,
                        style = DiaryTheme.typography.body.copy(color = colors.textSecondary, textAlign = TextAlign.Start),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = DiarySpacing.x3)
                    )
                }
                DiaryButtonPair(
                    secondary = secondary,
                    onSecondary = onSecondary,
                    primary = confirmLabel,
                    onPrimary = onConfirm,
                    modifier = Modifier.padding(top = DiarySpacing.x4),
                    primaryKind = if (destructive) DiaryButtonKind.DangerSecondary else DiaryButtonKind.Primary
                )
            }
        }
    }
}

/**
 * 내용을 직접 채우는 대화상자 틀. 모서리 28 · 유리 바탕
 * [width]를 주면 그 폭까지 채우고(기념일 카드 342), 없으면 내용 폭(280~560)
 * 안쪽 여백과 버튼은 내용이 정함. 넘치면 스크롤
 * [content]는 틀이 보일 수 있는 높이를 받음. 기념일 카드가 그림을 줄여 한 화면에 맞출 때 씀
 * 그 높이는 위아래 시스템 막대 안쪽에서 24씩 비운 값(MDC 대화상자 좌우 여백 24)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryDialogFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    content: @Composable ColumnScope.(maxHeight: Dp) -> Unit
) {
    DismissBehindKeyboard()
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
        DialogSurface { surface ->
            val bounds = if (width != null) {
                Modifier.widthIn(max = width).fillMaxWidth()
            } else {
                Modifier.widthIn(min = 280.dp, max = 560.dp)
            }
            BoxWithConstraints(
                modifier = bounds.then(surface),
                propagateMinConstraints = true
            ) {
                // 여백은 틀 밖에 두어 카드 밖을 누르면 닫힘
                val bars = WindowInsets.safeDrawing
                val density = LocalDensity.current
                val edges = with(density) { (bars.getTop(this) + bars.getBottom(this)).toDp() }
                val visible = maxHeight - edges - DiarySpacing.x6 * 2
                Column(Modifier.verticalScroll(rememberScrollState())) { content(visible) }
            }
        }
    }
}

// 확인창은 시트 위에도 뜬다. 같은 흐림 효과에 중성 회색을 섞어 흰 화면에서도 버튼과 바탕을 구분한다.
@Composable
private fun DialogSurface(content: @Composable (Modifier) -> Unit) {
    val base = DiaryTheme.colors
    val glass = if (rememberOpaqueGlass()) null else LocalWindowGlass.current
    val colors = remember(base, glass) { if (glass == null) base else base.dialogColors(glass.dark) }
    ApplyDialogDim(colors.scrim.alpha)
    val surface = Modifier.modalGlass(glass, DiaryRadius.r28, base.dialogTint(glass?.dark == true))
    CompositionLocalProvider(LocalButtonSurface provides ButtonSurface.Dialog, LocalDiaryColors provides colors) {
        content(surface)
    }
}

@Composable
internal expect fun ApplyDialogDim(amount: Float)

internal fun DiaryColors.dialogTint(dark: Boolean) = if (dark) sheetTint(true) else LightDialogTint

internal fun DiaryColors.dialogColors(dark: Boolean): DiaryColors = sheetColors(dark).copy(
    sunken = if (dark) raised else LightDialogButton,
    celebrationArt = if (dark) {
        accentText.copy(alpha = 0.08f).compositeOver(raised)
    } else {
        selected.copy(alpha = 0.6f).compositeOver(LightSheetPanel)
    }
)
