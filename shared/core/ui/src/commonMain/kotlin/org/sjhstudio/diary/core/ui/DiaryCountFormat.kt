package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.resources.Res as DesignRes
import org.sjhstudio.diary.core.designsystem.resources.ds_language
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage

internal const val TENTHS = 10.0

/** 화면 언어의 숫자 표기(1,000 · 1.000 · 1 000). 지역은 날짜 형식과 같은 규칙([formatLocaleTag]) */
interface DiaryCountFormat {
    fun format(value: Long): String

    fun format(value: Int): String = format(value.toLong())

    /** 10배로 센 값을 소수 한 자리까지(12 → 1.2 · 1,2). 나누어떨어지면 정수 */
    fun decimal(tenths: Long): String
}

@Composable
fun rememberDiaryCountFormat(): DiaryCountFormat {
    val language = diaryLanguage()
    val device = deviceLocaleTag()
    return remember(language, device) { localeCountFormat(language, device) }
}

@Composable
fun Int.grouped(): String = rememberDiaryCountFormat().format(this)

@Composable
fun Long.grouped(): String = rememberDiaryCountFormat().format(this)

/** 알림·토스트·내보내기처럼 화면 밖에서 만드는 글 */
suspend fun Int.groupedText(): String = localeCountFormat(getString(DesignRes.string.ds_language), systemLocaleTag()).format(this)

/** 기기 언어가 바뀌면 다시 읽음 */
@Composable
internal expect fun deviceLocaleTag(): String

internal expect fun systemLocaleTag(): String

internal expect fun localeCountFormat(language: String, device: String): DiaryCountFormat
