package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.blue
import androidx.core.graphics.createBitmap
import androidx.core.graphics.green
import androidx.core.graphics.red
import androidx.core.view.children
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/**
 * 위젯을 고르는 화면의 견본을 기기마다 다른 칸 크기로 그려 한쪽으로 쏠리거나 빠진 내용을 찾음
 * scripts/widget/previews.sh가 언어마다 함께 실행
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
class WidgetPreviewFitTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val density = context.resources.displayMetrics.density
    private val shots = File(context.cacheDir, "widget-preview-fit").also {
        it.deleteRecursively()
        it.mkdirs()
    }

    @Test
    fun every_sample_fits_its_card() {
        val manager = GlanceAppWidgetManager(context)
        runBlocking {
            WIDGETS.keys.forEach {
                assertEquals(GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS, manager.setWidgetPreviews(it.kotlin))
            }
        }
        val problems = mutableListOf<String>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            WIDGETS.forEach { (receiver, widget) ->
                hosts(widget.start).forEach { (width, height) ->
                    val name = "${widget.kind.id}-${widget.start.name.lowercase()}-${width}x$height"
                    val picture = picture(ComponentName(context, receiver), width, height)
                    problem(widget, picture)?.let { problems += "$name: $it" }
                    File(shots, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun problem(widget: DiaryWidget, picture: Bitmap): String? = when (widget.kind) {
        WidgetKind.MONTH -> {
            // 달력 위에 놓인 달 이름과 편수는 칸 끝까지 갈 수 있어 뺌
            val rows = (if (widget.start == WidgetSize.MEDIUM) 0 else picture.height / 2) until picture.height
            val inked = (0 until picture.width).filter { x -> rows.any { picture.getPixel(x, it) != Color.WHITE } }
            val left = inked.first()
            val right = picture.width - 1 - inked.last()
            "왼쪽 ${(left / density).roundToInt()}, 오른쪽 ${(right / density).roundToInt()}".takeIf { abs(left - right) > TOLERANCE * density }
        }

        // 사진은 왼쪽에 있고 카드 바탕은 흰색
        WidgetKind.MEMORY -> {
            val x = (PHOTO_AT * density).toInt()
            "사진 위아래가 빔".takeIf { listOf(1, picture.height - 2).any { picture.getPixel(x, it) == Color.WHITE } }
        }

        // 좁은 칸에서 질문이 세 줄이 되는 언어는 글만 둠
        WidgetKind.TODAY -> "연필이나 얼굴이 빠짐".takeIf { colorArea(picture) < PEN_AREA && picture.width >= ASK_WIDE * density }

        WidgetKind.STREAK -> "얼굴이 빠짐".takeIf { colorArea(picture) < FACES_AREA }
    }

    /** 색이 있는 넓이(dp²). 글은 무채색이라 그림만 남음 */
    private fun colorArea(picture: Bitmap): Float {
        val pixels = IntArray(picture.width * picture.height)
        picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
        return pixels.count { maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) > COLORFUL } / (density * density)
    }

    /** 폰, 큰 폰, 태블릿의 홈 화면 칸 */
    private fun hosts(size: WidgetSize): List<Pair<Int, Int>> = when (size) {
        WidgetSize.SMALL -> listOf(146 to 170, 176 to 203, 200 to 180, 240 to 240)
        WidgetSize.ROW -> listOf(304 to 72, 367 to 93, 480 to 100)
        WidgetSize.MEDIUM -> listOf(304 to 165, 367 to 203, 400 to 220, 480 to 240)
        WidgetSize.LARGE -> listOf(304 to 304, 367 to 423, 400 to 450, 480 to 490)
    }

    private fun picture(widget: ComponentName, width: Int, height: Int): Bitmap {
        val views = checkNotNull(
            AppWidgetManager.getInstance(context).getWidgetPreview(widget, null, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        )
        val across = (width * density).roundToInt()
        val down = (height * density).roundToInt()
        val view = AppWidgetHostView(context).apply { setPadding(0, 0, 0, 0) }
        view.place(across, down)
        view.updateAppWidget(views)
        repeat(2) { view.place(across, down) }
        // 둥근 모서리 밖도 카드와 같은 흰색으로 두어 내용으로 세지 않음
        return createBitmap(across, down).also {
            it.eraseColor(Color.WHITE)
            view.draw(Canvas(it))
        }
    }

    private fun View.place(width: Int, height: Int) {
        askLayout()
        measure(exactly(width), exactly(height))
        layout(0, 0, width, height)
    }

    private fun View.askLayout() {
        forceLayout()
        clearAnimation()
        if (this is ViewGroup) children.forEach { it.askLayout() }
    }

    private fun exactly(size: Int) = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)

    private companion object {
        const val TOLERANCE = 3
        const val PHOTO_AT = 60
        const val COLORFUL = 60

        const val PEN_AREA = 20
        const val ASK_WIDE = 160

        /** 불꽃만 남은 것과 구분 */
        const val FACES_AREA = 350
    }
}
