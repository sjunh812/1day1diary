package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage

/** 정수를 화면 언어의 자릿수 묶음으로(1,000 · 1.000 · 1 000). 지역은 날짜 형식과 같은 규칙([formatLocaleTag]) */
fun interface DiaryCountFormat {
    fun format(value: Int): String
}

@Composable
fun rememberDiaryCountFormat(): DiaryCountFormat = rememberPlatformCountFormat(diaryLanguage())

@Composable
internal expect fun rememberPlatformCountFormat(language: String): DiaryCountFormat
