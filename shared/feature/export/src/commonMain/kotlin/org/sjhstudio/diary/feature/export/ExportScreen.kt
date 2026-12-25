package org.sjhstudio.diary.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.source
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.io.buffered
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.sjhstudio.diary.core.designsystem.component.DiaryActionScroll
import org.sjhstudio.diary.core.designsystem.component.DiaryBackHandler
import org.sjhstudio.diary.core.designsystem.component.DiaryBasicPage
import org.sjhstudio.diary.core.designsystem.component.DiaryBookStack
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryDecoratedPage
import org.sjhstudio.diary.core.designsystem.component.DiaryDialog
import org.sjhstudio.diary.core.designsystem.component.DiaryNote
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteBox
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryPageStack
import org.sjhstudio.diary.core.designsystem.component.DiaryProgressBar
import org.sjhstudio.diary.core.designsystem.component.DiaryResultHeader
import org.sjhstudio.diary.core.designsystem.component.DiarySelectCard
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsHeader
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsRow
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsSwitchRow
import org.sjhstudio.diary.core.designsystem.component.DiaryTextPage
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.DiaryValueRow
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.ProvideTopBarBack
import org.sjhstudio.diary.core.designsystem.component.diaryPageDateColor
import org.sjhstudio.diary.core.designsystem.component.diaryToastBottom
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.designsystem.theme.DiaryPaperColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.export.ExportFormat
import org.sjhstudio.diary.core.export.ExportPeriod
import org.sjhstudio.diary.core.export.ExportPlace
import org.sjhstudio.diary.core.export.ExportPreviewEntry
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.core.export.ExportRange
import org.sjhstudio.diary.core.export.ExportText
import org.sjhstudio.diary.core.export.period
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.platform.saveTarget
import org.sjhstudio.diary.core.ui.DiaryRangeSheet
import org.sjhstudio.diary.core.ui.FramedMoodFace
import org.sjhstudio.diary.core.ui.KeepScreenOn
import org.sjhstudio.diary.core.ui.LoadFailedLine
import org.sjhstudio.diary.core.ui.LocalChosenFont
import org.sjhstudio.diary.core.ui.export.exportFooterIcon
import org.sjhstudio.diary.core.ui.export.exportFooterName
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberShareFile
import org.sjhstudio.diary.core.ui.rememberSystemDialog
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_action
import org.sjhstudio.diary.feature.export.resources.export_action_one
import org.sjhstudio.diary.feature.export.resources.export_all
import org.sjhstudio.diary.feature.export.resources.export_cancel
import org.sjhstudio.diary.feature.export.resources.export_caption
import org.sjhstudio.diary.feature.export.resources.export_count
import org.sjhstudio.diary.feature.export.resources.export_cover
import org.sjhstudio.diary.feature.export.resources.export_cover_photo_failed
import org.sjhstudio.diary.feature.export.resources.export_cover_value
import org.sjhstudio.diary.feature.export.resources.export_custom
import org.sjhstudio.diary.feature.export.resources.export_decorate
import org.sjhstudio.diary.feature.export.resources.export_decorate_body
import org.sjhstudio.diary.feature.export.resources.export_decorate_plus_body
import org.sjhstudio.diary.feature.export.resources.export_decorate_plus_cover
import org.sjhstudio.diary.feature.export.resources.export_decorate_plus_title
import org.sjhstudio.diary.feature.export.resources.export_done_pdf
import org.sjhstudio.diary.feature.export.resources.export_done_text
import org.sjhstudio.diary.feature.export.resources.export_empty
import org.sjhstudio.diary.feature.export.resources.export_failed
import org.sjhstudio.diary.feature.export.resources.export_file_prefix
import org.sjhstudio.diary.feature.export.resources.export_finishing
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_make
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_message
import org.sjhstudio.diary.feature.export.resources.export_font_confirm_title
import org.sjhstudio.diary.feature.export.resources.export_font_left_out
import org.sjhstudio.diary.feature.export.resources.export_format
import org.sjhstudio.diary.feature.export.resources.export_last_month
import org.sjhstudio.diary.feature.export.resources.export_making_pdf
import org.sjhstudio.diary.feature.export.resources.export_making_text
import org.sjhstudio.diary.feature.export.resources.export_no_space
import org.sjhstudio.diary.feature.export.resources.export_pdf
import org.sjhstudio.diary.feature.export.resources.export_pdf_body
import org.sjhstudio.diary.feature.export.resources.export_period
import org.sjhstudio.diary.feature.export.resources.export_plus
import org.sjhstudio.diary.feature.export.resources.export_plus_action
import org.sjhstudio.diary.feature.export.resources.export_plus_later
import org.sjhstudio.diary.feature.export.resources.export_preview
import org.sjhstudio.diary.feature.export.resources.export_progress_label
import org.sjhstudio.diary.feature.export.resources.export_progress_value
import org.sjhstudio.diary.feature.export.resources.export_sample
import org.sjhstudio.diary.feature.export.resources.export_save
import org.sjhstudio.diary.feature.export.resources.export_save_failed
import org.sjhstudio.diary.feature.export.resources.export_save_failed_left
import org.sjhstudio.diary.feature.export.resources.export_save_no_room
import org.sjhstudio.diary.feature.export.resources.export_saved
import org.sjhstudio.diary.feature.export.resources.export_saved_downloads
import org.sjhstudio.diary.feature.export.resources.export_saved_files
import org.sjhstudio.diary.feature.export.resources.export_saved_picked
import org.sjhstudio.diary.feature.export.resources.export_share
import org.sjhstudio.diary.feature.export.resources.export_share_failed
import org.sjhstudio.diary.feature.export.resources.export_skipped_photos
import org.sjhstudio.diary.feature.export.resources.export_skipped_photos_body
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
@Composable
fun ExportRoute(onBack: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, initial: ExportRange = ExportRange.ThisMonth) {
    // 설정과 상세의 내보내기가 같은 저장소를 쓰는 넓은 화면에서 서로 섞이지 않게
    val key = (initial as? ExportRange.Single)?.let { "export-${it.entryId}" } ?: "export"
    val viewModel = koinViewModel<ExportViewModel>(key = key) { parametersOf(initial) }
    val choice by viewModel.choice.collectAsStateWithLifecycle()
    val coverDraft by viewModel.coverDraft.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val loadFailed by viewModel.loadFailed.collectAsStateWithLifecycle()
    val count = summary?.count
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val stage by viewModel.stage.collectAsStateWithLifecycle()
    val plus by viewModel.plus.collectAsStateWithLifecycle()
    val plusSheet by viewModel.plusSheet.collectAsStateWithLifecycle()
    val text = rememberExportText()
    val today = choice.referenceDate
    val period = exportTitle(choice.range, text, today, summary?.period)
    // PDF는 종이라 다크에서도 라이트 테마 색
    val accent = DiaryTheme.brand.light.accent
    val dateColor = diaryPageDateColor()
    val decorated = choice.decorated && plus == true && choice.format == ExportFormat.PDF
    val layers = rememberExportArtLayers()
    val share = rememberShareFile()
    val toast = remember { DiaryToastState() }
    // 묻지 않고 둘 수 없는 기기(Android 9 이하)만 저장 창으로 고름
    val systemDialog = rememberSystemDialog()
    val picker =
        rememberFileSaverLauncher(FileKitDialogSettings.createDefault(), onError = {
            systemDialog.closed()
            viewModel.saveFailed()
        }) { file: PlatformFile? ->
            systemDialog.closed()
            file?.let { viewModel.saveTo(it.saveTarget()) }
        }
    val photoPicker =
        rememberFilePickerLauncher(FileKitType.Image, onError = {
            systemDialog.closed()
            viewModel.photoPickFailed()
        }) { file: PlatformFile? ->
            systemDialog.closed()
            file?.let { viewModel.editCover(CoverEdit.Photo(it.picked())) }
        }
    val coverActions =
        remember(viewModel, photoPicker, systemDialog) {
            ExportCoverActions(
                onOpen = viewModel::openCover,
                onTitle = { viewModel.editCover(CoverEdit.Title(it)) },
                onScene = { viewModel.editCover(CoverEdit.Scene(it)) },
                onPickPhoto = { systemDialog.open { photoPicker.launch() } },
                onDone = viewModel::commitCover,
                onDismiss = viewModel::discardCover
            )
        }
    val openPlus by rememberUpdatedState(onPlus)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExportEvent.Pick -> systemDialog.open { picker.launch(suggestedName = event.name, defaultExtension = event.extension) }

                // 알림이 떠 있는 동안에도 다음 일(공유, 결제 화면)은 바로
                ExportEvent.ShareFailed -> launch { toast.show(getString(Res.string.export_share_failed)) }

                ExportEvent.OpenPlus -> openPlus()

                ExportEvent.PhotoFailed -> launch { toast.show(getString(Res.string.export_cover_photo_failed)) }
            }
        }
    }
    viewModel.ownNews?.let { ExportFailureNotice(it, toast) }
    // 만드는 중 뒤로는 취소, 완료 화면 뒤로는 고르기로
    DiaryBackHandler(enabled = stage is ExportStage.Working, onBack = viewModel::cancel)
    DiaryBackHandler(enabled = stage is ExportStage.Done, onBack = viewModel::close)
    Box(modifier.fillMaxSize()) {
        when (val current = stage) {
            is ExportStage.Working -> ExportWorkingScreen(current, onCancel = viewModel::cancel)

            is ExportStage.Done ->
                ExportDoneScreen(
                    current,
                    busy = busy,
                    onSave = { viewModel.save(text.filePrefix) },
                    onShare = { viewModel.share(share) },
                    onBack = viewModel::close
                )

            ExportStage.Choosing -> {
                if (decorated) {
                    ExportArtRecorder(layers, viewModel.pageSize) {
                        ExportCoverArt(choice.cover, period, accent, spine = false, Modifier.fillMaxSize())
                    }
                }
                ExportScreen(
                    choice = choice,
                    count = count,
                    titlePeriod = summary?.period,
                    preview = preview,
                    loadFailed = loadFailed,
                    onRetry = viewModel::retry,
                    busy = busy,
                    text = text,
                    today = today,
                    plus = plus,
                    fontLeftOut = !LocalChosenFont.current.exportable,
                    onFormat = viewModel::selectFormat,
                    onRange = viewModel::selectRange,
                    onDecorate = viewModel::setDecorated,
                    plusSheet = plusSheet,
                    onSeePlus = viewModel::seePlus,
                    onDismissPlus = viewModel::dismissPlusSheet,
                    cover = coverActions,
                    coverDraft = coverDraft,
                    onExport = {
                        val argb = dateColor.toArgb().toLong() and ARGB
                        viewModel.export(text, look = if (decorated) ({ layers.capture(argb) }) else null)
                    },
                    onBack = onBack
                )
            }
        }
        DiaryToastHost(
            toast,
            Modifier.align(Alignment.BottomCenter).padding(bottom = diaryToastBottom()),
            reduceMotion = rememberReduceMotion()
        )
    }
}

