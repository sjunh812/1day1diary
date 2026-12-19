package org.sjhstudio.diary.feature.welcome

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.welcome.resources.Res
import org.sjhstudio.diary.feature.welcome.resources.onboarding_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_backup_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_drive_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_insight_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_journal_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_month_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_next
import org.sjhstudio.diary.feature.welcome.resources.onboarding_skip
import org.sjhstudio.diary.feature.welcome.resources.onboarding_start
import org.sjhstudio.diary.feature.welcome.resources.onboarding_tablet_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_trash_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_updated_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_weather_title

@OptIn(ExperimentalTestApi::class)
class OnboardingScreenUiTest {
    @Test
    fun preview_opens_the_requested_page_and_limits_it_to_the_selected_layout() = runComposeUiTest {
        val wide = mutableStateOf(true)
        var tablet = ""
        var trash = ""
        var start = ""
        var finished = 0
        setContent {
            tablet = stringResource(Res.string.onboarding_tablet_title)
            trash = stringResource(Res.string.onboarding_trash_title)
            start = stringResource(Res.string.onboarding_start)
            DiaryTheme(darkTheme = true) {
                OnboardingScreen(true, { finished++ }, Modifier.requiredWidth(390.dp), initialPage = 5, includeTablet = wide.value)
            }
        }
        onNode(hasText(tablet)).assertExists()
        runOnIdle { wide.value = false }
        waitForIdle()
        onNode(hasText(tablet)).assertDoesNotExist()
        onNode(hasText(trash)).assertExists()
        onNode(hasText(start)).performClick()
        runOnIdle { assertEquals(1, finished) }
    }

    private fun goesThrough(updated: Boolean, wide: Boolean) = runComposeUiTest {
        val width = mutableStateOf(if (wide) 840.dp else 839.dp)
        var next = ""
        var start = ""
        var tablet = ""
        var expected = emptyList<String>()
        var finished = 0
        setContent {
            next = stringResource(Res.string.onboarding_next)
            start = stringResource(Res.string.onboarding_start)
            tablet = stringResource(Res.string.onboarding_tablet_title)
            expected = if (updated) {
                listOf(
                    stringResource(Res.string.onboarding_backup_title),
                    stringResource(Res.string.onboarding_updated_album_title),
                    stringResource(Res.string.onboarding_weather_title),
                    stringResource(Res.string.onboarding_insight_title),
                    stringResource(Res.string.onboarding_trash_title)
                )
            } else {
                listOf(
                    stringResource(Res.string.onboarding_journal_title),
                    stringResource(Res.string.onboarding_album_title),
                    stringResource(Res.string.onboarding_month_title),
                    stringResource(Res.string.onboarding_drive_title)
                )
            }
            DiaryTheme(darkTheme = false) {
                OnboardingScreen(updated, { finished++ }, Modifier.requiredWidth(width.value))
            }
        }
        for (title in expected.dropLast(1)) {
            onNode(hasText(title)).assertExists()
            onNode(hasText(next)).performClick()
            waitForIdle()
        }
        onNode(hasText(expected.last())).assertExists()
        if (wide) {
            onNode(hasText(next)).performClick()
            waitForIdle()
            onNode(hasText(tablet)).assertExists()
            onNode(hasText(start)).assertExists()
            runOnIdle { width.value = 839.dp }
            waitForIdle()
            onNode(hasText(tablet)).assertDoesNotExist()
            onNode(hasText(expected.last())).assertExists()
            onNode(hasText(start)).assertExists()
            runOnIdle { width.value = 840.dp }
            waitForIdle()
            onNode(hasText(next)).performClick()
            waitForIdle()
        } else {
            onNode(hasText(tablet)).assertDoesNotExist()
        }
        onNode(hasText(start)).performClick()
        waitForIdle()
        assertEquals(1, finished)
    }

    @Test
    fun updatedPhone() = goesThrough(updated = true, wide = false)

    @Test
    fun newPhone() = goesThrough(updated = false, wide = false)

    @Test
    fun updatedWide() = goesThrough(updated = true, wide = true)

    @Test
    fun newWide() = goesThrough(updated = false, wide = true)

    @Test
    fun large_text_keeps_title_and_button_in_place() = runComposeUiTest {
        var journal = ""
        var album = ""
        var next = ""
        setContent {
            journal = stringResource(Res.string.onboarding_journal_title)
            album = stringResource(Res.string.onboarding_album_title)
            next = stringResource(Res.string.onboarding_next)
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                DiaryTheme(darkTheme = false) {
                    OnboardingScreen(false, {}, Modifier.requiredSize(320.dp, 560.dp))
                }
            }
        }
        val titleTop = onNode(hasText(journal)).getUnclippedBoundsInRoot().top
        val buttonTop = onNode(hasText(next)).getUnclippedBoundsInRoot().top
        onNode(hasText(next)).performClick()
        waitForIdle()
        assertEquals(titleTop, onNode(hasText(album)).getUnclippedBoundsInRoot().top)
        assertEquals(buttonTop, onNode(hasText(next)).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun skip_finishes_at_once() = runComposeUiTest {
        var skip = ""
        var finished = 0
        setContent {
            skip = stringResource(Res.string.onboarding_skip)
            DiaryTheme(darkTheme = false) { OnboardingScreen(updated = true, onFinish = { finished++ }) }
        }

        onNode(hasText(skip)).performClick().performClick()
        waitForIdle()

        assertEquals(1, finished)
    }
}
