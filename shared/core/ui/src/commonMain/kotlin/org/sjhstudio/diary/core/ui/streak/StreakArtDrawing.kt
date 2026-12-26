package org.sjhstudio.diary.core.ui.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isFinite
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.pluralStringResource
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DayArtKind
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.StreakArt
import org.sjhstudio.diary.core.model.YearMonths
import org.sjhstudio.diary.core.model.YearWritten
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.of
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.streak_art_days

/**
 * 기념일 그림(Figma "연속 기록 · 기념일 카드", 스펙 016 FR-005)
 * [progress]는 차오른 정도(0~1). 칸이 앞에서부터 나타남
 * [columns]만큼 해 줄은 열로 나누고, 얼굴은 한 줄 칸을 그 배수로, 점은 열마다 10칸씩 늘림
 */
@Composable
fun StreakArtDrawing(
    art: StreakArt,
    colors: StreakArtColors,
    modifier: Modifier = Modifier,
    columns: Int = 1,
    progress: () -> Float = { 1f }
) {
    when (art) {
        is StreakArt.Days ->
            if (art.kind == DayArtKind.Dots) {
                DotArt(art.moods, colors, progress, columns, modifier)
            } else {
                FaceArt(art.moods, art.kind, colors, progress, columns, modifier)
            }

        is StreakArt.Months -> MonthArt(art.years, colors, progress, columns, modifier)

        is StreakArt.Written -> WrittenArt(art.years, colors, progress, columns, modifier)
    }
}

/**
 * 공유 이미지 그림. 자리보다 크면 줄이되 열을 나눠 가장 크게 보이는 배치를 고름
 * 1:1처럼 넓고 낮은 자리에서 해 줄이 길게 늘어서 지나치게 작아지지 않게
 */
@Composable
fun StreakArtFit(art: StreakArt, colors: StreakArtColors, modifier: Modifier = Modifier) {
    // 막대는 짧아져도 읽혀 열을 좁힐 수 있음. 달 칸·얼굴·점은 칸 크기 그대로
    val narrowable = art is StreakArt.Written
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val gap = DiaryStreakSize.artColumnGap.roundToPx()

        fun fit(columns: Int): FitTry {
            val widest = width * columns + gap * (columns - 1)
            val drawing = subcompose(columns) { StreakArtDrawing(art, colors, columns = columns) }.first()
            val layoutWidth =
                if (narrowable && columns > 1) {
                    // 그림 비율을 자리에 맞추되 막대가 가장 짧은 길이보다 짧아지지 않게
                    val height = drawing.minIntrinsicHeight(widest)
                    val least = drawing.minIntrinsicWidth(height) + DiaryStreakSize.artBarLeast.roundToPx() * columns
                    val fitted = (height.toLong() * width / constraints.maxHeight.coerceAtLeast(1)).toInt()
                    fitted.coerceIn(maxOf(least, width), widest)
                } else {
                    widest
                }
            // 얼굴·점은 칸 폭만큼만 차지해 남는 폭을 줄이는 데 쓰지 않음
            val placeable = drawing.measure(Constraints(maxWidth = layoutWidth))
            val scale =
                minOf(
                    1f,
                    width / placeable.width.coerceAtLeast(1).toFloat(),
                    constraints.maxHeight / placeable.height.coerceAtLeast(1).toFloat()
                )
            return FitTry(placeable, scale)
        }

        // 줄이지 않아도 들어가면 한 열 그대로. 열을 늘려 더 커지지 않으면 멈춤
        var best = fit(1)
        var columns = 1
        while (best.scale < 1f && columns < MAX_COLUMNS) {
            val next = fit(++columns)
            if (next.scale <= best.scale) break
            best = next
        }
        val chosen = best
        val height = (chosen.placeable.height * chosen.scale).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            chosen.placeable.placeWithLayer((width - chosen.placeable.width) / 2, 0) {
                scaleX = chosen.scale
                scaleY = chosen.scale
                transformOrigin = TransformOrigin(CENTER, 0f)
            }
        }
    }
}

private class FitTry(val placeable: Placeable, val scale: Float)

/** 카드 그림 칸 안쪽. 그림마다 Figma 값 */
fun StreakArt.boxPadding(): PaddingValues = when (this) {
    is StreakArt.Days ->
        if (kind == DayArtKind.Faces) {
            PaddingValues(horizontal = DiarySpacing.x6, vertical = DiarySpacing.x8)
        } else {
            PaddingValues(DiaryStreakSize.artPadding)
        }

    // 달 칸·막대는 칸 모서리 20보다 넓게
    is StreakArt.Months, is StreakArt.Written -> PaddingValues(DiarySpacing.x6)
}

