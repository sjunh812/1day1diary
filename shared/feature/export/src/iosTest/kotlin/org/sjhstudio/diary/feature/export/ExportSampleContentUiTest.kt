package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.component.DiaryBasicPage
import org.sjhstudio.diary.core.designsystem.component.DiaryPageSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryTextPage
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.RichText

/** 긴 일기의 미리보기가 중간에서 끊겨 내보낸 글도 잘릴 것처럼 보이면 안 됨 */
@OptIn(ExperimentalTestApi::class)
class ExportSampleContentUiTest {
    @Test
    fun a_long_korean_entry_fills_the_pdf_page() = assertFilled(KOREAN, text = false)

    @Test
    fun a_long_korean_entry_fills_the_text_page() = assertFilled(KOREAN, text = true)

    @Test
    fun a_long_english_entry_fills_the_pdf_page() = assertFilled(ENGLISH, text = false)

    @Test
    fun a_long_english_entry_fills_the_text_page() = assertFilled(ENGLISH, text = true)

    private fun assertFilled(body: String, text: Boolean) = runComposeUiTest {
        setContent {
            DiaryTheme(darkTheme = false) {
                val sample = rememberPreviewContent(listOf(entry(body)), rememberExportText(), "", "")
                CompositionLocalProvider(LocalDensity provides Density(SCALE.toFloat())) {
                    DiaryPageSheet { if (text) DiaryTextPage(sample.text) else DiaryBasicPage(sample.basic, footer = "", icon = null) }
                }
            }
        }
        val pixels = onRoot().captureToImage().toPixelMap()
        val last = (0 until PAGE * SCALE).last { y -> (SIDE * SCALE until (WIDTH - SIDE) * SCALE).any { pixels[it, y].red < INK } }
        assertTrue(last > FILLED * SCALE, "글이 ${last / SCALE}dp에서 끝남")
    }

    private fun entry(body: String) = ExportPreviewEntry(
        Entry(
            id = "1",
            date = LocalDate(2026, 12, 25),
            time = LocalTime(9, 0),
            bodyHtml = "",
            plainText = body,
            mood = null,
            weather = null,
            placeName = null,
            isFavorite = false,
            createdAt = Instant.fromEpochMilliseconds(0),
            updatedAt = Instant.fromEpochMilliseconds(0)
        ),
        RichText(body, emptyList()),
        emptyList()
    )

    private companion object {
        val KOREAN = "오늘도 한강까지 걸었다. ".repeat(400)
        val ENGLISH = "I walked along the river again today. ".repeat(200)

        // 시험 창에 쪽이 다 들어가는 배율
        const val SCALE = 4
        const val WIDTH = 120
        const val SIDE = 14
        const val PAGE = 170
        const val FILLED = 140
        const val INK = 0.75f
    }
}
