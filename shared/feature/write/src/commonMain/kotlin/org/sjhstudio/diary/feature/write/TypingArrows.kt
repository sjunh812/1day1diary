package org.sjhstudio.diary.feature.write

import androidx.compose.ui.Modifier

/**
 * 옛 입력칸(값을 넘기는 BasicTextField)에서 연결한 키보드 방향키로 커서를 옮기게 함
 * 서식 편집기가 옛 입력칸을 써서 둠. 새 입력칸(TextFieldState)은 필요 없음
 * 입력칸 modifier 맨 앞에 붙임
 */
internal expect fun Modifier.typingArrows(): Modifier
