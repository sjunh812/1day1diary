package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.background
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

/**
 * 대화상자(`docs/design.md` 대화상자, M3 Dialog, 토스 UX 가이드)
 * 폭 280~560(M3 대화상자 최소 280, 폭 320 폰에서도 양옆이 남음) · 모서리 28 · 안쪽 24.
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
    val colors = DiaryTheme.colors
    DismissBehindKeyboard()
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .widthIn(min = 280.dp, max = 560.dp)
                    .clip(DiaryShapes.r28)
                    .background(colors.surface)
                    .verticalScroll(rememberScrollState())
                    .padding(DiarySpacing.x6),
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
        ) {
            PhraseText(text = title, style = DiaryTheme.typography.title2.copy(color = colors.textPrimary))
            if (message != null) PhraseText(text = message, style = DiaryTheme.typography.body.copy(color = colors.textSecondary))
            DiaryButtonPair(
                secondary = secondaryLabel ?: stringResource(Res.string.ds_close),
                onSecondary = onSecondary,
                primary = confirmLabel,
                onPrimary = onConfirm,
                modifier = Modifier.padding(top = DiarySpacing.x4),
                primaryKind = if (destructive) DiaryButtonKind.Danger else DiaryButtonKind.Primary
            )
        }
    }
}

/**
 * 내용을 직접 채우는 대화상자 틀. 모서리 28 · 바탕 `surface`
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
        BoxWithConstraints(
            modifier =
                Modifier
                    .then(if (width != null) Modifier.widthIn(max = width).fillMaxWidth() else Modifier.widthIn(min = 280.dp, max = 560.dp))
                    .clip(DiaryShapes.r28)
                    .background(DiaryTheme.colors.surface),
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
