package org.sjhstudio.diary.app.scaffold

import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import org.sjhstudio.diary.app.navigation.FakeWidgetEntries
import org.sjhstudio.diary.core.data.FeatureIntros
import org.sjhstudio.diary.core.datastore.WelcomeStore
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.platform.LongWork
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.widget.WidgetEntries
import org.sjhstudio.diary.core.widget.WidgetHost
import org.sjhstudio.diary.core.widget.WidgetUpdater

/** 위젯이 없고 새 기능 안내도 띄우지 않는 앱 틀 */
internal val fakeShellModule =
    module {
        single<WidgetEntries> { FakeWidgetEntries() }
        single { WidgetUpdater(emptyFlow(), emptyFlow(), NoWidgets, LongWork(), MainScope()) }
        // 이번 실행에 온보딩을 지난 것으로 둠
        single { FeatureIntros(WelcomeStore(InMemoryDataStore(emptyPreferences())), { true }, flowOf(AppSettings()), { false }) }
    }

private object NoWidgets : WidgetHost {
    override val missed = false

    override suspend fun refresh() = Unit
}
