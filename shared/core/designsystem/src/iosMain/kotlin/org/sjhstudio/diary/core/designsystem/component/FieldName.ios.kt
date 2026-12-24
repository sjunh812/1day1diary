package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// VoiceOver는 이름과 쓴 글을 따로 읽음
actual fun Modifier.fieldName(name: String, empty: () -> Boolean): Modifier = semantics { contentDescription = name }
