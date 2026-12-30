package org.sjhstudio.diary.feature.write

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.platform.FontInstaller

val writeFeatureModule =
    module {
        viewModel { (target: WriteTarget, restored: RestoredDraft) ->
            WriteViewModel(
                target,
                get(),
                mediaPath = get<WriteMediaPath>()::resolve,
                settings = get(),
                fonts = get<FontInstaller>(),
                plans = get(),
                places = get(),
                autoFill = get(),
                autoFillPreferences = get(),
                location = get(),
                restored = restored.takeIf { it.key.isNotEmpty() },
                tips = get(),
                editSaved = get<BadgeRepository>()::editSaved
            )
        }
    }

/** 화면이 기억해 둔 임시 저장본. 처음 연 화면이면 [key]가 빔 */
data class RestoredDraft(val key: String = "", val resumed: Boolean = false)

/** 사진 파일 이름을 앱 저장소 경로로. 파일 자리를 아는 앱 틀이 넘김 */
fun interface WriteMediaPath {
    fun resolve(fileName: String): String
}
