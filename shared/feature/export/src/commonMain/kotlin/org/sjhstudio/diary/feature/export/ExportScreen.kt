package org.sjhstudio.diary.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.sink
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.sjhstudio.diary.core.designsystem.component.DiaryBasicPage
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryNote
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteBox
import org.sjhstudio.diary.core.designsystem.component.DiaryPageStack
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiaryResultHeader
import org.sjhstudio.diary.core.designsystem.component.DiarySelectCard
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsHeader
import org.sjhstudio.diary.core.designsystem.component.DiaryTextPage
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.DiaryValueRow
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.period
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.ui.DiaryRangeSheet
import org.sjhstudio.diary.core.ui.KeepScreenOn
import org.sjhstudio.diary.core.ui.OkioSink
import org.sjhstudio.diary.core.ui.export.exportFooterIcon
import org.sjhstudio.diary.core.ui.export.exportFooterName
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberShareFile
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_action
import org.sjhstudio.diary.feature.export.resources.export_action_one
import org.sjhstudio.diary.feature.export.resources.export_all
import org.sjhstudio.diary.feature.export.resources.export_cancel
import org.sjhstudio.diary.feature.export.resources.export_caption
import org.sjhstudio.diary.feature.export.resources.export_count
import org.sjhstudio.diary.feature.export.resources.export_custom
import org.sjhstudio.diary.feature.export.resources.export_done_pdf
import org.sjhstudio.diary.feature.export.resources.export_done_text
import org.sjhstudio.diary.feature.export.resources.export_empty
import org.sjhstudio.diary.feature.export.resources.export_failed
import org.sjhstudio.diary.feature.export.resources.export_format
import org.sjhstudio.diary.feature.export.resources.export_last_month
import org.sjhstudio.diary.feature.export.resources.export_making_pdf
import org.sjhstudio.diary.feature.export.resources.export_making_text
import org.sjhstudio.diary.feature.export.resources.export_no_space
import org.sjhstudio.diary.feature.export.resources.export_pdf
import org.sjhstudio.diary.feature.export.resources.export_pdf_body
import org.sjhstudio.diary.feature.export.resources.export_period
import org.sjhstudio.diary.feature.export.resources.export_progress_label
import org.sjhstudio.diary.feature.export.resources.export_progress_value
import org.sjhstudio.diary.feature.export.resources.export_sample
import org.sjhstudio.diary.feature.export.resources.export_save
import org.sjhstudio.diary.feature.export.resources.export_saved
import org.sjhstudio.diary.feature.export.resources.export_saved_downloads
import org.sjhstudio.diary.feature.export.resources.export_saved_files
import org.sjhstudio.diary.feature.export.resources.export_saved_picked
import org.sjhstudio.diary.feature.export.resources.export_share
import org.sjhstudio.diary.feature.export.resources.export_text
import org.sjhstudio.diary.feature.export.resources.export_text_body
import org.sjhstudio.diary.feature.export.resources.export_this_month
import org.sjhstudio.diary.feature.export.resources.export_this_year
import org.sjhstudio.diary.feature.export.resources.export_top

