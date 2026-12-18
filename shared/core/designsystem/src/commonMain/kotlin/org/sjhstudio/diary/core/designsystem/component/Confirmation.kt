package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

internal class Confirmation(
    val title: String,
    val message: String?,
    val confirm: String,
    val cancel: String,
    val destructive: Boolean,
    val onConfirm: () -> Unit,
    val onCancel: () -> Unit
)

internal val LocalConfirmation = staticCompositionLocalOf<(@Composable (Confirmation) -> Unit)?> { null }
