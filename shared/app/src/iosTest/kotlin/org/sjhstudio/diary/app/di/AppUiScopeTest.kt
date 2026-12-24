package org.sjhstudio.diary.app.di

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.feature.export.ExportWork

/** 내보내기는 공유 창을 열어 화면 스레드 밖에서 돌면 iOS 앱이 꺼짐 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppUiScopeTest {
    private val main = StandardTestDispatcher()

    @BeforeTest
    fun holdMain() = Dispatchers.setMain(main)

    @AfterTest
    fun releaseMain() = Dispatchers.resetMain()

    @Test
    fun exporting_runs_on_the_main_thread() {
        val app = koinApplication { modules(appModules(isDebug = true)) }
        var ran = false

        // 넘길 파일이 없으면 빈 파일을 지우는 일만 함
        app.koin.get<ExportWork>().saveTo(SaveTarget({ error("쓰지 않음") }, { true }, { ran = true }))
        // 다른 스레드에서 돌면 이 사이에 끝남
        runBlocking { delay(200) }
        assertFalse(ran)
        main.scheduler.runCurrent()

        assertTrue(ran)
        app.close()
    }
}
