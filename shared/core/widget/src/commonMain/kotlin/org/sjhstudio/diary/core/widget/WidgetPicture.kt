package org.sjhstudio.diary.core.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryNightColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryPaperColors
import org.sjhstudio.diary.core.designsystem.theme.DiaryRadius
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.MoodPortrait
import org.sjhstudio.diary.core.ui.isDark
import org.sjhstudio.diary.core.widget.resources.Res
import org.sjhstudio.diary.core.widget.resources.widget_sample_photo

/** 견본 문구를 읽는 동안은 null. 앱 언어가 바뀌면 다시 읽음 */
@Composable
fun rememberWidgetSample(): WidgetSample? {
    val language = diaryLanguage()
    // 견본에는 시각이 없어 24시간제와 상관없음
    val sample by produceState<WidgetSample?>(null, language) { value = widgetSample(WidgetWords.read()) }
    return sample
}

/** 앱 안에 그리는 위젯. 크기는 아이폰 위젯과 같고, 안드로이드에만 있는 것은 칸 비율에 맞춤 */
enum class WidgetPicture(internal val width: Dp, internal val height: Dp = SMALL) {
    TODAY_SMALL(SMALL),

    /** 기분을 고른 뒤 */
    TODAY_MOOD(SMALL),

    /** 안드로이드 4×1 */
    TODAY_ROW(MEDIUM, ROW),
    TODAY_MEDIUM(MEDIUM),
    STREAK_SMALL(SMALL),
    STREAK_MEDIUM(MEDIUM),
    MONTH_SMALL(SMALL),
    MONTH_MEDIUM(MEDIUM),

    /** 안드로이드 4×4 */
    MONTH_LARGE(MEDIUM, MEDIUM),
    MEMORY_SMALL(SMALL),
    MEMORY_MEDIUM(MEDIUM)
}

/**
 * [picture]를 [height]로 줄여 그린 그림. 글자, 얼굴, 선, 모서리가 모두 같은 비율로 줄어듦
 * 홈 화면 칸에 맞출 때는 [width]도 정함
 */
@Composable
fun WidgetPicture(
    picture: WidgetPicture,
    sample: WidgetSample?,
    height: Dp,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    width: Dp = picture.width * (height / picture.height)
) {
    // 칸이 위젯보다 낮은 비율이어도 내용이 다 들어가게
    val scale = minOf(width / picture.width, height / picture.height)
    val corners = shape ?: RoundedCornerShape(DiaryRadius.r28 * scale)
    WidgetColors {
        Box(modifier.size(width, height).clip(corners).background(DiaryTheme.colors.surface).clearAndSetSemantics {}) {
            // 그림이라 큰 글자 설정을 따르지 않음
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f)) {
                if (sample != null) Content(picture, sample)
            }
        }
    }
}

/** 시트 안에서는 색 토큰이 시트에 맞게 바뀌어 있어, 위젯이 쓰는 원래 색으로 되돌림 */
@Composable
private fun WidgetColors(content: @Composable () -> Unit) =
    if (isDark(DiaryTheme.colors.canvas)) DiaryNightColors(content) else DiaryPaperColors(content)

@Composable
private fun Content(picture: WidgetPicture, sample: WidgetSample) = when (picture) {
    WidgetPicture.TODAY_SMALL -> Ask(sample.before)
    WidgetPicture.TODAY_MOOD -> MoodCard(sample.written)
    WidgetPicture.TODAY_ROW -> PickMoodRow(sample)
    WidgetPicture.TODAY_MEDIUM -> PickMood(sample)
    WidgetPicture.STREAK_SMALL -> StreakSmall(sample.day.streak)
    WidgetPicture.STREAK_MEDIUM -> StreakMedium(sample.day.streak)
    WidgetPicture.MONTH_SMALL -> MonthSmall(sample.day.month)
    WidgetPicture.MONTH_MEDIUM -> MonthMedium(sample.day.month)
    WidgetPicture.MONTH_LARGE -> MonthLarge(sample.day.month)
    WidgetPicture.MEMORY_SMALL -> MemorySmall(sample.memory)
    WidgetPicture.MEMORY_MEDIUM -> MemoryMedium(sample.memory)
}