/** 표지 시트에서 고르는 일 */
class ExportCoverActions(
    val onOpen: () -> Unit,
    val onTitle: (String) -> Unit,
    val onScene: (DiaryCoverScene) -> Unit,
    val onPickPhoto: () -> Unit,
    val onDone: () -> Unit,
    val onDismiss: () -> Unit
)

/** 쪽 머리·표지에 쓰는 기간 이름. 전체는 실제 쓴 기간, 읽기 전에는 "전체" */
@Composable
private fun exportTitle(range: ExportRange, text: ExportText, today: LocalDate, period: ExportPeriod?): String = when {
    period != null -> text.title(range, period)
    range == ExportRange.All -> stringResource(Res.string.export_all)
    else -> text.title(range, range.period(today))
}

internal fun failedText(reason: ExportProgress.Reason) = when (reason) {
    ExportProgress.Reason.NoSpace -> Res.string.export_no_space
    else -> Res.string.export_failed
}

internal fun saveFailedText(news: ExportNews.SaveFailed) = when {
    news.left -> Res.string.export_save_failed_left
    news.reason == ExportProgress.Reason.NoSpace -> Res.string.export_no_space
    news.reason == ExportProgress.Reason.NoRoom -> Res.string.export_save_no_room
    else -> Res.string.export_save_failed
}

