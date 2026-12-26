package org.sjhstudio.diary.feature.settings

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.data.autofill.AutoField
import org.sjhstudio.diary.core.platform.LocationState
import org.sjhstudio.diary.core.testing.FakeAutoFillPreferences
import org.sjhstudio.diary.core.testing.TestTelemetry

// 편의 기능: 따로 켜고 끄기, 권한 거부·다시 묻지 못함·권한 꺼짐 안내
@OptIn(ExperimentalCoroutinesApi::class)
class ConvenienceViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeAutoFillPreferences()
    private var granted = true
    private var servicesOn = true
    private val location =
        object : LocationState {
            override fun granted(): Boolean = granted

            override suspend fun servicesOn(): Boolean = servicesOn
        }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ConvenienceViewModel(settings, location, TestTelemetry)

    private val ConvenienceViewModel.now get() = checkNotNull(state.value)

    /** 저장된 값을 읽기 전에는 꺼짐으로 그리지 않음. 켜 둔 스위치가 꺼졌다 켜지는 것처럼 보이지 않게 */
    @Test
    fun nothing_is_shown_before_the_settings_are_read() = runTest(dispatcher) {
        settings.update { it.copy(weather = true) }
        val vm = viewModel()
        assertNull(vm.state.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        assertTrue(vm.now.autoFill.weather)
    }

    @Test
    fun weatherAndPlaceTurnOnSeparatelyAndRememberEverOn() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.setEnabled(AutoField.WEATHER, true)
        advanceUntilIdle()
        assertTrue(vm.now.autoFill.weather)
        assertFalse(vm.now.autoFill.place)
        vm.setEnabled(AutoField.WEATHER, false)
        advanceUntilIdle()
        assertFalse(vm.now.autoFill.weather)
        // 처음 알리기 팁은 한 번이라도 켰으면 다시 뜨지 않음
        assertTrue(vm.now.autoFill.everOn)
    }

    @Test
    fun deniedStaysOffWithNoticeUnderThatRow() = runTest(dispatcher) {
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.blocked(AutoField.PLACE, AutoNotice.DENIED)
        advanceUntilIdle()
        assertFalse(vm.now.autoFill.place)
        assertEquals(AutoField.PLACE to AutoNotice.DENIED, vm.now.notice)
        vm.blocked(AutoField.WEATHER, AutoNotice.CANNOT_ASK)
        advanceUntilIdle()
        assertEquals(AutoField.WEATHER to AutoNotice.CANNOT_ASK, vm.now.notice)
    }

    @Test
    fun allowingInSystemSettingsClearsBlockedNotice() = runTest(dispatcher) {
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.blocked(AutoField.WEATHER, AutoNotice.DENIED)
        advanceUntilIdle()
        granted = true
        vm.refreshLocation()
        advanceUntilIdle()
        assertNull(vm.now.notice)
    }

    @Test
    fun permissionTakenAwayKeepsSwitchOnAndShowsOneNotice() = runTest(dispatcher) {
        settings.update { it.copy(weather = true, place = true) }
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        // 읽기 전에는 안내를 띄우지 않음
        assertNull(vm.state.value?.notice)
        vm.refreshLocation()
        advanceUntilIdle()
        // 켜짐을 몰래 바꾸지 않음, 둘 다 켜도 안내는 첫 줄 아래 하나
        assertTrue(vm.now.autoFill.weather)
        assertEquals(AutoField.WEATHER to AutoNotice.PERMISSION_OFF, vm.now.notice)
        granted = true
        servicesOn = false
        vm.refreshLocation()
        advanceUntilIdle()
        assertEquals(AutoField.WEATHER to AutoNotice.LOCATION_OFF, vm.now.notice)
    }

    @Test
    fun permissionTurnsOnWhenGrantedAndExplainsOnlyAfterTheAnswer() = runTest(dispatcher) {
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.askingLocation(AutoField.PLACE)
        advanceUntilIdle()
        // 권한 창에서 허용하고 돌아옴(회전으로 창의 결과가 사라져도 돌아올 때 위치 상태를 다시 읽음)
        granted = true
        vm.refreshLocation()
        advanceUntilIdle()
        assertTrue(vm.now.autoFill.place)
        // 창이 닫혀 화면에 먼저 돌아온 때는 아직 답을 모름
        granted = false
        vm.askingLocation(AutoField.WEATHER)
        vm.refreshLocation()
        advanceUntilIdle()
        assertTrue(vm.now.notice?.second != AutoNotice.DENIED)
        // 거부하면 꺼진 채로 안내
        vm.locationAnswered(blocked = false)
        advanceUntilIdle()
        assertFalse(vm.now.autoFill.weather)
        assertEquals(AutoField.WEATHER to AutoNotice.DENIED, vm.now.notice)
    }

    /** iOS는 허용한 직후 화면에 먼저 돌아오고 위치 상태는 조금 뒤에 바뀔 수 있음 */
    @Test
    fun aGrantThatArrivesAfterReturningStillTurnsOn() = runTest(dispatcher) {
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.askingLocation(AutoField.WEATHER)
        vm.refreshLocation()
        advanceUntilIdle()

        granted = true
        vm.locationAnswered(blocked = false)
        advanceUntilIdle()

        assertTrue(vm.now.autoFill.weather)
        assertNull(vm.now.notice)
    }

    @Test
    fun blockedAnswerExplainsWithoutTurningOn() = runTest(dispatcher) {
        granted = false
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        // 창을 띄우지 못함(Android 다시 묻지 않음, iOS 거부)
        vm.askingLocation(AutoField.WEATHER)
        vm.locationAnswered(blocked = true)
        advanceUntilIdle()
        assertFalse(vm.now.autoFill.weather)
        assertEquals(AutoField.WEATHER to AutoNotice.CANNOT_ASK, vm.now.notice)
        // 창에서 허용하면 켜짐
        vm.askingLocation(AutoField.WEATHER)
        granted = true
        vm.locationAnswered(blocked = false)
        advanceUntilIdle()
        assertTrue(vm.now.autoFill.weather)
        assertNull(vm.now.notice)
    }
}
