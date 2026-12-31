package org.sjhstudio.diary.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.sjhstudio.diary.MainActivity
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetLink
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.ui.ShownMoodLook

/**
 * 홈 화면 위젯 하나. 내용은 [WidgetFrames]가 정하고 여기서는 그리기만
 * 이름과 간격이 칸의 실제 폭에 맞아야 해 크기는 [SizeMode.Exact]
 * [start]는 처음 놓이는 크기. 놓은 뒤에는 어느 쪽이든 크기에 맞춰 바뀜
 */
abstract class DiaryWidget(internal val kind: WidgetKind, internal val start: WidgetSize) :
    GlanceAppWidget(),
    KoinComponent {
    final override val sizeMode = SizeMode.Exact

    final override suspend fun provideGlance(context: Context, id: GlanceId) {
        // 읽지 못하면 안내를 그림
        val frame = orElseOnFailure(null) { get<WidgetFrames>().ready() }
        provideContent { Shown(frame) }
    }

    /** 안드로이드 15부터 위젯을 고르는 화면에 보임([WidgetPreviews]) */
    final override val previewSizeMode = SizeMode.Responsive(start.previews())

    final override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val sample = get<WidgetFrames>().sample()
        provideContent { Shown(sample) }
    }

    @Composable
    internal fun Shown(frame: WidgetFrame?) {
        val size = LocalSize.current
        val context = WidgetContext(LocalContext.current, size)
        CompositionLocalProvider(LocalContext provides context) {
            KeptViews(listOf(frame?.fingerprint, size, context.fontScale).hashCode()) {
                if (frame == null) OpenAppFirst() else Content(frame, size)
            }
        }
    }

    @Composable
    protected abstract fun Content(frame: WidgetFrame, size: DpSize)

    /** 기록 이전 전이거나 일기를 읽지 못함 */
    @Composable
    private fun OpenAppFirst() {
        val colors = WidgetColors(DiaryBrand.Lavender, ShownMoodLook())
        val context = LocalContext.current
        val name = context.getString(kind.title)
        val text = context.getString(R.string.widget_open_app)
        Card(colors.background, "$name, $text", GlanceModifier.clickable(open(WidgetTarget.App))) {
            CardColumn {
                Label(name, WidgetType.HEADLINE, colors.text)
                Gap(10.dp)
                Phrase(text, WidgetType.BODY, colors.text, maxLines = 3)
            }
        }
    }

    /** [target]을 여는 요청. 주소가 서로 달라 앞서 만든 요청과 섞이지 않음 */
    @Composable
    internal fun open(target: WidgetTarget): Action =
        actionStartActivity(openIntent(LocalContext.current, WidgetLink(kind, LocalSize.current.widgetSize(kind), target)))
}

/** 기기마다 칸 크기가 달라, 들어가는 것 가운데 가장 가까운 견본이 보임 */
private fun WidgetSize.previews(): Set<DpSize> = when (this) {
    // 2×2칸은 세로로 긴 홈 화면이 많음
    WidgetSize.SMALL -> setOf(
        DpSize(130.dp, 130.dp),
        DpSize(145.dp, 165.dp),
        DpSize(145.dp, 180.dp),
        DpSize(160.dp, 160.dp),
        DpSize(160.dp, 180.dp),
        DpSize(175.dp, 200.dp),
        DpSize(200.dp, 180.dp),
        DpSize(235.dp, 235.dp)
    )

    // 가장 낮은 칸에도 들어가게
    WidgetSize.ROW -> setOf(
        DpSize(240.dp, 50.dp),
        DpSize(265.dp, 50.dp),
        DpSize(290.dp, 50.dp),
        DpSize(315.dp, 50.dp),
        DpSize(340.dp, 50.dp),
        DpSize(365.dp, 50.dp)
    )

    WidgetSize.MEDIUM -> setOf(
        DpSize(240.dp, 150.dp),
        DpSize(290.dp, 150.dp),
        DpSize(300.dp, 160.dp),
        DpSize(315.dp, 160.dp),
        DpSize(340.dp, 160.dp),
        DpSize(365.dp, 200.dp),
        DpSize(400.dp, 200.dp),
        DpSize(480.dp, 220.dp)
    )

    WidgetSize.LARGE -> setOf(
        DpSize(240.dp, 300.dp),
        DpSize(300.dp, 300.dp),
        DpSize(315.dp, 300.dp),
        DpSize(340.dp, 340.dp),
        DpSize(365.dp, 410.dp),
        DpSize(400.dp, 440.dp),
        DpSize(480.dp, 480.dp)
    )
}

internal fun openIntent(context: Context, link: WidgetLink): Intent = Intent(context, MainActivity::class.java)
    .setData(link.toUri().toUri())
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/** Glance를 거치지 않는 뷰에 붙임 */
internal fun openOnTap(context: Context, link: WidgetLink): PendingIntent =
    PendingIntent.getActivity(context, 0, openIntent(context, link), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

private val WidgetKind.title: Int
    @StringRes get() = when (this) {
        WidgetKind.TODAY -> R.string.widget_today_name
        WidgetKind.STREAK -> R.string.widget_streak_name
        WidgetKind.MONTH -> R.string.widget_month_name
        WidgetKind.MEMORY -> R.string.widget_memory_name
    }
