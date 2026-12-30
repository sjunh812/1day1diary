package org.sjhstudio.diary.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.text.Layout
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.database.DatabaseFactory
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.widget.WidgetContent
import org.sjhstudio.diary.core.widget.WidgetRepository
import org.sjhstudio.diary.core.widget.widgetSamplePhoto

/**
 * 위젯 네 가지를 여러 크기와 큰 글자로 그려 잘린 글, 잘린 얼굴, 빈 얼굴을 찾음(스펙 024 SC-007)
 * 앱 언어로 한 번 돌아 언어마다 실행. 쓰는 법은 scripts/widget/fit.sh
 */
@RunWith(AndroidJUnit4::class)
class WidgetFitTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val koin = GlobalContext.get()
    private val problems = sortedSetOf<String>()
    private val shots = File(context.cacheDir, "widget-fit").also {
        it.deleteRecursively()
        it.mkdirs()
    }

    @Test
    fun nothing_is_cut() {
        val file = File(context.cacheDir, "widget-fit.db").also { it.delete() }
        val db = koin.get<DatabaseFactory>().createAt(file.path)
        try {
            runBlocking { drawAll(db) }
        } finally {
            db.close()
            file.delete()
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private suspend fun drawAll(db: DiaryDatabase) {
        db.entryDao().insertAll(diary(koin.get<Today>().read()))
        val repository =
            WidgetRepository(lazyOf(db), koin.get(), context.cacheDir.path.toPath(), koin.get(), koin.inject(), koin.get(), koin.get(), {
                true
            })
        val bytes = widgetSamplePhoto()
        val photo = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        for (day in listOf(LONG_STREAK, AFTER_LONG_STREAK, FEW_ENTRIES, NOTHING)) {
            val content = checkNotNull(repository.read(day..day))
            draw(content, WidgetKind.entries)
            draw(content, listOf(WidgetKind.MEMORY), photo)
        }
        // 기분마다 제목이 다름
        for (day in MOOD_DAYS) draw(checkNotNull(repository.read(day..day)), listOf(WidgetKind.TODAY))
    }

    private suspend fun draw(content: WidgetContent, kinds: List<WidgetKind>, photo: Bitmap? = null) {
        val frame = with(koin.get<WidgetFrames>()) { content.frame(photo) }
        val cases = kinds.flatMap { kind -> SIZES.filter { it.height >= 110.dp || kind == WidgetKind.TODAY }.map { kind to it } }
        // 한 장은 거의 기다리는 시간이라 함께 그림
        withContext(Dispatchers.Main) {
            cases.flatMap { (kind, size) -> FONTS.map { font -> async { check(kind, size, font, frame) } } }.awaitAll()
        }
    }

    private suspend fun check(kind: WidgetKind, size: DpSize, font: Float, frame: WidgetFrame) {
        val scaled = context.createConfigurationContext(Configuration(context.resources.configuration).apply { fontScale = font })
        val views = Drawn(WIDGETS.values.first { it.kind == kind }, frame).compose(scaled, size = size)
        val root = FrameLayout(scaled)
        root.addView(views.apply(scaled, root))
        val density = scaled.resources.displayMetrics.density
        val width = (size.width.value * density).roundToInt()
        val height = (size.height.value * density).roundToInt()
        root.measure(exactly(width), exactly(height))
        root.layout(0, 0, width, height)
        val where = "${kind.id} ${size.width.value.toInt()}x${size.height.value.toInt()} x$font"
        val found = mutableListOf<String>()
        root.inspect(root) { found += "$where: $it" }
        if (found.isNotEmpty()) {
            problems += found
            picture(root, where)
        }
    }

    /** 걸린 위젯을 눈으로 가리게 그림으로 남김 */
    private fun picture(root: View, where: String) {
        val bitmap = createBitmap(root.width, root.height)
        root.draw(Canvas(bitmap))
        val name = "$where ${problems.count { it.startsWith(where) }}".replace(' ', '-')
        File(shots, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun exactly(size: Int) = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)

    private fun View.inspect(root: ViewGroup, found: (String) -> Unit) {
        if (!isVisible) return
        when (this) {
            is TextView -> cut(root)?.let { found("$it \"$text\"") }

            is ImageView -> {
                if (id == R.id.widget_mood_face && drawable == null) found("빈 얼굴")
                if (id == R.id.widget_mood_face && outside(root)) found("잘린 얼굴")
            }

            is ViewGroup -> children.forEach { it.inspect(root, found) }
        }
    }

    private fun TextView.cut(root: ViewGroup): String? {
        val lines = layout ?: return null
        return when {
            // 일기 글은 칸에 맞춰 줄임
            text.isEmpty() || text.startsWith(BODY.take(4)) -> null

            lines.lineCount > maxLines || lines.getEllipsisCount(lines.lineCount - 1) > 0 -> "줄 넘침"

            (0 until lines.lineCount).any { lines.getLineMax(it) > width + 1 } -> "폭 넘침"

            inkBottom(lines) > height -> "높이 넘침"

            outside(root) -> "칸 밖"

            else -> null
        }
    }

    /** 마지막 줄에 그려진 글자의 아래 끝. 줄 높이에는 빈 자리가 있어 넘쳐도 글자는 잘리지 않을 수 있음 */
    private fun TextView.inkBottom(lines: Layout): Int {
        val last = lines.lineCount - 1
        val ink = Rect().also { paint.getTextBounds(text.toString(), lines.getLineStart(last), lines.getLineEnd(last), it) }
        return paddingTop + lines.getLineBaseline(last) + ink.bottom
    }

    private fun View.outside(root: ViewGroup): Boolean {
        val place = Rect(0, 0, width, height).also { root.offsetDescendantRectToMyCoords(this, it) }
        return place.left < -1 || place.top < -1 || place.right > root.width + 1 || place.bottom > root.height + 1
    }

    /** 실제 위젯의 내용을 정한 [frame]으로 */
    private class Drawn(private val widget: DiaryWidget, private val frame: WidgetFrame) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Exact

        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { widget.Shown(frame) }
    }

    private fun diary(today: LocalDate): List<EntryEntity> {
        fun entry(day: Int, mood: Mood?, text: String = BODY) = today.plus(DatePeriod(days = day)).let { date ->
            EntryEntity("fit$day", date.toString(), "09:00", "", text, mood?.id, null, null, false, 0, 0, null, null, null, null)
        }
        return (LONG_STREAK downTo LONG_STREAK - 364).map { entry(it, Mood.entries[(-it) % Mood.entries.size]) } +
            entry(FEW_ENTRIES + 2, null) + MOOD_DAYS.mapIndexed { index, day -> entry(day, Mood.entries[index]) }
    }

    private companion object {
        const val BODY = "퇴근길에 한강까지 걸었다. 바람이 차가워졌는데 그래서 더 좋았다."
        const val LONG_STREAK = -61
        const val AFTER_LONG_STREAK = -60
        const val FEW_ENTRIES = -40
        const val NOTHING = -3_000
        val MOOD_DAYS = -20 until -20 + Mood.entries.size
        val FONTS = listOf(1f, 2f)
        val SIZES =
            listOf(110, 150, 180, 240, 250, 290, 340).flatMap { width ->
                listOf(51, 64, 110, 160, 190, 340).map { DpSize(width.dp, it.dp) }
            }
    }
}