/**
 * 내보내기(Figma "내보내기 (G7)")
 * 다 만들면 완료 화면에서 [기기에 저장]·[공유하기]를 고름
 * 상세에서 열면 [initial]이 그 일기 한 편이고 기간 칩 대신 날짜만 보임
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ExportRoute(onBack: () -> Unit, modifier: Modifier = Modifier, initial: ExportRange = ExportRange.ThisMonth) {
    // 설정과 상세의 내보내기가 같은 저장소를 쓰는 넓은 화면에서 서로 섞이지 않게
    val key = (initial as? ExportRange.Single)?.let { "export-${it.entryId}" } ?: "export"
    val viewModel = koinViewModel<ExportViewModel>(key = key) { parametersOf(initial) }
    val choice by viewModel.choice.collectAsStateWithLifecycle()
    val count by viewModel.count.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val stage by viewModel.stage.collectAsStateWithLifecycle()
    val text = rememberExportText()
    val share = rememberShareFile()
    val toast = remember { DiaryToastState() }
    // 묻지 않고 둘 수 없는 기기(Android 9 이하)만 저장 창으로 고름
    val picker =
        rememberFileSaverLauncher(FileKitDialogSettings.createDefault()) { file: PlatformFile? ->
            file?.let { target -> viewModel.saveTo { OkioSink(target.sink()) } }
        }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExportEvent.Share -> share(event.path, event.mimeType)
                is ExportEvent.Pick -> picker.launch(suggestedName = event.name, defaultExtension = event.extension)
                is ExportEvent.Failed -> toast.show(getString(failedText(event.reason)))
            }
        }
    }
    // 만드는 중 뒤로는 취소, 완료 화면 뒤로는 고르기로
    BackHandler(enabled = stage is ExportStage.Working, onBack = viewModel::cancel)
    BackHandler(enabled = stage is ExportStage.Done, onBack = viewModel::close)
    Box(modifier.fillMaxSize()) {
        when (val current = stage) {
            is ExportStage.Working -> ExportWorkingScreen(current, choice.format, onCancel = viewModel::cancel)

            is ExportStage.Done ->
                ExportDoneScreen(
                    current,
                    busy = busy,
                    onSave = { viewModel.save(text.filePrefix) },
                    onShare = viewModel::share,
                    onBack = viewModel::close
                )

            ExportStage.Choosing ->
                ExportScreen(
                    choice = choice,
                    count = count,
                    busy = busy,
                    text = text,
                    today = rememberToday(),
                    onFormat = viewModel::selectFormat,
                    onRange = viewModel::selectRange,
                    onExport = { viewModel.export(text) },
                    onBack = onBack
                )
        }
        DiaryToastHost(
            toast,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = DiarySpacing.x14 + DiarySpacing.x6),
            reduceMotion = rememberReduceMotion()
        )
    }
}

private fun failedText(reason: ExportProgress.Reason) = when (reason) {
    ExportProgress.Reason.NoSpace -> Res.string.export_no_space
    else -> Res.string.export_failed
}

@Composable
fun ExportScreen(
    choice: ExportChoice,
    count: Int?,
    busy: Boolean,
    text: ExportText,
    today: LocalDate,
    onFormat: (ExportFormat) -> Unit,
    onRange: (ExportRange) -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DiaryTheme.colors
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(colors.canvas).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        DiaryTopBar(stringResource(Res.string.export_top), onBack = onBack)
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxWidth().weight(1f)) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Preview(
                    choice,
                    count,
                    text,
                    today,
                    Modifier.padding(start = LocalScreenGutter.current, end = LocalScreenGutter.current, top = DiarySpacing.x4)
                )
                DiarySettingsHeader(stringResource(Res.string.export_format), gapAbove = true)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = LocalScreenGutter.current),
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
                ) {
                    DiarySelectCard(
                        stringResource(Res.string.export_pdf),
                        stringResource(Res.string.export_pdf_body),
                        choice.format == ExportFormat.PDF,
                        { onFormat(ExportFormat.PDF) },
                        Modifier.weight(1f)
                    )
                    DiarySelectCard(
                        stringResource(Res.string.export_text),
                        stringResource(Res.string.export_text_body),
                        choice.format == ExportFormat.TEXT,
                        { onFormat(ExportFormat.TEXT) },
                        Modifier.weight(1f)
                    )
                }
                if (choice.range !is ExportRange.Single) {
                    DiarySettingsHeader(stringResource(Res.string.export_period), gapAbove = true)
                    RangeChips(choice.range, onRange, onCustom = { picking = true })
                }
                // 버튼 쪽에 두면 화면 높이가 바뀌어 방금 누른 칩이 가려짐
                if (count == 0) {
                    PhraseText(
                        stringResource(Res.string.export_empty),
                        style = DiaryTheme.typography.caption.copy(color = colors.textSecondary),
                        modifier = Modifier.padding(
                            start = LocalScreenGutter.current,
                            end = LocalScreenGutter.current,
                            top = DiarySpacing.x3
                        )
                    )
                }
            }
            DiaryButton(
                if (choice.range is ExportRange.Single) {
                    stringResource(Res.string.export_action_one)
                } else {
                    pluralStringResource(Res.plurals.export_action, count ?: 0, (count ?: 0).grouped())
                },
                onExport,
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3),
                size = DiaryButtonSize.XLarge,
                enabled = !busy && (count ?: 0) > 0
            )
        }
    }
    if (picking) {
        val custom = choice.range as? ExportRange.Custom
        DiaryRangeSheet(
            title = stringResource(Res.string.export_custom),
            initial = custom?.let { DateRange(it.from, it.to) },
            today = today,
            onDone = {
                onRange(ExportRange.Custom(it.start, it.end))
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
}

/** 고정 견본과 실제 기간·편 수 */
@Composable
private fun Preview(choice: ExportChoice, count: Int?, text: ExportText, today: LocalDate, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val period = choice.range.period(today)
    val title = if (choice.range == ExportRange.All) stringResource(Res.string.export_all) else text.title(choice.range, period)
    val shown = count ?: 0
    // 전체는 첫 날이 1년이라 견본 날짜는 이번 달로
    val first = if (choice.range == ExportRange.All) LocalDate(today.year, today.month, 1) else period.from
    val sample =
        rememberExportSample(
            text,
            title,
            pluralStringResource(Res.plurals.export_count, shown, shown.grouped()),
            first,
            stacked = shown > 1
        )
    Box(modifier.fillMaxWidth().clip(DiaryShapes.r16).background(colors.sunken)) {
        Column(
            Modifier.fillMaxWidth().padding(top = DiarySpacing.x5, bottom = DiarySpacing.x4 + DiarySpacing.x0_5),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
        ) {
            DiaryPageStack(stacked = shown > 1) {
                when (choice.format) {
                    ExportFormat.PDF -> DiaryBasicPage(sample.basic, exportFooterName(), exportFooterIcon())
                    ExportFormat.TEXT -> DiaryTextPage(sample.text)
                }
            }
            PhraseText(
                // 한 편은 기간 칩 대신 이 줄이 그 일기 날짜를 말함
                if (choice.range is ExportRange.Single) {
                    title
                } else {
                    pluralStringResource(
                        Res.plurals.export_caption,
                        shown,
                        title,
                        shown.grouped()
                    )
                },
                style = DiaryTheme.typography.caption.copy(color = colors.textSecondary, textAlign = TextAlign.Center),
                modifier = Modifier.padding(horizontal = DiarySpacing.x5)
            )
        }
        BasicText(
            stringResource(Res.string.export_sample),
            Modifier.padding(DiarySpacing.x5),
            style = DiaryTheme.typography.captionStrong.copy(color = colors.textSecondary)
        )
    }
}

