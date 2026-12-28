package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.designsystem.component.DiaryPreviewText
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.EntryRow

@OptIn(ExperimentalTestApi::class)
class ChecklistLineUiTest {
    /** iOS는 두 표시를 서로 다른 글꼴로 그려 줄 높이가 달라짐. 체크할 때 아래 글이 움직이면 안 됨 */
    @Test
    fun checking_an_item_keeps_the_lines_below_in_place() {
        val moved = ArrayList<String>()
        for (font in BUNDLED_DIARY_FONTS) {
            for (size in BodyTextSize.entries) {
                runComposeUiTest {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(3f)) {
                            DiaryTheme(darkTheme = false) {
                                val style = diaryBodyTextStyle(font, size) { null }
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    for (mark in MARKS) {
                                        key(mark) {
                                            DiaryRichText("<p>${mark}가<br>${mark}나<br>다</p>", style, Modifier.testTag("[$mark]"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val heights = MARKS.map { onNodeWithTag("[$it]").fetchSemanticsNode().size.height }
                    if (heights.distinct().size > 1) moved += "$font $size $heights"
                }
            }
        }
        assertEquals(emptyList(), moved)
    }

    /** 목록 미리보기에서 할 일이 있는 일기만 줄 사이가 벌어지면 안 됨 */
    @Test
    fun preview_lines_are_as_tall_as_plain_text() {
        val taller = ArrayList<String>()
        // □가 없는 글꼴은 기기 언어마다 다른 글꼴로 대신 그려 줄 높이도 언어를 따름
        for (font in BUNDLED_DIARY_FONTS - DiaryFont.NANUM_CHEER) {
            // ✓가 없는 글꼴은 대신 그리는 글꼴 탓에 줄이 높아짐. 맞추면 ✓가 글보다 떠 보여 그대로 둠
            val marks = if (font == DiaryFont.DEFAULT) PREVIEW_MARKS + "✓ " else PREVIEW_MARKS
            runComposeUiTest {
                setContent {
                    DiaryTheme(darkTheme = false) {
                        val style = diaryPreviewTextStyle(font, BodyTextSize.DEFAULT) { null }
                        Column {
                            for (mark in marks) {
                                key(mark) { DiaryPreviewText(rememberPreview(row(mark)), style, maxLines = 3, Modifier.testTag("[$mark]")) }
                            }
                        }
                    }
                }
                val heights = marks.map { onNodeWithTag("[$it]").fetchSemanticsNode().size.height }
                // 화소에 맞추며 생기는 1dp 안쪽 차이는 눈에 보이지 않음
                if (heights.max() - heights.min() > density.density) taller += "$font $heights"
            }
        }
        assertEquals(emptyList(), taller)
    }

    private fun row(mark: String) = EntryRow(
        id = mark,
        date = LocalDate(2026, 12, 24),
        time = LocalTime(9, 0),
        preview = "${mark}가\n${mark}나",
        mood = null,
        weather = null,
        placeName = null,
        isFavorite = false,
        photos = emptyList()
    )

    private companion object {
        val PREVIEW_MARKS = listOf("", "☐ ")

        val MARKS = listOf("", "☐ ", "☑ ")
    }
}
