package org.sjhstudio.diary.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class ExportRangeTest {
    private val today = LocalDate(2026, 1, 15)

    @Test
    fun last_month_crosses_year() {
        assertEquals(ExportPeriod(LocalDate(2025, 12, 1), LocalDate(2025, 12, 31)), ExportRange.LastMonth.period(today))
    }

    @Test
    fun this_month_ends_on_last_day() {
        assertEquals(ExportPeriod(LocalDate(2028, 2, 1), LocalDate(2028, 2, 29)), ExportRange.ThisMonth.period(LocalDate(2028, 2, 10)))
    }

    @Test
    fun custom_range_in_reverse_is_swapped() {
        val range = ExportRange.Custom(LocalDate(2026, 3, 9), LocalDate(2026, 3, 1))
        assertEquals(ExportPeriod(LocalDate(2026, 3, 1), LocalDate(2026, 3, 9)), range.period(today))
    }

    @Test
    fun file_names_use_iso_dates() {
        assertEquals("1일1일기_2026-01.pdf", exportFileName("1일1일기", ExportRange.ThisMonth, today, null, "pdf"))
        assertEquals("1일1일기_2025-12.txt", exportFileName("1일1일기", ExportRange.LastMonth, today, null, "txt"))
        assertEquals("1일1일기_2026.pdf", exportFileName("1일1일기", ExportRange.ThisYear, today, null, "pdf"))
        assertEquals("1일1일기_2026-01-03.pdf", exportFileName("1일1일기", ExportRange.Single("a", LocalDate(2026, 1, 3)), today, null, "pdf"))
        val sameDay = ExportRange.Custom(LocalDate(2026, 1, 3), LocalDate(2026, 1, 3))
        assertEquals("1일1일기_2026-01-03.pdf", exportFileName("1일1일기", sameDay, today, null, "pdf"))
    }

    @Test
    fun all_uses_written_span() {
        val written = ExportPeriod(LocalDate(2019, 4, 2), LocalDate(2026, 1, 14))
        assertEquals("diary_2019-04-02_2026-01-14.pdf", exportFileName("diary", ExportRange.All, today, written, "pdf"))
    }

    @Test
    fun forbidden_characters_are_removed() {
        assertEquals("ab_2026.pdf", exportFileName("a/b:", ExportRange.ThisYear, today, null, "pdf"))
        assertEquals("diary_2026.pdf", exportFileName(" ?* ", ExportRange.ThisYear, today, null, "pdf"))
    }

    @Test
    fun letter_paper_only_in_letter_regions() {
        assertEquals(PageSize.LETTER, pageSizeFor("us"))
        assertEquals(PageSize.A4, pageSizeFor("KR"))
        assertEquals(PageSize.A4, pageSizeFor(null))
    }
}