@Composable
private fun Ask(today: WidgetToday.Before) = Card(gap = 16.dp) {
    val colors = DiaryTheme.colors
    Box(Modifier.size(48.dp).clip(CircleShape).background(WidgetMark.circle(colors)), contentAlignment = Alignment.Center) {
        DiaryIcon(DiaryIcons.PenMark, contentDescription = null, tint = colors.accentText, size = 24.dp)
    }
    Label(today.title, WidgetText.question, lines = 3, shrinks = true)
}

@Composable
private fun MoodCard(today: WidgetToday.Written) {
    val mood = today.mood ?: return
    val colors = DiaryTheme.colors
    val look = LocalMoodLook.current
    val content = WidgetMoodCard.content(colors, look, mood)
    Box(Modifier.fillMaxSize().background(WidgetMoodCard.background(colors, look, mood)), contentAlignment = Alignment.TopCenter) {
        MoodPortrait(mood, PORTRAIT, PORTRAIT_ART, Modifier.offset(y = -PORTRAIT_LIFT))
        Column(Modifier.align(Alignment.BottomStart).padding(PADDING), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(today.title, WidgetText.title, color = content)
            Label(today.date, WidgetText.caption, color = content)
        }
    }
}

@Composable
private fun PickMood(sample: WidgetSample) = Card(gap = 20.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(sample.before.date, WidgetText.caption, color = DiaryTheme.colors.textSecondary)
        Label(sample.before.question, WidgetText.title)
    }
    // 하나라도 안 들어가면 모두 숨기고 얼굴을 키움
    val names = fits(sample.moods.take(MOODS_ON_PAGE).map { it.name } + sample.more, MOOD_PITCH - 2.dp)
    Moods(sample, face = if (names) 36.dp else 40.dp, names)
}

/** 낮은 칸에는 얼굴만 */
@Composable
private fun PickMoodRow(sample: WidgetSample) = Card(gap = 0.dp, vertical = 0.dp) { Moods(sample, face = 44.dp, names = false) }

@Composable
private fun Moods(sample: WidgetSample, face: Dp, names: Boolean) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        sample.moods.take(MOODS_ON_PAGE).forEach { (mood, name) -> Choice(name.takeIf { names }, face) { MoodFace(mood, face) } }
        Choice(sample.more.takeIf { names }, face) {
            val colors = DiaryTheme.colors
            Box(Modifier.size(face).clip(CircleShape).background(colors.sunken), contentAlignment = Alignment.Center) {
                DiaryIcon(DiaryIcons.ChevronMark, contentDescription = null, tint = colors.textSecondary, size = 20.dp)
            }
        }
    }

/** 이름은 얼굴 칸보다 넓어도 잘리지 않음 */
@Composable
private fun Choice(name: String?, face: Dp, picture: @Composable () -> Unit) =
    Column(Modifier.width(face), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        picture()
        if (name != null) Label(name, WidgetText.micro, modifier = Modifier.wrapContentWidth(unbounded = true))
    }

@Composable
private fun fits(names: List<String>, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { width.roundToPx() }
    return names.all { measurer.measure(it, WidgetText.micro, maxLines = 1).size.width <= room }
}

@Composable
private fun StreakSmall(streak: WidgetStreak) = Card(gap = 20.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Headline(streak)
        Label(streak.caption, WidgetText.caption, color = DiaryTheme.colors.textSecondary)
    }
    RecentDays(streak.days.takeLast(SMALL_DAYS), side = 22.dp, labels = false)
}

@Composable
private fun StreakMedium(streak: WidgetStreak) = Card(gap = 20.dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Headline(streak)
        Label(streak.caption, WidgetText.caption, color = DiaryTheme.colors.textSecondary)
    }
    RecentDays(streak.days, side = 34.dp, labels = true)
}

