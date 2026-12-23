package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

// 파일 주소를 넘겨 "파일에 저장"·메일 첨부에 이름이 그대로 감
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberShareFile(): suspend (path: String, mimeType: String) -> Boolean {
    val controller = LocalUIViewController.current
    return remember(controller) {
        { path, _ ->
            val sheet = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(path)), applicationActivities = null)
            // iPad는 띄울 자리가 있어야 함
            sheet.popoverPresentationController?.sourceView = controller.view
            sheet.popoverPresentationController?.sourceRect =
                controller.view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
            controller.presentViewController(sheet, animated = true, completion = null)
            true
        }
    }
}
