package org.sjhstudio.diary.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.AnalyticsEvents
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.ui.BUNDLED_DIARY_FONTS
import org.sjhstudio.diary.core.ui.WhileUiSubscribed
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.core.ui.launchWrite
import org.sjhstudio.diary.core.ui.stateInSafely

/**
 * 글꼴(G1) 상태
 * [settings]는 읽기 전에는 null. 기본 글꼴을 고른 것으로 보였다 바뀌지 않게
 * [installedPaths]는 받아 둔 글꼴 파일, [downloading]은 받는 중인 글꼴과 진행(0~1, 모르면 null)
 * 앱에 넣은 글꼴은 늘 쓸 수 있음
 */
data class FontUiState(
    val settings: AppSettings? = null,
    val installedPaths: Map<DiaryFont, String> = emptyMap(),
    val downloading: Map<DiaryFont, Float?> = emptyMap()
) {
    fun isReady(font: DiaryFont): Boolean = font in BUNDLED_DIARY_FONTS || font in installedPaths
}

/** 받지 못했을 때 한 번 알림 */
enum class FontNotice { Offline, NoSpace, NotFromStore, Failed }

/**
 * 글꼴 고르기
 * 앱에 있거나 받아 둔 글꼴은 바로 바꾸고, 아니면 받은 뒤 바꿈(`docs/design.md` 일기 본문 글꼴)
 * 받지 못하면 쓰던 글꼴을 그대로 둠
 * 받는 동안 다른 글꼴은 그대로 고를 수 있음
 * 화면을 닫으면 이 모델도 사라져 다 받은 뒤에도 바꾸지 않음. 회전이나 잠금은 닫은 것이 아님
 */
class FontSettingsViewModel(
    private val settings: SettingsRepository,
    private val installer: FontInstaller,
    private val telemetry: Telemetry,
    private val readFont: suspend (path: String) -> Unit,
    io: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    // 처음엔 확인해 둔 경로로 그리고, 파일 확인은 화면 스레드 밖에서
    private val installed = MutableStateFlow(installedPaths(installer::knownPath))
    private val downloading = MutableStateFlow<Map<DiaryFont, Float?>>(emptyMap())
    private val notices = Channel<FontNotice>(Channel.BUFFERED)

    /** 마지막으로 누른 글꼴 */
    private var picked: Pair<String, DiaryFont>? = null
    private var applying: Job? = null
    val notice: Flow<FontNotice> = notices.receiveAsFlow()

    init {
        viewModelScope.launchSafely {
            installer.changes.collect {
                installed.value = withContext(io) { installedPaths(installer::installedPath) }
            }
        }
        viewModelScope.launchSafely {
            // 언어를 바꾸면 그 전에 누른 글꼴은 파일만 받음
            settings.fontPreferences.language.collect { language -> if (picked?.first != language) picked = null }
        }
    }

    val state: StateFlow<FontUiState> =
        combine(settings.settings, installed, downloading) { app, paths, progress -> FontUiState(app, paths, progress) }
            .stateInSafely(viewModelScope, WhileUiSubscribed, FontUiState(installedPaths = installed.value))

    /** 현재 언어에서 마지막으로 누른 글꼴만 적용 */
    fun select(language: String, font: DiaryFont) {
        if (font !in DiaryFont.forLanguage(language)) return
        picked = language to font
        if (state.value.isReady(font)) {
            apply(language, font)
            return
        }
        download(font)
    }

    private fun download(font: DiaryFont) {
        if (font in downloading.value) return
        downloading.update { it + (font to null) }
        viewModelScope.launchSafely(onFailure = {
            downloading.update { it - font }
            if (picked == (settings.fontPreferences.language.value to font)) notices.trySend(FontNotice.Failed)
        }) {
            installer.install(font.id).collect { result ->
                when (result) {
                    is FontInstallState.Downloading -> downloading.update { it + (font to result.fraction) }

                    is FontInstallState.Installed -> {
                        downloading.update { it - font }
                        installed.update { it + (font to result.path) }
                        // 받는 동안 다른 글꼴을 골랐으면 그것을 둠
                        val current = settings.fontPreferences.language.value
                        if (current != null && picked == (current to font)) apply(current, font)
                    }

                    is FontInstallState.Failed -> {
                        downloading.update { it - font }
                        if (picked != (settings.fontPreferences.language.value to font)) return@collect
                        notices.send(
                            when (result.reason) {
                                FontInstallState.Reason.Offline -> FontNotice.Offline
                                FontInstallState.Reason.NoSpace -> FontNotice.NoSpace
                                FontInstallState.Reason.NotFromStore -> FontNotice.NotFromStore
                                FontInstallState.Reason.Other -> FontNotice.Failed
                            }
                        )
                    }
                }
            }
        }
    }

    private fun apply(language: String, font: DiaryFont) {
        // 먼저 누른 글꼴이 늦게 읽혀 나중에 누른 글꼴을 덮지 않게
        applying?.cancel()
        applying = viewModelScope.launchWrite {
            // 읽기 전에 바꾸면 앱 글자가 기본 글꼴로 잠깐 보임
            installed.value[font]?.let { readFont(it) }
            settings.fontPreferences.select(language, font)
        }
        // 글꼴 ID만 보냄(contracts/app-shell.md 사용 통계 고정 표)
        telemetry.log(AnalyticsEvents.SETTINGS_CHANGED, mapOf("name" to "font", "value" to font.id))
    }
}

/** 받는 글꼴 가운데 경로를 아는 것 */
private fun installedPaths(path: (String) -> String?): Map<DiaryFont, String> =
    DiaryFont.entries.filter { it !in BUNDLED_DIARY_FONTS }.mapNotNull { font -> path(font.id)?.let { font to it } }.toMap()
