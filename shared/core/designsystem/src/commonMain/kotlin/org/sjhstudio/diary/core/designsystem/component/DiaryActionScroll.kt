package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.theme.CenteredLineBreak
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter

/**
 * 스크롤 내용 위에 아래 버튼을 띄운 화면 몸통. 남은 높이를 모두 씀
 * 내용은 버튼 뒤로 이어지고 버튼 위는 바탕색으로 흐려져 아래에 더 있음을 보임
 * 끝까지 내리면 마지막 줄이 버튼 위로 올라옴. 보이게 올린 곳도 바와 버튼에 가리지 않음
 * [top]은 [DiaryPageScaffold]의 바 높이. 스크롤 안에서 비워 내용이 바 밑으로 지나감
 * [note]는 버튼 위 안내 글. 큰 글자에서 길어지면 고정하지 않고 내용 끝에 붙여 내용을 볼 자리를 지킴
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColumnScope.DiaryActionScroll(
    bottom: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    scroll: ScrollState = rememberScrollState(),
    surface: Color = DiaryTheme.colors.canvas,
    gap: Dp = DiarySpacing.x3,
    bottomAlignment: Alignment.Horizontal = Alignment.Start,
    note: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    DiaryPageEdge(scroll)
    val measurer = rememberTextMeasurer()
    val noteStyle = noteStyle()
    val gutter = LocalScreenGutter.current
    SubcomposeLayout(modifier.weight(1f).fillMaxWidth()) { constraints ->
        val loose = constraints.copy(minHeight = 0)
        val noteWidth = (constraints.maxWidth - gutter.roundToPx() * 2).coerceAtLeast(0)
        val noteScrolls = note != null &&
            measurer.measure(keepWords(note), noteStyle, constraints = Constraints(maxWidth = noteWidth)).size.height >
            constraints.maxHeight * NOTE_MAX_SHARE
        val bar = subcompose(ActionSlot.Bar) {
            DiaryActionBar(
                Modifier
                    .drawBehind {
                        // 흐림 아래는 바탕색 그대로(Clamp)라 버튼 뒤는 비치지 않음
                        drawRect(Brush.verticalGradient(listOf(surface.copy(alpha = 0f), surface), endY = FADE.toPx()))
                    }.padding(top = FADE - DiarySpacing.x3),
                gap = gap,
                horizontalAlignment = bottomAlignment
            ) {
                if (note != null && !noteScrolls) ActionNote(note)
                bottom()
            }
        }.map { it.measure(loose) }
        val barHeight = bar.maxOfOrNull { it.height } ?: 0
        val body = subcompose(ActionSlot.Body) {
            val inner = LocalBringIntoViewSpec.current
            val uncovered = remember(top, barHeight) { UncoveredSpec(top.toPx(), barHeight.toFloat()) }
            CompositionLocalProvider(LocalBringIntoViewSpec provides uncovered) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides inner) {
                        Spacer(Modifier.height(top))
                        content()
                        if (note != null && noteScrolls) {
                            ActionNote(note, Modifier.padding(horizontal = gutter).padding(top = DiarySpacing.x6))
                        }
                        Spacer(Modifier.height(barHeight.toDp()))
                    }
                }
            }
        }.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            body.forEach { it.place(0, 0) }
            bar.forEach { it.place(0, constraints.maxHeight - it.height) }
        }
    }
}

/**
 * 화면 아래 버튼 묶음. 화면 여백, 위아래 12, 내비게이션 막대 위
 * 막대 자리는 여기서 비우고 높이에 넣어 알림. 바깥에서 먼저 비우면 토스트가 버튼을 덮음
 * 스크롤 내용 위에 띄울 때는 [DiaryActionScroll]
 */
@Composable
fun DiaryActionBar(
    modifier: Modifier = Modifier,
    gap: Dp = DiarySpacing.x3,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = DiarySpacing.x3)
            .reportActionArea()
            .navigationBarsPadding()
            .padding(horizontal = LocalScreenGutter.current)
            .padding(bottom = DiarySpacing.x3),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalAlignment = horizontalAlignment,
        content = content
    )
}

@Composable
private fun ActionNote(text: String, modifier: Modifier = Modifier) =
    PhraseText(text, style = noteStyle(), modifier = modifier.fillMaxWidth())

@Composable
private fun noteStyle(): TextStyle = DiaryTheme.typography.caption.copy(
    color = DiaryTheme.colors.textSecondary,
    textAlign = TextAlign.Center,
    lineBreak = CenteredLineBreak
)

/** 위의 바와 아래 버튼에 가린 높이를 뺀 자리에 넣음 */
@OptIn(ExperimentalFoundationApi::class)
private class UncoveredSpec(private val top: Float, private val bottom: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        super.calculateScrollDistance(offset - top, size, containerSize - top - bottom)
}

private enum class ActionSlot { Body, Bar }

/** 안내 글을 버튼과 함께 고정할 수 있는 높이. 화면의 5분의 1 */
private const val NOTE_MAX_SHARE = 0.2f

/** 버튼 위 흐림 높이. 버튼 위 여백 12를 포함해 내용 한 줄 남짓이 비침 */
private val FADE = DiarySpacing.x10
