package org.sjhstudio.diary.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus

class ExportBuilderTest {
    @Test
    fun plain_text_is_used_without_html() {
        val body = ExportBuilder.body(entry(html = "", plain = "오늘\n\n"), keepStyles = false)
        assertEquals("오늘", body.text)
    }

    @Test
    fun basic_pdf_drops_styles_and_keeps_checklist_marks() {
        val body = ExportBuilder.body(entry(html = "<p><b>굵게</b></p><p>☑ 장보기</p><p>☐ 운동</p>"), keepStyles = false)
        assertTrue(body.spans.isEmpty())
        assertTrue("✓ 장보기" in body.text)
        assertTrue("☐ 운동" in body.text)
        assertTrue('☑' !in body.text)
    }

    @Test
    fun kept_styles_stay_inside_text() {
        val body = ExportBuilder.body(entry(html = "<p><b>굵게</b></p>"), keepStyles = true)
        assertTrue(body.spans.isNotEmpty())
        assertTrue(body.spans.all { it.end <= body.text.length })
    }

    @Test
    fun photos_skip_missing_and_not_downloaded_in_order() {
        val media = listOf(
            media("c", 2),
            media("a", 0),
            media("b", 1, MediaStatus.entries.first { it != MediaStatus.NORMAL }),
            media("d", 3)
        )
        val sources = ExportBuilder.photoSources(media, "/m") { it != "/m/d.jpg" }
        assertEquals(listOf("/m/a.jpg", "/m/c.jpg"), sources)
    }

    private fun entry(html: String, plain: String = "") = Entry(
        id = "e",
        date = LocalDate(2026, 11, 1),
        time = LocalTime(21, 40),
        bodyHtml = html,
        plainText = plain,
        mood = null,
        weather = null,
        placeName = null,
        isFavorite = false,
        createdAt = T0,
        updatedAt = T0,
        deletedAt = null
    )

    private fun media(id: String, order: Int, status: MediaStatus = MediaStatus.NORMAL) = Media(
        id = id,
        entryId = "e",
        sortOrder = order,
        status = status,
        fileName = "$id.jpg",
        sha256 = id,
        width = 1,
        height = 1,
        byteSize = 1,
        legacyPath = null,
        createdAt = T0
    )

    private companion object {
        val T0 = Instant.parse("2026-11-01T00:00:00Z")
    }
}
