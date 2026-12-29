package org.sjhstudio.diary.feature.settings.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.rememberWidgetSample
import org.sjhstudio.diary.feature.settings.WidgetSettingsScreen
import org.sjhstudio.diary.feature.settings.WidgetSettingsUiState

// 위젯 프리뷰. 네 가지, 추가하는 방법, 큰 글자

@Composable
private fun WidgetSettingsSample(
    kind: WidgetKind = WidgetKind.TODAY,
    dark: Boolean = false,
    style: HomeScreenStyle = HomeScreenStyle.ANDROID,
    guide: Boolean = false,
    size: WidgetSize = WidgetSize.MEDIUM
) = DiaryTheme(darkTheme = dark) {
    WidgetSettingsScreen(
        state = WidgetSettingsUiState(style, canAdd = style == HomeScreenStyle.ANDROID && !guide, kind, size, guide),
        sample = rememberWidgetSample(),
        onKind = {},
        onSize = {},
        onAdd = {},
        onGuideClose = {},
        onBack = {}
    )
}

@Preview(name = "위젯 · 오늘 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TodayLight() = WidgetSettingsSample()

@Preview(name = "위젯 · 오늘 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TodayDark() = WidgetSettingsSample(dark = true)

@Preview(name = "위젯 · 오늘 · 도형 테마", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TodayShape() = CompositionLocalProvider(LocalMoodLook provides ShownMoodLook(MoodTheme.SHAPE)) { WidgetSettingsSample() }

@Preview(name = "위젯 · 오늘 · 4×1 고름", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TodayRow() = WidgetSettingsSample(size = WidgetSize.ROW)

@Preview(name = "위젯 · 연속 기록 · 2×2 고름", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun StreakLight() = WidgetSettingsSample(WidgetKind.STREAK, size = WidgetSize.SMALL)

@Preview(name = "위젯 · 이번 달 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun MonthLight() = WidgetSettingsSample(WidgetKind.MONTH)

@Preview(name = "위젯 · 이번 달 · 4×4 고름 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun MonthLarge() = WidgetSettingsSample(WidgetKind.MONTH, dark = true, size = WidgetSize.LARGE)

@Preview(name = "위젯 · 지난 오늘 · 아이폰", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun MemoryIos() = WidgetSettingsSample(WidgetKind.MEMORY, style = HomeScreenStyle.IOS)

@Preview(name = "위젯 · 추가하는 방법 · 아이폰", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun GuideIos() = WidgetSettingsSample(style = HomeScreenStyle.IOS, guide = true)

@Preview(name = "위젯 · 추가하는 방법 · iOS 17", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun GuideIos17() = WidgetSettingsSample(style = HomeScreenStyle.IOS_17, guide = true)

@Preview(name = "위젯 · 추가하는 방법 · 안드로이드", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun GuideAndroid() = WidgetSettingsSample(guide = true)

@Preview(name = "위젯 · 큰 글자", locale = "ko", widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
private fun LargeText() = WidgetSettingsSample()
