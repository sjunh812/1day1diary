package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.ThemeChoice
import org.sjhstudio.diary.core.model.WidgetSize

/**
 * 안드로이드 14까지 위젯을 고르는 화면에 보일 그림(`drawable-<언어>-nodpi/widget_preview_*`)을 만드는 도구
 * 운영체제에 넘긴 견본을 그대로 그림. 앱 언어로 한 벌씩 만들고 쓰는 법은 scripts/widget/previews.sh
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
class WidgetPreviewImages {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    /** 휴대폰이나 앱에서 다크를 골랐어도 라이트로 */
    private val light: Context =
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
            }
        )

    @Test
    fun draw() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("widgetPreviews") == "true")
        val settings = GlobalContext.get().get<SettingsRepository>()
        runBlocking {
            val chosen = settings.settings.first()
            // 기기에서 고른 테마 대신 처음 설치한 모습으로
            settings.updateTheme { ThemeChoice() }
            settings.updateMoodLook { MoodLook() }
            try {
                publish()
                saveAll()
            } finally {
                settings.updateTheme { chosen.theme }
                settings.updateMoodLook { chosen.moodLook }
            }
        }
    }

    private suspend fun publish() {
        val manager = GlanceAppWidgetManager(context)
        WIDGETS.keys.forEach {
            check(manager.setWidgetPreviews(it.kotlin) == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) { "견본 넘기기 한도" }
        }
    }

    private fun saveAll() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            WIDGETS.forEach { (receiver, widget) ->
                // 폰의 홈 화면 칸과 같게. 더 작은 칸에 그리면 고르는 화면에서 얼굴과 글자가 커 보임
                val (name, size) =
                    when (widget.start) {
                        WidgetSize.SMALL -> "_small" to SizeF(176f, 204f)
                        WidgetSize.ROW -> "_row" to SizeF(368f, 90f)
                        WidgetSize.MEDIUM -> "" to SizeF(368f, 204f)
                        WidgetSize.LARGE -> "_large" to SizeF(368f, 424f)
                    }
                save(widget.kind.id + name, picture(ComponentName(context, receiver), size))
            }
        }
    }

    private fun picture(widget: ComponentName, size: SizeF): Bitmap {
        val views =
            checkNotNull(
                AppWidgetManager.getInstance(context).getWidgetPreview(widget, null, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            )
        val density = context.resources.displayMetrics.density
        val width = (size.width * density).roundToInt()
        val height = (size.height * density).roundToInt()
        val view = AppWidgetHostView(light).apply { setPadding(0, 0, 0, 0) }
        // 크기를 먼저 정해야 맞는 견본을 고름
        view.place(width, height)
        view.updateAppWidget(views)
        repeat(2) { view.place(width, height) }
        return Bitmap.createBitmap((size.width * SCALE).toInt(), (size.height * SCALE).toInt(), Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.scale(SCALE / density, SCALE / density)
            // 화면에서는 테두리로 자르는 모서리를 그림에서는 직접 자름
            val corner = CORNER * density
            canvas.clipPath(Path().apply { addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, Path.Direction.CW) })
            view.draw(canvas)
        }
    }

    private fun save(name: String, bitmap: Bitmap) {
        val folder = File(context.cacheDir, "widget_previews").apply { mkdirs() }
        File(folder, "widget_preview_$name.webp").outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, QUALITY, it) }
    }

    private fun View.place(width: Int, height: Int) {
        askLayout()
        measure(exactly(width), exactly(height))
        layout(0, 0, width, height)
    }

    /** 놓는 중에 바뀐 뷰까지 다시 재게 함 */
    private fun View.askLayout() {
        forceLayout()
        // 기분 쪽이 밀려 들어오는 첫 장면이 아니라 멈춘 모습을 그림
        clearAnimation()
        if (this is ViewGroup) children.forEach { it.askLayout() }
    }

    private fun exactly(size: Int) = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)

    private companion object {
        const val SCALE = 3f
        const val CORNER = 28f
        const val QUALITY = 90
    }
}