@Composable
private fun Headline(streak: WidgetStreak) =
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(FLAME, WidgetText.flame)
        Label(streak.headline.orEmpty(), WidgetText.display)
    }

/** 첫 얼굴과 끝 얼굴이 여백 선에 붙음 */
@Composable
private fun RecentDays(cells: List<WidgetCell>, side: Dp, labels: Boolean) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        cells.forEachIndexed { index, cell ->
            Column(
                Modifier.width(side),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val colors = DiaryTheme.colors
                if (labels) {
                    val ink = if (index == cells.lastIndex) colors.textPrimary else colors.textSecondary
                    Label(cell.label, WidgetText.micro, Modifier.wrapContentWidth(unbounded = true), ink)
                }
                DayFace(cell, side)
            }
        }
    }

@Composable
private fun DayFace(cell: WidgetCell, side: Dp) {
    val mood = cell.mood
    if (mood != null) MoodFace(mood, side) else Box(Modifier.size(side).clip(CircleShape).background(DiaryTheme.colors.sunken))
}

@Composable
private fun MonthSmall(month: WidgetMonth) = Card(gap = 10.dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(month.title, WidgetText.title, modifier = Modifier.weight(1f))
        Label(month.count.orEmpty(), WidgetText.caption, color = DiaryTheme.colors.textSecondary)
    }
    MonthFaces(month, side = 15.dp, Arrangement.spacedBy(2.8.dp), Modifier.fillMaxWidth())
}

@Composable
private fun MonthMedium(month: WidgetMonth) =
    Row(Modifier.fillMaxSize().padding(PADDING), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val colors = DiaryTheme.colors
            Label(month.title, WidgetText.title1)
            Label(month.count.orEmpty(), WidgetText.caption, Modifier.padding(top = 4.dp), colors.textSecondary)
            Spacer(Modifier.weight(1f))
            month.top?.let { top ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoodFace(top.mood, 24.dp)
                    Label("${top.name} ${top.count}", WidgetText.body)
                }
            }
        }
        // 홈 화면 칸에 맞추면 폭이 좁은 휴대폰에서 높이가 158보다 낮아 줄 사이를 좁힘
        MonthFaces(month, side = 21.dp, Arrangement.SpaceBetween, Modifier.width(MONTH_WIDTH).fillMaxHeight())
    }

/** 요일은 첫 주에 붙이고, 안 쓴 날은 날짜 */
@Composable
private fun MonthLarge(month: WidgetMonth) = Card(gap = 16.dp) {
    val colors = DiaryTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Label(month.title, WidgetText.display)
        Label(month.count.orEmpty(), WidgetText.body, color = colors.textSecondary)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val side = 34.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (weekday in month.weekdays) {
                Box(Modifier.width(side), contentAlignment = Alignment.Center) {
                    Label(weekday, WidgetText.micro, Modifier.wrapContentWidth(unbounded = true), colors.textSecondary)
                }
            }
        }
        MonthFaces(month, side, Arrangement.spacedBy(12.dp), Modifier.fillMaxWidth(), numbers = true)
    }
}

@Composable
private fun MonthFaces(month: WidgetMonth, side: Dp, weeks: Arrangement.Vertical, modifier: Modifier = Modifier, numbers: Boolean = false) =
    Column(modifier, verticalArrangement = weeks) {
        for (week in 0 until month.weeks) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (weekday in 0 until DAYS_IN_WEEK) {
                    val cell = month.days.getOrNull(week * DAYS_IN_WEEK + weekday - month.leading)
                    when {
                        cell == null -> Spacer(Modifier.size(side))

                        numbers && cell.mood == null -> Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                            Label(cell.label, WidgetText.caption, color = DiaryTheme.colors.textSecondary)
                        }

                        else -> DayFace(cell, side)
                    }
                }
            }
        }
    }

