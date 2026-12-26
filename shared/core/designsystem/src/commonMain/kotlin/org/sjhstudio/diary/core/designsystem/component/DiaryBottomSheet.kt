package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.ds_close
import org.sjhstudio.diary.core.designsystem.theme.DarkSheetArt
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryRadius
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LightSheetArt
import org.sjhstudio.diary.core.designsystem.theme.LightSheetPanel
import org.sjhstudio.diary.core.designsystem.theme.LocalDiaryColors
import org.sjhstudio.diary.core.designsystem.theme.okLchToRgb
import org.sjhstudio.diary.core.designsystem.theme.toOkLch

/** 시트 최대 높이. 창 높이 대비 비율(`docs/design.md` 바텀 시트) */
private const val MAX_HEIGHT_RATIO = 0.9f

/** 이보다 낮은 창(가로로 든 폰)은 버튼까지 함께 스크롤. M3 compact height */
private val CompactHeight = 480.dp

/** 버튼을 고정할 때 내용에 남길 가장 낮은 높이. 설명 한 줄과 입력 칸이 들어감 */
private val MinBodyHeight = 120.dp

/** 스크롤한 내용이 제목과 버튼에 닿기 전에 흐려지는 높이 */
private val EdgeFade = DiarySpacing.x8

/** [DiaryBottomSheet] 내용이 받는 범위 */
interface DiarySheetScope : ColumnScope {
    /**
     * 시트 안 버튼으로 닫기. 내려가는 움직임 없이 바로 사라짐(밖 누르기·끌어내리기만 내려감)
     * 시트의 onDismiss를 부름
     */
    fun close()
}

private class SheetScope(column: ColumnScope, private val onClose: () -> Unit) :
    DiarySheetScope,
    ColumnScope by column {
    override fun close() = onClose()
}

/**
 * 떠 있는 바텀 시트(`docs/design.md` 바텀 시트, TDS BottomSheet, SEED 최대 폭 480)
 * 좌우·아래 10 띄움 · 모서리 34 · 오른쪽 위 닫기 버튼 · 안쪽 24, 아래 32 · 제목 title2 · 폭 최대 480 · 높이 최대 90%.
 * 아래는 내용 사이(12~20)보다 넓어야 내용이 끝난 게 보임
 * 높이가 한 단계라 손잡이 없음. 내용이 길어도 닫기 버튼은 제자리에 남음
 * 내용 사이 12, 글과 두 버튼 사이 24
 * 내용에 지연 목록이나 세로 `weight`를 넣지 않음
 * [header]는 제목 대신 연월 선택처럼 닫기 버튼 옆에 놓을 조작부
 * [wideDialogWidth]를 지정하면 두 칸 화면에서는 이 폭으로 가운데에 표시
 * [listContent]는 첫 줄에 이미 위쪽 여백이 있는 선택·동작 목록용
 * [art]는 제목 위 그림. 그림과 제목 사이는 24(결제 화면과 같음)
 * [actions]는 시트 맨 아래 버튼. 내용이 길어도 스크롤되지 않고 제자리에 남음(낮은 창은 함께 스크롤)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    art: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    listContent: Boolean = false,
    topPadding: Dp = DiarySpacing.x3,
    wideDialogWidth: Dp? = null,
    actions: (@Composable DiarySheetScope.() -> Unit)? = null,
    content: @Composable DiarySheetScope.() -> Unit = {}
) {
    val glass = if (rememberOpaqueGlass()) null else LocalWindowGlass.current
    val base = DiaryTheme.colors
    val colors = remember(base, glass) { if (glass == null) base else base.sheetColors(glass.dark) }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    DismissBehindKeyboard()
    SheetContainer(onDismiss, wideDialogWidth, colors, modifier) { bounds ->
        Column(
            modifier = bounds
                .heightIn(max = windowHeight * MAX_HEIGHT_RATIO)
                .modalGlass(glass, DiaryRadius.r34, base.sheetTint(glass?.dark == true), topOnly = true)
                .padding(top = topPadding)
        ) {
            CompositionLocalProvider(LocalButtonSurface provides ButtonSurface.Sheet, LocalDiaryColors provides colors) {
                // 시트 위의 버튼이 뒤 화면을 한 번 더 흐리지 않도록 분리
                CompositionLocalProvider(LocalGlassSource provides null) {
                    SheetHeader(if (art == null) title else null, header, onDismiss)
                }
                // 설명은 제목에 가깝게 두고, 입력칸과 그림은 닫기 버튼에서 충분히 띄움
                val gap = when {
                    art != null -> DiarySpacing.x4
                    header != null -> DiarySpacing.x2
                    description != null || listContent -> 0.dp
                    else -> DiarySpacing.x2_5
                }
                Spacer(Modifier.height(gap))
                SheetBody(onDismiss, actions, pinned = windowHeight >= CompactHeight, Modifier.weight(1f, fill = false)) {
                    if (art != null) {
                        Box(Modifier.padding(bottom = DiarySpacing.x3)) { art() }
                        if (title != null) SheetTitle(title)
                    }
                    if (description != null) {
                        PhraseText(text = description, style = DiaryTheme.typography.body.copy(color = colors.textSecondary))
                    }
                    content()
                }
            }
        }
    }
}

/**
 * [pinned]면 내용만 스크롤하고 [actions]는 아래에 남기는 시트 몸통
 * 키보드나 큰 글자로 내용 자리가 [MinBodyHeight]보다 낮아지면 버튼까지 함께 스크롤
 */