/** [index]번째 칸이 나타난 정도 */
private fun appear(progress: Float, index: Int, count: Int): Float = (progress * count - index).coerceIn(0f, 1f)

@Composable
private fun FaceArt(
    moods: List<Mood?>,
    kind: DayArtKind,
    colors: StreakArtColors,
    progress: () -> Float,
    columns: Int,
    modifier: Modifier = Modifier
) {
    val (size, gap, rowOfOne) =
        when (kind) {
            DayArtKind.Faces -> Triple(DiaryStreakSize.artFace, DiaryStreakSize.artFaceGap, FACES_PER_ROW)
            DayArtKind.SmallFaces -> Triple(DiaryStreakSize.artSmallFace, DiaryStreakSize.artSmallGap, FACES_PER_ROW)
            else -> Triple(DiaryStreakSize.artGridFace, DiaryStreakSize.artSmallGap, GRID_PER_ROW)
        }
    val perRow = rowOfOne * columns
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // 칸이 좁으면 줄을 넘기지 않고 얼굴을 줄임. 반올림으로 넘치지 않게 픽셀에서 내림
        val density = LocalDensity.current
        val fit = with(density) { ((constraints.maxWidth - gap.roundToPx() * (perRow - 1)) / perRow).toDp() }
        val face = minOf(size, fit)
        // FlowRow는 줄을 나눌 때 간격을 올림해 화면 밀도에 따라 마지막 얼굴이 다음 줄로 내려감
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            moods.chunked(perRow).forEachIndexed { row, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEachIndexed { column, mood ->
                        val shown = Modifier.graphicsLayer { alpha = appear(progress(), row * perRow + column, moods.size) }
                        if (mood != null) {
                            MoodFace(mood, face, shown)
                        } else {
                            NoMoodCheck(face, shown, circle = colors.noMood, check = colors.check)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DotArt(moods: List<Mood?>, colors: StreakArtColors, progress: () -> Float, columns: Int, modifier: Modifier = Modifier) {
    val perRow = DOTS_PER_ROW + DOTS_STEP * (columns - 1)
    val rows = ceil(moods.size / perRow.toFloat()).toInt()
    val palette = DiaryTheme.colors.mood
    val fills = remember(moods, palette, colors.noMood) { moods.map { mood -> mood?.let(palette::of) ?: colors.noMood } }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // 칸이 좁으면 점과 사이를 같은 비율로 줄여 한 줄 점 수를 지킴
        val natural = DiaryStreakSize.artDot * perRow + DiaryStreakSize.artDotGap * (perRow - 1)
        val fit = minOf(1f, maxWidth / natural)
        val dot = DiaryStreakSize.artDot * fit
        val gap = DiaryStreakSize.artDotGap * fit
        Canvas(Modifier.size(width = dot * perRow + gap * (perRow - 1), height = dot * rows + gap * (rows - 1))) {
            val step = (dot + gap).toPx()
            val radius = dot.toPx() / 2
            val shown = progress()
            fills.forEachIndexed { index, color ->
                val alpha = appear(shown, index, fills.size)
                if (alpha > 0f) {
                    val center = Offset(index % perRow * step + radius, index / perRow * step + radius)
                    drawCircle(color, radius, center, alpha = alpha)
                }
            }
        }
    }
}

@Composable
private fun MonthArt(years: List<YearMonths>, colors: StreakArtColors, progress: () -> Float, columns: Int, modifier: Modifier = Modifier) {
    val count = years.size * MONTHS
    val moods = DiaryTheme.colors.mood
    val fills =
        remember(years, moods, colors.noMood) {
            years.map { year -> year.months.map { cell -> cell?.let { it.mood?.let(moods::of) ?: colors.noMood } } }
        }
    // 움직이는 동안 칸마다 새로 만들지 않음
    val clip = remember { Path() }
    val yearStyle = DiaryTheme.typography.micro.copy(color = colors.label)
    val yearWidth = labelWidth(years.map { it.year.toString() }, yearStyle, DiaryStreakSize.artYearLabel)
    YearColumns(years.size, columns, DiaryStreakSize.artYearRowGap, modifier) { row ->
        val year = years[row]
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(year.year.toString(), Modifier.width(yearWidth), style = yearStyle, maxLines = 1, softWrap = false)
            Canvas(Modifier.weight(1f).height(DiaryStreakSize.artMonth)) {
                val gap = DiaryStreakSize.artMonthGap.toPx()
                val cell = minOf(DiaryStreakSize.artMonth.toPx(), (size.width - gap * (MONTHS - 1)) / MONTHS)
                val radius = CornerRadius(DiaryStreakSize.artCellRadius.toPx())
                val shown = progress()
                year.months.forEachIndexed { month, value ->
                    val left = month * (cell + gap)
                    drawRoundRect(colors.empty, Offset(left, 0f), Size(cell, cell), radius)
                    val alpha = appear(shown, row * MONTHS + month, count)
                    val fill = fills[row][month]
                    if (value != null && fill != null && alpha > 0f) {
                        clipRound(clip, left, cell, cell, radius) {
                            drawRect(
                                fill,
                                Offset(left + value.from * cell, 0f),
                                Size((value.to - value.from) * cell, cell),
                                alpha = alpha
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 디자인 시스템 "막대 줄" 꼴. 해 이름, 365일 바탕에 쓴 날만큼 채움, 일수 */
@Composable
private fun WrittenArt(
    years: List<YearWritten>,
    colors: StreakArtColors,
    progress: () -> Float,
    columns: Int,
    modifier: Modifier = Modifier
) {
    val type = DiaryTheme.typography
    val yearStyle = type.caption.copy(color = colors.count)
    val countStyle = type.captionStrong.copy(color = colors.value, textAlign = TextAlign.End)
    // 연도는 지역 형식 없이 숫자 그대로
    val names = years.map { it.year.toString() }
    val counts = years.map { pluralStringResource(Res.plurals.streak_art_days, it.days, it.days.grouped()) }
    val yearWidth = labelWidth(names, yearStyle, DiaryStreakSize.artYearLabel)
    val countWidth = labelWidth(counts, countStyle, DiaryStreakSize.artCount)
    YearColumns(years.size, columns, DiaryStreakSize.artBarRowGap, modifier) { index ->
        val year = years[index]
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(names[index], Modifier.width(yearWidth), style = yearStyle, maxLines = 1, softWrap = false)
            Canvas(Modifier.weight(1f).height(DiaryStreakSize.artBar)) {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(colors.track, cornerRadius = radius)
                val bar = size.width * year.days / year.length * progress()
                if (bar > 0f) drawRoundRect(colors.bar, size = Size(maxOf(bar, size.height), size.height), cornerRadius = radius)
            }
            BasicText(counts[index], Modifier.width(countWidth), style = countStyle, maxLines = 1, softWrap = false)
        }
    }
}

/** 해 줄을 [columns]열로 나눔. 위에서 아래로 채우고 다음 열로 */
@Composable
private fun YearColumns(rows: Int, columns: Int, rowGap: Dp, modifier: Modifier = Modifier, row: @Composable (index: Int) -> Unit) {
    val perColumn = ceil(rows / columns.toFloat()).toInt().coerceAtLeast(1)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DiaryStreakSize.artColumnGap)) {
        repeat(columns) { column ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(rowGap)) {
                for (index in column * perColumn until minOf(rows, (column + 1) * perColumn)) row(index)
            }
        }
    }
}

/**
 * 이름 칸 폭. 줄마다 같아 그림 끝이 맞음
 * 언어·글자 크기로 이름이 길어지면 가장 긴 이름에 그림과의 사이를 더함
 */
@Composable
private fun labelWidth(texts: List<String>, style: TextStyle, min: Dp): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, density, measurer) {
        val widest = texts.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0
        maxOf(min, with(density) { widest.toDp() } + DiaryStreakSize.artLabelGap)
    }
}

private inline fun DrawScope.clipRound(
    path: Path,
    left: Float,
    width: Float,
    height: Float,
    radius: CornerRadius,
    block: DrawScope.() -> Unit
) {
    path.reset()
    path.addRoundRect(RoundRect(left, 0f, left + width, height, radius))
    clipPath(path, block = block)
}

/**
 * 자리보다 크면 위 가운데를 기준으로 줄여 넣음
 * 기념일 카드처럼 높이가 모자랄 때 그림 전체가 보이게
 * [maxHeight]는 자리 밖에서 정한 높이(기념일 카드). [minScale]보다 작게는 줄이지 않고 넘침
 */
@Composable
fun ScaleToFit(modifier: Modifier = Modifier, maxHeight: Dp = Dp.Infinity, minScale: Float = 0f, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        val natural = placeables.maxOfOrNull { it.height } ?: 0
        val limit = if (maxHeight.isFinite) minOf(constraints.maxHeight, maxHeight.roundToPx()) else constraints.maxHeight
        val scale = if (natural <= limit || natural == 0) 1f else maxOf(minScale, limit / natural.toFloat())
        val height = (natural * scale).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            placeables.forEach { placeable ->
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(CENTER, 0f)
                }
            }
        }
    }
}

private const val FACES_PER_ROW = 7
private const val GRID_PER_ROW = 10
private const val DOTS_PER_ROW = 20
private const val DOTS_STEP = 10
private const val MONTHS = 12
private const val CENTER = 0.5f

// 공유 이미지 그림을 나누는 최대 열
private const val MAX_COLUMNS = 4
