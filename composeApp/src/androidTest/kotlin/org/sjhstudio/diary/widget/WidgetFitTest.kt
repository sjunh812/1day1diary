package org.sjhstudio.diary.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.database.DatabaseFactory
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.model.ClayHair
import org.sjhstudio.diary.core.model.ClaySkin
import org.sjhstudio.diary.core.model.LockSettings
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.widget.WidgetContent
import org.sjhstudio.diary.core.widget.WidgetMemory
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

    /** 칸에 맞춰 줄이는 일기 글 */
    private val stories = mutableSetOf(BODY)
    private val shots = File(context.cacheDir, "widget-fit").also {
        it.deleteRecursively()
        it.mkdirs()
    }

    @Test
    fun nothing_is_cut() = withDiary { db ->
        val open = repository(db)
        for (day in listOf(LONG_STREAK, AFTER_LONG_STREAK, FEW_ENTRIES, NOTHING)) {
            val content = open.at(day)
            draw(content, WidgetKind.entries)
            draw(content, listOf(WidgetKind.MEMORY), samplePhoto())
        }
        for (day in listOf(MOOD_MEMORY, EMPTY_MEMORY)) draw(open.at(day), listOf(WidgetKind.MEMORY))
        for (content in months(open)) draw(content, listOf(WidgetKind.MONTH))
        // 기분마다 제목이 다름
        for (day in MOOD_DAYS) draw(open.at(day), listOf(WidgetKind.TODAY))
        val locked = repository(db, locked = true)
        for (day in listOf(LONG_STREAK, AFTER_LONG_STREAK)) draw(locked.at(day), WidgetKind.entries)
    }

    /** 기분 테마마다 얼굴이 다 있고 칸 안에 드는지. `cache/widget-themes`의 그림은 눈으로 봄 */
    @Test
    fun every_mood_theme_shows_its_faces() = withDiary { db ->
        val sheets = File(context.cacheDir, "widget-themes").also {
            it.deleteRecursively()
            it.mkdirs()
        }
        val open = repository(db)
        val sample = checkNotNull(open.sample())
        (sample.days.first().memory as? WidgetMemory.Entry)?.text?.let { stories += it }
        val moods = MOOD_DAYS.map { open.at(it) }
        val memory = open.at(MOOD_MEMORY)
        for ((name, look) in LOOKS) {
            fun WidgetContent.dressed() = copy(setup = setup.copy(look = look))
            for (night in listOf(false, true)) {
                val shade = if (night) "dark" else "light"
                val widgets =
                    cards(sample.dressed(), WidgetKind.entries, night, samplePhoto()) +
                        cards(memory.dressed(), listOf(WidgetKind.MEMORY), night)
                save(File(sheets, "$name-$shade.png"), widgets)
                save(File(sheets, "$name-$shade-moods.png"), moods.flatMap { cards(it.dressed(), listOf(WidgetKind.TODAY), night) })
            }
        }
    }

    /** 쓴 날, 기분 없음, 앱 잠금, 기록 없음 등 상태마다 한 장. `cache/widget-cases`의 그림은 눈으로 봄 */
    @Test
    fun every_case_is_drawn() = withDiary { db ->
        val sheets = File(context.cacheDir, "widget-cases").also {
            it.deleteRecursively()
            it.mkdirs()
        }
        val open = repository(db)
        val locked = repository(db, locked = true)
        val sample = checkNotNull(open.sample())
        (sample.days.first().memory as? WidgetMemory.Entry)?.text?.let { stories += it }
        val cases =
            listOf(sample) +
                listOf(LONG_STREAK, AFTER_LONG_STREAK, FEW_ENTRIES, NO_MOOD, NOTHING, MOOD_MEMORY, EMPTY_MEMORY).map { open.at(it) } +
                months(open) + listOf(LONG_STREAK, AFTER_LONG_STREAK).map { locked.at(it) }
        for (night in listOf(false, true)) {
            val shade = if (night) "dark" else "light"
            cases.forEachIndexed { index, content ->
                val photo = if (content === sample) samplePhoto() else null
                save(File(sheets, "case$index-$shade.png"), cards(content, WidgetKind.entries, night, photo))
            }
            save(File(sheets, "moods-$shade.png"), MOOD_DAYS.flatMap { cards(open.at(it), listOf(WidgetKind.TODAY), night) })
        }
    }

    /** 그림이 한도를 넘으면 운영체제가 위젯을 받지 않음. 폴더블처럼 넓은 칸과 여러 크기까지 */
    @Test
    fun month_pictures_stay_in_the_bitmap_room() = withDiary { db ->
        val open = repository(db)
        val contents = months(open) + listOf(LONG_STREAK, FEW_ENTRIES, NOTHING).map { open.at(it) } + checkNotNull(open.sample())
        for (look in LOOKS.values) {
            for (content in contents) {
                val frame = with(koin.get<WidgetFrames>()) { content.copy(setup = content.setup.copy(look = look)).frame(null) }
                val month = frame.day.month
                for (width in listOf(110, 340, 700)) {
                    for (numbers in listOf(false, true)) {
                        for (sizes in listOf(1, 2, 4)) {
                            val pitch = (width / GridSpec.COLUMNS).dp
                            val spec = GridSpec(pitch - 4.dp, pitch, pitch, month.weeks, numbers)
                            val painter = GridPainter(context, frame, month, spec, sizes)
                            val faces = painter.faces()
                            val marks = listOf(painter.empties(), painter.today(), painter.writtenCircles(), painter.writtenChecks())
                            val bytes = (marks + faces?.day + faces?.night).filterNotNull().sumOf { it.allocationByteCount }
                            val room = bitmapRoom(context, sizes)
                            if (bytes > room) problems += "$look $width 숫자 $numbers 크기 $sizes 견본 ${frame.isSample}: $bytes > $room"
                        }
                    }
                }
            }
        }
    }

    private fun withDiary(test: suspend (DiaryDatabase) -> Unit) {
        val file = File(context.cacheDir, "widget-fit.db").also { it.delete() }
        val db = koin.get<DatabaseFactory>().createAt(file.path)
        try {
            runBlocking {
                db.entryDao().insertAll(diary(koin.get<Today>().read()))
                test(db)
            }
        } finally {
            db.close()
            file.delete()
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun repository(db: DiaryDatabase, locked: Boolean = false): WidgetRepository {
        val lock = object : LockRepository by koin.get<LockRepository>() {
            override val settings = flowOf(LockSettings(enabled = locked))
        }
        return WidgetRepository(
            lazyOf(db),
            koin.get(),
            context.cacheDir.path.toPath(),
            koin.get(),
            koin.inject(),
            lock,
            koin.get(),
            { true }
        )
    }

    private suspend fun WidgetRepository.at(day: Int): WidgetContent = checkNotNull(read(day..day))

    private suspend fun samplePhoto(): Bitmap = widgetSamplePhoto().let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    /** 주 수가 다른 달을 하나씩 */
    private suspend fun months(repository: WidgetRepository): List<WidgetContent> =
        (LONG_STREAK downTo LONG_STREAK - 330 step 28).map { repository.at(it) }.distinctBy { it.days.first().month.weeks }

    /** 크기마다 한 장씩 */
    private suspend fun cards(content: WidgetContent, kinds: List<WidgetKind>, night: Boolean, photo: Bitmap? = null): List<Bitmap> {
        val frame = with(koin.get<WidgetFrames>()) { content.frame(photo) }
        return withContext(Dispatchers.Main) {
            WIDGETS.values.filter { it.kind in kinds }.map { widget ->
                async {
                    val root = root(widget.kind, SHOWN.getValue(widget.start), 1f, frame, night)
                    val where = "${content.setup.look} ${widget.kind.id} ${widget.start}"
                    root.inspect(root) { problems += "$where: $it" }
                    createBitmap(root.width, root.height).also { root.draw(Canvas(it)) }
                }
            }.awaitAll()
        }
    }

    private fun save(file: File, cards: List<Bitmap>) {
        val gap = 24
        val across = 3200
        var x = gap
        var y = gap
        var row = 0
        val places = cards.map { card ->
            if (x + card.width > across) {
                x = gap
                y += row + gap
                row = 0
            }
            (x to y).also {
                x += card.width + gap
                row = maxOf(row, card.height)
            }
        }
        val sheet = createBitmap(across, y + row + gap)
        val canvas = Canvas(sheet).apply { drawColor(Color.GRAY) }
        cards.zip(places).forEach { (card, place) -> canvas.drawBitmap(card, place.first.toFloat(), place.second.toFloat(), null) }
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
        val root = root(kind, size, font, frame)
        val where = "${kind.id} ${size.width.value.toInt()}x${size.height.value.toInt()} x$font"
        val found = mutableListOf<String>()
        root.inspect(root) { found += "$where: $it" }
        if (found.isNotEmpty()) {
            problems += found
            picture(root, where)
        }
    }

    private suspend fun root(kind: WidgetKind, size: DpSize, font: Float, frame: WidgetFrame, night: Boolean = false): FrameLayout {
        val scaled = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                fontScale = font
                val shade = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or shade
            }
        )
        val views = Drawn(WIDGETS.values.first { it.kind == kind }, frame).compose(scaled, size = size)
        val root = FrameLayout(scaled)
        root.addView(views.apply(scaled, root))
        val density = scaled.resources.displayMetrics.density
        val width = (size.width.value * density).roundToInt()
        val height = (size.height.value * density).roundToInt()
        root.measure(exactly(width), exactly(height))
        root.layout(0, 0, width, height)
        root.settle()
        return root
    }

    /** 기분을 넘기는 움직임의 첫 장면은 얼굴이 칸 밖에 있음 */
    private fun View.settle() {
        clearAnimation()
        if (this is ViewGroup) children.forEach { it.settle() }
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
            text.isEmpty() || stories.any { text.startsWith(it.take(4)) } -> null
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
        fun entry(date: LocalDate, mood: Mood?, text: String = BODY) =
            EntryEntity("fit$date", date.toString(), "09:00", "", text, mood?.id, null, null, false, 0, 0, null, null, null, null)

        fun at(day: Int) = today.plus(DatePeriod(days = day))

        fun yearBefore(day: Int) = at(day).minus(DatePeriod(years = 1))
        return (LONG_STREAK downTo LONG_STREAK - 364).map { entry(at(it), Mood.entries[(-it) % Mood.entries.size]) } +
            entry(at(NO_MOOD), null) +
            entry(yearBefore(MOOD_MEMORY), Mood.GOOD, text = "") +
            entry(yearBefore(EMPTY_MEMORY), null, text = "") +
            MOOD_DAYS.mapIndexed { index, day -> entry(at(day), Mood.entries[index]) }
    }

    private companion object {
        const val BODY = "퇴근길에 한강까지 걸었다. 바람이 차가워졌는데 그래서 더 좋았다."
        const val LONG_STREAK = -61
        const val AFTER_LONG_STREAK = -60
        const val FEW_ENTRIES = -40
        const val NO_MOOD = FEW_ENTRIES + 2
        const val NOTHING = -3_000

        /** 지난 오늘에 기분만 있거나 아무것도 없음 */
        const val MOOD_MEMORY = -1_500
        const val EMPTY_MEMORY = -2_000
        val MOOD_DAYS = -20 until -20 + Mood.entries.size
        val LOOKS =
            MoodTheme.entries.associate { it.id to ShownMoodLook(it) } +
                mapOf(
                    "shape-sticker" to ShownMoodLook(MoodTheme.SHAPE, sticker = true),
                    "clay-long-glasses" to ShownMoodLook(MoodTheme.CLAY, hair = ClayHair.LONG, skin = ClaySkin.SKIN6, glasses = true),
                    "clay-bun" to ShownMoodLook(MoodTheme.CLAY, hair = ClayHair.BUN, skin = ClaySkin.SKIN1)
                )
        val SHOWN =
            mapOf(
                WidgetSize.SMALL to DpSize(160.dp, 170.dp),
                WidgetSize.ROW to DpSize(340.dp, 64.dp),
                WidgetSize.MEDIUM to DpSize(340.dp, 165.dp),
                WidgetSize.LARGE to DpSize(340.dp, 340.dp)
            )
        val FONTS = listOf(1f, 2f)
        val SIZES =
            listOf(110, 150, 180, 240, 250, 290, 340).flatMap { width ->
                listOf(51, 64, 110, 160, 190, 340).map { DpSize(width.dp, it.dp) }
            }
    }
}