@Composable
private fun SheetBody(
    onDismiss: () -> Unit,
    actions: (@Composable DiarySheetScope.() -> Unit)?,
    pinned: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable DiarySheetScope.() -> Unit
) {
    val scroll = rememberScrollState()
    val whole = rememberScrollState()
    val keyboard = WindowInsets.ime
    val bodyScroll = if (pinned) {
        Modifier.fadeScrollEdges(scroll, bottom = actions != null).liftAboveKeyboard(scroll, keyboard).verticalScroll(scroll)
    } else {
        Modifier
    }
    BoxWithConstraints(modifier) {
        val room = constraints.maxHeight
        Layout(
            content = {
                // 버튼이 있으면 아래 12에 버튼 묶음의 위 여백 12를 더해 24
                SheetColumn(
                    onDismiss,
                    bottom = if (actions == null) DiarySpacing.x8 else DiarySpacing.x3,
                    modifier = bodyScroll.graphicsLayer(),
                    content = content
                )
                if (actions != null) SheetColumn(onDismiss, bottom = DiarySpacing.x8, content = actions)
            },
            modifier = Modifier.fadeScrollEdges(whole, bottom = false).liftAboveKeyboard(whole, keyboard).verticalScroll(whole)
        ) { parts, limits ->
            val loose = limits.copy(minHeight = 0)
            val bar = parts.getOrNull(1)?.measure(loose)
            val barHeight = bar?.height ?: 0
            val bodyMax = if (pinned) maxOf(room - barHeight, MinBodyHeight.roundToPx()) else Constraints.Infinity
            val body = parts[0].measure(loose.copy(maxHeight = bodyMax))
            layout(limits.maxWidth, body.height + barHeight) {
                body.place(0, 0)
                bar?.place(0, body.height)
            }
        }
    }
}

@Composable
private fun SheetColumn(onDismiss: () -> Unit, bottom: Dp, modifier: Modifier = Modifier, content: @Composable DiarySheetScope.() -> Unit) =
    Column(
        modifier.padding(start = DiarySpacing.x6, end = DiarySpacing.x6, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)
    ) {
        remember(this, onDismiss) { SheetScope(this, onDismiss) }.content()
    }

/**
 * 스크롤에 가려지는 위아래 끝을 서서히 지움(HIG scroll edge effect)
 * 색을 덮지 않고 투명하게 지워 유리 바탕에 띠가 생기지 않음
 * 끝에 가까울수록 낮아져, 다 보이는 쪽에는 흐림이 없음
 * 낮은 화면에서 글까지 흐려지지 않게 보이는 높이의 1/4까지만
 */
