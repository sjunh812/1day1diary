package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import org.sjhstudio.diary.core.model.DiaryFont

/** 사용자가 고른 글꼴. 앱 글자 밖(iOS 광고 카드, 내보내기 견본)도 같은 값을 씀 */
val LocalChosenFont = staticCompositionLocalOf { DiaryFont.DEFAULT }
