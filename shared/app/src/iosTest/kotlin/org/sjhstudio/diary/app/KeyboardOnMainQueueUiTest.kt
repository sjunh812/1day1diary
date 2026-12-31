package org.sjhstudio.diary.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** 키보드 연결은 Compose가 작업을 처리하는 동안이 아니라 메인 큐의 차례에 시작하고 끝남 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class KeyboardOnMainQueueUiTest {
    private val mainQueue = MainQueue()
    private val connection = mutableListOf<String>()

    /** 실제 키보드 대신 연결과 해제만 기록 */
    private val keyboard = PlatformTextInputInterceptor { request, _ ->
        val field = request.state.text
        connection += "$field 연결"
        try {
            awaitCancellation()
        } finally {
            connection += "$field 해제"
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(mainQueue)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun the_keyboard_connects_on_the_main_queue() = runComposeUiTest {
        setFields("가")

        onNode(hasText("가")).performClick()
        waitForIdle()
        assertEquals(emptyList(), connection, "Compose의 작업 처리 안에서 연결함")

        runMainQueue()
        assertEquals(listOf("가 연결"), connection)
    }

    @Test
    fun losing_focus_disconnects_and_focusing_again_reconnects_once() = runComposeUiTest {
        val focus = setFields("가")
        onNode(hasText("가")).performClick()
        runMainQueue()

        runOnIdle { focus().clearFocus() }
        runMainQueue()
        assertEquals(listOf("가 연결", "가 해제"), connection)

        // 두 번 누르기로 읽히지 않게 시간을 보냄
        mainClock.advanceTimeBy(1_000)
        onNode(hasText("가")).performClick()
        runMainQueue()
        assertEquals(listOf("가 연결", "가 해제", "가 연결"), connection)
    }

    /** 누르자마자 닫은 화면의 키보드가 뒤늦게 올라오지 않음 */
    @Test
    fun a_field_left_before_its_turn_never_connects() = runComposeUiTest {
        val focus = setFields("가")
        onNode(hasText("가")).performClick()
        waitForIdle()

        runOnIdle { focus().clearFocus() }
        runMainQueue()

        assertEquals(emptyList(), connection)
    }

    @Test
    fun moving_to_another_field_disconnects_the_first_before_connecting() = runComposeUiTest {
        setFields("가", "나")
        onNode(hasText("가")).performClick()
        runMainQueue()

        onNode(hasText("나")).performClick()
        runMainQueue()

        assertEquals(listOf("가 연결", "가 해제", "나 연결"), connection)
    }

    /** 작성 화면처럼 입력칸 가까이에 다른 인터셉터를 두어도 이어짐 */
    @Test
    fun an_interceptor_inside_still_reaches_the_keyboard() = runComposeUiTest {
        val inside = PlatformTextInputInterceptor { request, next ->
            connection += "안쪽"
            next.startInputMethod(request)
        }
        setContent {
            InterceptPlatformTextInput(keyboard) {
                KeyboardOnMainQueue {
                    InterceptPlatformTextInput(inside) { BasicTextField(rememberTextFieldState("가")) }
                }
            }
        }

        onNode(hasText("가")).performClick()
        runMainQueue()

        assertEquals(listOf("안쪽", "가 연결"), connection)
    }

    private fun ComposeUiTest.setFields(vararg texts: String): () -> FocusManager {
        lateinit var focus: FocusManager
        setContent {
            focus = LocalFocusManager.current
            InterceptPlatformTextInput(keyboard) {
                KeyboardOnMainQueue {
                    Column { texts.forEach { BasicTextField(rememberTextFieldState(it)) } }
                }
            }
        }
        return { focus }
    }

    private fun ComposeUiTest.runMainQueue() {
        waitForIdle()
        mainQueue.runAll()
        waitForIdle()
        mainQueue.runAll()
    }
}

/** iOS 메인 큐처럼 차례가 와야 실행하고, immediate만 바로 실행. Compose 시험의 시계와 따로 돎 */
@OptIn(ExperimentalCoroutinesApi::class)
private class MainQueue : MainCoroutineDispatcher() {
    private val tasks = ArrayDeque<Runnable>()

    override val immediate: MainCoroutineDispatcher = Immediate()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        tasks += block
    }

    fun runAll() {
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
    }

    private inner class Immediate : MainCoroutineDispatcher() {
        override val immediate: MainCoroutineDispatcher get() = this

        override fun isDispatchNeeded(context: CoroutineContext) = false

        override fun dispatch(context: CoroutineContext, block: Runnable) = this@MainQueue.dispatch(context, block)
    }
}
