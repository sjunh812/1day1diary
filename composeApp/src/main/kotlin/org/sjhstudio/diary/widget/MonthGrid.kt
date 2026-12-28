package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.Composable
import androidx.core.graphics.createBitmap
import androidx.core.os.BundleCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.layout.Box
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import kotlin.math.sqrt
import org.sjhstudio.diary.core.widget.WidgetCellState
import org.sjhstudio.diary.core.widget.WidgetMark
import org.sjhstudio.diary.core.widget.WidgetMonth

/**
 * 한 달 치 얼굴
 * 칸마다 뷰를 두면 위젯의 뷰 개수 한도를 넘어 그림으로 그림
 * 라이트·다크에서 색이 다른 것은 따로 그려 홈 화면이 색을 입히게 함
 */
@Composable
internal fun MonthGrid(frame: WidgetFrame, spec: GridSpec) {
    val painter = GridPainter(LocalContext.current, frame, frame.day.month, spec, LocalAppWidgetOptions.current.sizeCount())
    Box(GlanceModifier.size(spec.width, spec.height)) {
        painter.empties()?.let { Layer(it, if (spec.numbers) frame.colors.secondary else frame.colors.empty, spec) }
        painter.today()?.let { Layer(it, frame.colors.ring, spec) }
        painter.writtenCircles()?.let { Layer(it, frame.colors.accentSoft, spec) }
        painter.writtenChecks()?.let { Layer(it, frame.colors.accent, spec) }
        painter.faces()?.let { Picture(it, GlanceModifier.size(spec.width, spec.height)) }
    }
}

/** 홈 화면이 이 위젯에 쓸 크기 수. 안드로이드 12 아래는 세로와 가로 둘 */
private fun Bundle.sizeCount(): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 2
    return BundleCompat.getParcelableArrayList(this, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)?.size?.coerceAtLeast(1)
        ?: 2
}

@Composable
private fun Layer(bitmap: Bitmap, color: ColorProvider, spec: GridSpec) = Image(
    ImageProvider(bitmap),
    contentDescription = null,
    modifier = GlanceModifier.size(spec.width, spec.height),
    colorFilter = ColorFilter.tint(color)
)

