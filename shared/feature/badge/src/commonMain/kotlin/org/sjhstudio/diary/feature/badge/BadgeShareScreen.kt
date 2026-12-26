package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.sjhstudio.diary.core.designsystem.component.DiaryActionBar
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiarySegmentedTabs
import org.sjhstudio.diary.core.designsystem.component.DiaryStillPage
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.badge.BadgeFace
import org.sjhstudio.diary.core.ui.badge.BadgeShareCanvas
import org.sjhstudio.diary.core.ui.badge.BadgeShareStyle
import org.sjhstudio.diary.core.ui.badge.badgeCondition
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.core.ui.badge.rememberBadgeArt
import org.sjhstudio.diary.core.ui.badge.tint
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.core.ui.share.ShareGateHost
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_share
import org.sjhstudio.diary.feature.badge.resources.badge_share_card
import org.sjhstudio.diary.feature.badge.resources.badge_share_sticker
import org.sjhstudio.diary.feature.badge.resources.badge_share_sticker_note
import org.sjhstudio.diary.feature.badge.resources.badge_share_title

/**
 * 배지 공유 화면(`docs/design.md` 배지 공유 화면)
 * [카드 | 스티커]를 고르고 [공유하기]. 무료 사용자는 보상형 광고 뒤에 공유
 * [adFreeSheet]·[askConsent]·[showText]는 앱 틀이 넘김([ShareGateHost])
 */
@Composable
fun BadgeShareRoute(
    badge: Badge,
    onBack: () -> Unit,
    adFreeSheet: @Composable (onDismiss: () -> Unit) -> Unit,
    askConsent: @Composable () -> Unit,
    showText: (String) -> Unit
) {
    val viewModel = koinViewModel<BadgeShareViewModel>(key = badge.id) { parametersOf(badge) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gate by viewModel.gate.state.collectAsStateWithLifecycle()
    val layer = rememberGraphicsLayer()
    BadgeShareScreen(state, gate.busy, layer, onBack, viewModel::pickStyle, viewModel.gate::share)
    ShareGateHost(viewModel.gate, layer, adFreeSheet, askConsent, showText)
}

@Composable
internal fun BadgeShareScreen(
    state: BadgeShareUiState,
    busy: Boolean,
    layer: GraphicsLayer,
    onBack: () -> Unit,
    onStyle: (BadgeShareStyle) -> Unit,
    onShare: () -> Unit
) {
    val gutter = LocalScreenGutter.current
    val colors = DiaryTheme.colors
    val view = state.view?.takeIf { it.earned }
    val art = view?.let { rememberBadgeArt(it.badge, it.tier, BadgeFace.LARGE, it.artNumber(rememberToday())) }
    DiaryStillPage {
        Column(
            // 아래쪽은 버튼 자리가 비움
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DiaryTopBar(title = stringResource(Res.string.badge_share_title), onBack = onBack)
            DiarySegmentedTabs(
                labels = listOf(stringResource(Res.string.badge_share_card), stringResource(Res.string.badge_share_sticker)),
                selected = state.style.ordinal,
                onSelect = { onStyle(BadgeShareStyle.entries[it]) },
                modifier =
                    Modifier
                        .widthIn(max = DiaryWriteSize.settingsMax)
                        .padding(start = gutter, end = gutter, top = DiarySpacing.x2)
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = gutter).padding(top = DiarySpacing.x6),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (view != null && art != null) {
                    val badge = view.badge
                    val sticker = state.style == BadgeShareStyle.Sticker
                    BadgeShareCanvas(
                        art = art.painter,
                        name = badgeName(badge),
                        condition = badgeCondition(view),
                        received = rememberDiaryDateFormat().fullDate(view.achieved.last()),
                        tint = badge.tint,
                        style = state.style,
                        layer = layer,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = DiaryBadgeSize.shareFrame)
                                .then(if (sticker) Modifier.checkerboard(colors.canvas, colors.line) else Modifier)
                    )
                }
                if (state.style == BadgeShareStyle.Sticker) {
                    BasicText(
                        stringResource(Res.string.badge_share_sticker_note),
                        Modifier.padding(top = DiarySpacing.x4),
                        style = DiaryTheme.typography.body.copy(color = colors.textSecondary, textAlign = TextAlign.Center)
                    )
                }
            }
            DiaryActionBar(Modifier.widthIn(max = DiaryWriteSize.settingsMax).padding(top = DiarySpacing.x5)) {
                DiaryButton(
                    stringResource(Res.string.badge_share),
                    onShare,
                    Modifier.fillMaxWidth(),
                    size = DiaryButtonSize.XLarge,
                    // 공유 그림은 보이는 미리보기를 그대로 담음. 배지 그림이 뜨기 전에는 담지 않음
                    enabled = art?.ready == true,
                    loading = busy
                )
            }
        }
    }
}

/** 투명 스티커 미리보기 바탕. 보내는 그림에는 담기지 않음 */
private fun Modifier.checkerboard(light: Color, dark: Color): Modifier = drawWithCache {
    // 칸 경로는 크기가 바뀔 때만 만듦
    val cell = DiarySpacing.x2.toPx()
    val bounds = size.toRect()
    val cells = Path()
    for (row in 0 until ceil(size.height / cell).toInt()) {
        for (column in 0 until ceil(size.width / cell).toInt()) {
            // 크기가 칸의 배수가 아니면 끝 칸이 미리보기 밖으로 나감
            if ((row + column) % 2 == 1) cells.addRect(Rect(Offset(column * cell, row * cell), Size(cell, cell)).intersect(bounds))
        }
    }
    onDrawBehind {
        drawRect(light)
        drawPath(cells, dark)
    }
}
