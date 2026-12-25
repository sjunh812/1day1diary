package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.darwin.NSObject

@Composable
internal actual fun rememberMakeFile(viewModel: FileBackupViewModel, made: FileBackupUi.Made?): (name: String) -> Unit {
    val controller = LocalUIViewController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(made) {
        if (made?.choosing != true) return@LaunchedEffect
        // 앱 밖에서 다 만들었으면 돌아온 뒤에 엶. 그 전에 열면 잠금 화면 위에 뜸
        lifecycle.withResumed { }
        val name = controller.choosePlace(made.path)
        if (name == null) viewModel.choosePlace(false) else viewModel.placed(name)
    }
    return { name -> if (made == null) viewModel.make("$name.zip") else viewModel.choosePlace(true) }
}

/**
 * [path]의 파일을 둘 곳을 고르게 하고 둔 이름을 돌려줌. 고르지 않거나 창이 뜨지 못하면 null
 * 사본을 넘겨, 두지 못해도 앱 안의 파일로 다시 고를 수 있음
 * 화면이 잠겨 사라지면 창도 닫음. 두면 잠금을 풀지 않고 일기를 내보낼 수 있음
 */
internal suspend fun UIViewController.choosePlace(path: String): String? {
    // 멈출지 묻던 창이 닫히기 전이면 시스템이 저장 창을 띄우지 않고 알리지도 않음
    while (presentedViewController != null) withFrameNanos {}
    // 멈추기와 겹쳐 지운 파일을 넘기면 시스템이 앱을 끔
    val ready = view.window != null && NSFileManager.defaultManager.fileExistsAtPath(path)
    return if (ready) showPicker(path) else null
}

private suspend fun UIViewController.showPicker(path: String): String? = suspendCancellableCoroutine { continuation ->
    val picker = UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(path)), asCopy = true)
    val choice = PlaceChoice { continuation.resume(it) }
    picker.delegate = choice
    continuation.invokeOnCancellation {
        // UIKit은 delegate를 붙잡지 않아 끝날 때까지 여기서 쥠
        choice.closed = true
        picker.dismissViewControllerAnimated(false, completion = null)
    }
    presentViewController(picker, animated = true, completion = null)
}

private class PlaceChoice(private val onChosen: (String?) -> Unit) :
    NSObject(),
    UIDocumentPickerDelegateProtocol {
    var closed = false

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        choose((didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.lastPathComponent)

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = choose(null)

    private fun choose(name: String?) {
        if (closed) return
        closed = true
        onChosen(name)
    }
}