@Composable
fun ExportScreen(
    choice: ExportChoice,
    count: Int?,
    busy: Boolean,
    text: ExportText,
    today: LocalDate,
    /** 요금제를 모르면 null. 그동안 Plus 표시를 그리지 않음 */
    plus: Boolean?,
    onFormat: (ExportFormat) -> Unit,
    onRange: (ExportRange) -> Unit,
    onDecorate: (Boolean) -> Unit,
    cover: ExportCoverActions,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    titlePeriod: ExportPeriod? = null,
    preview: List<ExportPreviewEntry>? = emptyList(),
    loadFailed: Boolean = false,
    onRetry: () -> Unit = {},
    coverDraft: CoverDraft? = null,
    fontLeftOut: Boolean = false,
    /** 무료 사용자가 책처럼 꾸미기를 눌러 띄운 Plus 안내 */
    plusSheet: Boolean = false,
    onSeePlus: () -> Unit = {},
    onDismissPlus: () -> Unit = {}
) {
    val colors = DiaryTheme.colors
    var picking by rememberSaveable { mutableStateOf(false) }
    var askFont by rememberSaveable { mutableStateOf(false) }
    val decorated = choice.decorated && plus == true && choice.format == ExportFormat.PDF
    val period = exportTitle(choice.range, text, today, titlePeriod)
    val accent = DiaryTheme.brand.light.accent
    val sample = rememberSample(choice, preview, count, period, text, today)
    DiaryPageScaffold(bar = { DiaryTopBar(stringResource(Res.string.export_top), onBack = onBack) }, modifier = modifier) { top ->
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxSize()) {
            DiaryActionScroll(
                bottom = {
                    DiaryButton(
                        // 세기 전에는 편 수 없이
                        if (choice.range is ExportRange.Single || count == null) {
                            stringResource(Res.string.export_action_one)
                        } else {
                            pluralStringResource(Res.plurals.export_action, count, count.grouped())
                        },
                        // 고른 글꼴이 빠지는 꾸민 PDF는 만들기 전에 알림
                        { if (decorated && fontLeftOut) askFont = true else onExport() },
                        Modifier.fillMaxWidth(),
                        size = DiaryButtonSize.XLarge,
                        enabled = !busy && (count ?: 0) > 0
                    )
                },
                top = top
            ) {
                Preview(
                    choice,
                    sample,
                    real = preview?.isNotEmpty(),
                    count,
                    period,
                    accent.takeIf { decorated },
                    Modifier.padding(start = LocalScreenGutter.current, end = LocalScreenGutter.current, top = DiarySpacing.x4)
                )
                DiarySettingsHeader(stringResource(Res.string.export_format), gapAbove = true)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = LocalScreenGutter.current).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
                ) {
                    DiarySelectCard(
                        stringResource(Res.string.export_pdf),
                        stringResource(Res.string.export_pdf_body),
                        choice.format == ExportFormat.PDF,
                        { onFormat(ExportFormat.PDF) },
                        Modifier.weight(1f).fillMaxHeight()
                    )
                    DiarySelectCard(
                        stringResource(Res.string.export_text),
                        stringResource(Res.string.export_text_body),
                        choice.format == ExportFormat.TEXT,
                        { onFormat(ExportFormat.TEXT) },
                        Modifier.weight(1f).fillMaxHeight()
                    )
                }
                if (choice.range !is ExportRange.Single) {
                    DiarySettingsHeader(stringResource(Res.string.export_period), gapAbove = true)
                    RangeChips(choice.range, onRange, onCustom = { picking = true })
                }
                if (choice.format == ExportFormat.PDF) {
                    Spacer(Modifier.height(DiarySpacing.x2_5))
                    DiarySettingsSwitchRow(
                        stringResource(Res.string.export_decorate),
                        checked = decorated,
                        onCheckedChange = onDecorate,
                        description = stringResource(Res.string.export_decorate_body),
                        badge = if (plus == false) stringResource(Res.string.export_plus) else null
                    )
                    if (decorated) {
                        DiarySettingsRow(
                            stringResource(Res.string.export_cover),
                            onClick = cover.onOpen,
                            // 제목을 비우면 기간이 표지에 들어가 위 견본이 보여 줌
                            value = choice.cover.title.takeIf { it.isNotBlank() }?.let {
                                stringResource(Res.string.export_cover_value, it, coverArtName(choice.cover.art))
                            } ?: coverArtName(choice.cover.art)
                        )
                        if (fontLeftOut) {
                            PhraseText(
                                stringResource(Res.string.export_font_left_out),
                                style = DiaryTheme.typography.caption.copy(color = colors.textSecondary),
                                modifier = Modifier.padding(
                                    start = LocalScreenGutter.current,
                                    end = LocalScreenGutter.current,
                                    top = DiarySpacing.x3
                                )
                            )
                        }
                    }
                }
                // 버튼 쪽에 두면 화면 높이가 바뀌어 방금 누른 칩이 가려짐
                if (loadFailed) {
                    LoadFailedLine(onRetry, Modifier.padding(horizontal = LocalScreenGutter.current))
                } else if (count == 0) {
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
        }
    }
    if (coverDraft != null && decorated) {
        ExportCoverSheet(
            cover = coverDraft.cover,
            readingPhoto = coverDraft.readingPhoto,
            period = period,
            accent = accent,
            onTitle = cover.onTitle,
            onScene = cover.onScene,
            onPickPhoto = cover.onPickPhoto,
            onDone = cover.onDone,
            onDismiss = cover.onDismiss
        )
    }
    if (plusSheet) {
        DecoratePlusSheet(onPlus = onSeePlus, onDismiss = onDismissPlus) {
            // 무료는 표지를 고르지 않아 늘 기본 노을 표지. 견본이라 그림에 맞는 제목을 붙임
            DecoratedBook(ExportCover(title = stringResource(Res.string.export_decorate_plus_cover)), period, accent, sample)
        }
    }
    if (askFont) {
        DiaryDialog(
            title = stringResource(Res.string.export_font_confirm_title),
            message = stringResource(Res.string.export_font_confirm_message),
            confirmLabel = stringResource(Res.string.export_font_confirm_make),
            onConfirm = {
                askFont = false
                onExport()
            },
            onDismiss = { askFont = false }
        )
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

/**
 * 미리보기 쪽에 그릴 내용. 고른 기간의 앞 두 편
 * [entries]가 비면 고정 견본, 읽기 전(null)에는 빈 종이
 */
@Composable
private fun rememberSample(
    choice: ExportChoice,
    entries: List<ExportPreviewEntry>?,
    count: Int?,
    title: String,
    text: ExportText,
    today: LocalDate
): ExportSampleContent {
    val period = choice.range.period(today)
    // 전체는 첫 날이 1년이라 견본 날짜는 이번 달로
    val first = if (choice.range == ExportRange.All) LocalDate(today.year, today.month, 1) else period.from
    // 세기 전에는 0편으로 보이지 않게 비움
    val subtitle = if (count == null) "" else pluralStringResource(Res.plurals.export_count, count, count.grouped())
    return if (entries?.isNotEmpty() != false) {
        rememberPreviewContent(entries.orEmpty(), text, title, subtitle)
    } else {
        rememberExportSample(text, title, subtitle, first, stacked = (count ?: 0) > 1)
    }
}

/**
 * 고른 기간의 앞 두 편과 실제 기간·편 수. 테마 색 [accent]가 있으면 표지와 꾸민 첫 쪽
 * [real]이 거짓이면 견본("예시"), 읽기 전(null)에는 머리 글자 없이 빈 종이
 */
@Composable
private fun Preview(
    choice: ExportChoice,
    sample: ExportSampleContent,
    real: Boolean?,
    count: Int?,
    title: String,
    accent: Color?,
    modifier: Modifier = Modifier
) {
    val colors = DiaryTheme.colors
    val shown = count ?: 0
    // 예시는 책 위 한 줄. 좁은 폭·긴 언어·큰 글자에서도 책에 겹치지 않게
    Column(
        modifier.fillMaxWidth().clip(DiaryShapes.r16).background(colors.sunken)
            .padding(top = DiarySpacing.x5, bottom = DiarySpacing.x4 + DiarySpacing.x0_5)
    ) {
        BasicText(
            when (real) {
                true -> stringResource(Res.string.export_preview)
                false -> stringResource(Res.string.export_sample)
                null -> ""
            },
            Modifier.padding(horizontal = DiarySpacing.x5),
            style = DiaryTheme.typography.captionStrong.copy(color = colors.textSecondary)
        )
        Spacer(Modifier.height(DiarySpacing.x3))
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
        ) {
            if (accent != null) {
                DecoratedBook(choice.cover, title, accent, sample)
            } else {
                DiaryPageStack(stacked = shown > 1) {
                    when (choice.format) {
                        ExportFormat.PDF -> DiaryBasicPage(sample.basic, exportFooterName(), exportFooterIcon())
                        ExportFormat.TEXT -> DiaryTextPage(sample.text)
                    }
                }
            }
            PhraseText(
                // 한 편은 기간 칩 대신 이 줄이 그 일기 날짜를 말함. 세기 전에는 편 수 없이
                if (choice.range is ExportRange.Single || count == null) {
                    title
                } else {
                    pluralStringResource(
                        Res.plurals.export_caption,
                        count,
                        title,
                        count.grouped()
                    )
                },
                style = DiaryTheme.typography.caption.copy(color = colors.textSecondary, textAlign = TextAlign.Center),
                modifier = Modifier.padding(horizontal = DiarySpacing.x5)
            )
        }
    }
}

