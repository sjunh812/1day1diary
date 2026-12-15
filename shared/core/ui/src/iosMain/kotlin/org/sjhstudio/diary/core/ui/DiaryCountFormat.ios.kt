package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier

@Composable
internal actual fun deviceLocaleTag(): String = systemLocaleTag()

internal actual fun systemLocaleTag(): String = NSLocale.currentLocale.localeIdentifier

internal actual fun localeCountFormat(language: String, device: String): DiaryCountFormat {
    val tag = formatLocaleTag(language, device)
    // 기기 언어와 같으면 기기 지역의 자릿수 묶음까지 따름(날짜 형식과 같음)
    val format =
        NSNumberFormatter().apply {
            numberStyle = NSNumberFormatterDecimalStyle
            locale = NSLocale(localeIdentifier = if (tag == languageTag(device)) device else tag)
            minimumFractionDigits = 0u
            maximumFractionDigits = 1u
        }
    return object : DiaryCountFormat {
        override fun format(value: Long): String = format.stringFromNumber(NSNumber(longLong = value)) ?: value.toString()

        override fun decimal(tenths: Long): String = (tenths / TENTHS).let {
            format.stringFromNumber(NSNumber(double = it)) ?: it.toString()
        }
    }
}
