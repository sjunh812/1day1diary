package org.sjhstudio.diary.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.File
import okio.Path.Companion.toPath
import org.koin.core.context.GlobalContext
import org.sjhstudio.diary.app.dev.DevSamples
import org.sjhstudio.diary.app.navigation.SettingsKey
import org.sjhstudio.diary.app.scaffold.AppScaffold
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.designsystem.component.DiaryEntryRow
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion
import org.sjhstudio.diary.core.designsystem.component.ProvideScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.ui.DiaryPhotoCell
import org.sjhstudio.diary.core.ui.ProvideDiaryImageLoader
import org.sjhstudio.diary.core.ui.observeReduceMotion
import org.sjhstudio.diary.feature.lock.LockSettingsRoute
import org.sjhstudio.diary.feature.welcome.OnboardingScreen

/**
 * 개발 빌드에만 있는 화면 모음
 * 앱 틀에서 아직 들어갈 길이 없는 화면을 견본 상태로 띄워 Figma와 견줌
 * 일기 DB나 설정은 건드리지 않음
 *
 *   adb shell am start -n org.sjhstudio.diary/.debug.ScreenCatalogActivity --es screen migration_report
 *   화면 이름: migration_report(M5), support_sheet(M5 · 복구 문의), photo_cell(일기 줄 사진 칸, 옮긴 사진으로),
 *   lock_forgot(L3 · 비밀번호를 잊어버렸을 때), lock_settings(L4 잠금 설정), settings(앱 틀의 설정 탭: S6과 G2·G3·L4·M5),
 *   backup_connected(B1 연결됨), backup_rollback(B9 되돌리기), backup_no_space(B10), backup_options(B13), backup_lines(B11 홈 백업 줄)
 * lock_settings와 settings는 실제 설정을 바꿈
 * 에뮬레이터에서 잠금을 켜거나 설정을 바꿔 볼 때 씀
 */
class ScreenCatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val screen = intent.getStringExtra(EXTRA_SCREEN)
        setContent {
            DiaryTheme(darkTheme = isSystemInDarkTheme()) {
                CompositionLocalProvider(LocalReduceMotion provides observeReduceMotion()) {
                    when (screen) {
                        PHOTO_CELL -> PhotoCellSample()
                        LOCK_SETTINGS -> LockSettingsRoute(onBack = ::finish)
                        SETTINGS -> ProvideScreenGutter { AppScaffold(startTab = SettingsKey) }
                        ONBOARDING_NEW, ONBOARDING_UPDATED -> OnboardingScreen(updated = screen == ONBOARDING_UPDATED, onFinish = ::finish)
                        null -> finish()
                        else -> DevSamples.Show(screen, intent.getStringExtra(EXTRA_INTRO), ::finish)
                    }
                }
            }
        }
    }
    companion object {
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_INTRO = "intro"
        const val FEATURE_INTRO = DevSamples.FEATURE_INTRO
        const val PHOTO_CELL = "photo_cell"
        const val LOCK_SETTINGS = "lock_settings"
        const val SETTINGS = "settings"
        const val ONBOARDING_UPDATED = "onboarding_updated"
        const val ONBOARDING_NEW = "onboarding_new"
    }
}

/**
 * 옮긴 사진(`files/media`)으로 일기 줄 사진 칸을 그림
 * 사진 칸은 썸네일만 읽고, 없으면 처음 보일 때 만듦
 * 앱 틀처럼 이미지 로더를 썸네일 저장소에 이음
 */
@Composable
private fun PhotoCellSample() {
    val context = LocalContext.current
    val thumbnails = remember { GlobalContext.get().get<ThumbnailRepository>() }
    ProvideDiaryImageLoader { thumbnails.thumbnail(it.toPath())?.toString() }
    val photos = remember { File(context.filesDir, "media").listFiles().orEmpty().map { it.absolutePath }.sorted() }
    val colors = DiaryTheme.colors
    Column(Modifier.fillMaxSize().background(colors.canvas).systemBarsPadding()) {
        listOf(photos.take(1), photos, photos + null).forEachIndexed { index, cell ->
            DiaryEntryRow(
                weekday = null,
                day = (index + 1).toString(),
                preview = cell.size.toString(),
                dividerAbove = index > 0,
                photo = { DiaryPhotoCell(cell) },
                meta = {}
            )
        }
    }
}
