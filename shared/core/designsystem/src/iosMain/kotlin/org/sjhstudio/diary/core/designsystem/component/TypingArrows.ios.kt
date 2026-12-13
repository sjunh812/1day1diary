package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.Modifier

// iOS 입력칸은 방향키로 초점을 옮기지 않음
actual fun Modifier.typingArrows(): Modifier = this
