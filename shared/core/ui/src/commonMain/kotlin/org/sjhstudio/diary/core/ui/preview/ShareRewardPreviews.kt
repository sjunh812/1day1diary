package org.sjhstudio.diary.core.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.ui.share.RewardSheet

@Composable
private fun Sample(dark: Boolean, watching: Boolean = false) = DiaryTheme(darkTheme = dark) {
    Box(Modifier.fillMaxSize().background(DiaryTheme.colors.canvas)) {
        RewardSheet(watching, onCancel = {}, onWatch = {}, onRemoveAds = {})
    }
}

@Preview(name = "공유 광고 안내 시트 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun RewardLight() = Sample(dark = false)

@Preview(name = "공유 광고 안내 시트 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun RewardDark() = Sample(dark = true)

@Preview(name = "공유 광고 안내 시트 · 광고 여는 중", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun RewardWatching() = Sample(dark = false, watching = true)
