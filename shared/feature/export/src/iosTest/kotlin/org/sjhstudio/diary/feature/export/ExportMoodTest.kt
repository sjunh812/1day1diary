package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.PageSize
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.ShownMoodLook

@OptIn(ExperimentalTestApi::class)
class ExportMoodTest {
    @Test
    fun gouache_brush_strokes_fit_inside_the_pdf_image() = runComposeUiTest {
        lateinit var layers: ExportArtLayers
        setContent {
            DiaryTheme(darkTheme = true) {
                CompositionLocalProvider(LocalMoodLook provides ShownMoodLook(MoodTheme.GOUACHE)) {
                    layers = rememberExportArtLayers()
                    ExportArtRecorder(layers, PageSize.A4) {}
                }
            }
        }
        runOnIdle {
            for (mood in Mood.entries) {
                val pixels = runBlocking { layers.faces.getValue(mood).snapshot() }.toPixelMap()
                val end = pixels.width - 1
                assertTrue(pixels[end / 2, end / 2].alpha > 0.9f, mood.id)
                // 과슈 붓 원본은 네 변 모두 투명한 여백이 있다.
                for (i in 0..end) {
                    assertTrue(pixels[i, 0].alpha < 0.05f && pixels[i, end].alpha < 0.05f, mood.id)
                    assertTrue(pixels[0, i].alpha < 0.05f && pixels[end, i].alpha < 0.05f, mood.id)
                }
            }
        }
    }
}
