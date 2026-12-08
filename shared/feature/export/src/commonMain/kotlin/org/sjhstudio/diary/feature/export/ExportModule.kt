package org.sjhstudio.diary.feature.export

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.export.devicePageSize
import org.sjhstudio.diary.core.model.currentDate

val exportFeatureModule =
    module {
        viewModel { ExportViewModel(get(), ::currentDate, ::devicePageSize) }
    }
