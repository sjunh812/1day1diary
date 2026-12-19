package org.sjhstudio.diary.feature.welcome

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.sjhstudio.diary.core.designsystem.theme.DiaryArtSize
import org.sjhstudio.diary.core.ui.DiaryLottie
import org.sjhstudio.diary.feature.welcome.resources.Res

internal enum class OnboardingArt(val file: String, val frames: Int) {
    JOURNAL("onboarding_journal.json", 111),
    ALBUM("onboarding_album.json", 110),
    MONTH("onboarding_month.json", 106),
    BACKUP("onboarding_backup.json", 96),
    WEATHER("onboarding_weather.json", 99),
    INSIGHT("onboarding_insight.json", 109),
    TRASH("onboarding_trash.json", 104),
    TABLET("onboarding_tablet.json", 100)
}

@Composable
internal fun OnboardingIllustration(art: OnboardingArt, active: Boolean, modifier: Modifier = Modifier) {
    DiaryLottie(
        read = { Res.readBytes("files/${art.file}") },
        millis = (art.frames * 1_000 + 15) / 30,
        active = active,
        modifier = modifier.size(DiaryArtSize.width, DiaryArtSize.height)
    )
}
