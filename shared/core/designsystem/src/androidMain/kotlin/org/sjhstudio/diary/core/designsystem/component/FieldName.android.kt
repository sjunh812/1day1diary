package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// 글이 있을 때도 이름을 두면 TalkBack이 글자·낱말 단위로 쓴 글이 아니라 이름을 훑음
actual fun Modifier.fieldName(name: String, empty: () -> Boolean): Modifier = semantics { if (empty()) contentDescription = name }
