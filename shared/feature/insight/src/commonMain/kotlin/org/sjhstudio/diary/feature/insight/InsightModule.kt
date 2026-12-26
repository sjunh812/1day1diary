package org.sjhstudio.diary.feature.insight

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.PlanRepository

val insightFeatureModule =
    module {
        viewModel { InsightViewModel(get(), plans = get<PlanRepository>().forPreview, saved = get(), tips = get(), entries = get()) }
        viewModel { AdvancedStatsViewModel(get(), saved = get()) }
    }