@Composable
private fun MemorySmall(memory: WidgetMemory.Entry) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
    SamplePhoto(
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            // 흰 사진 위에서도 흰 글자가 읽히는 그늘
            val top = size.height * SHADE_FROM
            drawRect(Brush.verticalGradient(*SHADE, startY = top, endY = size.height), topLeft = Offset(0f, top))
        }
    )
    Column(Modifier.padding(PADDING), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val ink = DiaryTheme.colors.onPhotoContent
        Label(memory.title, WidgetText.title, color = ink)
        Label(memory.date, WidgetText.caption, color = ink)
    }
}

@Composable
private fun MemoryMedium(memory: WidgetMemory.Entry) = Row(Modifier.fillMaxSize()) {
    SamplePhoto(Modifier.fillMaxHeight().weight(PHOTO_SHARE))
    Column(
        Modifier.weight(1f - PHOTO_SHARE).fillMaxHeight().padding(PADDING),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(memory.title, WidgetText.title)
            Label(memory.date, WidgetText.caption, color = DiaryTheme.colors.textSecondary)
        }
        Label(memory.text.orEmpty(), WidgetText.body, lines = 3)
    }
}

@Composable
private fun SamplePhoto(modifier: Modifier = Modifier) =
    Image(painterResource(Res.drawable.widget_sample_photo), contentDescription = null, modifier, contentScale = ContentScale.Crop)

/** 남는 높이는 위아래로 똑같이 */
@Composable
private fun Card(gap: Dp, vertical: Dp = PADDING, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().padding(horizontal = PADDING, vertical = vertical),
    verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
    content = content
)

@Composable
private fun Label(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = DiaryTheme.colors.textPrimary,
    lines: Int = 1,
    // 여러 줄 글은 줄이지 않고 줄을 바꿈
    shrinks: Boolean = lines == 1
) = PhraseText(
    text,
    style.copy(color = color),
    modifier,
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
    autoSize = if (shrinks) shrinkToFit(style) else null
)

/** 위젯은 앱에서 고른 글꼴 대신 기기 글꼴 */
private object WidgetText {
    private val base = TextStyle(fontFamily = FontFamily.Default)
    val display = base.copy(fontSize = 28.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
    val title1 = base.copy(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val title = base.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)

    // 글자와 함께 줄 높이도 줄어야 긴 언어의 셋째 줄이 들어감
    val question = title.copy(lineHeight = (24f / 17f).em)
    val body = base.copy(fontSize = 15.sp, lineHeight = 22.sp)
    val caption = base.copy(fontSize = 13.sp, lineHeight = 18.sp)
    val micro = base.copy(fontSize = 12.sp, lineHeight = 16.sp)
    val flame = base.copy(fontSize = 22.sp, lineHeight = 30.sp)
}

private val SMALL = 158.dp
private val MEDIUM = 338.dp

/** 안드로이드 한 줄의 높이 */
private val ROW = 64.dp
private val PADDING = 18.dp

/** 카드 위로 [PORTRAIT_LIFT]만큼 올려 눈과 입만 보임 */
private val PORTRAIT = 120.dp
private val PORTRAIT_LIFT = 14.dp

/** 그림 둘레의 빈 곳을 빼면 제목 위에 남는 높이 66 */
private val PORTRAIT_ART = 80.dp

private const val MOODS_ON_PAGE = 5
private val MOOD_PITCH = 53.dp
private const val SMALL_DAYS = 5
private val MONTH_WIDTH = 168.dp

private const val PHOTO_SHARE = 0.44f
private const val SHADE_FROM = 0.25f
private val SHADE =
    listOf(0f to 0f, 0.14f to 0.07f, 0.3f to 0.32f, 0.46f to 0.58f, 1f to 0.68f)
        .map { (at, alpha) -> at to Color(0.06f, 0.05f, 0.1f, alpha) }
        .toTypedArray()

private const val FLAME = "🔥"
