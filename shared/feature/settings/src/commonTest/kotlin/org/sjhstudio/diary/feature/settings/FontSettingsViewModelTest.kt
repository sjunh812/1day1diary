package org.sjhstudio.diary.feature.settings

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.TestTelemetry

// 글꼴(G1): 앱에 있는 글꼴은 바로, 받는 글꼴은 받은 뒤에 바뀜
// 받지 못하면 쓰던 글꼴 그대로(docs/design.md 일기 본문 글꼴)
@OptIn(ExperimentalCoroutinesApi::class)
class FontSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsRepository().apply { fontPreferences.language.value = "ko" }
    private val installer = FakeInstaller()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(readFont: suspend (String) -> Unit = {}) =
        FontSettingsViewModel(settings, installer, TestTelemetry, readFont, io = dispatcher)

    /** 저장된 글꼴을 읽기 전에는 기본 글꼴을 고른 것으로 그리지 않음 */
    @Test
    fun nothing_is_chosen_before_the_settings_are_read() = runTest(dispatcher) {
        settings.setFont(DiaryFont.NANUM_CHEER)
        val vm = viewModel()
        assertNull(vm.state.value.settings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        assertEquals(DiaryFont.NANUM_CHEER, vm.state.value.settings?.font)
    }

    @Test
    fun late_download_after_language_change_only_caches_the_file() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        settings.fontPreferences.language.value = "ja"
        vm.select("ja", DiaryFont.KLEE_ONE)
        advanceUntilIdle()
        settings.fontPreferences.language.value = "ko"
        installer.emit(FontInstallState.Installed("/fonts/klee_one.ttf"))
        advanceUntilIdle()
        assertTrue(vm.state.value.isReady(DiaryFont.KLEE_ONE))
        assertTrue(settings.settings.first().fontsByLanguage.isEmpty())
    }

    @Test
    fun going_back_to_the_same_language_does_not_revive_an_old_request() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.select("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI)
        advanceUntilIdle()
        settings.fontPreferences.language.value = "ja"
        advanceUntilIdle()
        settings.fontPreferences.language.value = "ko"
        installer.emit(FontInstallState.Installed("/fonts/hakgyoansim_geurimilgi.ttf"))
        advanceUntilIdle()
        assertTrue(vm.state.value.isReady(DiaryFont.HAKGYOANSIM_GEURIMILGI))
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))
        vm.select("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI)
        advanceUntilIdle()
        assertEquals(DiaryFont.HAKGYOANSIM_GEURIMILGI, settings.settings.first().fontFor("ko"))
        assertEquals(listOf("hakgyoansim_geurimilgi"), installer.requested)
    }

    @Test
    fun bundled_font_changes_right_away() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.select("ko", DiaryFont.HAKGYOANSIM_BADASSEUGI)
        advanceUntilIdle()
        assertEquals(DiaryFont.HAKGYOANSIM_BADASSEUGI, settings.settings.first().fontFor("ko"))
        assertEquals(emptyList(), installer.requested)
    }

    /** 받아 둔 글꼴 확인은 파일을 읽어 화면 스레드에서 하지 않음. 확인이 끝나면 바로 고를 수 있음 */
    @Test
    fun downloaded_fonts_are_checked_off_the_screen_thread() = runTest(dispatcher) {
        installer.downloaded["sejong_geulggot"] = "/fonts/sejong_geulggot.ttf"
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals(0, installer.fileChecks, "만들 때 파일을 읽지 않음")

        advanceUntilIdle()
        assertTrue(vm.state.value.isReady(DiaryFont.SEJONG_GEULGGOT))
    }

    @Test
    fun downloaded_font_changes_after_it_is_installed() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.select("ko", DiaryFont.SEJONG_GEULGGOT)
        advanceUntilIdle()
        installer.emit(FontInstallState.Downloading(0.5f))
        advanceUntilIdle()
        assertEquals(0.5f, vm.state.value.downloading[DiaryFont.SEJONG_GEULGGOT])
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))

        installer.emit(FontInstallState.Installed("/fonts/sejong_geulggot.ttf"))
        advanceUntilIdle()
        assertEquals(DiaryFont.SEJONG_GEULGGOT, settings.settings.first().fontFor("ko"))
        assertTrue(vm.state.value.isReady(DiaryFont.SEJONG_GEULGGOT))
        assertEquals(listOf("sejong_geulggot"), installer.requested)
    }

    /** 받는 동안 다른 글꼴을 고르면 받기가 끝나도 그 글꼴을 둠. 고른 것을 말없이 바꾸지 않음 */
    @Test
    fun a_finished_download_does_not_replace_a_font_picked_later() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.select("ko", DiaryFont.SEJONG_GEULGGOT)
        advanceUntilIdle()
        vm.select("ko", DiaryFont.HAKGYOANSIM_BADASSEUGI)
        advanceUntilIdle()
        installer.emit(FontInstallState.Installed("/fonts/sejong_geulggot.ttf"))
        advanceUntilIdle()

        assertEquals(DiaryFont.HAKGYOANSIM_BADASSEUGI, settings.settings.first().fontFor("ko"))
        assertTrue(vm.state.value.isReady(DiaryFont.SEJONG_GEULGGOT))
    }

    @Test
    fun offline_keeps_the_current_font_and_tells_once() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val notices = mutableListOf<FontNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.notice.collect { notices += it } }

        vm.select("ko", DiaryFont.GOWUN_BATANG)
        advanceUntilIdle()
        installer.emit(FontInstallState.Failed(FontInstallState.Reason.Offline))
        advanceUntilIdle()
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))
        assertEquals(listOf(FontNotice.Offline), notices)
        assertTrue(DiaryFont.GOWUN_BATANG !in vm.state.value.downloading)
    }

    /** 공간이 차 받지 못하면 그렇다고 알림. 다시 시도해도 같아서 일반 실패와 나눔 */
    @Test
    fun a_full_device_says_storage_is_short() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val notices = mutableListOf<FontNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.notice.collect { notices += it } }

        vm.select("ko", DiaryFont.GOWUN_BATANG)
        advanceUntilIdle()
        installer.emit(FontInstallState.Failed(FontInstallState.Reason.NoSpace))
        advanceUntilIdle()
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))
        assertEquals(listOf(FontNotice.NoSpace), notices)
        assertTrue(DiaryFont.GOWUN_BATANG !in vm.state.value.downloading)
    }

    /** Play에서 설치하지 않은 앱은 다시 해도 못 받아 일반 실패와 나눔 */
    @Test
    fun an_app_not_from_the_store_says_where_to_install() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val notices = mutableListOf<FontNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.notice.collect { notices += it } }

        vm.select("ko", DiaryFont.GOWUN_BATANG)
        advanceUntilIdle()
        installer.emit(FontInstallState.Failed(FontInstallState.Reason.NotFromStore))
        advanceUntilIdle()
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))
        assertEquals(listOf(FontNotice.NotFromStore), notices)
    }

    @Test
    fun a_font_installed_during_restore_appears_without_reopening_settings() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        val font = DiaryFont.SEJONG_GEULGGOT
        installer.downloaded[font.id] = "/fonts/sejong_geulggot.ttf"
        installer.changes.value++
        advanceUntilIdle()
        assertTrue(vm.state.value.isReady(font))
        installer.downloaded.clear()
        installer.changes.value++
        advanceUntilIdle()
        assertTrue(!vm.state.value.isReady(font))
    }

    @Test
    fun a_failed_install_can_be_retried() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val font = DiaryFont.SEJONG_GEULGGOT
        installer.fail = true
        vm.select("ko", font)
        advanceUntilIdle()
        assertTrue(vm.state.value.downloading.isEmpty())
        assertEquals(FontNotice.Failed, vm.notice.first())
        installer.fail = false
        vm.select("ko", font)
        advanceUntilIdle()
        assertEquals(listOf(font.id, font.id), installer.requested)
        installer.emit(FontInstallState.Installed("/fonts/sejong_geulggot.ttf"))
        advanceUntilIdle()
        assertTrue(vm.state.value.downloading.isEmpty())
        assertEquals(font, settings.settings.first().fontFor("ko"))
    }

    /** 읽기 전에 바꾸면 앱 글자가 기본 글꼴로 잠깐 보임 */
    @Test
    fun a_downloaded_font_is_read_before_it_is_applied() = runTest(dispatcher) {
        val font = DiaryFont.SEJONG_GEULGGOT
        installer.downloaded[font.id] = "/fonts/sejong_geulggot.ttf"
        val reading = CompletableDeferred<Unit>()
        val read = mutableListOf<String>()
        val vm = viewModel {
            read += it
            reading.await()
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()

        vm.select("ko", font)
        advanceUntilIdle()
        assertEquals(listOf("/fonts/sejong_geulggot.ttf"), read)
        assertEquals(DiaryFont.PRETENDARD, settings.settings.first().fontFor("ko"))

        reading.complete(Unit)
        advanceUntilIdle()
        assertEquals(font, settings.settings.first().fontFor("ko"))
    }

    @Test
    fun a_font_picked_while_another_is_read_stays() = runTest(dispatcher) {
        val slow = DiaryFont.SEJONG_GEULGGOT
        installer.downloaded[slow.id] = "/fonts/sejong_geulggot.ttf"
        val reading = CompletableDeferred<Unit>()
        val vm = viewModel { reading.await() }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()

        vm.select("ko", slow)
        advanceUntilIdle()
        vm.select("ko", DiaryFont.HAKGYOANSIM_BADASSEUGI)
        advanceUntilIdle()
        reading.complete(Unit)
        advanceUntilIdle()

        assertEquals(DiaryFont.HAKGYOANSIM_BADASSEUGI, settings.settings.first().fontFor("ko"))
    }

    private class FakeInstaller : FontInstaller {
        override val changes = MutableStateFlow(0)
        var fail = false
        val requested = mutableListOf<String>()
        private val results = MutableSharedFlow<FontInstallState>(extraBufferCapacity = 8)

        suspend fun emit(state: FontInstallState) = results.emit(state)

        val downloaded = mutableMapOf<String, String>()
        var fileChecks = 0

        override fun installedPath(id: String): String? {
            fileChecks++
            return downloaded[id]
        }

        override fun knownPath(id: String): String? = null

        override fun install(id: String): Flow<FontInstallState> {
            requested += id
            if (fail) error("install")
            var done = false
            return results.takeWhile { !done }.also { }.let { flow ->
                kotlinx.coroutines.flow.flow {
                    flow.collect { state ->
                        emit(state)
                        if (state !is FontInstallState.Downloading) done = true
                    }
                }
            }
        }
    }
}
