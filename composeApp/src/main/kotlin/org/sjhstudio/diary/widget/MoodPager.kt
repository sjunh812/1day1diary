package org.sjhstudio.diary.widget

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.sjhstudio.diary.R
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetLink
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.model.WidgetTarget
import org.sjhstudio.diary.core.widget.WidgetMoodName
import org.sjhstudio.diary.core.widget.WidgetToday

/** 한 번에 보이는 얼굴 */
internal const val MOODS_ON_PAGE = 5

private val PAGE = intPreferencesKey("mood_page")
private val PAGE_DAY = stringPreferencesKey("mood_page_day")

/** [더보기]로 넘긴 자리. 날이 바뀌면 처음부터 */
internal fun Preferences.moodPage(day: String): Int = if (this[PAGE_DAY] == day) this[PAGE] ?: 0 else 0

internal fun Preferences.nextMoodPage(day: String): Preferences = toMutablePreferences().apply {
    this[PAGE] = moodPage(day) + 1
    this[PAGE_DAY] = day
}

/** 미리 그린 쪽. 그 사이 일기나 설정, 날이 바뀌었으면 쓰지 않음 */
internal class MoodPageViews(private val frame: WidgetFrame, private val state: Preferences, val views: RemoteViews) {
    fun shows(frame: WidgetFrame?, state: Preferences): Boolean = frame === this.frame && state == this.state
}

/** 넘길 기분이 보이는지 */
internal fun WidgetFrame.picksMood(kind: WidgetKind, size: DpSize?): Boolean =
    kind == WidgetKind.TODAY && day.today is WidgetToday.Before && size?.widgetSize(kind) != WidgetSize.SMALL

/** 오늘 일기를 쓰면 처음부터 */
internal suspend fun forgetMoodPages(context: Context, ids: List<Int>) {
    val manager = GlanceAppWidgetManager(context)
    ids.forEach { id ->
        updateAppWidgetState(context, manager.getGlanceIdBy(id)) { state ->
            state.remove(PAGE)
            state.remove(PAGE_DAY)
        }
    }
}

/** Glance가 이름으로 찾아 인자 없이 만듦(`proguard-rules.pro`) */
class MoreMoods :
    ActionCallback,
    KoinComponent {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val day = get<Today>().read().toString()
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { it.nextMoodPage(day) }
        get<WidgetPainter>().draw(GlanceAppWidgetManager(context).getAppWidgetId(glanceId))
    }
}

internal class MoodPagerSpec(val page: Int, val face: Dp, val size: WidgetSize, val showNames: Boolean)

/**
 * 기분 다섯 개씩 옆으로 넘기는 줄
 * Glance에는 옆으로 미는 움직임이 없어 이 줄만 `ViewFlipper`로 둠
 * 쪽마다 같은 뷰를 다시 쓰게(`addStableView`) 해야 넘길 때 밀림. API 31 아래는 움직임 없이 바뀜
 */
internal fun moodPager(context: Context, frame: WidgetFrame, spec: MoodPagerSpec): RemoteViews {
    val slides = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ValueAnimator.areAnimatorsEnabled()
    val layout = if (slides) R.layout.widget_mood_pager else R.layout.widget_mood_pager_still
    val pager = RemoteViews(context.packageName, layout)
    pager.removeAllViews(R.id.widget_mood_pager)
    val pages = frame.moods.chunked(MOODS_ON_PAGE)
    pages.forEachIndexed { index, moods ->
        val row = RemoteViews(context.packageName, R.layout.widget_mood_page)
        row.removeAllViews(R.id.widget_mood_page)
        moods.forEach { row.addKept(R.id.widget_mood_page, moodCell(context, frame, it, spec), it.mood.ordinal) }
        pager.addKept(R.id.widget_mood_pager, row, index)
    }
    pager.setDisplayedChild(R.id.widget_mood_pager, spec.page % pages.size)
    return pager
}

private fun moodCell(context: Context, frame: WidgetFrame, choice: WidgetMoodName, spec: MoodPagerSpec): RemoteViews {
    val cell = RemoteViews(context.packageName, R.layout.widget_mood_cell)
    frame.face(choice.mood, spec.face)?.let { cell.setArt(R.id.widget_mood_face, it) }
    // API 31 아래는 뷰 크기를 바꿀 수 없어 안쪽 여백으로 줄임
    val inset = ((WidgetMetrics.PickFace - spec.face).value / 2 * context.resources.displayMetrics.density).toInt()
    cell.setViewPadding(R.id.widget_mood_face, inset, inset, inset, inset)
    if (spec.showNames) {
        cell.setTextViewText(R.id.widget_mood_label, choice.name)
        cell.setTextViewTextSize(R.id.widget_mood_label, TypedValue.COMPLEX_UNIT_DIP, WidgetType.MICRO.size * context.widgetFontScale())
        cell.setLabelColor(frame.colors.secondaryArgb, frame.night)
    } else {
        cell.setViewVisibility(R.id.widget_mood_label, View.GONE)
    }
    cell.setContentDescription(R.id.widget_mood_cell, choice.name)
    val link = WidgetLink(WidgetKind.TODAY, spec.size, WidgetTarget.Today(choice.mood))
    // 주소가 기분마다 달라 요청 번호가 같아도 섞이지 않음
    cell.setOnClickPendingIntent(
        R.id.widget_mood_cell,
        openOnTap(context, link)
    )
    return cell
}

private fun RemoteViews.setLabelColor(color: DayNightArgb, night: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setColorInt(R.id.widget_mood_label, "setTextColor", color.day, color.night)
    } else {
        setTextColor(R.id.widget_mood_label, if (night) color.night else color.day)
    }
}
