package org.sjhstudio.diary.feature.write

import com.mohamedrejeb.richeditor.model.RichTextState

/** 화면 동작 묶음. 화면은 상태만 받아 그림 */
internal class WriteActions(
    val viewModel: WriteViewModel,
    val rich: RichTextState,
    val colors: () -> EditorColors,
    val mediaPath: (String) -> String,
    val onPlus: () -> Unit = {},
    /** 처음 알리기 팁의 [켜기]. 설정 > 편의 기능으로 감 */
    val onConvenience: () -> Unit = {}
)
