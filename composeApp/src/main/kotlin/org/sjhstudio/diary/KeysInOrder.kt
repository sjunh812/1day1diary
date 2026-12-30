package org.sjhstudio.diary

import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession

/**
 * 화면 키보드가 키로 보낸 줄바꿈, 지우기, 커서 옮기기를 글자와 섞어 온 순서대로 처리함
 * 삼성 키보드는 줄바꿈과 지우기를 키로 보내고, Compose는 키를 대기열 맨 뒤에 다시 넣음
 * 앱이 잠깐 밀리면 이어 친 글자가 먼저 들어가 줄이 붙거나 한글이 나뉨
 * 키보드를 다시 연결할 때는 앞서 조합하던 글자를 확정함
 */
internal object KeysInOrder : PlatformTextInputInterceptor {
    override suspend fun interceptStartInputMethod(
        request: PlatformTextInputMethodRequest,
        nextHandler: PlatformTextInputSession
    ): Nothing = nextHandler.startInputMethod { attributes ->
        KeysInOrderConnection(request.createInputConnection(attributes), nextHandler.view).also {
            // 새로 연결한 키보드는 앞서 조합하던 글자를 몰라, 남겨 두면 다음 글자가 그 낱말을 덮음
            it.finishComposingText()
        }
    }
}

internal class KeysInOrderConnection(connection: InputConnection, private val view: View) : InputConnectionWrapper(connection, false) {
    private var batches = 0

    override fun beginBatchEdit(): Boolean {
        batches++
        return super.beginBatchEdit()
    }

    override fun endBatchEdit(): Boolean {
        if (batches > 0) batches--
        return super.endBatchEdit()
    }

    override fun closeConnection() {
        batches = 0
        super.closeConnection()
    }

    /** 입력칸이 쓰지 않는 키만 시스템에 넘김 */
    override fun sendKeyEvent(event: KeyEvent): Boolean = applyingBatch { view.dispatchKeyEvent(event) } || super.sendKeyEvent(event)

    /** 묶음 안에서 바꾼 글은 묶음이 끝나야 들어가, 앞선 글자를 먼저 넣고 묶음을 다시 엶 */
    private fun applyingBatch(key: () -> Boolean): Boolean {
        val open = batches
        repeat(open) { super.endBatchEdit() }
        val used = key()
        // 키가 입력칸을 닫았으면 열 묶음이 없음
        repeat(batches.coerceAtMost(open)) { super.beginBatchEdit() }
        return used
    }
}
