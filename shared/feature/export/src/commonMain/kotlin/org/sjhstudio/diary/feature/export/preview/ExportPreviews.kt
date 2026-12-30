package org.sjhstudio.diary.feature.export.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryDialog
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.feature.export.CoverArt
import org.sjhstudio.diary.feature.export.CoverDraft
import org.sjhstudio.diary.feature.export.ExportChoice
import org.sjhstudio.diary.feature.export.ExportCover
import org.sjhstudio.diary.feature.export.ExportCoverActions
import org.sjhstudio.diary.feature.export.ExportCoverSheet
import org.sjhstudio.diary.feature.export.ExportDoneScreen
import org.sjhstudio.diary.feature.export.ExportScreen
import org.sjhstudio.diary.feature.export.ExportStage
import org.sjhstudio.diary.feature.export.ExportWorkingScreen
import org.sjhstudio.diary.feature.export.rememberExportText
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_make
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_message
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_title

private val Today = LocalDate(2026, 11, 30)

private val NoCover = ExportCoverActions({}, {}, {}, {}, {}, {})

@Composable
private fun Screen(
    choice: ExportChoice,
    count: Int?,
    plus: Boolean = false,
    fontLeftOut: Boolean = false,
    plusSheet: Boolean = false,
    loadFailed: Boolean = false
) = ExportScreen(
    choice = choice,
    count = count,
    busy = false,
    text = rememberExportText(),
    today = Today,
    plus = plus,
    onFormat = {},
    onRange = {},
    onDecorate = {},
    cover = NoCover,
    onExport = {},
    onBack = {},
    fontLeftOut = fontLeftOut,
    plusSheet = plusSheet,
    preview = if (loadFailed) null else emptyList(),
    loadFailed = loadFailed
)

@Composable
private fun Export(dark: Boolean, count: Int?, format: ExportFormat = ExportFormat.PDF) = DiaryTheme(darkTheme = dark) {
    Screen(ExportChoice(Today, format = format), count)
}

@Composable
private fun Decorated(dark: Boolean, fontLeftOut: Boolean = false) = DiaryTheme(darkTheme = dark) {
    Screen(ExportChoice(Today, decorated = true, cover = ExportCover("바다 보러 간 겨울")), 12, plus = true, fontLeftOut = fontLeftOut)
}

@Composable
private fun CoverSheet(dark: Boolean, photoFailed: Boolean = false) = DiaryTheme(darkTheme = dark) {
    ExportCoverSheet(
        draft = CoverDraft(ExportCover("바다 보러 간 겨울", CoverArt.Scene(DiaryCoverScene.HILLS)), photoFailed = photoFailed),
        period = "2026년 11월",
        accent = DiaryTheme.brand.light.accent,
        onTitle = {},
        onScene = {},
        onPickPhoto = {},
        onDone = {},
        onDismiss = {}
    )
}

@Composable
private fun Working(dark: Boolean) = DiaryTheme(darkTheme = dark) { ExportWorkingScreen(ExportStage.Working(ExportFormat.PDF, 5, 12), {}) }

@Composable
private fun Single(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    Screen(ExportChoice(Today, range = ExportRange.Single("a", Today)), 1)
}

@Composable
private fun Done(dark: Boolean, saved: ExportPlace?, skippedPhotos: Int = 0) = DiaryTheme(darkTheme = dark) {
    val file = ExportProgress.Done("", "1일1일기_2026-11.pdf", ExportFormat.PDF, 12, skippedPhotos)
    ExportDoneScreen(ExportStage.Done(file, saved), busy = false, onSave = {}, onShare = {}, onBack = {})
}

@Preview(locale = "ko")
@Composable
private fun ExportLight() = Export(false, 12)

@Preview(locale = "ko")
@Composable
private fun ExportDark() = Export(true, 12)

@Preview(locale = "ko")
@Composable
private fun ExportDecoratedLight() = Decorated(false)

@Preview(locale = "ko")
@Composable
private fun ExportDecoratedDark() = Decorated(true)

@Preview(locale = "ko")
@Composable
private fun ExportFontLeftOutLight() = Decorated(false, fontLeftOut = true)

@Preview(locale = "ko")
@Composable
private fun ExportFontLeftOutDark() = Decorated(true, fontLeftOut = true)

@Preview(locale = "ko")
@Composable
private fun ExportFontConfirmLight() = FontConfirm(false)

@Preview(locale = "ko")
@Composable
private fun ExportFontConfirmDark() = FontConfirm(true)

/** 꾸민 PDF에 넣지 못하는 글꼴일 때 만들기 전에 뜨는 확인 창 */
@Composable
private fun FontConfirm(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    DiaryDialog(
        title = stringResource(Res.string.export_font_confirm_title),
        message = stringResource(Res.string.export_font_confirm_message),
        confirmLabel = stringResource(Res.string.export_font_confirm_make),
        onConfirm = {},
        onDismiss = {}
    )
}

/** 무료 사용자가 책처럼 꾸미기를 누르면 뜨는 Plus 안내 */
@Composable
private fun PlusSheet(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    Screen(ExportChoice(Today, decorated = true), 12, plusSheet = true)
}

@Preview(locale = "ko")
@Composable
private fun ExportPlusSheetLight() = PlusSheet(false)

@Preview(locale = "ko")
@Composable
private fun ExportPlusSheetDark() = PlusSheet(true)

@Preview(locale = "ko")
@Composable
private fun ExportCoverSheetLight() = CoverSheet(false)

@Preview(locale = "ko")
@Composable
private fun ExportCoverSheetDark() = CoverSheet(true)

@Preview(locale = "ko")
@Composable
private fun ExportCoverSheetPhotoFailed() = CoverSheet(false, photoFailed = true)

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

@Composable
private fun Failed(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    Screen(ExportChoice(Today, format = ExportFormat.TEXT), null, loadFailed = true)
}

@Preview(locale = "ko")
@Composable
private fun ExportFailedLight() = Failed(false)

@Preview(locale = "ko")
@Composable
private fun ExportFailedDark() = Failed(true)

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

@Preview(locale = "ko")
@Composable
private fun ExportDoneSkippedLight() = Done(false, null, skippedPhotos = 3)

@Preview(locale = "ko")
@Composable
private fun ExportDoneSkippedDark() = Done(true, null, skippedPhotos = 3)
