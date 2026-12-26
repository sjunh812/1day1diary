package org.sjhstudio.diary.feature.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.sjhstudio.diary.core.designsystem.component.DiaryToastResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.ui.ResultNews
import org.sjhstudio.diary.core.ui.ResultNotice
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_see

/**
 * 앱 범위의 만들기가 끝나면 앱 틀에서 알림. 내보내기 화면이 떠 있으면 실패만 알림
 * 다 만든 파일은 보기를 눌러 저장하거나 공유함
 * 일기를 쓰는 동안은 기다림([quiet])
 */
@Composable
fun ExportNotice(toast: DiaryToastState, onResultScreen: Boolean, quiet: Boolean, onOpen: () -> Unit) {
    val work = koinInject<ExportWork>()
    val places = ExportPlace.entries.associateWith { savedText(it) }
    val action = stringResource(Res.string.export_see)
    // 화면을 옮겨도 떠 있는 토스트가 사라지지 않게 여기서 띄움
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(onOpen)
    val tellFailure: (ExportNews) -> Unit = { scope.launch { toast.showFailure(it) } }
    ResultNotice(work.news, onResultScreen, quiet, seen = tellFailure) { result ->
        // 저장까지 끝난 파일은 더 할 일이 없음
        if (result is ExportNews.Saved) work.close()
        scope.launch {
            val message =
                when (result) {
                    is ExportNews.Made -> getString(doneText(result.format))
                    is ExportNews.Saved -> places.getValue(result.place)
                    is ExportNews.Failed -> getString(failedText(result.reason))
                    is ExportNews.SaveFailed -> getString(saveFailedText(result))
                }
            val seen = toast.show(message, action.takeIf { result !is ExportNews.Saved })
            if (seen == DiaryToastResult.ActionPerformed) open()
        }
    }
}

/** 한 편 내보내기는 화면과 함께 끝나 그 화면에서 실패를 알림 */
@Composable
internal fun ExportFailureNotice(news: ResultNews<ExportNews>, toast: DiaryToastState) {
    val scope = rememberCoroutineScope()
    ResultNotice(news, onResultScreen = true, quiet = false, seen = { scope.launch { toast.showFailure(it) } }) {}
}

/** 만들었거나 저장한 것은 화면이 보여 주니 실패만 */
private suspend fun DiaryToastState.showFailure(news: ExportNews) {
    when (news) {
        is ExportNews.Failed -> show(getString(failedText(news.reason)))
        is ExportNews.SaveFailed -> show(getString(saveFailedText(news)))
        is ExportNews.Made, is ExportNews.Saved -> Unit
    }
}
