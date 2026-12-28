package org.sjhstudio.diary.widget

import android.os.Build
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.layout.fillMaxSize
import org.sjhstudio.diary.R

/**
 * [layout]이 앞서 그린 것과 같을 때만 홈 화면이 보이던 뷰를 다시 씀
 * 다시 쓰는 뷰에는 새로 정하지 않은 색과 누름이 그대로 남아, 배치가 바뀌면 새로 만들어야 함
 * 같은 배치에서 다시 써야 [더보기]가 옆으로 밀림([moodPager])
 */
@Composable
internal fun KeptViews(layout: Int, content: @Composable () -> Unit) {
    val name = LocalContext.current.packageName
    val root = RemoteViews(name, R.layout.widget_root)
    root.removeAllViews(R.id.widget_root)
    root.addKept(R.id.widget_root, RemoteViews(name, R.layout.widget_slot), layout)
    AndroidRemoteViews(root, R.id.widget_slot, GlanceModifier.fillMaxSize(), content)
}

/** [id]가 같은 뷰를 다시 씀. API 31 아래는 늘 새로 만듦 */
internal fun RemoteViews.addKept(parent: Int, child: RemoteViews, id: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) addStableView(parent, child, id) else addView(parent, child)
}
