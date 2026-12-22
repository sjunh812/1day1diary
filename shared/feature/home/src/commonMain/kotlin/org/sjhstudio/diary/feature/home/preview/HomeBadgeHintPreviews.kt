package org.sjhstudio.diary.feature.home.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.feature.home.HomeBadgeHint

@Preview(name = "사진 일기 · 홈", locale = "ko", widthDp = 390)
@Composable
private fun PhotoHintLight() = BadgeHintPreview(Badge.PHOTO_ENTRIES, 9, false)

@Preview(name = "사진 일기 · 큰 글자", locale = "ko", widthDp = 320, fontScale = 2f)
@Composable
private fun PhotoHintLarge() = BadgeHintPreview(Badge.PHOTO_ENTRIES, 9, false)

@Preview(name = "사진 일기 · 넓은 화면", locale = "ko", widthDp = 360)
@Composable
private fun PhotoHintPane() = BadgeHintPreview(Badge.PHOTO_ENTRIES, 9, false)

@Preview(name = "사진 일기 · 영어", locale = "en", widthDp = 390)
@Composable
private fun PhotoHint() = BadgeHintPreview(Badge.PHOTO_ENTRIES, 9, false)

@Preview(name = "아끼는 일기 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun FavoriteHint() = BadgeHintPreview(Badge.FAVORITES, 8, true)

@Composable
private fun BadgeHintPreview(badge: Badge, count: Int, dark: Boolean) = DiaryTheme(darkTheme = dark) {
    Box(Modifier.background(DiaryTheme.colors.canvas).padding(horizontal = DiarySpacing.x5)) {
        HomeBadgeHint(BadgeView(BadgeStatus(badge, emptyList(), count, 10), emptyList(), false), onOpen = {}, onDismiss = {})
    }
}
