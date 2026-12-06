package org.sjhstudio.diary.core.ui.streak

import androidx.compose.ui.unit.Dp
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize

/**
 * 공유 이미지 비율. 세로/가로
 * [frame]은 그리는 기준 폭, [side]는 좌우 여백. 두 비율 모두 저장 이미지에서 좌우 120px
 */
enum class ShareRatio(val heightPerWidth: Float, val frame: Dp, val side: Dp) {
    /** 9:16, 인스타그램 스토리 1080×1920 */
    Story(STORY_HEIGHT / STORY_WIDTH, DiaryStreakSize.shareFrame, DiarySpacing.x6),

    /** 1:1, 피드 */
    Square(1f, DiaryStreakSize.shareFrameSquare, DiarySpacing.x8)
}

private const val STORY_WIDTH = 9f
private const val STORY_HEIGHT = 16f
