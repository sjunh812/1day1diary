package org.sjhstudio.diary.app.font

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.ui.BUNDLED_DIARY_FONTS

/** 이전·복원한 기존 글꼴 6종만 자동으로 받고 신규 글꼴은 직접 선택할 때까지 대기 */
class ChosenFontDownload(
    private val settings: SettingsRepository,
    private val installer: FontInstaller,
    private val scope: CoroutineScope
) {
    fun start() {
        scope.launch {
            installer.removeExcept(DiaryFont.entries.mapTo(HashSet()) { it.id })
            // 기존 6종만 자동 복구한다. 신규 파일은 복원 후에도 사용자가 받기를 눌러야 한다.
            combine(settings.settings, settings.fontPreferences.language) { app, language ->
                language?.let(app::fontFor)?.takeIf { it in DiaryFont.forLanguage("en") }
            }.distinctUntilChanged().collectLatest { font ->
                if (font == null || font in BUNDLED_DIARY_FONTS || installer.installedPath(font.id) != null) return@collectLatest
                installer.install(font.id).takeWhile { it is FontInstallState.Downloading }.collect {}
            }
        }
    }
}
