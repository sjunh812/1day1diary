package org.sjhstudio.diary.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiarySheetTextButton
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.diaryTouchOutset
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.limitFontScale
import org.sjhstudio.diary.core.model.RecentDay
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.streak.NoMoodCheck
import org.sjhstudio.diary.feature.home.resources.Res
import org.sjhstudio.diary.feature.home.resources.detail_share
import org.sjhstudio.diary.feature.home.resources.home_empty_action
import org.sjhstudio.diary.feature.home.resources.streak_chip
import org.sjhstudio.diary.feature.home.resources.streak_day_open
import org.sjhstudio.diary.feature.home.resources.streak_days
import org.sjhstudio.diary.feature.home.resources.streak_days_written
import org.sjhstudio.diary.feature.home.resources.streak_every_day
import org.sjhstudio.diary.feature.home.resources.streak_longest
import org.sjhstudio.diary.feature.home.resources.streak_started
import org.sjhstudio.diary.feature.home.resources.streak_today

/**
 * 기록 시트(Figma "연속 기록 · 칩과 기록 시트 (S1-d)", 스펙 016 FR-003)
 * 머리 숫자, 시작한 날, 최근 7일, 최고 기록·지금까지 쓴 날, 보라 글자 버튼 [공유하기]
 * 오늘 아직이면 숫자는 어제까지, "오늘" 칸은 빈 원
 * 최근 7일 칸을 누르면 쓴 날은 얼굴이 보이는 일기([onOpen]), 안 쓴 날은 그 날짜로 쓰기([onWrite])
 */
@Composable
fun StreakSheet(
    state: StreakSheetState,
    today: LocalDate,
    onShare: () -> Unit,
    onOpen: (entryId: String) -> Unit,
    onWrite: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val streak = state.streak
    DiaryBottomSheet(
        onDismiss = onDismiss,
        modifier = modifier,
        header = { StreakHeader(streak.current) },
        topPadding = DiarySpacing.x5,
        // 다른 시트 끝 버튼처럼 폭을 채워 가운데. 누르는 곳도 줄 전체
        actions = if (state.shareable) {
            { DiarySheetTextButton(stringResource(Res.string.detail_share), onShare, Modifier.fillMaxWidth()) }
        } else {
            null
        }
    ) {
        streak.start?.let { start -> StartedLine(start, today) }
        RecentDays(state.recent, onOpen, onWrite)
        Row(
            Modifier.fillMaxWidth().padding(top = DiarySpacing.x1).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
        ) {
            Stat(stringResource(Res.string.streak_longest), streak.longest, Modifier.weight(1f).fillMaxHeight())
            Stat(stringResource(Res.string.streak_days_written), streak.daysWritten, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun StreakHeader(current: Int) {
    val type = DiaryTheme.typography
    val colors = DiaryTheme.colors
    // 숫자가 길거나 글자가 크면 뒤 문구가 다음 줄로
    FlowRow(horizontalArrangement = Arrangement.spacedBy(DiaryStreakSize.headGap), itemVerticalAlignment = Alignment.Bottom) {
        BasicText(
            "$FIRE ${pluralStringResource(Res.plurals.streak_chip, current, current.grouped())}",
            style = type.display.copy(color = colors.textPrimary)
        )
        BasicText(
            stringResource(Res.string.streak_every_day),
            Modifier.padding(bottom = DiarySpacing.x1),
            style = type.body.copy(color = colors.textSecondary)
        )
    }
}

/** "11월 27일에 시작했어요". 날짜만 굵게, 해가 다르면 연도까지 */
@Composable
private fun StartedLine(start: LocalDate, today: LocalDate) {
    val colors = DiaryTheme.colors
    val dates = rememberDiaryDateFormat()
    val date = if (start.year == today.year) dates.monthDay(start) else dates.fullDate(start)
    val line = stringResource(Res.string.streak_started, date)
    val text =
        remember(line, date, colors.textPrimary) {
            buildAnnotatedString {
                val at = line.indexOf(date)
                if (at < 0) {
                    append(line)
                } else {
                    append(line.substring(0, at))
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)) { append(date) }
                    append(line.substring(at + date.length))
                }
            }
        }
    BasicText(text, style = DiaryTheme.typography.body.copy(color = colors.textSecondary))
}

/**
 * 최근 7일. 마지막 칸이 오늘
 * 누르는 곳은 칸 둘레 8씩 넓힘. 좁은 폰(360)에서도 이웃 칸과 겹치지 않는 폭, 위아래도 같은 여백
 */
@Composable
private fun RecentDays(days: List<RecentDay>, onOpen: (entryId: String) -> Unit, onWrite: (LocalDate) -> Unit) {
    val colors = DiaryTheme.colors
    val dates = rememberDiaryDateFormat()
    val todayLabel = stringResource(Res.string.streak_today)
    val openLabel = stringResource(Res.string.streak_day_open)
    val writeLabel = stringResource(Res.string.home_empty_action)
    val weekday = DiaryTheme.typography.micro.limitFontScale()
    Row(Modifier.fillMaxWidth().padding(vertical = DiarySpacing.x1), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEachIndexed { index, day ->
            val isToday = index == days.lastIndex
            val entry = day.entry
            val interaction = remember { MutableInteractionSource() }
            val label = listOfNotNull(dates.fullDate(day.date), day.mood?.let { moodName(it) }).joinToString(", ")
            Column(
                Modifier
                    // 긴 요일이 이웃 칸을 밀어내지 않게 7분의 1까지만
                    .weight(1f, fill = false)
                    .diaryTouchOutset(horizontal = DiarySpacing.x2, vertical = DiarySpacing.x2)
                    .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = if (entry != null) openLabel else writeLabel
                    ) { if (entry != null) onOpen(entry.id) else onWrite(day.date) }
                    .padding(DiarySpacing.x2)
                    .clearAndSetSemantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5)
            ) {
                val style = weekday.copy(color = if (isToday) colors.textPrimary else colors.textSecondary)
                BasicText(
                    if (isToday) todayLabel else dates.weekdayShort(day.date),
                    style = style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = shrinkToFit(style)
                )
                val mood = day.mood
                when {
                    !day.written && isToday ->
                        Box(
                            Modifier
                                .size(DiaryStreakSize.face)
                                .padding(DiarySpacing.hairline)
                                .border(DiaryStreakSize.todayRing, colors.lineStrong, DiaryShapes.full)
                        )

                    !day.written -> Box(Modifier.size(DiaryStreakSize.face).clip(DiaryShapes.full).background(colors.sunken))

                    mood != null -> MoodFace(mood, DiaryStreakSize.face)

                    else -> NoMoodCheck(DiaryStreakSize.face)
                }
            }
        }
    }
}

/** 숫자 칸. 이름과 숫자를 한 번에 읽음 */
@Composable
private fun Stat(label: String, days: Int, modifier: Modifier = Modifier) {
    val colors = DiaryTheme.colors
    val value = pluralStringResource(Res.plurals.streak_days, days, days.grouped())
    Column(
        modifier
            .clip(DiaryShapes.r16)
            .background(colors.sheetPanel)
            .clearAndSetSemantics { contentDescription = "$label, $value" }
            .padding(horizontal = DiarySpacing.x4, vertical = DiarySpacing.x3_5),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x0_5)
    ) {
        BasicText(label, style = DiaryTheme.typography.caption.copy(color = colors.textSecondary))
        BasicText(value, style = DiaryTheme.typography.headline.copy(color = colors.textPrimary))
    }
}

internal const val FIRE = "🔥"
