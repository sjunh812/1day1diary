package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryActionScroll
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWidgetSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.WidgetHomePicture
import org.sjhstudio.diary.core.widget.WidgetSample
import org.sjhstudio.diary.core.widget.cells
import org.sjhstudio.diary.core.widget.cellsSpeech
import org.sjhstudio.diary.core.widget.rememberWidgetSample
import org.sjhstudio.diary.core.widget.sizes
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.settings_widget
import org.sjhstudio.diary.feature.settings.resources.widget_add
import org.sjhstudio.diary.feature.settings.resources.widget_guide
import org.sjhstudio.diary.feature.settings.resources.widget_guide_android_1
import org.sjhstudio.diary.feature.settings.resources.widget_guide_android_2
import org.sjhstudio.diary.feature.settings.resources.widget_guide_android_3
import org.sjhstudio.diary.feature.settings.resources.widget_guide_confirm
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_1
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_17_2
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_2
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_3
import org.sjhstudio.diary.feature.settings.resources.widget_guide_title
import org.sjhstudio.diary.feature.settings.resources.widget_memory
import org.sjhstudio.diary.feature.settings.resources.widget_memory_body
import org.sjhstudio.diary.feature.settings.resources.widget_month
import org.sjhstudio.diary.feature.settings.resources.widget_month_body
import org.sjhstudio.diary.feature.settings.resources.widget_size
import org.sjhstudio.diary.feature.settings.resources.widget_streak
import org.sjhstudio.diary.feature.settings.resources.widget_streak_body
import org.sjhstudio.diary.feature.settings.resources.widget_today
import org.sjhstudio.diary.feature.settings.resources.widget_today_body

@Composable
fun WidgetSettingsRoute(onBack: () -> Unit) {
    val viewModel = koinViewModel<WidgetSettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    WidgetSettingsScreen(
        state = state,
        sample = rememberWidgetSample(),
        onKind = viewModel::select,
        onSize = viewModel::selectSize,
        onAdd = viewModel::add,
        onGuideClose = viewModel::closeGuide,
        onBack = onBack
    )
}

/** 설정 > 화면 > 위젯(Figma "위젯 (G8)"). 종류를 고르고, 홈 화면에 놓은 모습을 보며 크기를 골라 추가 */
@Composable
fun WidgetSettingsScreen(
    state: WidgetSettingsUiState,
    sample: WidgetSample?,
    onKind: (WidgetKind) -> Unit,
    onSize: (WidgetSize) -> Unit,
    onAdd: () -> Unit,
    onGuideClose: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    DiaryPageScaffold(bar = {
        DiaryTopBar(title = stringResource(Res.string.settings_widget), onBack = onBack)
    }, modifier = modifier) { top ->
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = DiaryWidgetSize.pageMax(maxWidth, maxHeight)).fillMaxSize()) {
                DiaryActionScroll(
                    top = top,
                    bottom = {
                        DiaryButton(
                            stringResource(if (state.canAdd) Res.string.widget_add else Res.string.widget_guide),
                            onAdd,
                            Modifier.fillMaxWidth(),
                            size = DiaryButtonSize.XLarge
                        )
                    }
                ) {
                    Column(Modifier.padding(top = DiarySpacing.x2, bottom = DiarySpacing.x4)) {
                        WidgetKinds(state.kind, onKind)
                        Column(
                            Modifier.padding(horizontal = LocalScreenGutter.current).padding(top = DiarySpacing.x5),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WidgetHomePicture(state.kind, sample, size = state.size.takeIf { state.canAdd })
                            PhraseText(
                                stringResource(state.kind.body()),
                                style = DiaryTheme.typography.body.copy(
                                    color = DiaryTheme.colors.textSecondary,
                                    textAlign = TextAlign.Center
                                ),
                                modifier = Modifier.padding(top = DiarySpacing.x3)
                            )
                            if (state.canAdd) WidgetSizes(state.kind, state.size, onSize, Modifier.padding(top = DiarySpacing.x6))
                        }
                    }
                }
            }
        }
    }
    if (state.showsGuide) WidgetGuideSheet(state.style, onGuideClose)
}

