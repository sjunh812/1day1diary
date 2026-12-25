package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.Composable
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.name
import org.sjhstudio.diary.core.platform.saveTarget
import org.sjhstudio.diary.core.ui.rememberSystemDialog

@Composable
internal actual fun rememberMakeFile(viewModel: FileBackupViewModel, made: FileBackupUi.Made?): (name: String) -> Unit {
    val systemDialog = rememberSystemDialog()
    val saver =
        rememberFileSaverLauncher(FileKitDialogSettings.createDefault(), onError = {
            systemDialog.closed()
            viewModel.saveFailed()
        }) { file: PlatformFile? ->
            systemDialog.closed()
            file?.let { picked -> viewModel.write({ picked.name }, picked.saveTarget()) }
        }
    return { name -> systemDialog.open { saver.launch(suggestedName = name, defaultExtension = "zip") } }
}