/** 표지와 꾸민 첫 쪽. 쪽에는 그 편의 기분 얼굴 */
@Composable
private fun DecoratedBook(cover: ExportCover, title: String, accent: Color, sample: ExportSampleContent) {
    val family = exportFontFamily()
    DiaryBookStack(
        cover = { ExportCoverArt(cover, title, accent, spine = true, Modifier.fillMaxSize()) },
        page = {
            DiaryDecoratedPage(sample.decorated, cover.title.ifBlank { title }, family) { index, size ->
                sample.moods.getOrNull(index)?.let { DiaryPaperColors { FramedMoodFace(it, size) } }
            }
        }
    )
}

/** 책처럼 꾸미기는 Plus 기능. 다른 Plus 안내 시트와 같은 꼴에 꾸민 견본을 더함 */
@Composable
private fun DecoratePlusSheet(onPlus: () -> Unit, onDismiss: () -> Unit, book: @Composable () -> Unit) {
    DiaryBottomSheet(
        onDismiss,
        title = stringResource(Res.string.export_decorate_plus_title),
        description = stringResource(Res.string.export_decorate_plus_body),
        art = {
            Box(
                Modifier.fillMaxWidth().clip(DiaryShapes.r20).background(DiaryTheme.colors.sheetArt).padding(vertical = DiarySpacing.x8),
                contentAlignment = Alignment.Center
            ) { Box(Modifier.scaled(SHEET_BOOK_SCALE)) { book() } }
        },
        actions = {
            DiaryButtonPair(
                secondary = stringResource(Res.string.export_plus_later),
                onSecondary = { close() },
                primary = stringResource(Res.string.export_plus_action),
                onPrimary = onPlus,
                size = DiaryButtonSize.XLarge
            )
        }
    )
}

