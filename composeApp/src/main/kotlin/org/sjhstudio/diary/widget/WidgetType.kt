package org.sjhstudio.diary.widget

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight

/** 디자인 시스템 글자 단계. 위젯은 기기 기본 글꼴 */
internal enum class WidgetType(val size: Int, val weight: FontWeight) {
    DISPLAY(28, FontWeight.Bold),
    TITLE1(22, FontWeight.Bold),
    TITLE2(20, FontWeight.Bold),
    HEADLINE(17, FontWeight.Bold),
    SUBHEAD(15, FontWeight.Bold),
    BODY(15, FontWeight.Normal),
    CAPTION(13, FontWeight.Normal),
    MICRO(12, FontWeight.Normal)
}

/** 칸은 글자를 따라 커지지 않아 1.3배까지만 */
private const val MAX_FONT_SCALE = 1.3f

/** 여기까지는 키우지 않고, [BIG_TEXT_STEP]만큼 더 크면 끝까지 키움 */
private val BIG_TEXT_FROM = DpSize(130.dp, 160.dp)
private val BIG_TEXT_STEP = 30.dp

/** 키운 글자가 잘리지 않게 [size] 칸에 맞는 글자 배율을 함께 넘김 */
internal class WidgetContext(base: Context, size: DpSize) : ContextWrapper(base) {
    val fontScale: Float = base.resources.configuration.fontScale.coerceAtMost(largest(size))
    val homePaint: TextPaint = base.homePaint()

    private fun largest(size: DpSize): Float {
        val spare = minOf(size.width - BIG_TEXT_FROM.width, size.height - BIG_TEXT_FROM.height) / BIG_TEXT_STEP
        return 1f + (MAX_FONT_SCALE - 1f) * spare.coerceIn(0f, 1f)
    }
}

internal fun Context.widgetFontScale(): Float = (this as? WidgetContext)?.fontScale ?: 1f

/** 홈 화면이 글을 그릴 때와 글꼴도 재는 방식도 같게. 앱의 기본값으로 재면 삼성 휴대폰에서 글이 넘침 */
internal fun Context.widgetPaint(style: Int): TextPaint = TextPaint((this as? WidgetContext)?.homePaint ?: homePaint()).apply {
    typeface = Typeface.create(typeface, style)
}

private fun Context.homePaint(): TextPaint = TextView(ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault)).paint

/** 안드로이드 14부터 큰 글자는 덜 커져 시스템이 거꾸로 셈함. 비례하지 않아 [shrink]는 셈하기 전에 곱함 */
internal fun WidgetType.sp(context: Context, shrink: Float = 1f): TextUnit {
    val metrics = context.resources.displayMetrics
    val pixels = pixels(context) * shrink
    val sp =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, pixels, metrics)
        } else {
            pixels / TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, metrics)
        }
    return sp.sp
}

internal val Context.density: Float get() = resources.displayMetrics.density

private fun WidgetType.pixels(context: Context): Float = size * context.widgetFontScale() * context.density

/** 홈 화면이 그리는 픽셀 크기로 재야 폭이 맞음. 폭은 글자 크기에 꼭 비례하지 않아 [shrink]마다 다시 잼 */
internal fun WidgetType.paint(context: Context, shrink: Float = 1f): TextPaint =
    context.widgetPaint(if (weight == FontWeight.Bold) Typeface.BOLD else Typeface.NORMAL).also { it.textSize = pixels(context) * shrink }
