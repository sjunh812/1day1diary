package org.sjhstudio.diary.feature.backup

import androidx.compose.runtime.Composable

/**
 * 파일을 만들고 시스템 창에서 고른 곳에 저장. 돌려준 함수는 확장자를 뺀 이름을 받음
 * Android는 저장할 곳을 먼저 골라 거기에 바로 씀
 * iOS는 앱 안에 다 만든 뒤 고름([made]). 먼저 고르면 [대치]하는 순간 시스템이 예전 파일을 비움
 */
@Composable
internal expect fun rememberMakeFile(viewModel: FileBackupViewModel, made: FileBackupUi.Made?): (name: String) -> Unit
