package org.sjhstudio.diary.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryToastResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.font_replaced_change
import org.sjhstudio.diary.feature.settings.resources.font_replaced_notice

/**
 * "쓰던 글꼴 대신 ○○ 글꼴로 보여 드려요" 토스트(Figma 프로토타입 "H1 홈 · 글꼴이 바뀌었어요", `docs/design.md` 일기 본문 글꼴)
 * 이전 뒤 앱 틀이 처음 뜰 때 한 번만 띄우고, "바꾸기"를 누르면 [onChange]로 글꼴 화면에 감
 * 띄운 뒤에는 누르지 않아도 다시 띄우지 않음
 * 일기를 쓰는 동안은 기다림([quiet])
 */
@Composable
fun FontReplacedNotice(toast: DiaryToastState, quiet: Boolean, onChange: () -> Unit) {
    val viewModel = koinViewModel<FontReplacedNoticeViewModel>()
    val change by rememberUpdatedState(onChange)
    // 띄운 뒤 쓰기를 열어도 토스트가 사라지지 않게 효과 밖에서 띄움
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel, quiet) {
        if (quiet) return@LaunchedEffect
        viewModel.notice.collect { font ->
            val message = getString(Res.string.font_replaced_notice, getString(font.label()))
            val action = getString(Res.string.font_replaced_change)
            scope.launch { if (toast.show(message, action) == DiaryToastResult.ActionPerformed) change() }
        }
    }
}