/** 차지하는 자리까지 함께 줄임. graphicsLayer만 쓰면 자리는 그대로라 칸이 꽉 차 보임 */
private fun Modifier.scaled(scale: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** 시트 그림 칸에서 책이 칸을 꽉 채우지 않게 줄임(새 기능 안내 그림 칸처럼 위아래 32) */
private const val SHEET_BOOK_SCALE = 0.8f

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
        for ((preset, label) in presets) {
            DiaryChip(stringResource(label), range == preset, { onRange(preset) }, fitVisible = true)
        }
        DiaryChip(stringResource(Res.string.export_custom), range is ExportRange.Custom, onCustom, fitVisible = true)
    }
}

/** 0.5초 넘게 걸릴 때만 뜨는 진행 화면. 편 수로 얼마나 남았는지 보임 */
@Composable
fun ExportWorkingScreen(working: ExportStage.Working, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    KeepScreenOn()
    Column(
        modifier.fillMaxSize().background(DiaryTheme.colors.canvas).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DiaryActionScroll(
            bottom = {
                DiaryButton(
                    stringResource(Res.string.export_cancel),
                    onCancel,
                    Modifier.fillMaxWidth(),
                    // 파일을 닫는 동안은 멈출 수 없음
                    enabled = !working.finishing,
                    kind = DiaryButtonKind.Secondary,
                    size = DiaryButtonSize.XLarge
                )
            },
            modifier = Modifier.widthIn(max = DiaryWriteSize.settingsMax)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // 다른 진행 화면과 같은 자리. 머리가 위아래 24를 스스로 둠
                Spacer(Modifier.height(DiarySpacing.x14 + DiarySpacing.x14 - DiarySpacing.x6))
                DiaryResultHeader(
                    DiaryIcons.Download,
                    stringResource(if (working.format == ExportFormat.PDF) Res.string.export_making_pdf else Res.string.export_making_text)
                )
                Spacer(Modifier.height(DiarySpacing.x8 - DiarySpacing.x6))
                Column(Modifier.fillMaxWidth().padding(horizontal = LocalScreenGutter.current)) {
                    DiaryProgressBar(working.done.toFloat() / working.total.coerceAtLeast(1))
                    Spacer(Modifier.height(DiarySpacing.x4))
                    // 값 줄이 스스로 화면 여백을 두는데 이 칸은 이미 여백 안임
                    CompositionLocalProvider(LocalScreenGutter provides Dp.Hairline) {
                        DiaryValueRow(
                            stringResource(Res.string.export_progress_label),
                            if (working.finishing) {
                                stringResource(Res.string.export_finishing)
                            } else {
                                pluralStringResource(
                                    Res.plurals.export_progress_value,
                                    working.total,
                                    working.done.grouped(),
                                    working.total.grouped()
                                )
                            }
                        )
                    }
                }
            }
        }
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
    DiaryPageScaffold(
        bar = {
            // 뒤로 가면 고르기로 돌아감
            ProvideTopBarBack(moved = true) {
                DiaryTopBar(stringResource(Res.string.export_top), onBack = onBack)
            }
        },
        modifier = modifier
    ) { top ->
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxSize()) {
            DiaryActionScroll(
                bottom = {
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
                },
                top = top,
                gap = DiarySpacing.x2
            ) {
                // 진행 화면과 머리 자리를 맞춰 바뀔 때 튀지 않게
                Spacer(Modifier.height(DiarySpacing.x14 - DiarySpacing.x6))
                DiaryResultHeader(
                    DiaryIcons.CircleCheck,
                    stringResource(doneText(file.format))
                )
                DiaryNoteBox(
                    listOfNotNull(
                        DiaryNote(
                            DiaryIcons.Download,
                            file.name,
                            done.saved?.let { savedText(it) }
                                ?: pluralStringResource(Res.plurals.export_count, done.file.entries, done.file.entries.grouped())
                        ),
                        file.skippedPhotos.takeIf { it > 0 }?.let {
                            DiaryNote(
                                DiaryIcons.ImageOff,
                                pluralStringResource(Res.plurals.export_skipped_photos, it, it.grouped()),
                                stringResource(Res.string.export_skipped_photos_body)
                            )
                        }
                    ),
                    Modifier.padding(horizontal = LocalScreenGutter.current)
                )
            }
        }
    }
}

internal fun doneText(format: ExportFormat): StringResource =
    if (format == ExportFormat.PDF) Res.string.export_done_pdf else Res.string.export_done_text

/** 파일을 둔 곳 */
@Composable
internal fun savedText(place: ExportPlace): String = when (place) {
    ExportPlace.Downloads -> stringResource(Res.string.export_saved_downloads, stringResource(Res.string.export_file_prefix))
    ExportPlace.AppFolder -> stringResource(Res.string.export_saved_files, exportFooterName())
    ExportPlace.Picked -> stringResource(Res.string.export_saved_picked)
}

// 표지 사진은 쪽 너비(595pt)의 두 배 남짓이면 인쇄에도 충분

/** 한 번에 읽는 조각 크기 */
private const val PICK_CHUNK = 64 * 1024

// 원본을 통째로 메모리에 올리지 않고 조각으로 넘김(쓰기 화면과 같음)
private fun PlatformFile.picked() = PickedImage { write ->
    source().buffered().use { source ->
        val chunk = ByteArray(PICK_CHUNK)
        while (true) {
            val read = source.readAtMostTo(chunk)
            if (read < 0) break
            write(chunk, read)
        }
    }
}
private const val ARGB = 0xFFFFFFFFL
