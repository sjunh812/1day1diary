package org.sjhstudio.diary.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.ClayHair
import org.sjhstudio.diary.core.model.ClaySkin
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme

// 위젯 얼굴이 앱 얼굴과 다르면 같은 일기가 다른 기분처럼 보임
@OptIn(ExperimentalTestApi::class, ExperimentalResourceApi::class)
class MoodFaceBitmapsUiTest {
    @Test
    fun widget_face_is_the_same_picture_as_the_app_face_in_every_theme() = runComposeUiTest {
        val looks =
            MoodTheme.entries.map { ShownMoodLook(it) } +
                ShownMoodLook(MoodTheme.SHAPE, sticker = true) +
                ShownMoodLook(MoodTheme.CLAY, hair = ClayHair.entries.last(), skin = ClaySkin.SKIN6, glasses = true)
        var shown by mutableStateOf(Triple(looks.first(), Mood.GOOD, false))
        lateinit var colors: DiaryColors
        setContent {
            DiaryTheme(darkTheme = shown.third) {
                colors = DiaryTheme.colors
                CompositionLocalProvider(LocalMoodLook provides shown.first) {
                    Box(Modifier.testTag("face").background(Color.White)) { FramedMoodFace(shown.second, SIZE) }
                }
            }
        }
        for (look in looks) {
            for (dark in listOf(false, true)) {
                for (mood in listOf(Mood.GOOD, Mood.BAD, Mood.COOL)) {
                    shown = Triple(look, mood, dark)
                    waitForIdle()
                    val app = onNodeWithTag("face").captureToImage()
                    val widget = runBlocking { MoodFaceBitmaps(look, colors.mood, dark, density).face(mood, SIZE) }
                    assertSame(app, widget, "$look $mood dark=$dark")
                }
            }
        }
    }

    // 큰 그림 한 장을 줄여 쓰면 작은 얼굴의 선이 얇아짐
    @Test
    fun small_widget_face_keeps_the_line_weight_of_the_app_face() = runComposeUiTest {
        var size by mutableStateOf(44.dp)
        lateinit var colors: DiaryColors
        setContent {
            DiaryTheme(darkTheme = false) {
                colors = DiaryTheme.colors
                Box(Modifier.testTag("face").background(Color.White)) { FramedMoodFace(Mood.GOOD, size) }
            }
        }
        for (shown in listOf(16.dp, 23.dp, 36.dp)) {
            size = shown
            waitForIdle()
            val app = onNodeWithTag("face").captureToImage()
            val widget = runBlocking { MoodFaceBitmaps(ShownMoodLook(MoodTheme.BASIC), colors.mood, false, density).face(Mood.GOOD, shown) }
            assertSame(app, widget, "$shown")
        }
    }

    // 빈 곳이 남으면 위젯에서 표정이 한쪽으로 치우쳐 보임
    @Test
    fun large_expression_has_no_empty_edge() = runBlocking {
        val art = MoodFaceBitmaps(ShownMoodLook(MoodTheme.BASIC), diaryColors(false).mood, false, Density(3f))
        for (mood in Mood.entries) {
            for (image in listOf(art.portrait(mood, 140.dp, 100.dp), art.portraitLine(mood, 140.dp))) {
                val pixels = image.toPixelMap()
                val columns = listOf(0, image.width - 1).map { x -> (0 until image.height).any { pixels[x, it].alpha > 0f } }
                val rows = listOf(0, image.height - 1).map { y -> (0 until image.width).any { pixels[it, y].alpha > 0f } }
                assertTrue(columns.any { it } && rows.all { it }, "$mood")
            }
        }
    }

    // 눈물과 zZ까지 넣은 폭의 가운데에 맞추면 얼굴이 왼쪽으로 밀림
    @Test
    fun large_expression_keeps_the_face_in_the_middle() = runBlocking {
        val art = MoodFaceBitmaps(ShownMoodLook(MoodTheme.BASIC), diaryColors(false).mood, false, Density(3f))
        for (mood in listOf(Mood.GOOD, Mood.SAD, Mood.TIRED)) {
            for (image in listOf(art.portrait(mood, 140.dp, 100.dp), art.portraitLine(mood, 140.dp))) {
                val pixels = image.toPixelMap()
                val mouth = (0 until image.width).filter { pixels[it, image.height - 5].alpha > 0f }
                assertEquals(image.width / 2f, (mouth.first() + mouth.last() + 1) / 2f, 2f, "$mood")
            }
        }
    }

    // 같은 색 카드 위의 표정만 보이면 도형과 붓 자국이 사라져 어느 테마인지 알 수 없음
    @Test
    fun large_theme_picture_keeps_its_whole_shape() = runBlocking {
        for (theme in MoodTheme.entries - MoodTheme.BASIC) {
            for (dark in listOf(false, true)) {
                val art = MoodFaceBitmaps(ShownMoodLook(theme), diaryColors(dark).mood, dark, Density(3f))
                for (mood in Mood.entries) {
                    val whole = checkNotNull(bounds(ShownMoodLook(theme), mood, dark))
                    val portrait = art.portrait(mood, 156.dp, 96.dp)
                    assertEquals(whole.height * 96 * 3, portrait.height.toFloat(), 3f, "$theme $mood dark=$dark")
                }
            }
        }
    }

