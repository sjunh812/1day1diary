package org.sjhstudio.diary.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import java.time.ZonedDateTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.dsl.module
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.PlacedWidget
import org.sjhstudio.diary.core.widget.PlacedWidgets
import org.sjhstudio.diary.core.widget.WidgetAdder
import org.sjhstudio.diary.core.widget.WidgetHost
import org.sjhstudio.diary.core.widget.WidgetToday
import org.sjhstudio.diary.core.widget.sizes
import org.sjhstudio.diary.helper.afterStartup

/**
 * 종류와 처음 크기마다 하나. 추가 창에 크기를 넘길 수 없어 크기마다 따로 둠([sizes])
 * 이름을 바꾸면 사용자가 놓은 위젯이 사라짐
 */
abstract class DiaryWidgetReceiver :
    GlanceAppWidgetReceiver(),
    KoinComponent {
    /** 그리는 일만 [WidgetPainter]로 돌리고 나머지는 Glance가 함 */
    final override fun onReceive(context: Context, intent: Intent) = when (intent.action) {
        // 놓을 때, 부팅과 앱 업데이트 뒤, 새 휴대폰으로 옮긴 뒤
        AppWidgetManager.ACTION_APPWIDGET_UPDATE, AppWidgetManager.ACTION_APPWIDGET_RESTORED -> {
            scheduleNextDay(context)
            draw(context, intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: IntArray(0))
        }

        AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED ->
            draw(context, intArrayOf(intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)))

        else -> super.onReceive(context, intent)
    }

    private fun draw(context: Context, ids: IntArray) = afterStartup(onTimeout = { scheduleRetry(context) }) {
        val painter = get<WidgetPainter>()
        ids.forEach { painter.draw(it) }
    }
}

class TodayWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = TodayWidget(WidgetSize.MEDIUM)
}

class TodaySmallWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = TodayWidget(WidgetSize.SMALL)
}

class TodayRowWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = TodayWidget(WidgetSize.ROW)
}

class StreakWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = StreakWidget(WidgetSize.MEDIUM)
}

class StreakSmallWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = StreakWidget(WidgetSize.SMALL)
}

class MonthWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = MonthWidget(WidgetSize.MEDIUM)
}

class MonthSmallWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = MonthWidget(WidgetSize.SMALL)
}

class MonthLargeWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = MonthWidget(WidgetSize.LARGE)
}

class MemoryWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = MemoryWidget(WidgetSize.MEDIUM)
}

class MemorySmallWidgetReceiver : DiaryWidgetReceiver() {
    override val glanceAppWidget = MemoryWidget(WidgetSize.SMALL)
}

/** 자정이 지났거나 시각, 시간대, 언어, 글자 크기가 바뀜 */
@SuppressLint("UnsafeProtectedBroadcastReceiver") // 다른 앱이 부를 수 없고(exported=false), 무엇이 깨우든 하는 일이 같음
class WidgetDayReceiver :
    BroadcastReceiver(),
    KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        if (!hasWidgets(context)) return
        // 그리다 실패해도 내일은 다시 깨어남
        scheduleNextDay(context)
        val retrying = intent.action == ACTION_RETRY
        afterStartup(onTimeout = { if (!retrying) scheduleRetry(context) }) {
            get<WidgetHost>().run {
                refresh()
                refreshSamples()
            }
        }
    }
}

internal fun redrawWidgets(context: Context) = context.sendBroadcast(Intent(context, WidgetDayReceiver::class.java))

/** 놓인 위젯을 모두 새 내용으로. 하나도 없으면 일기를 읽지 않음 */
class GlanceWidgetHost(
    private val context: Context,
    private val frames: WidgetFrames,
    private val painter: WidgetPainter,
    private val previews: WidgetPreviews
) : WidgetHost {
    override val missed get() = painter.undrawn.any

    override suspend fun refresh() {
        frames.forget()
        val placed = painter.placed()
        painter.undrawn.keepOnly(placed.mapTo(HashSet()) { it.id })
        if (placed.isNotEmpty()) {
            // 강제 종료로 지워진 예약도 앱을 열면 다시 걺
            scheduleNextDay(context)
            // 읽지 못해도 다시 그림. 보이던 일기가 안내로 바뀜
            val frame = orElseOnFailure(null) { frames.ready() }
            if (frame?.day?.today is WidgetToday.Written) {
                quietly { forgetMoodPages(context, placed.filter { it.widget.kind == WidgetKind.TODAY }.map { it.id }) }
            }
            painter.drawAll()
        }
    }

    override suspend fun refreshSamples() = previews.publish()
}

