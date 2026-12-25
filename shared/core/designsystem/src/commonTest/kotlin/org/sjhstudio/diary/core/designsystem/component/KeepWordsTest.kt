package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class KeepWordsTest {
    private fun breakable(text: String): List<String> = keepWords(text).split(' ').map { it.replace("⁠", "") }

    @Test
    fun narrow_hint_can_wrap_before_the_count_without_splitting_the_unit() {
        val text = AnnotatedString("일기가 9편이에요")
        val wrapped = keepWords(text, allowBreakBeforeCount = true)
        assertEquals(listOf(keepWords("일기가"), keepWords("9편이에요")), wrapped.text.split(' '))
    }

    @Test
    fun breaksOnlyAtSpaces() {
        assertEquals(listOf("이", "휴대폰에만", "있어요"), breakable("이 휴대폰에만 있어요"))
        assertEquals("휴⁠대⁠폰", keepWords("휴대폰"))
    }

    // "사진 5,002 / 장이"처럼 숫자와 단위가 끊겼음
    @Test
    fun keepsNumberWithItsUnit() {
        assertEquals("5,002⁠장⁠이", keepWords("5,002장이"))
        assertEquals("요⁠.", keepWords("요."))
    }

    // "사진 / 5,003장이"처럼 낱말과 숫자 사이에서 끊겼음
    @Test
    fun keepsWordWithTheCountAfterIt() {
        assertEquals(listOf("일기\u00A010,004편과", "사진\u00A05,003장이"), breakable("일기 10,004편과 사진 5,003장이"))
    }

    // "Galaxy S24 / · 10월 31일"처럼 가운뎃점이 줄 맨 앞에 왔음
    @Test
    fun keepsMiddleDotWithTheWordBeforeIt() {
        assertEquals(listOf("S24\u00A0·", "10월\u00A031일"), breakable("S24 · 10월 31일"))
        assertEquals("Galaxy S24\u00A0· Oct 31", keepWords("Galaxy S24 · Oct 31"))
    }

    @Test
    fun leavesTextWithoutHangulAlone() {
        assertEquals("1,204 photos", keepWords("1,204 photos"))
    }

    // "…_11-22-33.zi / p"처럼 확장자 가운데서 끊겼음
    @Test
    fun breaksFileNamesBeforeTheDateAndTime() {
        fun parts(name: String) = keepWords(name).replace("\u2060", "").split('\u200B')
        assertEquals(listOf("백업-", "2026-12-25_", "11-22-33.zip"), parts("백업-2026-12-25_11-22-33.zip"))
        assertEquals(listOf("1Day1Diary-backup-", "2026-12-25_", "11-22-33.zip"), parts("1Day1Diary-backup-2026-12-25_11-22-33.zip"))
        assertEquals(listOf("peut-être"), parts("peut-être"))
    }

    // 강조가 붙임 글자만큼 밀리지 않으면 앞 낱말 끝 글자가 굵어짐
    @Test
    fun keepsEmphasisOnTheSameWord() {
        val text = buildAnnotatedString {
            append("오늘은 ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("좋음") }
            append("이 많았어요")
        }
        val joined = keepWords(text)
        val span = joined.spanStyles.single()
        assertEquals("좋⁠음", joined.text.substring(span.start, span.end))
    }
}
