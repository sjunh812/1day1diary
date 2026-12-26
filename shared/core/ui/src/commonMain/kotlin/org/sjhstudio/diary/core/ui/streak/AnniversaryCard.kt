package org.sjhstudio.diary.core.ui.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isFinite
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearsUntil
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryDialogFrame
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.PhraseTitle
import org.sjhstudio.diary.core.designsystem.component.diaryScrollFade
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Anniversary
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.streakRange
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.anniversary_confirm
import org.sjhstudio.diary.core.ui.resources.anniversary_share
import org.sjhstudio.diary.core.ui.resources.anniversary_since_line
import org.sjhstudio.diary.core.ui.resources.anniversary_streak_title
import org.sjhstudio.diary.core.ui.resources.anniversary_week_line
import org.sjhstudio.diary.core.ui.resources.anniversary_week_line_hard
import org.sjhstudio.diary.core.ui.resources.anniversary_written_line
import org.sjhstudio.diary.core.ui.resources.anniversary_written_title
import org.sjhstudio.diary.core.ui.resources.anniversary_years_line

/**
 * 기념일 카드(Figma "연속 기록 · 기념일 카드 (S1-e)", 스펙 016 US3)
 * 홈 위 가운데 대화상자. 그림이 차오르고 제목, 한 줄, [공유하기]·[확인]
 * [art]를 못 읽었으면 그림 칸 없이 글만, [hardDay]면 한 줄을 차분하게
 * [filled]면 다 찬 그림부터. 그림이 다 차면 [onFillEnd]
 * 바깥을 누르거나 뒤로 가면 [onDismiss]
 */
@Composable
fun AnniversaryCard(
    anniversary: Anniversary,
    art: StreakArt?,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hardDay: Boolean = false,
    filled: Boolean = false,
    onFillEnd: () -> Unit = {}
) {
    DiaryDialogFrame(onDismiss, modifier, width = DiaryStreakSize.card) { maxHeight ->
        AnniversaryCardContent(
            anniversary,
            art,
            onShare,
            onDismiss,
            maxHeight = maxHeight,
            hardDay = hardDay,
            filled = filled,
            onFillEnd = onFillEnd
        )
    }
}

/**
 * 카드 안. 시험과 미리보기는 대화상자 없이 이것만 그림
 * [maxHeight]는 카드가 보일 수 있는 높이. 그림이 길면 줄여 카드가 스크롤되지 않게
 * 줄여도 넘치는 낮은 화면은 그림 칸만 스크롤해 제목과 버튼이 늘 보임
 */
@Composable
fun AnniversaryCardContent(
    anniversary: Anniversary,
    art: StreakArt?,
    onShare: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp = Dp.Infinity,
    hardDay: Boolean = false,
    filled: Boolean = false,
    onFillEnd: () -> Unit = {}
) {
    val colors = DiaryTheme.colors
    val reduceMotion = rememberReduceMotion()
    // 동작 줄이기면 다 찬 그림부터
    val fill = remember(anniversary) { Animatable(if (reduceMotion || filled) 1f else 0f) }
    val fillEnd by rememberUpdatedState(onFillEnd)
    LaunchedEffect(anniversary) {
        // 다 찬 그림은 같은 값으로 900ms를 돌지 않고 바로 끝
        if (fill.value < 1f) fill.animateTo(1f, tween(FILL_MILLIS, easing = DiaryMotion.decelerate))
        fillEnd()
    }
    val padding = DiarySpacing.x6
    // 그림 글자가 1배 크기의 절반보다 작아질 만큼은 줄이지 않음
    val minScale = (HALF_TEXT / LocalDensity.current.fontScale).coerceAtMost(1f)
    ArtAboveWords(
        available = maxHeight - padding * 2,
        modifier = modifier.fillMaxWidth().padding(padding),
        art = { left ->
            if (art != null) {
                val box = art.boxPadding()
                // 가장 작은 그림 칸보다 낮아지지 않음. 글과 버튼이 화면을 다 쓰면 틀이 스크롤
                val window = maxOf(left, DiaryStreakSize.artWindowMin)
                val scroll = rememberScrollState()
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = window)
                        .clip(DiaryShapes.r20)
                        .background(colors.celebrationArt)
                        // 줄여도 넘치면 그림 칸만 스크롤. 아래가 더 있으면 끝을 흐림
                        .diaryScrollFade(scroll, colors.celebrationArt.compositeOver(colors.surface))
                        .verticalScroll(scroll)
                        .padding(box)
                ) {
                    // 해가 많은 그림은 비율 그대로 줄여 한 화면에
                    ScaleToFit(
                        maxHeight = window - box.calculateTopPadding() - box.calculateBottomPadding(),
                        minScale = minScale
                    ) {
                        StreakArtDrawing(art, StreakArtColors.app(), progress = { fill.value })
                    }
                }
            }
        }
    ) {
        AnniversaryWords(anniversary, hasArt = art != null, hardDay, onShare, onConfirm)
    }
}