@Composable
private fun RangeChips(range: ExportRange, onRange: (ExportRange) -> Unit, onCustom: () -> Unit) {
    val presets =
        listOf(
            ExportRange.ThisMonth to Res.string.export_this_month,
            ExportRange.LastMonth to Res.string.export_last_month,
            ExportRange.ThisYear to Res.string.export_this_year,
            ExportRange.All to Res.string.export_all
        )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = LocalScreenGutter.current),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        for ((preset, label) in presets) DiaryChip(stringResource(label), range == preset, { onRange(preset) })
        DiaryChip(stringResource(Res.string.export_custom), range is ExportRange.Custom, onCustom)
    }
}

/** 0.5초 넘게 걸릴 때만 뜨는 진행 화면. 편 수로 얼마나 남았는지 보임 */
@Composable
fun ExportWorkingScreen(working: ExportStage.Working, format: ExportFormat, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    KeepScreenOn()
    Column(
        modifier.fillMaxSize().background(DiaryTheme.colors.canvas).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier.weight(1f).widthIn(max = DiaryWriteSize.settingsMax).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 다른 진행 화면과 같은 자리. 머리가 위아래 24를 스스로 둠
            Spacer(Modifier.height(DiarySpacing.x14 + DiarySpacing.x14 - DiarySpacing.x6))
            DiaryResultHeader(
                DiaryIcons.Download,
                stringResource(if (format == ExportFormat.PDF) Res.string.export_making_pdf else Res.string.export_making_text)
            )
            Spacer(Modifier.height(DiarySpacing.x8 - DiarySpacing.x6))
            Column(Modifier.fillMaxWidth().padding(horizontal = LocalScreenGutter.current)) {
                DiaryProgressBar(working.done.toFloat() / working.total.coerceAtLeast(1))
                Spacer(Modifier.height(DiarySpacing.x4))
                // 값 줄이 스스로 화면 여백을 두는데 이 칸은 이미 여백 안임
                CompositionLocalProvider(LocalScreenGutter provides Dp.Hairline) {
                    DiaryValueRow(
                        stringResource(Res.string.export_progress_label),
                        pluralStringResource(
                            Res.plurals.export_progress_value,
                            working.total,
                            working.done.grouped(),
                            working.total.grouped()
                        )
                    )
                }
            }
        }
        DiaryButton(
            stringResource(Res.string.export_cancel),
            onCancel,
            Modifier.widthIn(
                max = DiaryWriteSize.settingsMax
            ).fillMaxWidth().padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3),
            kind = DiaryButtonKind.Secondary,
            size = DiaryButtonSize.XLarge
        )
    }
}

