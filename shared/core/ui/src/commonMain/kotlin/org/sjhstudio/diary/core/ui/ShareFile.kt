package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable

/**
 * 만들어 둔 파일을 시스템 공유 창으로 보내기(일기 내보내기)
 * 사용자가 고른 곳으로만 나감(헌법 II). 파일 이름이 받는 곳에 그대로 보임
 * 파일은 공유 폴더(`AppFiles.shareDirectory`)에 있어야 하고 다음 내보내기 때 지움
 */
@Composable
expect fun rememberShareFile(): suspend (path: String, mimeType: String) -> Boolean
