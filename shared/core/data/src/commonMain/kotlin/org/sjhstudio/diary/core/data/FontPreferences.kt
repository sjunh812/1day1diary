package org.sjhstudio.diary.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont

/** 현재 앱 언어는 실행 중에만 쓰고, 언어별로 고른 글꼴만 설정에 저장한다. */
class FontPreferences(private val update: suspend ((AppSettings) -> AppSettings) -> Unit) {
    val language = MutableStateFlow<String?>(null)

    suspend fun select(language: String, font: DiaryFont) = update { it.withFont(language, font) }

    suspend fun restore(legacy: DiaryFont?, choices: Map<String, DiaryFont>, replace: Boolean) =
        update { it.restoreFonts(legacy, choices, replace) }
}
