package org.sjhstudio.diary.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.app.gate.FirstScreenShown
import org.sjhstudio.diary.app.gate.LockGate
import org.sjhstudio.diary.app.gate.MigrationGate
import org.sjhstudio.diary.app.gate.WelcomeGate
import org.sjhstudio.diary.app.navigation.ProvideTabViewModelStores
import org.sjhstudio.diary.app.scaffold.AppScaffold
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.designsystem.component.DiaryActionArea
import org.sjhstudio.diary.core.designsystem.component.DiaryPresentationHost
import org.sjhstudio.diary.core.designsystem.component.LocalDiaryActionArea
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion
import org.sjhstudio.diary.core.designsystem.component.ProvideScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.ThemeMode
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.ui.BodyLook
import org.sjhstudio.diary.core.ui.LocalChosenFont
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.ProvideDiaryImageLoader
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.ui.bodyLook
import org.sjhstudio.diary.core.ui.diaryBodyTypeface
import org.sjhstudio.diary.core.ui.observeReduceMotion
import org.sjhstudio.diary.core.ui.rememberFileFontFamily
import org.sjhstudio.diary.core.ui.rememberThemeBrand

/** 받은 파일이 없으면 선택은 남겨 두고 해당 언어의 기본 글꼴로 표시한다. */
@Composable
fun chosenTypeface(settings: AppSettings): DiaryTypeface? = chosenTypeface(chosenLook(settings, diaryLanguage()))

@Composable
private fun chosenLook(settings: AppSettings, language: String): BodyLook {
    val installer = koinInject<FontInstaller>()
    val changes by installer.changes.collectAsStateWithLifecycle()
    val font = settings.fontFor(language)
    val path by key(font) {
        produceState(installer.knownPath(font.id), changes) {
            value = withContext(Dispatchers.IO) { installer.installedPath(font.id) }
        }
    }
    return settings.bodyLook(language) { path }
}

@Composable
private fun chosenTypeface(look: BodyLook): DiaryTypeface? {
    val installed = rememberFileFontFamily(look.fontPath)
    return diaryBodyTypeface(look.font) { installed }.takeUnless { look.font == DiaryFont.PRETENDARD }
}

/**
 * 안드로이드와 iOS가 같이 띄우는 앱의 뿌리(contracts/app-shell.md 시작 순서 3)
 * `DiaryTheme` → 잠금 관문 → 이전 관문 → 앱 틀 순
 */
@Composable
fun DiaryApp() {
    val thumbnails = koinInject<ThumbnailRepository>()
    ProvideDiaryImageLoader { thumbnails.thumbnail(it.toPath())?.toString() }
    val startup = koinInject<Startup>()
    // 첫 화면 표시는 이 앱 화면의 것. 화면이 사라지면 되돌려 다음 화면도 첫 화면을 기다림
    DisposableEffect(startup) { onDispose(startup::screenGone) }
    val repository = koinInject<SettingsRepository>()
    // 시작 단계에서 읽은 설정으로 첫 프레임부터 화면 모드를 맞춤
    val initial = (startup.state.value as? StartupState.Ready)?.settings ?: AppSettings()
    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = initial)
    val darkTheme =
        when (settings.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    // 요금제는 기기에 남긴 값이라 첫 프레임부터 Plus의 직접 고른 색이 보임
    val plan by koinInject<PlanRepository>().plan.collectAsStateWithLifecycle()
    val brand = rememberThemeBrand(settings.theme, customAllowed = plan.customTheme)
    val language = diaryLanguage()
    SideEffect { repository.fontPreferences.language.value = language }
    val look = chosenLook(settings, language)
    DiaryTheme(darkTheme = darkTheme, typeface = chosenTypeface(look), brand = brand) {
        ApplyPlatformTheme(settings.themeMode, darkTheme)
        val moodLook = settings.moodLook
        val shownMood = remember(moodLook, plan.moodThemes) { ShownMoodLook.of(moodLook, plan.moodThemes) }
        CompositionLocalProvider(
            LocalChosenFont provides look.font,
            LocalMoodLook provides shownMood,
            LocalReduceMotion provides observeReduceMotion(),
            LocalDiaryActionArea provides remember { DiaryActionArea() }
        ) {
            DiaryPresentationHost(darkTheme) {
                ProvideScreenGutter {
                    ProvideTabViewModelStores {
                        LockGate {
                            MigrationGate {
                                // 일기 DB는 이전 관문을 지난 뒤에만 열어 정리와 백업 확인도 여기서 시작
                                val root = koinViewModel<AppRootViewModel>()
                                LifecycleResumeEffect(root) {
                                    root.resumed()
                                    onPauseOrDispose {}
                                }
                                WelcomeGate { modifier ->
                                    FirstScreenShown()
                                    AppScaffold(modifier)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
