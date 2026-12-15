package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier

@Composable
internal actual fun rememberPlatformCountFormat(language: String): DiaryCountFormat {
    val device = NSLocale.currentLocale.localeIdentifier
    return remember(language, device) {
        val tag = formatLocaleTag(language, device)
        // 기기 언어와 같으면 기기 지역의 자릿수 묶음까지 따름(날짜 형식과 같음)
        val format =
            NSNumberFormatter().apply {
                numberStyle = NSNumberFormatterDecimalStyle
                locale = NSLocale(localeIdentifier = if (tag == languageTag(device)) device else tag)
            }
        DiaryCountFormat { format.stringFromNumber(NSNumber(int = it)) ?: it.toString() }
    }
}
