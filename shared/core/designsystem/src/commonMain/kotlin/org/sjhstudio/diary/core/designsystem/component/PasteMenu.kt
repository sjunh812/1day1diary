package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 입력칸을 길게 누를 때 나오는 메뉴를 지금 글과 클립보드에 맞춤
 * [field]가 받은 Modifier를 입력칸에 이어 붙임
 */
@Composable
expect fun PasteMenu(field: @Composable (Modifier) -> Unit)

/** 닫히는 메뉴를 보이던 자리에 둠. 입력칸의 decorator에서 글 자리 [field]를 감쌈 */
@Composable
expect fun SteadyMenu(field: @Composable () -> Unit)
