package org.sjhstudio.diary

import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 키보드가 보낸 순서와 입력칸이 받는 순서가 같은지 봄 */
@RunWith(AndroidJUnit4::class)
class KeysInOrderTest {
    private val seen = mutableListOf<String>()
    private val waiting = mutableListOf<String>()
    private var batches = 0
    private var used = true

    /** 삼성 키보드는 줄을 바꿀 때 글자를 확정하고 키를 보내는 것을 한 묶음으로 보냄 */
    @Test
    fun a_line_break_comes_after_the_letters_before_it_and_before_the_next() = onMain { keyboard ->
        keyboard.setComposingText("나라", 1)
        keyboard.beginBatchEdit()
        keyboard.finishComposingText()
        keyboard.press(KeyEvent.KEYCODE_ENTER)
        keyboard.endBatchEdit()
        keyboard.setComposingText("ㅁ", 1)

        assertEquals(listOf("글자 나라", "확정", "키 66", "글자 ㅁ"), seen)
    }

    @Test
    fun letters_around_a_key_in_a_batch_keep_their_order() = onMain { keyboard ->
        keyboard.beginBatchEdit()
        keyboard.beginBatchEdit()
        keyboard.setComposingText("가", 1)
        keyboard.press(KeyEvent.KEYCODE_DEL)
        keyboard.setComposingText("나", 1)
        keyboard.endBatchEdit()
        assertEquals(listOf("글자 가", "키 67"), seen)

        keyboard.endBatchEdit()
        assertEquals(listOf("글자 가", "키 67", "글자 나"), seen)
        assertEquals(0, batches)
    }

    /** 커서를 옮긴 뒤 지우면 옮긴 자리에서 지워야 함 */
    @Test
    fun deleting_comes_after_moving_the_cursor() = onMain { keyboard ->
        keyboard.press(KeyEvent.KEYCODE_DPAD_LEFT)
        keyboard.press(KeyEvent.KEYCODE_DEL)
        keyboard.setComposingText("하", 1)

        assertEquals(listOf("키 21", "키 67", "글자 하"), seen)
    }

    /** 입력칸 밖으로 나가는 커서 키처럼 시스템이 쓰는 키 */
    @Test
    fun a_key_the_field_does_not_use_goes_the_usual_way() = onMain { keyboard ->
        used = false
        keyboard.press(KeyEvent.KEYCODE_DPAD_DOWN)

        assertEquals(listOf("키 20", "넘김 20"), seen)
    }

    /** 줄바꿈으로 글을 보내고 입력칸을 닫는 화면이 있음 */
    @Test
    fun a_key_that_closes_the_field_does_not_open_a_batch_again() = onMain { keyboard ->
        onKey = { keyboard.closeConnection() }
        keyboard.beginBatchEdit()
        keyboard.press(KeyEvent.KEYCODE_ENTER)

        assertEquals(0, batches)
    }

    private var onKey: () -> Unit = {}

    private fun KeysInOrderConnection.press(code: Int) {
        sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    }

    private fun onMain(test: (KeysInOrderConnection) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var failure: Throwable? = null
        instrumentation.runOnMainSync {
            val field = Field(instrumentation.targetContext)
            failure = runCatching { test(KeysInOrderConnection(Connection(field), field)) }.exceptionOrNull()
        }
        failure?.let { throw it }
    }

    private inner class Field(context: Context) : View(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            seen += "키 ${event.keyCode}"
            onKey()
            return used
        }
    }

    /** Compose의 연결처럼 묶음 안에서 바꾼 글은 가장 바깥 묶음이 끝날 때 넣음 */
    private inner class Connection(field: View) : BaseInputConnection(field, false) {
        override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean = edit("글자 $text")

        override fun finishComposingText(): Boolean = edit("확정")

        private fun edit(what: String): Boolean {
            waiting += what
            if (batches == 0) apply()
            return true
        }

        private fun apply() {
            seen += waiting
            waiting.clear()
        }

        override fun beginBatchEdit(): Boolean {
            batches++
            return true
        }

        override fun endBatchEdit(): Boolean {
            if (batches > 0 && --batches == 0) apply()
            return batches > 0
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean = seen.add("넘김 ${event.keyCode}")

        override fun closeConnection() {
            batches = 0
            waiting.clear()
        }
    }
}
