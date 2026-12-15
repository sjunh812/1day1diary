package org.sjhstudio.diary.feature.badge

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.model.badge.Badge

val badgeFeatureModule =
    module {
        viewModel { BadgesViewModel(get()) }
        viewModel { (badge: Badge) -> BadgeDetailViewModel(badge, get(), get()) }
        viewModel { (badge: Badge) -> BadgeShareViewModel(badge, get(), get()) }
    }
