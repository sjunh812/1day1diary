package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.Modifier

/**
 * 연결한 키보드의 방향키로 입력칸 안 커서를 옮기게 함
 * 입력칸(BasicTextField)의 modifier 맨 앞에 붙임
 */
expect fun Modifier.typingArrows(): Modifier
