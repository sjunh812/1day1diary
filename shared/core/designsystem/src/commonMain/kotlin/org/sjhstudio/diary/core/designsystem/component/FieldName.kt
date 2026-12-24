package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.Modifier

/** 낭독기가 읽을 입력칸 이름. [empty]는 쓴 글이 없는지 */
expect fun Modifier.fieldName(name: String, empty: () -> Boolean): Modifier
