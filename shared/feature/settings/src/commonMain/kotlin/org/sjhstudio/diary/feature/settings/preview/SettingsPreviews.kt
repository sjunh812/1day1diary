package org.sjhstudio.diary.feature.settings.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.LockSettings
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.model.RelockAfter
import org.sjhstudio.diary.core.platform.NotificationChannels
import org.sjhstudio.diary.core.ui.BodyLook
import org.sjhstudio.diary.feature.settings.FontSettingsScreen
import org.sjhstudio.diary.feature.settings.FontUiState
import org.sjhstudio.diary.feature.settings.MoodThemePreviewSheet
import org.sjhstudio.diary.feature.settings.ReminderRow
import org.sjhstudio.diary.feature.settings.ReminderSettingsScreen
import org.sjhstudio.diary.feature.settings.ReminderUiState
import org.sjhstudio.diary.feature.settings.SettingsPane
import org.sjhstudio.diary.feature.settings.SettingsScreen
import org.sjhstudio.diary.feature.settings.SettingsUiState
import org.sjhstudio.diary.feature.settings.TextSizeSettingsScreen

// 설정 목록(S6), 글꼴(G1), 본문 글자 크기(G2), 매일 알림 프리뷰. 테마는 ThemePreviews
// 값은 Figma 화면과 같음

private val sample =
    SettingsUiState(
        settings = AppSettings(font = DiaryFont.NANUM_CHEER, bodyTextSize = BodyTextSize.LARGE, reminderEnabled = true),
        lock = LockSettings(enabled = true, pinMac = "bWFj", pinSalt = "c2FsdA==", relockAfter = RelockAfter.ONE_MINUTE),
        showsMigrationReport = true,
        plan = Plan.FREE,
        reminder = ReminderRow.WRITING
    )

@Composable
private fun SettingsList(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    SettingsScreen(sample, onFont = {
    }, onTextSize = {}, onTheme = {}, onReminder = {}, onLock = {}, onMigrationReport = {}, onLicenses = {})
}

/** 태블릿 두 칸 왼쪽 목록. 오른쪽에 연 줄을 칠함 */
@Preview(name = "S6 설정 · 태블릿 목록 · 글꼴 고름", locale = "ko", widthDp = 360, heightDp = 834)
@Composable
private fun ListPicked() = DiaryTheme(darkTheme = false) {
    SettingsScreen(sample, onFont = {
    }, onTextSize = {}, onTheme = {}, onReminder = {}, onLock = {}, onMigrationReport = {}, onLicenses = {}, selected = SettingsPane.FONT)
}

@Preview(name = "S6 설정 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ListLight() = SettingsList(dark = false)

@Preview(name = "S6 설정 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ListDark() = SettingsList(dark = true)

@Composable
private fun TextSize(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    TextSizeSettingsScreen(BodyTextSize.LARGE, sampleDate = LocalDate(2026, 10, 31), look = BodyLook(DiaryFont.NANUM_CHEER), onSelect = {
    }, onBack = {})
}

@Preview(name = "G2 본문 글자 크기 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TextSizeLight() = TextSize(dark = false)

@Preview(name = "G2 본문 글자 크기 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun TextSizeDark() = TextSize(dark = true)

@Composable
private fun Reminder(dark: Boolean, state: ReminderUiState) = DiaryTheme(darkTheme = dark) {
    ReminderSettingsScreen(
        state,
        timeLabel = "오후 10:00",
        streakTimeLabel = "오후 10:00",
        onEnabledChange = {},
        onStreakEnabledChange = {},
        onTime = {},
        onAllow = {},
        onBack = {}
    )
}

@Preview(name = "R1 매일 알림 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderLight() =
    Reminder(dark = false, ReminderUiState(enabled = true, allowed = NotificationChannels(app = true), loaded = true))

@Preview(name = "R1 매일 알림 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderDark() =
    Reminder(dark = true, ReminderUiState(enabled = true, allowed = NotificationChannels(app = true), loaded = true))

@Preview(name = "R1 매일 알림 · 허용 필요", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderNeedsPermission() =
    Reminder(dark = false, ReminderUiState(enabled = true, allowed = NotificationChannels(app = false), loaded = true))

@Preview(name = "R1 매일 알림 · 연속 알림만 막힘", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderStreakBlocked() =
    Reminder(dark = false, ReminderUiState(enabled = true, allowed = NotificationChannels(app = true, streak = false), loaded = true))

@Preview(name = "R1 매일 알림 · 끔", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderOff() = Reminder(dark = false, ReminderUiState(enabled = false, streakEnabled = false, loaded = true))

@Preview(name = "R1 매일 알림 · 연속 알림만 켬", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ReminderStreakOnly() = Reminder(
    dark = false,
    ReminderUiState(enabled = false, streakEnabled = true, allowed = NotificationChannels(app = true), loaded = true)
)

private val fontSample = FontUiState(settings = AppSettings(font = DiaryFont.NANUM_CHEER))

@Composable
private fun Font(dark: Boolean, state: FontUiState) = DiaryTheme(darkTheme = dark) { FontSettingsScreen(state, onSelect = {}, onBack = {}) }

@Preview(name = "G1 글꼴 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun FontLight() = Font(dark = false, fontSample)

@Preview(name = "G1 글꼴 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun FontDark() = Font(dark = true, fontSample)

@Preview(name = "G1 글꼴 · 받는 중", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun FontDownloading() = Font(dark = false, fontSample.copy(downloading = mapOf(DiaryFont.SEJONG_GEULGGOT to 0.42f)))

@Preview(name = "G5 기분 테마 · 넓은 화면", locale = "ko", widthDp = 1024, heightDp = 720)
@Composable
private fun MoodWidePreview() = DiaryTheme(darkTheme = false) {
    MoodThemePreviewSheet(MoodTheme.CLAY, MoodLook(), true, {}, {}, {})
}

@Preview(name = "G5 기분 테마 · 권한 확인 중", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun MoodPendingPreview() = DiaryTheme(darkTheme = false) {
    MoodThemePreviewSheet(MoodTheme.CLAY, MoodLook(), null, {}, {}, {})
}

@Preview(locale = "ko")
@Composable
private fun MoodApplyPreview() = DiaryTheme(darkTheme = false) {
    MoodThemePreviewSheet(MoodTheme.SHAPE, MoodLook(), false, {}, {}, {})
}

@Preview(locale = "ko")
@Composable
private fun MoodCurrentPreview() = DiaryTheme(darkTheme = false) {
    MoodThemePreviewSheet(MoodTheme.BASIC, MoodLook(), false, {}, {}, {})
}

@Preview(locale = "ko")
@Composable
private fun MoodLockedPreview() = DiaryTheme(darkTheme = true) {
    MoodThemePreviewSheet(MoodTheme.CLAY, MoodLook(), false, {}, {}, {})
}
