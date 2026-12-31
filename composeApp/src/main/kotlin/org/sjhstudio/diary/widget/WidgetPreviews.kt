package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.flow.first
import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.widget.WidgetRepository

/**
 * 위젯을 고르는 화면의 견본(안드로이드 15부터). 그 아래는 `previewImage`
 * 운영체제가 한 시간에 몇 번만 받아 앱 버전, 언어, 모양이 바뀔 때만 넘김
 */
class WidgetPreviews(private val context: Context, private val repository: WidgetRepository, private val store: WelcomeStore) {
    suspend fun publish() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val look = look()
        val upToDate = store.current().widgetPreview == look && allSet()
        // 기록 이전 전에는 넘길 견본이 없음
        if (upToDate || repository.sample() == null) return
        val manager = GlanceAppWidgetManager(context)
        val sent = WIDGETS.keys.all { manager.setWidgetPreviews(it.kotlin) == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS }
        // 한도에 걸렸으면 다음 변화나 다음 실행에서 다시 넘김
        if (sent) store.widgetPreview(look)
    }

    private suspend fun look(): String {
        val setup = repository.setup.first()
        val config = context.resources.configuration
        val version = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        return listOf(version, config.locales.toLanguageTags(), setup.look, setup.brand.hashCode()).joinToString("|")
    }

    /** 새 휴대폰으로 설정만 옮겨 왔으면 견본이 비어 있음 */
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun allSet(): Boolean = AppWidgetManager.getInstance(context)
        .getInstalledProvidersForPackage(context.packageName, null)
        .all { it.generatedPreviewCategories != 0 }
}
