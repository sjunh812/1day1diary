package org.sjhstudio.diary.feature.welcome

import org.jetbrains.compose.resources.StringResource
import org.sjhstudio.diary.feature.welcome.resources.Res
import org.sjhstudio.diary.feature.welcome.resources.onboarding_album_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_backup_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_backup_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_drive_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_drive_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_insight_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_insight_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_journal_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_journal_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_month_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_month_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_tablet_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_tablet_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_trash_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_trash_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_updated_album_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_updated_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_weather_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_weather_title

enum class OnboardingPage(val title: StringResource, val body: StringResource, val art: OnboardingArt) {
    JOURNAL(Res.string.onboarding_journal_title, Res.string.onboarding_journal_body, OnboardingArt.JOURNAL),
    ALBUM(Res.string.onboarding_album_title, Res.string.onboarding_album_body, OnboardingArt.ALBUM),
    MONTH(Res.string.onboarding_month_title, Res.string.onboarding_month_body, OnboardingArt.MONTH),
    DRIVE(Res.string.onboarding_drive_title, Res.string.onboarding_drive_body, OnboardingArt.BACKUP),
    BACKUP(Res.string.onboarding_backup_title, Res.string.onboarding_backup_body, OnboardingArt.BACKUP),
    UPDATED_ALBUM(Res.string.onboarding_updated_album_title, Res.string.onboarding_updated_album_body, OnboardingArt.ALBUM),
    WEATHER(Res.string.onboarding_weather_title, Res.string.onboarding_weather_body, OnboardingArt.WEATHER),
    INSIGHT(Res.string.onboarding_insight_title, Res.string.onboarding_insight_body, OnboardingArt.INSIGHT),
    TRASH(Res.string.onboarding_trash_title, Res.string.onboarding_trash_body, OnboardingArt.TRASH),
    TABLET(Res.string.onboarding_tablet_title, Res.string.onboarding_tablet_body, OnboardingArt.TABLET)
}

private val UpdatedPages =
    listOf(OnboardingPage.BACKUP, OnboardingPage.UPDATED_ALBUM, OnboardingPage.WEATHER, OnboardingPage.INSIGHT, OnboardingPage.TRASH)
private val NewPages = listOf(OnboardingPage.JOURNAL, OnboardingPage.ALBUM, OnboardingPage.MONTH, OnboardingPage.DRIVE)

fun onboardingPages(updated: Boolean, wide: Boolean): List<OnboardingPage> {
    val base = if (updated) UpdatedPages else NewPages
    return if (wide) base + OnboardingPage.TABLET else base
}
