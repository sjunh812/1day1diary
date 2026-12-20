package org.sjhstudio.diary.app.dev

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.dev_album
import org.sjhstudio.diary.app.resources.dev_current
import org.sjhstudio.diary.app.resources.dev_drive
import org.sjhstudio.diary.app.resources.dev_insight
import org.sjhstudio.diary.app.resources.dev_journal
import org.sjhstudio.diary.app.resources.dev_month
import org.sjhstudio.diary.app.resources.dev_new
import org.sjhstudio.diary.app.resources.dev_pages
import org.sjhstudio.diary.app.resources.dev_phone
import org.sjhstudio.diary.app.resources.dev_photos
import org.sjhstudio.diary.app.resources.dev_screen
import org.sjhstudio.diary.app.resources.dev_start
import org.sjhstudio.diary.app.resources.dev_trash
import org.sjhstudio.diary.app.resources.dev_updated
import org.sjhstudio.diary.app.resources.dev_user
import org.sjhstudio.diary.app.resources.dev_weather
import org.sjhstudio.diary.app.resources.dev_wide
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsHeader
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.feature.welcome.OnboardingIllustration
import org.sjhstudio.diary.feature.welcome.OnboardingPage
import org.sjhstudio.diary.feature.welcome.onboardingPages

private val OnboardingPage.label get() = when (this) {
    OnboardingPage.JOURNAL -> Res.string.dev_journal
    OnboardingPage.ALBUM, OnboardingPage.UPDATED_ALBUM -> Res.string.dev_album
    OnboardingPage.MONTH -> Res.string.dev_month
    OnboardingPage.DRIVE -> Res.string.dev_drive
    OnboardingPage.BACKUP -> Res.string.dev_photos
    OnboardingPage.WEATHER -> Res.string.dev_weather
    OnboardingPage.INSIGHT -> Res.string.dev_insight
    OnboardingPage.TRASH -> Res.string.dev_trash
    OnboardingPage.TABLET -> Res.string.dev_wide
}

@Composable
internal fun DevOnboarding(
    updated: Boolean,
    mode: DisplayMode,
    wide: Boolean,
    onUser: (Boolean) -> Unit,
    onMode: (DisplayMode) -> Unit,
    play: (Int) -> Unit
) {
    val pages = onboardingPages(updated, mode.tablet ?: wide)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Options(
                stringResource(Res.string.dev_user),
                listOf(
                    stringResource(Res.string.dev_new),
                    stringResource(Res.string.dev_updated)
                ),
                if (updated) 1 else 0
            ) { onUser(it == 1) }
            Options(
                stringResource(Res.string.dev_screen),
                listOf(
                    stringResource(Res.string.dev_current),
                    stringResource(Res.string.dev_phone),
                    stringResource(Res.string.dev_wide)
                ),
                mode.ordinal
            ) { onMode(DisplayMode.entries[it]) }
            DiarySettingsHeader(stringResource(Res.string.dev_pages))
            pages.forEachIndexed { index, page ->
                key(page) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { play(index) }.padding(
                            horizontal = LocalScreenGutter.current,
                            vertical = DiarySpacing.x2
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompositionLocalProvider(LocalReduceMotion provides true) {
                            OnboardingIllustration(page.art, false, Modifier.size(DiarySpacing.x14, DiarySpacing.x10))
                        }
                        PhraseText(
                            stringResource(page.label),
                            DiaryTheme.typography.body.copy(color = DiaryTheme.colors.textPrimary),
                            Modifier.weight(1f).padding(horizontal = DiarySpacing.x3)
                        )
                        DiaryIcon(
                            DiaryIcons.ChevronRight,
                            contentDescription = null,
                            tint = DiaryTheme.colors.textTertiary,
                            size = DiaryIconSize.i20
                        )
                    }
                }
            }
        }
        DiaryButton(
            stringResource(Res.string.dev_start),
            { play(0) },
            Modifier.fillMaxWidth().padding(
                horizontal = LocalScreenGutter.current,
                vertical = DiarySpacing.x3
            ),
            size = DiaryButtonSize.XLarge
        )
    }
}

@Composable
private fun Options(title: String, labels: List<String>, selected: Int, choose: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(
            horizontal = LocalScreenGutter.current,
            vertical = DiarySpacing.x2
        ),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        PhraseText(
            title,
            DiaryTheme.typography.body.copy(color = DiaryTheme.colors.textSecondary),
            Modifier.widthIn(min = DiarySpacing.x10 * 2).align(Alignment.CenterVertically)
        )
        labels.forEachIndexed { index, label -> DiaryChip(label, index == selected, { choose(index) }, role = Role.RadioButton) }
    }
}
