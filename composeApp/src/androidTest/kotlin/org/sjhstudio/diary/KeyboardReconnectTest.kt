package org.sjhstudio.diary

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.PreviewActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.designsystem.component.keepFirst

/** 키보드 연결이 새로 열릴 때 쓰던 글이 그대로인지 실제 입력칸으로 봄 */
@RunWith(AndroidJUnit4::class)
class KeyboardReconnectTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var activity: Activity? = null

    @Volatile
    private var opened: Pair<InputConnection, View>? = null

    /** 다른 앱이나 사진 고르기를 다녀오면 연결이 새로 열림 */
    @Test
    fun a_word_being_composed_stays_when_the_keyboard_connects_again() {
        val field = open("")
        onKeyboard { setComposingText("한도", 1) }
        reconnect()
        assertEquals(null, field.composition)

        onKeyboard { setComposingText("ㅈ", 1) }
        assertEquals("한도ㅈ", field.text.toString())
    }

    /** 키보드가 묶음을 끝내지 못하고 연결이 끊김 */
    @Test
    fun a_word_stays_when_a_batch_was_left_open() {
        val field = open("")
        onKeyboard {
            setComposingText("한도", 1)
            beginBatchEdit()
        }
        reconnect()

        onKeyboard { setComposingText("ㅈ", 1) }
        assertEquals("한도ㅈ", field.text.toString())
    }

    /** 입력칸이 넘친 글을 빼면 친 글자를 처리하는 중에 연결이 새로 열림 */
    @Test
    fun a_letter_typed_into_a_full_field_goes_in_once() {
        val field = open("가나다라마", caret = 2, InputTransformation.keepFirst(5))
        onKeyboard { setComposingText("ㅎ", 1) }

        assertEquals("가나ㅎ다라", field.text.toString())
        assertEquals(TextRange(3), field.selection)
    }

    @After
    fun close() {
        instrumentation.runOnMainSync { activity?.finish() }
    }

    private fun open(text: String, caret: Int = text.length, limit: InputTransformation? = null): TextFieldState {
        val field = TextFieldState(text, TextRange(caret))
        val intent = Intent(instrumentation.targetContext, PreviewActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val screen = instrumentation.startActivitySync(intent) as ComponentActivity
        activity = screen
        instrumentation.runOnMainSync {
            screen.setContent {
                InterceptPlatformTextInput(Opened()) {
                    InterceptPlatformTextInput(KeysInOrder) {
                        val focus = remember { FocusRequester() }
                        BasicTextField(field, Modifier.focusRequester(focus), inputTransformation = limit)
                        LaunchedEffect(Unit) { focus.requestFocus() }
                    }
                }
            }
        }
        waitUntil { opened != null }
        return field
    }

    private fun reconnect() {
        val (old, view) = checkNotNull(opened)
        instrumentation.runOnMainSync { view.context.getSystemService(InputMethodManager::class.java).restartInput(view) }
        waitUntil { opened?.first !== old }
        assertNotSame(old, opened?.first)
    }

    private fun onKeyboard(type: InputConnection.() -> Unit) {
        instrumentation.runOnMainSync { checkNotNull(opened).first.type() }
        instrumentation.waitForIdleSync()
    }

    private fun waitUntil(done: () -> Boolean) {
        val end = System.currentTimeMillis() + WAIT_MILLIS
        while (!done()) {
            check(System.currentTimeMillis() < end) { "키보드가 연결되지 않음" }
            Thread.sleep(50)
        }
    }

    /** 연결은 시험만 씀. 기기의 키보드에는 빈 연결을 넘겨 시험이 넣는 글자에 끼어들지 못하게 함 */
    private inner class Opened : PlatformTextInputInterceptor {
        override suspend fun interceptStartInputMethod(
            request: PlatformTextInputMethodRequest,
            nextHandler: PlatformTextInputSession
        ): Nothing = nextHandler.startInputMethod { attributes ->
            val connection = request.createInputConnection(attributes)
            opened = connection to nextHandler.view
            Unused(nextHandler.view, connection)
        }
    }

    /** 닫힘은 그대로 전함 */
    private class Unused(view: View, private val connection: InputConnection) : BaseInputConnection(view, true) {
        override fun closeConnection() {
            super.closeConnection()
            connection.closeConnection()
        }
    }

    private companion object {
        const val WAIT_MILLIS = 10_000L
    }
}
