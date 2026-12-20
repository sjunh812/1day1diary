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

// 유리에 비치는 글과 그림을 다시 그리지 않도록 한 겹으로 합성
actual fun Modifier.glassContentLayer(enabled: () -> Boolean): Modifier = graphicsLayer {
    compositingStrategy = if (enabled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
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