private fun Modifier.fadeScrollEdges(scroll: ScrollState, bottom: Boolean): Modifier = this
    .graphicsLayer { if (scroll.maxValue > 0) compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val reach = minOf(EdgeFade.toPx(), size.height / 4)
        val above = scroll.value.toFloat().coerceAtMost(reach)
        val below = if (bottom) (scroll.maxValue - scroll.value).toFloat().coerceAtMost(reach) else 0f
        if (above > 0f) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = above),
                size = size.copy(height = above),
                blendMode = BlendMode.DstIn
            )
        }
        if (below > 0f) {
            val start = size.height - below
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = start, endY = size.height),
                topLeft = Offset(0f, start),
                size = size.copy(height = below),
                blendMode = BlendMode.DstIn
            )
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetContainer(
    onDismiss: () -> Unit,
    wideDialogWidth: Dp?,
    colors: DiaryColors,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    // 창 너비가 바뀌어도 같은 시트의 스크롤 위치를 유지
    val latestContent by rememberUpdatedState(content)
    val body = remember { movableContentOf { bounds: Modifier -> latestContent(bounds) } }
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    if (wideDialogWidth != null && width >= DiaryWriteSize.twoPaneMin) {
        BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
            ApplyDialogDim(colors.scrim.alpha)
            body(Modifier.widthIn(max = wideDialogWidth).fillMaxWidth())
        }
        return
    }
    var typingInside by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = Color.Transparent,
        // 바탕이 투명하면 Material이 글자색을 검정으로 짐작해 다크에서도 상태 표시줄을 검게 칠함
        contentColor = colors.textPrimary,
        scrimColor = colors.scrim,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        // 시트 안 입력칸에 커서가 있을 때만 키보드 위로 올라옴
        // 늘 키보드를 따르면 뒤 화면 키보드가 내려가는 동안 시트가 출렁이며 늦게 떠서,
        // 키보드 내리기와 시트 올리기를 동시에 함
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .then(if (typingInside) Modifier.imePadding() else Modifier)
                .keepBelow(WindowInsets.statusBars)
                .onFocusChanged { typingInside = it.hasFocus },
            contentAlignment = Alignment.BottomCenter
        ) {
            body(
                Modifier
                    .padding(start = DiarySpacing.x2_5, end = DiarySpacing.x2_5, bottom = DiarySpacing.x2_5)
                    .widthIn(max = DiaryWriteSize.settingsMax)
                    .fillMaxWidth()
            )
        }
    }
}

/**
 * 키보드로 자리가 줄어도 시트가 [bar]를 덮지 않게 높이만 제한
 * 여백으로 두면 시트 위의 빈 곳을 눌러도 닫히지 않음
 */
internal fun Modifier.keepBelow(bar: WindowInsets): Modifier = layout { measurable, limits ->
    val room = (limits.maxHeight - bar.getTop(this)).coerceAtLeast(limits.minHeight)
    val sheet = measurable.measure(limits.copy(maxHeight = room))
    layout(sheet.width, sheet.height) { sheet.place(0, 0) }
}

/** 제목이 여러 줄이어도 닫기 버튼은 첫 줄 옆. 가운데에 맞추면 오른쪽 위에서 내려옴 */
@Composable
private fun SheetHeader(title: String?, header: (@Composable () -> Unit)?, onDismiss: () -> Unit) {
    val firstLine = with(LocalDensity.current) { DiaryTheme.typography.title2.lineHeight.toDp() } + DiarySpacing.x2 * 2
    val rowHeight = if (title == null && header == null) DiarySpacing.minTouchTarget else maxOf(firstLine, DiarySpacing.minTouchTarget)
    Row(
        Modifier.fillMaxWidth().padding(start = DiarySpacing.x6, end = DiarySpacing.x3),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top
    ) {
        if (header != null) {
            Box(
                Modifier.weight(1f).padding(end = DiarySpacing.x2).heightIn(min = rowHeight),
                contentAlignment = Alignment.CenterStart
            ) { header() }
        } else if (title != null) {
            Box(
                Modifier
                    .weight(1f)
                    .padding(end = DiarySpacing.x3)
                    .padding(vertical = (rowHeight - firstLine) / 2 + DiarySpacing.x2)
            ) {
                SheetTitle(title)
            }
        }
        DiaryGlassIconButton(
            DiaryIcons.Close,
            stringResource(Res.string.ds_close),
            onDismiss,
            Modifier.padding(top = (rowHeight - DiarySpacing.minTouchTarget) / 2)
        )
    }
}

@Composable
private fun SheetTitle(title: String) {
    PhraseTitle(text = title, style = DiaryTheme.typography.title2.copy(color = DiaryTheme.colors.textPrimary))
}

/** 시트 줄의 내용 정렬은 그대로 두고 누름 면만 양옆 12까지 확장 */
@Composable
fun Modifier.diarySheetRowAction(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this
        .fillMaxWidth()
        .layout { measurable, constraints ->
            val outset = DiarySpacing.x3.roundToPx()
            // 메뉴가 가장 긴 줄의 폭을 잴 때는 최대 폭이 무한대라 직접 더하면 넘침
            val placeable = measurable.measure(constraints.offset(horizontal = outset * 2))
            layout(placeable.width - outset * 2, placeable.height) { placeable.place(-outset, 0) }
        }
        .diaryPress(interaction, DiaryTheme.colors.textPrimary, DiaryShapes.r12)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
        .padding(horizontal = DiarySpacing.x3)
}

