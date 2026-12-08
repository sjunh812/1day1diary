package org.sjhstudio.diary.feature.export.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.feature.export.ExportChoice
import org.sjhstudio.diary.feature.export.ExportDoneScreen
import org.sjhstudio.diary.feature.export.ExportScreen
import org.sjhstudio.diary.feature.export.ExportStage
import org.sjhstudio.diary.feature.export.ExportWorkingScreen
import org.sjhstudio.diary.feature.export.rememberExportText

private val Today = LocalDate(2026, 11, 30)

@Composable
private fun Export(dark: Boolean, count: Int?, format: ExportFormat = ExportFormat.PDF) = DiaryTheme(darkTheme = dark) {
    ExportScreen(ExportChoice(format = format), count, false, rememberExportText(), Today, {}, {}, {}, {})
}

@Composable
private fun Working(dark: Boolean) = DiaryTheme(darkTheme = dark) { ExportWorkingScreen(ExportStage.Working(5, 12), ExportFormat.PDF, {}) }

@Composable
private fun Single(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    ExportScreen(ExportChoice(range = ExportRange.Single("a", Today)), 1, false, rememberExportText(), Today, {}, {}, {}, {})
}

@Composable
private fun Done(dark: Boolean, saved: ExportPlace?) = DiaryTheme(darkTheme = dark) {
    val file = ExportProgress.Done("", "1일1일기_2026-11.pdf", ExportFormat.PDF)
    ExportDoneScreen(ExportStage.Done(file, 12, saved), busy = false, onSave = {}, onShare = {}, onBack = {})
}

@Preview(locale = "ko")
@Composable
private fun ExportLight() = Export(false, 12)

@Preview(locale = "ko")
@Composable
private fun ExportDark() = Export(true, 12)

@Preview(locale = "ko")
@Composable
private fun ExportTextLight() = Export(false, 12, ExportFormat.TEXT)

@Preview(locale = "ko")
@Composable
private fun ExportTextDark() = Export(true, 12, ExportFormat.TEXT)

@Preview(locale = "ko")
@Composable
private fun ExportEmptyLight() = Export(false, 0)

@Preview(locale = "ko")
@Composable
private fun ExportEmptyDark() = Export(true, 0)

@Preview(locale = "ko")
@Composable
private fun ExportWorkingLight() = Working(false)

@Preview(locale = "ko")
@Composable
private fun ExportWorkingDark() = Working(true)

@Preview(locale = "ko")
@Composable
private fun ExportSingleLight() = Single(false)

@Preview(locale = "ko")
@Composable
private fun ExportSingleDark() = Single(true)

@Preview(locale = "ko")
@Composable
private fun ExportDoneLight() = Done(false, null)

@Preview(locale = "ko")
@Composable
private fun ExportDoneDark() = Done(true, null)

@Preview(locale = "ko")
@Composable
private fun ExportSavedLight() = Done(false, ExportPlace.Downloads)

@Preview(locale = "ko")
@Composable
private fun ExportSavedDark() = Done(true, ExportPlace.Downloads)