/** 홈 화면 앱마다 칸 크기가 달라 실제 크기로 이름을 정함 */
class GlancePlacedWidgets(private val painter: WidgetPainter) : PlacedWidgets {
    override suspend fun read(): Set<PlacedWidget> = painter.placed().mapNotNullTo(HashSet()) { placed ->
        val kind = placed.widget.kind
        painter.size(placed.id)?.let { PlacedWidget(kind, it.widgetSize(kind)) }
    }
}

/** 홈 화면 앱이 추가 창을 띄울 수 있을 때만(API 26부터) */
class GlanceWidgetAdder(private val context: Context) : WidgetAdder {
    override val style = HomeScreenStyle.ANDROID

    override val canAdd: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

    // 추가 창에도 내 일기 대신 위젯을 고르는 화면과 같은 견본
    override suspend fun add(kind: WidgetKind, size: WidgetSize): Boolean {
        val receiver = WIDGETS.entries.first { it.value.kind == kind && it.value.start == size }.key
        return canAdd && GlanceAppWidgetManager(context).requestPinGlanceAppWidget(receiver)
    }
}

internal val widgetModule =
    module {
        single { WidgetFrames(get(), get(), get(), get()) }
        single { WidgetPainter(get(), get()) }
        single<WidgetHost> { GlanceWidgetHost(get(), get(), get(), get()) }
        single { WidgetPreviews(get(), get(), get()) }
        single<WidgetAdder> { GlanceWidgetAdder(get()) }
        single<PlacedWidgets> { GlancePlacedWidgets(get()) }
    }

internal val WIDGETS: Map<Class<out DiaryWidgetReceiver>, DiaryWidget> =
    mapOf(
        TodayWidgetReceiver::class.java to TodayWidget(WidgetSize.MEDIUM),
        TodaySmallWidgetReceiver::class.java to TodayWidget(WidgetSize.SMALL),
        TodayRowWidgetReceiver::class.java to TodayWidget(WidgetSize.ROW),
        StreakWidgetReceiver::class.java to StreakWidget(WidgetSize.MEDIUM),
        StreakSmallWidgetReceiver::class.java to StreakWidget(WidgetSize.SMALL),
        MonthWidgetReceiver::class.java to MonthWidget(WidgetSize.MEDIUM),
        MonthSmallWidgetReceiver::class.java to MonthWidget(WidgetSize.SMALL),
        MonthLargeWidgetReceiver::class.java to MonthWidget(WidgetSize.LARGE),
        MemoryWidgetReceiver::class.java to MemoryWidget(WidgetSize.MEDIUM),
        MemorySmallWidgetReceiver::class.java to MemoryWidget(WidgetSize.SMALL)
    )

private fun hasWidgets(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context) ?: return false
    return WIDGETS.keys.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
}

/** 일기 알림처럼 몇 분 늦어도 돼 정확한 알람 권한 없이 깨움 */
private fun scheduleNextDay(context: Context) = wakeAt(context, nextDay(ZonedDateTime.now()).toInstant().toEpochMilli(), WINDOW_MILLIS)

/** 서머타임으로 자정이 없는 날에도 다음 날의 첫 시각 */
internal fun nextDay(now: ZonedDateTime): ZonedDateTime = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)

/** 느린 휴대폰이 부팅 직후 시간 안에 못 그리면 어제 모습이 남아 조금 뒤 한 번 더 */
private fun scheduleRetry(context: Context) = wakeAt(context, System.currentTimeMillis() + RETRY_MILLIS, RETRY_MILLIS, ACTION_RETRY)

private fun wakeAt(context: Context, time: Long, window: Long, action: String? = null) {
    val wake =
        PendingIntent.getBroadcast(
            context,
            0,
            // 동작 이름이 다르면 예약도 따로라 다음 날 예약이 남음
            Intent(context, WidgetDayReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    context.getSystemService(AlarmManager::class.java)?.setWindow(AlarmManager.RTC, time, window, wake)
}

private const val WINDOW_MILLIS = 10 * 60 * 1000L
private const val RETRY_MILLIS = 60 * 1000L
private const val ACTION_RETRY = "org.sjhstudio.diary.widget.RETRY"
