package org.sjhstudio.diary.feature.export

import kotlinx.coroutines.flow.first
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.devicePageSize
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.ui.bodyLook

val exportFeatureModule =
    module {
        viewModel { params ->
            val settings = get<SettingsRepository>()
            val fonts = get<FontInstaller>()
            ExportViewModel(
                repository = get(),
                plans = get(),
                font = { settings.settings.first().bodyLook(settings.fontPreferences.language.value ?: "en", fonts::knownPath).font },
                today = ::currentDate,
                page = ::devicePageSize,
                badges = get(),
                initial = params.get(),
                // 한 편 내보내기는 전체 화면이라 화면과 함께 끝남
                shared = if (params.get<ExportRange>() is ExportRange.Single) null else get()
            )
        }
    }
