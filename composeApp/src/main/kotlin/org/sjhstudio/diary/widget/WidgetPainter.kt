package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.state.getAppWidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetLink
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.model.quietly
import org.sjhstudio.diary.core.widget.UndrawnWidgets

/**
 * 놓인 위젯을 부른 자리에서 바로 그려 보냄
 * Glance의 `update`는 WorkManager가 그리는데, 앱에서 홈으로 나올 때 그 작업을 멈추는 휴대폰이 있음(삼성)
 * Glance는 멈춘 작업을 살아 있다고 보고 바뀐 크기와 내용을 넘겨, 위젯이 옛 모습으로 남음
 */
class WidgetPainter(private val context: Context, private val frames: WidgetFrames) {
    /** 같은 위젯을 겹쳐 그리면 앞선 그리기가 실패함. 차례로 그려 마지막 크기와 내용이 남음 */
    private val turn = Mutex()

    val undrawn = UndrawnWidgets()

    /** Glance는 새로 그릴 때마다 0.2초를 기다려, [더보기]를 누르기 전에 다음 쪽을 그려 둠 */
    private val nextPages = mutableMapOf<Int, MoodPageViews>()

    suspend fun draw(id: Int) {
        show(id)
        prepareNextPage(id)
    }

    /** 크기는 차례가 왔을 때 읽음 */
    private suspend fun show(id: Int) = turn.withLock {
        val manager = AppWidgetManager.getInstance(context) ?: return@withLock
        val next = nextPages.remove(id)
        // 그 사이 지운 위젯
        val widget = manager.widget(id) ?: return@withLock
        // 읽지 못하면 위젯은 안내를 그림
        val read = orElseOnFailure(false) { frames.ready().let { true } }
        val views = orElseOnFailure(null) {
            val state = widget.state(id)
            next?.takeIf { read && it.shows(frames.ready(), state) }?.views ?: manager.compose(widget, id, state)
        }
        // 그리지 못하면 보이던 일기 대신 안내
        val shown = views != null && orElseOnFailure(false) { manager.updateAppWidget(id, views).let { true } }
        undrawn.drawn(id, complete = read && shown)
        if (!shown) manager.updateAppWidget(id, openAppFirst(widget))
    }

    private suspend fun prepareNextPage(id: Int) = quietly {
        turn.withLock {
            val manager = AppWidgetManager.getInstance(context) ?: return@withLock
            val widget = manager.widget(id) ?: return@withLock
            val frame = frames.ready() ?: return@withLock
            if (!frame.picksMood(widget.kind, size(id))) return@withLock
            val state = widget.state(id).nextMoodPage(frame.day.date.toString())
            nextPages[id] = MoodPageViews(frame, state, manager.compose(widget, id, state))
        }
    }

    private fun AppWidgetManager.widget(id: Int): DiaryWidget? {
        val receiver = getAppWidgetInfo(id)?.provider?.className
        return WIDGETS.entries.firstOrNull { it.key.name == receiver }?.value
    }

    private suspend fun DiaryWidget.state(id: Int): Preferences =
        getAppWidgetState(context, GlanceAppWidgetManager(context).getGlanceIdBy(id))

    /** Glance는 화면 스레드에서 그림 */
    private suspend fun AppWidgetManager.compose(widget: DiaryWidget, id: Int, state: Preferences): RemoteViews =
        withContext(Dispatchers.Main) {
            widget.compose(context, GlanceAppWidgetManager(context).getGlanceIdBy(id), getAppWidgetOptions(id), state = state)
        }

    private fun openAppFirst(widget: DiaryWidget) = RemoteViews(context.packageName, R.layout.widget_message).apply {
        // 홈 화면이 글을 읽으면 앱에서 고른 언어 대신 기기 언어로 나옴
        setTextViewText(R.id.widget_message, ContextCompat.getContextForLanguage(context).getString(R.string.widget_open_app))
        setOnClickPendingIntent(android.R.id.background, openOnTap(context, WidgetLink(widget.kind, widget.start, WidgetTarget.App)))
    }

    /**
     * 하나를 그리지 못해도 나머지는 그림
     * 앱 잠금을 켜면 일기 글과 사진부터 가리게 지난 오늘을 먼저
     */
    suspend fun drawAll() {
        val ids = placed().sortedByDescending { it.widget.kind == WidgetKind.MEMORY }.map { it.id }
        ids.forEach { quietly { show(it) } }
        ids.forEach { prepareNextPage(it) }
    }

    /** 홈 화면에 놓인 위젯 */
    fun placed(): List<Placed> {
        val manager = AppWidgetManager.getInstance(context) ?: return emptyList()
        return WIDGETS.flatMap { (receiver, widget) ->
            manager.getAppWidgetIds(ComponentName(context, receiver)).map { Placed(it, widget) }
        }
    }

    suspend fun size(id: Int): DpSize? = with(GlanceAppWidgetManager(context)) { getAppWidgetSizes(getGlanceIdBy(id)).firstOrNull() }

    class Placed(val id: Int, val widget: DiaryWidget)
}
