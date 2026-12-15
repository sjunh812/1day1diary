package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FormatsTest {
    private val english = localeCountFormat("en", "en-US")
    private val german = localeCountFormat("de", "de-DE")

    @Test
    fun grouping() {
        assertEquals(
            listOf("0", "999", "1,284", "12,345", "1,000,000"),
            listOf(0, 999, 1284, 12345, 1_000_000).map { english.format(it) }
        )
    }

    @Test
    fun grouping_and_decimals_follow_the_screen_language() {
        assertEquals("1.234.567", german.format(1_234_567))
        assertEquals("1,2", german.decimal(12))
        assertEquals("1,284", localeCountFormat("ko", "ko-KR").format(1284))
        assertEquals("1,2", localeCountFormat("pt", "pt-BR").decimal(12))
        // 프랑스어의 묶음 공백은 운영체제 판에 따라 U+00A0과 U+202F로 갈림
        val french = localeCountFormat("fr", "fr-FR").format(12_345)
        assertTrue(Regex("12[\\u00A0\\u202F]345").matches(french), french)
    }

    /** 기기 언어와 화면 언어가 다르면 화면 언어의 표기 */
    @Test
    fun another_device_language_does_not_change_the_numbers() {
        assertEquals("1,284", localeCountFormat("en", "it-IT").format(1284))
        assertEquals("1.2", localeCountFormat("en", "de-DE").decimal(12))
    }

    @Test
    fun a_whole_value_drops_the_decimal() {
        assertEquals("10", english.decimal(100))
        assertEquals("9,999", english.decimal(99_990))
    }

    @Test
    fun bytes() {
        assertEquals(ByteSize(10, ByteUnit.KB), byteSize(1))
        assertEquals(ByteSize(6_370, ByteUnit.KB), byteSize(636_535))
        assertEquals(ByteSize(10, ByteUnit.MB), byteSize(999_500))
        assertEquals(ByteSize(12, ByteUnit.MB), byteSize(1_150_000))
        assertEquals(ByteSize(100, ByteUnit.MB), byteSize(9_950_000))
        assertEquals(ByteSize(8_500, ByteUnit.MB), byteSize(850_000_000))
        assertEquals(ByteSize(10, ByteUnit.GB), byteSize(999_500_000))
        assertEquals(ByteSize(12, ByteUnit.GB), byteSize(1_150_000_000))
    }
}
