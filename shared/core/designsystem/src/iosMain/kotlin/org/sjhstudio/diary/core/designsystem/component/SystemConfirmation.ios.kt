package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertActionStyleDestructive
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert

/** 앱에서만 시스템 확인창을 쓴다. 미리보기에는 창을 띄울 뷰 컨트롤러가 없다. */
@Composable
fun ProvideSystemConfirmation(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalConfirmation provides { SystemConfirmation(it) }, content = content)
}

@Composable
private fun SystemConfirmation(model: Confirmation) {
    val controller = LocalUIViewController.current
    val latest by rememberUpdatedState(model)
    DisposableEffect(controller, model.title, model.message, model.confirm, model.cancel, model.destructive) {
        val alert = UIAlertController.alertControllerWithTitle(model.title, model.message, UIAlertControllerStyleAlert)
        val style = if (model.destructive) UIAlertActionStyleDestructive else UIAlertActionStyleDefault
        alert.addAction(UIAlertAction.actionWithTitle(model.cancel, UIAlertActionStyleCancel) { latest.onCancel() })
        alert.addAction(UIAlertAction.actionWithTitle(model.confirm, style) { latest.onConfirm() })
        controller.presentViewController(alert, animated = true, completion = null)
        // 앱이 잠기거나 화면을 벗어났을 때 이 확인창만 닫는다.
        onDispose {
            if (alert.presentingViewController != null && !alert.isBeingDismissed()) {
                alert.dismissViewControllerAnimated(false, completion = null)
            }
        }
    }
}
