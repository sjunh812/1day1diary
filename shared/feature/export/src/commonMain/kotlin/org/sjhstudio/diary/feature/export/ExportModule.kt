package org.sjhstudio.diary.feature.export

import kotlinx.coroutines.flow.first
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.export.devicePageSize
import org.sjhstudio.diary.core.model.currentDate

val exportFeatureModule =
    module {
        viewModel { params ->
            val settings = get<SettingsRepository>()
            ExportViewModel(
                repository = get(),
                plans = get(),
                font = { settings.settings.first().font },
                today = ::currentDate,
                page = ::devicePageSize,
                badges = get(),
                initial = params.get()
            )
        }
    }