/**
 * 시트 안의 동작 줄(`docs/design.md` 누름)
 * 글자는 시트 안쪽 선에 맞추고, 누름 면은 양옆 12 나와 글자에 여백이 보임
 * 면이 줄 폭과 같으면 아이콘이 면 끝에 붙어 보임
 */
@Composable
fun DiarySheetAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.diarySheetRowAction(onClick).padding(vertical = DiarySpacing.x3),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DiaryIcon(icon, contentDescription = null, tint = tint)
        BasicText(label, style = DiaryTheme.typography.body.copy(color = tint))
    }
}

/**
 * 시트 맨 아래 버튼 하나(`docs/design.md` 바텀 시트)
 * 앞 내용과 24 띄움. 나란한 두 버튼은 [DiaryButtonPair]
 */
@Composable
fun DiarySheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: DiaryButtonKind = DiaryButtonKind.Primary,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    DiaryButton(
        text,
        onClick,
        modifier.padding(top = DiarySpacing.x3).fillMaxWidth(),
        size = DiaryButtonSize.XLarge,
        kind = kind,
        enabled = enabled,
        loading = loading
    )
}

/**
 * 시트 맨 아래 글자 버튼(`docs/design.md` 바텀 시트)
 * 누르는 칸 48은 그대로 두고 글자 아래 빈칸만큼 자리를 덜 차지해, 글자 아래 보이는 여백이 시트 아래 32와 같음.
 * 빈칸까지 자리를 차지하면 글자 아래가 44로 벌어져 버튼이 따로 떨어져 보임
 * 다른 길로 가는 버튼은 [DiaryButtonKind.Text], 선택을 해제할 때는 [DiaryButtonKind.QuietText], 글을 버릴 때는 [DiaryButtonKind.DangerText]
 */
@Composable
fun DiarySheetTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: DiaryButtonKind = DiaryButtonKind.Text) {
    val line = DiaryTheme.typography.headline.lineHeight
    DiaryButton(
        text,
        onClick,
        modifier.fillMaxWidth().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val blank = ((DiarySpacing.minTouchTarget.toPx() - line.toPx()) / 2).toInt().coerceAtLeast(0)
            layout(placeable.width, placeable.height - blank) { placeable.place(0, 0) }
        },
        kind = kind
    )
}

/**
 * 시트 끝 고르기 줄 묶음([DiarySheetChoiceRow]). 줄끼리 붙임
 * 마지막 줄의 아래 안쪽 14만큼 자리를 덜 차지해 보이는 아래가 시트 아래 32에 가까움
 */
@Composable
fun DiarySheetChoices(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().trimBottom(CHOICE_ROW_INSET), content = content)
}

/** 고르기 줄 위아래 안쪽(`DiarySettingsChoiceRow`) */
private val CHOICE_ROW_INSET = 14.dp

/** 아래 [blank]만큼 자리를 덜 차지함. 누르는 칸은 그대로 */
private fun Modifier.trimBottom(blank: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - blank.roundToPx()).coerceAtLeast(0)) { placeable.place(0, 0) }
}

// 뒤 화면이 비쳐도 설명이 읽히고 날씨 칩과 보조 버튼이 바탕에 묻히지 않게
internal fun DiaryColors.sheetColors(dark: Boolean): DiaryColors {
    // 사진이 검거나 희어도 바탕 위 글자의 명암비를 4.5 이상으로 유지
    val descriptionInk = if (dark) 0.2f else 0.65f
    return copy(
        scrim = scrim.copy(alpha = if (dark) 0.48f else 0.2f),
        line = modalLine,
        lineStrong = textPrimary.copy(alpha = 0.26f),
        sunken = raised,
        sheetPanel = if (dark) raised else LightSheetPanel,
        sheetArt = if (dark) DarkSheetArt else LightSheetArt,
        textSecondary = lerp(textSecondary, textPrimary, descriptionInk),
        accentIcon = accentText.sheetTone(dark, icon = true),
        accentText = accentText.sheetTone(dark)
    )
}

// 테마 색과 채도는 두고 명도만 조절. 기준은 체크 3:1, 글자 4.5:1
private fun Color.sheetTone(dark: Boolean, icon: Boolean = false): Color {
    val tone = toArgb().toOkLch()
    val lightness = if (dark) {
        maxOf(tone.l, if (icon) 0.80 else 0.93)
    } else {
        minOf(tone.l, if (icon) 0.42 else 0.32)
    }
    return Color(Color.Black.toArgb() or okLchToRgb(lightness, tone.c, tone.h))
}
