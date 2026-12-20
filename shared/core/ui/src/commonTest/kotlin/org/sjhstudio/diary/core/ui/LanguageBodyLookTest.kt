package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont

class LanguageBodyLookTest {
    @Test
    fun missing_files_use_language_defaults_without_losing_choices() {
        val app = AppSettings().withFont("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI).withFont("ja", DiaryFont.KLEE_ONE)
        assertEquals(DiaryFont.PRETENDARD, app.bodyLook("ko") { null }.font)
        assertEquals(DiaryFont.SYSTEM, app.bodyLook("ja") { null }.font)
        val ready = app.bodyLook("ja") { "/fonts/$it.ttf" }
        assertEquals(DiaryFont.KLEE_ONE, ready.font)
        assertEquals("/fonts/klee_one.ttf", ready.fontPath)
        assertNull(app.bodyLook("en") { error("기본 글꼴은 파일을 찾지 않음") }.fontPath)
        assertEquals(DiaryFont.HAKGYOANSIM_GEURIMILGI, app.fontFor("ko"))
    }
}
