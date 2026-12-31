package org.sjhstudio.diary.widget

import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.widget.WidgetMark

/** 화면 읽기는 [speech] 하나로 읽음 */
@Composable
internal fun Card(
    color: ColorProvider,
    speech: String?,
    modifier: GlanceModifier = GlanceModifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) = Box(
    modifier =
        modifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(color))
            .let { if (speech == null) it else it.semantics { contentDescription = speech } },
    contentAlignment = contentAlignment,
    content = content
)

/** 남는 높이는 위아래로 똑같이. 큰 글자로 시작해 얼굴로 끝나면 글자 위의 빈 곳([headSpace])만큼 [top]을 줄임 */
@Composable
internal fun CardColumn(
    top: Dp = WidgetMetrics.Padding,
    bottom: Dp = WidgetMetrics.Padding,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) = Column(
    modifier =
        GlanceModifier.fillMaxSize()
            .padding(start = WidgetMetrics.Padding, top = top, end = WidgetMetrics.Padding, bottom = bottom),
    verticalAlignment = Alignment.CenterVertically,
    horizontalAlignment = horizontalAlignment,
    content = content
)

@Composable
internal fun Gap(height: Dp) = Spacer(GlanceModifier.height(height))

@Composable
internal fun Picture(
    bitmap: Bitmap,
    modifier: GlanceModifier = GlanceModifier,
    alpha: Float? = null,
    contentScale: ContentScale = ContentScale.Fit
) = if (alpha == null) {
    Image(ImageProvider(bitmap), contentDescription = null, modifier = modifier, contentScale = contentScale)
} else {
    Image(ImageProvider(bitmap), contentDescription = null, alpha = alpha, modifier = modifier, contentScale = contentScale)
}

/** 라이트·다크 그림이 다르면 홈 화면이 고르게 함. Glance의 그림은 한 장만 받아 뷰로 넣음 */
@Composable
internal fun Picture(art: WidgetArt, modifier: GlanceModifier = GlanceModifier) {
    if (art.night == null) return Picture(art.day, modifier)
    val views = RemoteViews(LocalContext.current.packageName, R.layout.widget_picture)
    views.setArt(R.id.widget_picture, art)
    AndroidRemoteViews(views, modifier)
}

internal fun RemoteViews.setArt(@IdRes view: Int, art: WidgetArt) {
    if (art.night != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setIcon(view, "setImageIcon", Icon.createWithBitmap(art.day), Icon.createWithBitmap(art.night))
    } else {
        setImageViewBitmap(view, art.day)
    }
}

@Composable
internal fun Tinted(@DrawableRes drawable: Int, color: ColorProvider, size: Dp) =
    Image(ImageProvider(drawable), contentDescription = null, modifier = GlanceModifier.size(size), colorFilter = ColorFilter.tint(color))

/** 옅은 강조 동그라미 위의 그림 */
@Composable
internal fun Mark(@DrawableRes icon: Int, colors: WidgetColors, size: Dp = WidgetMetrics.Mark) =
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Tinted(R.drawable.widget_circle, colors.accentSoft, size)
        Tinted(icon, colors.accent, size * WidgetMark.ICON)
    }
