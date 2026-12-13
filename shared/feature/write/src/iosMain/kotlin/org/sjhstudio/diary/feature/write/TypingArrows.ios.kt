package org.sjhstudio.diary.feature.write

import androidx.compose.ui.Modifier

// iOS 입력칸은 방향키로 초점을 옮기지 않음
internal actual fun Modifier.typingArrows(): Modifier = this