@Composable
private fun WidgetKinds(selected: WidgetKind, onKind: (WidgetKind) -> Unit) = Row(
    Modifier.fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = LocalScreenGutter.current)
        .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
) {
    for (kind in WidgetKind.entries) {
        DiaryChip(stringResource(kind.label()), kind == selected, { onKind(kind) }, role = Role.RadioButton, fitVisible = true)
    }
}

/** 글자가 커서 한 줄에 안 들어가면 칩이 다음 줄로 */
@Composable
private fun WidgetSizes(kind: WidgetKind, selected: WidgetSize, onSize: (WidgetSize) -> Unit, modifier: Modifier = Modifier) = FlowRow(
    modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2),
    itemVerticalAlignment = Alignment.CenterVertically
) {
    BasicText(stringResource(Res.string.widget_size), style = DiaryTheme.typography.body.copy(color = DiaryTheme.colors.textSecondary))
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
        for (size in kind.sizes) {
            val speech = size.cellsSpeech()
            DiaryChip(
                size.cells(),
                size == selected,
                { onSize(size) },
                Modifier.semantics { contentDescription = speech },
                role = Role.RadioButton,
                fitVisible = true
            )
        }
    }
}

/** 홈 화면에 직접 추가하는 세 단계 */
@Composable
internal fun WidgetGuideSheet(style: HomeScreenStyle, onDismiss: () -> Unit) = DiaryBottomSheet(
    onDismiss = onDismiss,
    title = stringResource(Res.string.widget_guide_title),
    actions = {
        // 새 기능 안내처럼 줄 묶음과 버튼 사이 32
        DiaryButton(
            stringResource(Res.string.widget_guide_confirm),
            onDismiss,
            Modifier.fillMaxWidth().padding(top = DiarySpacing.x5),
            size = DiaryButtonSize.XLarge
        )
    }
) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    // 설명이 여러 줄이어도 번호를 첫 줄 가운데에 맞춤
    val offset = (DiaryWidgetSize.step - with(LocalDensity.current) { typography.body.lineHeight.toDp() }) / 2
    Column(Modifier.padding(top = DiarySpacing.x3), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
        style.steps().forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
                Box(
                    Modifier.padding(
                        top = (-offset).coerceAtLeast(Dp.Hairline)
                    ).size(DiaryWidgetSize.step).background(colors.sunken, DiaryShapes.full),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText((index + 1).toString(), style = typography.captionStrong.copy(color = colors.textSecondary))
                }
                PhraseText(
                    stringResource(step),
                    style = typography.body.copy(color = colors.textPrimary),
                    modifier = Modifier.padding(vertical = offset.coerceAtLeast(Dp.Hairline))
                )
            }
        }
    }
}

private fun HomeScreenStyle.steps(): List<StringResource> = when (this) {
    HomeScreenStyle.ANDROID ->
        listOf(Res.string.widget_guide_android_1, Res.string.widget_guide_android_2, Res.string.widget_guide_android_3)

    HomeScreenStyle.IOS -> listOf(Res.string.widget_guide_ios_1, Res.string.widget_guide_ios_2, Res.string.widget_guide_ios_3)

    HomeScreenStyle.IOS_17 ->
        listOf(Res.string.widget_guide_ios_1, Res.string.widget_guide_ios_17_2, Res.string.widget_guide_ios_3)
}

private fun WidgetKind.label(): StringResource = when (this) {
    WidgetKind.TODAY -> Res.string.widget_today
    WidgetKind.STREAK -> Res.string.widget_streak
    WidgetKind.MONTH -> Res.string.widget_month
    WidgetKind.MEMORY -> Res.string.widget_memory
}

private fun WidgetKind.body(): StringResource = when (this) {
    WidgetKind.TODAY -> Res.string.widget_today_body
    WidgetKind.STREAK -> Res.string.widget_streak_body
    WidgetKind.MONTH -> Res.string.widget_month_body
    WidgetKind.MEMORY -> Res.string.widget_memory_body
}
