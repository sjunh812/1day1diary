package org.sjhstudio.diary.feature.write

import org.sjhstudio.diary.core.data.diary.canSave
import org.sjhstudio.diary.core.model.Draft

/** 편집기를 읽는 시점과 원문 HTML 보존을 관리한다. */
internal class WriteEditor(private val onEdit: () -> Unit, private val onBodyChanged: () -> Unit, private val onRead: () -> Unit) {
    private var body: String = ""

    /**
     * 편집기가 불러온 뒤 다시 내보낸 HTML과 그때의 저장 값
     * 태그 모양만 다른 값을 고친 것으로 치지 않는 데 씀
     */
    private var loadedBody: String? = null
    private var loadedSource: String = ""

    /** 편집기에서 지금 HTML을 꺼내는 함수. 화면이 붙어 있을 때만 있음 */
    private var editor: (() -> String)? = null

    /** 편집기가 바뀌었는데 아직 [body]로 꺼내지 않음 */
    private var editorChanged = false

    /** [editorChanged]인 동안 저장 버튼을 켤지 정하는 값 */
    private var editorHasText = false

    fun load(html: String) {
        body = html
        loadedBody = null
        editorChanged = false
    }

    fun canSave(draft: Draft): Boolean = if (editorChanged) draft.canSave(hasText = editorHasText) else draft.canSave()

    /** 편집기에 넣을 지금 본문. 저장본의 옛 글이 아니라 마지막으로 꺼낸 글 */
    fun currentBody(): String = body

    /**
     * 편집기에 본문을 넣은 뒤 편집기가 다시 내보낸 HTML.
     * 태그 모양만 다른 값을 고친 것으로 치지 않아 손대지 않은 레거시 글이 원문 그대로 남음
     */
    fun onBodyLoaded(editorHtml: String) {
        loadedBody = editorHtml
        loadedSource = body
    }

    /** 화면이 편집기를 붙임. [read]는 메인에서 불리고 지금 본문을 저장 값으로 돌려줌 */
    fun attachEditor(read: () -> String) {
        editor = read
    }

    /** 편집기가 화면에서 사라짐. 사라지면 꺼낼 수 없어 마지막 입력을 먼저 받아 둠 */
    fun detachEditor() {
        takeEditorBody()
        editor = null
    }

    /**
     * 글자를 칠 때마다 불림
     * 변환은 글이 길수록 느려 표시만 해 두고 임시 저장본에 쓰기 직전에 꺼냄
     * [hasText]는 변환 전에도 저장 버튼을 바로 켜고 끄는 데 씀
     */
    fun onEditorChanged(hasText: Boolean) {
        editorChanged = true
        editorHasText = hasText
        onEdit()
    }

    /**
     * 쓰기 직전이나 화면을 떠날 때 불림
     * 앱이 꺼져도 마지막 입력이 남게 여기서 동기로 꺼냄(헌법 I)
     */
    fun takeEditorBody() {
        val read = editor ?: return
        if (!editorChanged) return
        editorChanged = false
        val html = read()
        val value = if (html == loadedBody) loadedSource else html
        if (value != body) {
            body = value
            onBodyChanged()
        }
        onRead()
    }
}
