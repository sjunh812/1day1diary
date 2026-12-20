package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceTransparencyEnabled
import platform.UIKit.UIAccessibilityReduceTransparencyStatusDidChangeNotification

@Composable
internal actual fun observeOpaqueGlass(): Boolean {
    var reduced by remember { mutableStateOf(UIAccessibilityIsReduceTransparencyEnabled()) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val observer =
            center.addObserverForName(UIAccessibilityReduceTransparencyStatusDidChangeNotification, null, NSOperationQueue.mainQueue) {
                reduced = UIAccessibilityIsReduceTransparencyEnabled()
            }
        onDispose { center.removeObserver(observer) }
    }
    return reduced
}

actual fun Modifier.glassContentLayer(enabled: () -> Boolean): Modifier = this

// iOS에서는 시스템이 확인창 뒤의 밝기를 정한다.
@Composable
internal actual fun ApplyDialogDim(amount: Float) = Unit