/**
 * 다 만든 파일(Figma "내보내기 완료")
 * 파일로 백업하기 완료와 같은 꼴. 저장하면 알림 대신 파일 줄이 둔 곳을 말함
 */
@Composable
fun ExportDoneScreen(
    done: ExportStage.Done,
    busy: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val file = done.file
    Column(
        modifier.fillMaxSize().background(DiaryTheme.colors.canvas).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DiaryTopBar(stringResource(Res.string.export_top), onBack = onBack)
        Column(Modifier.weight(1f).widthIn(max = DiaryWriteSize.settingsMax).fillMaxWidth().verticalScroll(rememberScrollState())) {
            // 진행 화면과 머리 자리를 맞춰 바뀔 때 튀지 않게
            Spacer(Modifier.height(DiarySpacing.x14 - DiarySpacing.x6))
            DiaryResultHeader(
                DiaryIcons.CircleCheck,
                stringResource(if (file.format == ExportFormat.PDF) Res.string.export_done_pdf else Res.string.export_done_text)
            )
            DiaryNoteBox(
                listOf(DiaryNote(DiaryIcons.Download, file.name, savedText(done))),
                Modifier.padding(horizontal = LocalScreenGutter.current)
            )
        }
        Column(
            Modifier
                .widthIn(max = DiaryWriteSize.settingsMax)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3),
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
        ) {
            DiaryButton(
                stringResource(if (done.saved == null) Res.string.export_save else Res.string.export_saved),
                onSave,
                Modifier.fillMaxWidth(),
                size = DiaryButtonSize.XLarge,
                enabled = !busy && done.saved == null
            )
            DiaryButton(
                stringResource(Res.string.export_share),
                onShare,
                Modifier.fillMaxWidth(),
                kind = DiaryButtonKind.Secondary,
                size = DiaryButtonSize.XLarge
            )
        }
    }
}

/** 저장 전에는 편 수, 저장 뒤에는 둔 곳 */
@Composable
private fun savedText(done: ExportStage.Done): String = when (done.saved) {
    null -> pluralStringResource(Res.plurals.export_count, done.entries, done.entries.grouped())
    ExportPlace.Downloads -> stringResource(Res.string.export_saved_downloads, rememberExportText().filePrefix)
    ExportPlace.AppFolder -> stringResource(Res.string.export_saved_files, exportFooterName())
    ExportPlace.Picked -> stringResource(Res.string.export_saved_picked)
}
