package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.MoodFaceBitmaps
import org.sjhstudio.diary.core.ui.ShownMoodLook

@OptIn(ExperimentalTestApi::class)
class ExportMoodTest {
    @Test
    fun gouache_brush_strokes_fit_inside_the_pdf_image() = runComposeUiTest {
        val look = ShownMoodLook(MoodTheme.GOUACHE)
        lateinit var layers: ExportArtLayers
        setContent {
            DiaryTheme(darkTheme = true) {
                CompositionLocalProvider(LocalMoodLook provides look) {
                    layers = rememberExportArtLayers()
                    ExportArtRecorder(layers, PageSize.A4) {}
                }
            }
        }
        runOnIdle {
            for (mood in Mood.entries) {
                val face = runBlocking { layers.faces.getValue(mood).snapshot() }
                val pixels = face.toPixelMap()
                val shown = face.painted()
                val whole =
                    runBlocking { MoodFaceBitmaps(look, diaryColors(false).mood, false, Density(1f)).face(mood, face.width.dp) }.painted()
                assertTrue(pixels[pixels.width / 2, pixels.height / 2].alpha > 0.9f, mood.id)
                assertEquals(whole.width.toFloat(), shown.width.toFloat(), 2f, mood.id)
                assertEquals(whole.height.toFloat(), shown.height.toFloat(), 2f, mood.id)
            }
        }
    }

    /** 칠한 곳의 폭과 높이. 잘리면 작아짐 */
    private fun ImageBitmap.painted(): IntSize {
        val pixels = toPixelMap()
        val columns = (0 until width).filter { x -> (0 until height).any { y -> pixels[x, y].alpha > 0f } }
        val rows = (0 until height).filter { y -> (0 until width).any { x -> pixels[x, y].alpha > 0f } }
        return IntSize(columns.last() - columns.first() + 1, rows.last() - rows.first() + 1)
    }
}