    // 투명한 여백을 빼면 기본 테마와 같은 크기여야 함
    @Test
    fun small_theme_picture_is_a_little_smaller_than_the_basic_face_and_not_cut() = runBlocking {
        val looks =
            (MoodTheme.entries - MoodTheme.BASIC).map { ShownMoodLook(it) } +
                ShownMoodLook(MoodTheme.SHAPE, sticker = true) +
                ClayHair.entries.map { ShownMoodLook(MoodTheme.CLAY, hair = it) }
        val basic =
            MoodFaceBitmaps(
                ShownMoodLook(MoodTheme.BASIC),
                diaryColors(false).mood,
                false,
                Density(1f)
            ).face(Mood.GOOD, 100.dp).paintedPixels()
        for (look in looks) {
            for (dark in listOf(false, true)) {
                val art = MoodFaceBitmaps(look, diaryColors(dark).mood, dark, Density(1f))
                for (mood in Mood.entries) {
                    val name = "$look $mood dark=$dark"
                    val whole = checkNotNull(bounds(look, mood, dark))
                    val face = art.face(mood, 100.dp)
                    val shown = checkNotNull(face.paintedBounds())
                    val scale = minOf(FRAMED_ART_SCALE, 1f / maxOf(whole.width, whole.height))
                    assertEquals(whole.width * scale * 100, shown.width.toFloat(), 3f, name)
                    assertEquals(whole.height * scale * 100, shown.height.toFloat(), 3f, name)
                    assertTrue(face.paintedPixels() < basic, "$name ${face.paintedPixels()} / $basic")
                }
            }
        }
    }

    // 그림을 바꾸고 배율을 다시 재지 않으면 어떤 테마만 커 보임
    @Test
    fun theme_picture_in_the_app_never_paints_more_than_the_basic_face() = runBlocking {
        val basic = PI.toFloat() / 4
        val looks =
            (MoodTheme.entries - MoodTheme.BASIC).map { ShownMoodLook(it) } +
                ShownMoodLook(MoodTheme.SHAPE, sticker = true) +
                ClayHair.entries.map { ShownMoodLook(MoodTheme.CLAY, hair = it) }
        for (look in looks) {
            for (dark in listOf(false, true)) {
                val shares =
                    Mood.entries.map { mood ->
                        val share = paintedShare(look, mood, dark) * look.artScale(mood) * look.artScale(mood) / basic
                        assertTrue(share < 1f, "$look $mood dark=$dark $share")
                        share
                    }
                // 속이 비치는 비눗방울과 가는 채소도 기본 얼굴 넓이의 절반쯤은 됨
                assertTrue(shares.average() > MIN_SHARE, "$look dark=$dark ${shares.average()}")
            }
        }
    }

    /** 겹친 그림이 칸에서 칠한 넓이. 칸 넓이가 1 */
    private suspend fun paintedShare(look: ShownMoodLook, mood: Mood, dark: Boolean): Float {
        val layers =
            look.arts(mood, dark, small = true).map { art ->
                getDrawableResourceBytes(getSystemResourceEnvironment(), art).decodeToImageBitmap().toPixelMap()
            }
        val side = layers.first().width
        val painted = (0 until side * side).count { at -> layers.any { it[at % side, at / side].alpha > PAINTED_ALPHA } }
        return painted.toFloat() / (side * side)
    }

    private fun ImageBitmap.paintedPixels(): Int {
        val pixels = toPixelMap()
        return (0 until width * height).count { pixels[it % width, it / width].alpha > 0.5f }
    }

    /** 원본에서 칠한 곳의 크기. 그림 한 변이 1 */
    private suspend fun bounds(look: ShownMoodLook, mood: Mood, dark: Boolean): Size? {
        val bounds =
            look.arts(mood, dark, small = false).mapNotNull { art ->
                val image = getDrawableResourceBytes(getSystemResourceEnvironment(), art).decodeToImageBitmap()
                image.paintedBounds()?.let {
                    Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) to
                        image.width
                }
            }
        if (bounds.isEmpty()) return null
        return Size(
            bounds.maxOf { (rect, side) -> rect.right / side } - bounds.minOf { (rect, side) -> rect.left / side },
            bounds.maxOf { (rect, side) -> rect.bottom / side } - bounds.minOf { (rect, side) -> rect.top / side }
        )
    }

    private fun assertSame(app: ImageBitmap, widget: ImageBitmap, name: String) {
        assertEquals(app.width, widget.width, name)
        val a = app.toPixelMap()
        val b = widget.toPixelMap()
        var difference = 0f
        for (x in 0 until app.width) {
            for (y in 0 until app.height) {
                val shown = a[x, y].compositeOver(Color.White)
                val mine = b[x, y].compositeOver(Color.White)
                difference += abs(shown.red - mine.red) + abs(shown.green - mine.green) + abs(shown.blue - mine.blue)
            }
        }
        val average = difference / (app.width * app.height * CHANNELS)
        assertTrue(average < TOLERANCE, "$name: $average")
    }

    private companion object {
        val SIZE = 44.dp
        const val CHANNELS = 3
        const val TOLERANCE = 0.01f
        const val PAINTED_ALPHA = 0.2f
        const val MIN_SHARE = 0.45
    }
}
