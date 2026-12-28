package org.sjhstudio.diary.feature.welcome.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.feature.welcome.FeatureIntroSheet

@Preview(name = "새 기능 안내 · 기분 테마", locale = "ko")
@Composable
private fun MoodThemesLight() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.MOOD_THEMES, {}, {}) }

@Preview(name = "새 기능 안내 · 기분 테마 · 다크", locale = "ko")
@Composable
private fun MoodThemesDark() = DiaryTheme(darkTheme = true) { FeatureIntroSheet(FeatureIntro.MOOD_THEMES, {}, {}) }

@Preview(name = "새 기능 안내 · 큰 글자", locale = "ko", fontScale = 2f)
@Composable
private fun MoodThemesLargeText() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.MOOD_THEMES, {}, {}) }

@Preview(name = "새 기능 안내 · 태블릿", locale = "ko", widthDp = 1194, heightDp = 834)
@Composable
private fun MoodThemesTablet() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.MOOD_THEMES, {}, {}) }

@Preview(name = "새 기능 안내 · 내보내기", locale = "ko")
@Composable
private fun ExportLight() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.EXPORT, {}, {}) }

@Preview(name = "새 기능 안내 · 내보내기 · 다크", locale = "ko")
@Composable
private fun ExportDark() = DiaryTheme(darkTheme = true) { FeatureIntroSheet(FeatureIntro.EXPORT, {}, {}) }

@Preview(name = "새 기능 안내 · 내보내기 · 큰 글자", locale = "ko", fontScale = 2f)
@Composable
private fun ExportLargeText() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.EXPORT, {}, {}) }

@Preview(name = "새 기능 안내 · 내보내기 · 태블릿", locale = "ko", widthDp = 1194, heightDp = 834)
@Composable
private fun ExportTablet() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.EXPORT, {}, {}) }

@Preview(name = "새 기능 안내 · 위젯", locale = "ko")
@Composable
private fun WidgetsLight() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.WIDGETS, {}, {}) }

@Preview(name = "새 기능 안내 · 위젯 · 다크", locale = "ko")
@Composable
private fun WidgetsDark() = DiaryTheme(darkTheme = true) { FeatureIntroSheet(FeatureIntro.WIDGETS, {}, {}) }

@Preview(name = "새 기능 안내 · 위젯 · 큰 글자", locale = "ko", fontScale = 2f)
@Composable
private fun WidgetsLargeText() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.WIDGETS, {}, {}) }

@Preview(name = "새 기능 안내 · 위젯 · 태블릿", locale = "ko", widthDp = 1194, heightDp = 834)
@Composable
private fun WidgetsTablet() = DiaryTheme(darkTheme = false) { FeatureIntroSheet(FeatureIntro.WIDGETS, {}, {}) }
