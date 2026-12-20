package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 하단 탭·레일 한 칸. 고른 칸은 [selectedIcon](채운 아이콘)을 씀
 * [dot]은 새 소식 점(테마 색, M3 작은 배지 6)과 화면 읽기가 읽을 뜻. null이면 점 없음
 */
data class DiaryNavItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val dot: String? = null)
