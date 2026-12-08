package org.sjhstudio.diary.feature.export.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.feature.export.ExportChoice
import org.sjhstudio.diary.feature.export.ExportScreen
import org.sjhstudio.diary.feature.export.ExportWorking
import org.sjhstudio.diary.feature.export.ExportWorkingScreen
import org.sjhstudio.diary.feature.export.rememberExportText

private val Today = LocalDate(2026, 11, 30)

@Composable
private fun Export(dark: Boolean, count: Int?, format: ExportFormat = ExportFormat.PDF) = DiaryTheme(darkTheme = dark) {
    ExportScreen(ExportChoice(format = format), count, false, rememberExportText(), Today, {}, {}, {}, {})
}

@Composable
private fun Working(dark: Boolean) = DiaryTheme(darkTheme = dark) { ExportWorkingScreen(ExportWorking(5, 12), ExportFormat.PDF, {}) }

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
