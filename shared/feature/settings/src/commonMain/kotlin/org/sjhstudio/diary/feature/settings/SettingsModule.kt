package org.sjhstudio.diary.feature.settings

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.AdPrivacy
import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.data.diary.TrashRepository
import org.sjhstudio.diary.core.data.statusOrNull
import org.sjhstudio.diary.core.migration.MigrationFollowUp
import org.sjhstudio.diary.core.model.BackupConnection
import org.sjhstudio.diary.core.ui.cachedFontFamily

val settingsFeatureModule =
    module {
        viewModel {
            // MigrationFollowUp은 앱 모듈이 일기 DB와 함께 만듦
            val followUp = get<MigrationFollowUp>()
            MigrationReportViewModel(
                get(),
                TimeZone.currentSystemDefault(),
                retryDeferred = { followUp.retryDeferredNow() },
                retries = followUp.retries
            )
        }
        viewModel {
            SettingsViewModel(
                get(),
                get(),
                trashCount = get<TrashRepository>().count(),
                plans = get(),
                showsMigrationReport = { showsMigrationReport(get()) },
                fonts = get(),
                notifications = get(),
                backup = get<BackupRepository>().statusOrNull
                    .map { status -> status?.let { SettingsBackup(it.connection != BackupConnection.NotConnected, it.lastSuccessAt) } }
                    .distinctUntilChanged(),
                adPrivacyRequired = get<AdPrivacy>().choicesRequired,
                telemetry = get(),
                themeColorUsed = get<BadgeRepository>()::themeColorUsed
            )
        }
        viewModel { MoodThemeViewModel(get(), get(), telemetry = get()) }
        viewModel { ReminderSettingsViewModel(get(), get(), get(), get(), get(), get()) }
        viewModel { ConvenienceViewModel(get(), get(), get()) }
        viewModel { FontSettingsViewModel(get(), get(), get(), readFont = { cachedFontFamily(it) }) }
        viewModel { LicensesViewModel() }
        viewModel { FontReplacedNoticeViewModel(get()) }
        viewModel { WidgetSettingsViewModel(get()) }
    }