private class GridPainter(
    context: Context,
    private val frame: WidgetFrame,
    private val month: WidgetMonth,
    private val spec: GridSpec,
    sizes: Int
) {
    // Canvas에도 density가 있어 다른 이름으로
    private val pixels = context.resources.displayMetrics.density
    private val cell = spec.cell.value * pixels

    // 위젯 하나가 넘기는 그림은 화면 1.5장까지. 홈 화면이 쓸 크기마다 한 벌씩 넘기고 폴더블은 접었을 때와 폈을 때로 네 벌
    private val limit = context.resources.displayMetrics.run { widthPixels * heightPixels * SCREENS * COLOR_BYTES } / sizes
    private val area = spec.width.value * spec.height.value * pixels * pixels

    // 날짜와 동그라미가 얼굴보다 먼저 또렷하게. 접은 화면에서 펼친 화면의 큰 달력을 그려도 얼굴 몫의 절반은 남김
    private val maskShare = fit(limit / 2, area * masks())
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val number =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT
            textSize = WidgetType.CAPTION.size * context.widgetFontScale() * pixels
        }

    /** 안 쓴 날. 대에서는 날짜, 소와 중에서는 옅은 동그라미 */
    fun empties(): Bitmap? = layer(WidgetCellState.EMPTY, WidgetCellState.TODAY.takeIf { spec.numbers }) { index, x, y ->
        if (spec.numbers) {
            drawText(month.days[index].label, x, y - (number.ascent() + number.descent()) / 2, number)
        } else {
            drawCircle(x, y, cell / 2, fill)
        }
    }

    /** 오늘인데 아직 안 씀 */
    fun today(): Bitmap? = layer(WidgetCellState.TODAY) { _, x, y ->
        line.strokeWidth = RING * pixels
        drawCircle(x, y, (cell - line.strokeWidth) / 2, line)
    }

    fun writtenCircles(): Bitmap? = layer(WidgetCellState.WRITTEN) { _, x, y -> drawCircle(x, y, cell / 2, fill) }

    fun writtenChecks(): Bitmap? = layer(WidgetCellState.WRITTEN) { _, x, y ->
        line.strokeWidth = WidgetMark.checkLine(spec.cell).value * pixels
        val unit = cell * WidgetMark.ICON / ICON_BOX
        drawPath(
            Path().apply {
                moveTo(x + CHECK_SIDE * unit, y - CHECK_TOP * unit)
                lineTo(x - CHECK_TURN * unit, y + CHECK_BOTTOM * unit)
                lineTo(x - CHECK_SIDE * unit, y)
            },
            line
        )
    }

    fun faces(): WidgetArt? {
        val night = faces(WidgetArt::night)
        return faces(WidgetArt::day, twice = night != null)?.let { WidgetArt(it, night) }
    }

    private fun faces(pick: (WidgetArt) -> Bitmap?, twice: Boolean = true): Bitmap? {
        val art = month.days.map { day -> day.mood?.let { frame.face(it, spec.cell) }?.let(pick) }
        if (art.all { it == null }) return null
        val share = fit(limit - area * masks() * maskShare * maskShare, area * COLOR_BYTES * if (twice) 2 else 1)
        return layer(WidgetCellState.MOOD, config = Bitmap.Config.ARGB_8888, share = share) { index, x, y ->
            art[index]?.let { drawBitmap(it, null, RectF(x - cell / 2, y - cell / 2, x + cell / 2, y + cell / 2), fill) }
        }
    }

    /** [bytes]짜리 그림을 [room]에 맞추려고 가로세로를 줄이는 비율 */
    private fun fit(room: Float, bytes: Float): Float = if (bytes <= room) 1f else sqrt(room / bytes)

    /** 얼굴 말고 겹쳐 보낼 그림 수. 점 하나에 1바이트 */
    private fun masks(): Int = month.days.map { it.state }.distinct().sumOf { state ->
        when (state) {
            WidgetCellState.MOOD -> 0
            WidgetCellState.WRITTEN -> 2
            WidgetCellState.EMPTY, WidgetCellState.TODAY -> 1
        }
    }

    private fun layer(
        vararg states: WidgetCellState?,
        // 시스템이 견본을 저장할 때 투명도만 있는 그림을 잃음
        config: Bitmap.Config = if (frame.isSample) Bitmap.Config.ARGB_8888 else Bitmap.Config.ALPHA_8,
        share: Float = maskShare,
        draw: Canvas.(index: Int, x: Float, y: Float) -> Unit
    ): Bitmap? {
        val days = month.days.indices.filter { month.days[it].state in states }
        if (days.isEmpty()) return null
        val scale = pixels * share
        val bitmap = createBitmap((spec.width.value * scale).toInt() + 1, (spec.height.value * scale).toInt() + 1, config)
        val canvas = Canvas(bitmap)
        canvas.scale(share, share)
        for (index in days) {
            val slot = month.leading + index
            canvas.draw(
                index,
                slot % GridSpec.COLUMNS * spec.pitchX.value * pixels + cell / 2,
                slot / GridSpec.COLUMNS * spec.pitchY.value * pixels + cell / 2
            )
        }
        return bitmap
    }

    private companion object {
        const val RING = 1.5f
        const val SCREENS = 1.5f
        const val COLOR_BYTES = 4
        const val ICON_BOX = 24f

        // 가운데에서 잰 체크의 꺾이는 자리(24칸 기준)
        const val CHECK_SIDE = 8
        const val CHECK_TOP = 6
        const val CHECK_TURN = 3
        const val CHECK_BOTTOM = 5
    }
}
