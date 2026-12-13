package org.sjhstudio.diary.core.ui.badge

/** 배지 공유 꼴. 카드는 배지 색 바탕, 스티커는 바탕 없는 PNG */
enum class BadgeShareStyle(val heightPerWidth: Float) {
    Card(STORY_HEIGHT / STORY_WIDTH),
    Sticker(1f)
}

// 스토리 9:16
private const val STORY_WIDTH = 9f
private const val STORY_HEIGHT = 16f
