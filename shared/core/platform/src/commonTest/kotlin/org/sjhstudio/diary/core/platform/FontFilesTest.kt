package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.sjhstudio.diary.core.model.DiaryFont

class FontFilesTest {
    /** 받다가 멈춰도 보통 굵기만 남지 않게 굵은 파일을 먼저 복사 */
    @Test
    fun the_regular_file_is_copied_last() {
        assertEquals(listOf("heejoy.bold", "heejoy"), fontFileNames("heejoy"))
        assertEquals(listOf("gowun_batang"), fontFileNames("gowun_batang"))
    }

    @Test
    fun the_bold_file_sits_beside_the_regular_file() {
        assertEquals("/a.b/fonts/busan_dandi_gothic.bold.ttf", boldFontPath("/a.b/fonts/busan_dandi_gothic.ttf"))
        for (font in DiaryFont.entries.filterNot { it.hasBold }) assertNull(boldFontPath("/fonts/${font.id}.ttf"), font.id)
    }

    /** 안 쓰는 글꼴을 지울 때 파일 이름의 첫 점 앞을 글꼴 ID로 봄 */
    @Test
    fun every_file_name_starts_with_the_font_id() {
        for (font in DiaryFont.entries) {
            for (name in fontFileNames(font.id)) assertEquals(font.id, name.substringBefore('.'))
        }
    }
}
