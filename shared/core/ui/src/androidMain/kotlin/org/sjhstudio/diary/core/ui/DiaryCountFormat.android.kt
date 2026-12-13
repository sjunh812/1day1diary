package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.util.Locale

@Composable
internal actual fun rememberPlatformCountFormat(language: String): DiaryCountFormat {
    val device = LocalConfiguration.current.locales[0].toLanguageTag()
    return remember(language, device) {
        val format = NumberFormat.getIntegerInstance(Locale.forLanguageTag(formatLocaleTag(language, device)))
        DiaryCountFormat { format.format(it) }
    }
}
