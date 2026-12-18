package org.sjhstudio.diary.core.designsystem.component

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

// Android 12 이하는 흐림이 없거나 원본 글자가 비쳐 보임. 투명 효과를 끄는 공개 설정은 없음
@Composable
internal actual fun observeOpaqueGlass(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU

// 시트 뒤의 유리 칩을 매 프레임 다시 그리지 않도록 상단 바만 한 겹으로 합침
actual fun Modifier.glassBarLayer(covered: () -> Boolean): Modifier = graphicsLayer {
    compositingStrategy = if (covered()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}

@Composable
internal actual fun ApplyDialogDim(amount: Float) {
    val window = (LocalView.current.parent as DialogWindowProvider).window
    DisposableEffect(window, amount) {
        val previous = window.attributes.dimAmount
        window.setDimAmount(amount)
        onDispose { window.setDimAmount(previous) }
    }
}
