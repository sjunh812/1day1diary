package org.sjhstudio.diary.feature.migration

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.migration.OriginalExporter
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.ui.launchSafely
import org.sjhstudio.diary.feature.migration.resources.Res
import org.sjhstudio.diary.feature.migration.resources.migration_export_done
import org.sjhstudio.diary.feature.migration.resources.migration_export_done_partly
import org.sjhstudio.diary.feature.migration.resources.migration_export_failed
import org.sjhstudio.diary.feature.migration.resources.migration_export_failed_left
import org.sjhstudio.diary.feature.migration.resources.migration_export_no_room
import org.sjhstudio.diary.feature.migration.resources.migration_export_occupied
import org.sjhstudio.diary.feature.migration.resources.migration_readme

/** 원본 내보내기. 앱 범위([scope])라 화면을 떠나도 끝까지 쓰고 결과를 알림 */
class OriginalExportWriter(
    private val exporter: OriginalExporter,
    private val news: OriginalExportNews,
    private val scope: CoroutineScope
) {
    /** 사용자가 고른 [target]에 씀 */
    fun write(target: SaveTarget) {
        scope.launchSafely { news.tell(withContext(Dispatchers.IO) { save(target) }) }
    }

    private suspend fun save(target: SaveTarget): StringResource {
        val complete = orElseOnFailure(false) { exporter.write(target, getString(Res.string.migration_readme)) }
        // 쓰다 만 zip을 온전한 원본으로 알고 보관하지 않게
        target.discard()
        return when {
            target.saved -> if (complete) Res.string.migration_export_done else Res.string.migration_export_done_partly
            target.left -> Res.string.migration_export_failed_left
            target.occupied -> Res.string.migration_export_occupied
            target.noRoom -> Res.string.migration_export_no_room
            else -> Res.string.migration_export_failed
        }
    }
}