/** 제목, 한 줄, [공유하기]·[확인] */
@Composable
private fun AnniversaryWords(anniversary: Anniversary, hasArt: Boolean, hardDay: Boolean, onShare: () -> Unit, onConfirm: () -> Unit) {
    val colors = DiaryTheme.colors
    val type = DiaryTheme.typography
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PhraseTitle(
            anniversaryTitle(anniversary),
            modifier = Modifier.then(if (hasArt) Modifier.padding(top = DiarySpacing.x6) else Modifier).semantics { heading() },
            style = type.title1.copy(color = colors.textPrimary, textAlign = TextAlign.Center)
        )
        PhraseText(
            anniversaryLine(anniversary, hardDay),
            modifier = Modifier.padding(top = DiarySpacing.x2),
            style = type.body.copy(color = colors.textSecondary, textAlign = TextAlign.Center)
        )
        DiaryButtonPair(
            secondary = stringResource(Res.string.anniversary_share),
            onSecondary = onShare,
            primary = stringResource(Res.string.anniversary_confirm),
            onPrimary = onConfirm,
            modifier = Modifier.padding(top = DiaryStreakSize.artPadding)
        )
    }
}

/** 글·버튼이 먼저 자리를 잡고, 그림은 [available]에서 남는 높이를 받아 그 안에 맞춤 */
@Composable
private fun ArtAboveWords(
    available: Dp,
    art: @Composable (left: Dp) -> Unit,
    modifier: Modifier = Modifier,
    words: @Composable () -> Unit
) {
    SubcomposeLayout(modifier) { constraints ->
        val width = Constraints.fixedWidth(constraints.maxWidth)
        val placedWords = subcompose(CardSlot.Words, words).map { it.measure(width) }
        val wordsHeight = placedWords.sumOf { it.height }
        val left = if (available.isFinite) (available.roundToPx() - wordsHeight).coerceAtLeast(0).toDp() else Dp.Infinity
        // 그림 칸 스크롤은 높이 끝이 있어야 함. 높이를 받지 못한 시험·미리보기는 놓인 자리 높이까지
        val artSpace = width.copy(maxHeight = constraints.maxHeight)
        val placedArt = subcompose(CardSlot.Art) { art(left) }.map { it.measure(artSpace) }
        val artTotal = placedArt.sumOf { it.height }
        layout(constraints.maxWidth, artTotal + wordsHeight) {
            var y = 0
            (placedArt + placedWords).forEach { part ->
                part.place(0, y)
                y += part.height
            }
        }
    }
}

/** 카드 제목. "7일째 일기를 썼어요", "지금까지 일기를 1,000일 썼어요" */
@Composable
fun anniversaryTitle(anniversary: Anniversary): String = when (anniversary) {
    is Anniversary.StreakDays -> pluralStringResource(Res.plurals.anniversary_streak_title, anniversary.days, anniversary.days.grouped())
    is Anniversary.WrittenDays -> pluralStringResource(Res.plurals.anniversary_written_title, anniversary.days, anniversary.days.grouped())
}

/**
 * 카드 한 줄
 * 7일은 일주일, 1년까지는 첫날(해가 다르면 연도까지), 1년 넘으면 햇수와 첫날
 * 7일에 그날 힘든 기분([hardDay])이면 축하 대신 적어둔 것을 알아봄. 날짜만 말하는 줄은 그대로
 */
@Composable
fun anniversaryLine(anniversary: Anniversary, hardDay: Boolean = false): String {
    val dates = rememberDiaryDateFormat()
    val today = rememberToday()
    return when (anniversary) {
        is Anniversary.WrittenDays -> stringResource(Res.string.anniversary_written_line)

        is Anniversary.StreakDays -> {
            val start = anniversary.start
            val end = streakRange(start, anniversary.days).end
            val years = start.yearsUntil(end)
            when {
                anniversary.days == WEEK && hardDay -> stringResource(Res.string.anniversary_week_line_hard)
                anniversary.days == WEEK -> stringResource(Res.string.anniversary_week_line)
                years >= 1 -> pluralStringResource(Res.plurals.anniversary_years_line, years, years.grouped(), dates.fullDate(start))
                else -> stringResource(Res.string.anniversary_since_line, firstDay(start, today, dates::monthDay, dates::fullDate))
            }
        }
    }
}

private fun firstDay(start: LocalDate, today: LocalDate, monthDay: (LocalDate) -> String, full: (LocalDate) -> String): String =
    if (start.year == today.year) monthDay(start) else full(start)

private enum class CardSlot { Art, Words }

private const val WEEK = 7

// 그림 글자를 1배 크기의 절반까지만 줄임
private const val HALF_TEXT = 0.5f

// 카드가 뜬 뒤 그림이 다 차는 시간
private const val FILL_MILLIS = 900
