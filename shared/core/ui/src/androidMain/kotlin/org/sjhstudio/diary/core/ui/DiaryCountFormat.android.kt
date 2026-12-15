package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.util.Locale

@Composable
internal actual fun deviceLocaleTag(): String = LocalConfiguration.current.locales[0].toLanguageTag()

internal actual fun systemLocaleTag(): String = Locale.getDefault().toLanguageTag()

internal actual fun localeCountFormat(language: String, device: String): DiaryCountFormat {
    val format =
        NumberFormat.getNumberInstance(Locale.forLanguageTag(formatLocaleTag(language, device))).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 1
        }
    return object : DiaryCountFormat {
        override fun format(value: Long): String = format.format(value)

        override fun decimal(tenths: Long): String = format.format(tenths / TENTHS)
    }
}
