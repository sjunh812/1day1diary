package org.sjhstudio.diary.feature.migration

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.ui.ResultNews
import org.sjhstudio.diary.core.ui.ResultNotice

/**
 * 실패·일부만 화면의 원본 내보내기와 문의하기
 * 옮길 옛 앱이 없는 iOS는 null.
 * [contactWithAttachment]는 일부만 옮겨진 기기에서 사용자가 복구 문의 시트로 고를 때만 부름
 */
class MigrationActions(val exportOriginal: () -> Unit, val contact: () -> Unit, val contactWithAttachment: () -> Unit)

/** 내보내기·메일 결과를 토스트로 알리려고 넘기는 문구 */
fun interface MigrationMessage {
    fun show(message: String)
}

/** 원본 내보내기 결과 문구 */
class OriginalExportNews {
    internal val news = ResultNews<StringResource>()

    fun tell(result: StringResource) = news.arrive(result)
}

/**
 * 원본을 다 쓰면 알림. 쓰는 동안 화면을 떠날 수 있어 이전 관문과 앱 틀이 알림
 * 일기를 쓰는 동안은 기다림([quiet])
 */
@Composable
fun OriginalExportNotice(toast: DiaryToastState, quiet: Boolean) {
    val news = koinInject<OriginalExportNews>().news
    // 띄운 뒤 화면을 옮겨도 토스트가 사라지지 않게 효과 밖에서 띄움
    val scope = rememberCoroutineScope()
    // 결과를 보여 주는 화면은 따로 없음
    ResultNotice(news, onResultScreen = false, quiet) { scope.launch { toast.show(getString(it)) } }
}

@Composable
expect fun rememberMigrationActions(onMessage: MigrationMessage): MigrationActions?
