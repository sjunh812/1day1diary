package org.sjhstudio.diary.feature.backup.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.BundleEstimate
import org.sjhstudio.diary.feature.backup.FileBackupScreen
import org.sjhstudio.diary.feature.backup.FileBackupUi
import org.sjhstudio.diary.feature.backup.UnfinishedFile

private val Estimate = BundleEstimate(entries = 312, photos = 1_203, bytes = 1_840_000_000)

@Composable
private fun Screen(state: FileBackupUi, dark: Boolean = false) = DiaryTheme(darkTheme = dark) {
    FileBackupScreen(Estimate, state, onMake = {}, onDone = {}, onBack = {})
}

@Preview(locale = "ko")
@Composable
private fun StartLight() = Screen(FileBackupUi.Idle)

@Preview(locale = "ko")
@Composable
private fun WritingLight() = Screen(FileBackupUi.Writing(480, 1_203))

@Preview(name = "다 만들고 저장할 곳 고르기", locale = "ko")
@Composable
private fun MadeLight() = Screen(FileBackupUi.Made("", 1_840_000_000))

@Preview(name = "다 만들고 저장할 곳 고르기", locale = "ko")
@Composable
private fun MadeDark() = Screen(FileBackupUi.Made("", 1_840_000_000), dark = true)

@Preview(name = "기기 공간 부족", locale = "ko")
@Composable
private fun NoSpaceLight() = Screen(FileBackupUi.WriteFailed(UnfinishedFile.NO_SPACE))

@Preview(name = "이미 있는 파일을 고름", locale = "ko")
@Composable
private fun OccupiedLight() = Screen(FileBackupUi.WriteFailed(UnfinishedFile.OCCUPIED))

@Preview(name = "이미 있는 파일을 고름", locale = "ko")
@Composable
private fun OccupiedDark() = Screen(FileBackupUi.WriteFailed(UnfinishedFile.OCCUPIED), dark = true)

@Preview(locale = "ko")
@Composable
private fun SavedDark() = Screen(FileBackupUi.Saved("1일1일기-백업-2026-12-25_21-30-00.zip", 1_840_000_000), dark = true)
