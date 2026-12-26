package org.sjhstudio.diary.app.di

import androidx.lifecycle.SavedStateHandle
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.parameter.ParametersHolder
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.model.SearchFilter
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.feature.badge.BadgeDetailViewModel
import org.sjhstudio.diary.feature.badge.BadgeShareViewModel
import org.sjhstudio.diary.feature.export.ExportViewModel
import org.sjhstudio.diary.feature.home.EntryDetailViewModel
import org.sjhstudio.diary.feature.home.StreakShareTarget
import org.sjhstudio.diary.feature.home.StreakShareViewModel
import org.sjhstudio.diary.feature.search.SearchViewModel
import org.sjhstudio.diary.feature.write.RestoredDraftKey
import org.sjhstudio.diary.feature.write.WriteTarget
import org.sjhstudio.diary.feature.write.WriteViewModel

/** 빠진 등록은 그 화면을 열 때에야 앱이 꺼져 드러남. 공용과 iOS에 등록한 것을 모두 한 번씩 만들어 봄 */
@OptIn(KoinInternalApi::class, ExperimentalCoroutinesApi::class)
class KoinGraphTest {
    // 화면 모델이 시작하는 일은 돌리지 않음
    @BeforeTest
    fun holdMain() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun releaseMain() = Dispatchers.resetMain()

    @Test
    fun everything_registered_can_be_created() {
        val app = koinApplication { modules(appModules(isDebug = true)) }
        val definitions = app.koin.instanceRegistry.instances.values.map { it.beanDefinition }.distinct()

        val broken =
            definitions.mapNotNull { definition ->
                runCatching {
                    app.koin.get<Any>(definition.primaryType, definition.qualifier) { screenParameters(definition.primaryType) }
                }.exceptionOrNull()?.let { "${definition.primaryType.simpleName}: ${it.message}" }
            }

        app.close()
        assertEquals(emptyList(), broken)
    }

    /** 화면 이동 때 넘기는 값. 없으면 되살린 상태만 */
    private fun screenParameters(type: KClass<*>): ParametersHolder = when (type) {
        BadgeDetailViewModel::class, BadgeShareViewModel::class -> parametersOf(Badge.FIRST_ENTRY)
        EntryDetailViewModel::class -> parametersOf("entry")
        StreakShareViewModel::class -> parametersOf(StreakShareTarget(days = 7))
        ExportViewModel::class -> parametersOf(ExportRange.ThisMonth)
        SearchViewModel::class -> parametersOf(SearchFilter(), SavedStateHandle())
        WriteViewModel::class -> parametersOf(WriteTarget.New(), RestoredDraftKey(null))
        else -> parametersOf(SavedStateHandle(), "snapshot")
    }
}
