package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.centeredTo
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily

/**
 * 내보낼 파일의 첫 쪽 견본(`docs/design.md` 내보내기)
 * 작은 그림에서도 읽히게 글자를 실제 PDF보다 키운 그림이라 화면 글자 단계와 색 변수 밖의 값을 씀
 * 글자 크기 설정을 따라가지 않음. 읽는 정보는 견본 아래 줄이 말하고 견본은 보조기술에서 뺌
 */
@Immutable
data class DiaryPageSample(val title: String, val subtitle: String, val entries: List<DiaryPageSampleEntry>)

/** [heading]이 없으면 쪽 머리가 그 일기의 날짜인 한 편 견본 */
@Immutable
data class DiaryPageSampleEntry(val heading: String?, val details: String?, val blocks: List<DiaryPageBlock>)

@Immutable
sealed interface DiaryPageBlock {
    /** 꾸민 견본은 [text]의 형광펜·밑줄까지 그림 */
    data class Paragraph(val text: AnnotatedString) : DiaryPageBlock {
        constructor(text: String) : this(AnnotatedString(text))
    }

    /** 목록·체크리스트 줄. 줄 사이를 띄우지 않음 */
    data class Lines(val lines: List<String>) : DiaryPageBlock

    /** 두 장까지 나란히. [tall]은 한 편 쪽의 큰 사진. [photos]가 비면 견본 그림 */
    data class Photos(val tall: Boolean = false, val photos: List<Painter> = emptyList()) : DiaryPageBlock
}

/** 종이 위 형광펜 노랑. 쓰기 화면의 노랑(`MarkColor.YELLOW`)과 같은 값이고 테마와 상관없음 */
val DiaryPaperMark: Color = Color(0xFFFEF08A)

/**
 * 2편 이상이면 뒷장을 겹쳐 여러 쪽임을 보임
 * 한 장일 때도 겹친 자리만큼 차지해 편 수가 바뀌어도 아래 줄이 움직이지 않음
 */
@Composable
fun DiaryPageStack(stacked: Boolean, modifier: Modifier = Modifier, front: @Composable () -> Unit) {
    Box(modifier.size(PAGE_WIDTH + STACK_X, PAGE_HEIGHT + STACK_Y).clearAndSetSemantics {}) {
        if (stacked) {
            DiaryPageSheet(Modifier.offset(STACK_X, STACK_Y)) {}
            DiaryPageSheet(content = front)
        } else {
            DiaryPageSheet(Modifier.align(Alignment.TopCenter), content = front)
        }
    }
}

/** 흰 종이 한 장(A판 비율) */
@Composable
fun DiaryPageSheet(modifier: Modifier = Modifier, paper: Color = Color.White, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    Box(
        modifier
            .size(PAGE_WIDTH, PAGE_HEIGHT)
            .shadow(SHADOW, PAGE_SHAPE, ambientColor = SHADOW_COLOR, spotColor = SHADOW_COLOR)
            .background(paper, PAGE_SHAPE)
            .clip(PAGE_SHAPE)
    ) {
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) { content() }
    }
}

/**
 * 꾸민 PDF는 표지 위에 첫 쪽을 비스듬히 겹쳐 책처럼 보임(Figma "책처럼 꾸미기 켬")
 * 쪽을 위에 두어 표지가 쪽 글을 가리지 않음
 * 쪽 겹침과 같은 높이라 꾸미기를 켜고 꺼도 아래 줄이 움직이지 않음
 */
@Composable
fun DiaryBookStack(cover: @Composable () -> Unit, page: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(BOOK_WIDTH, PAGE_HEIGHT + STACK_Y).clearAndSetSemantics {}) {
        // 겹친 쪽 몫의 높이가 아래에만 남지 않게 세로 가운데
        // 표지 그림이 종이를 덮어 흰 바탕을 깔면 기울인 가장자리에 흰 테가 비침
        TiltedSheet(COVER_TILT, Modifier.align(Alignment.CenterStart), paper = Color.Transparent, content = cover)
        TiltedSheet(PAGE_TILT, Modifier.align(Alignment.CenterEnd), content = page)
    }
}

/**
 * 종이를 똑바로 그린 그림을 통째로 기울임
 * 기울인 채 자르면 가장자리가 계단마다 물결쳐, 그림자까지 담을 투명 여백을 두고 그림째 돌림
 * 작은 글자와 얼굴이 번지지 않게 [TILT_DETAIL]배로 그린 뒤 줄이며 돌림
 */
@Composable
private fun TiltedSheet(degrees: Float, modifier: Modifier = Modifier, paper: Color = Color.White, content: @Composable () -> Unit) {
    val screen = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(screen.density * TILT_DETAIL, screen.fontScale)) {
        DiaryPageSheet(modifier.tilted(degrees), paper, content)
    }
}

/** 차지하는 자리는 화면에 보이는 종이 크기 */
private fun Modifier.tilted(degrees: Float): Modifier = this
    .layout { measurable, _ ->
        val sheet = measurable.measure(Constraints())
        val margin = TILT_MARGIN.roundToPx()
        val width = (sheet.width - margin * 2) / TILT_DETAIL
        val height = (sheet.height - margin * 2) / TILT_DETAIL
        layout(width, height) {
            sheet.placeWithLayer((width - sheet.width) / 2, (height - sheet.height) / 2) {
                rotationZ = degrees
                scaleX = 1f / TILT_DETAIL
                scaleY = 1f / TILT_DETAIL
                compositingStrategy = CompositingStrategy.Offscreen
            }
        }
    }
    .padding(TILT_MARGIN)

/** 꾸민 쪽의 날짜 색. 종이라 다크에서도 라이트 값이고, 옅은 테마 색도 글자로 읽히는 톤. PDF 파일도 같은 색 */
@Composable
fun diaryPageDateColor(): Color = DiaryTheme.brand.light.accentText

/**
 * 꾸민 PDF 첫 쪽. 머리말, 기분 얼굴과 테마 색 날짜([diaryPageDateColor]), 쓴 서식, 쪽 번호
 * [face]는 [DiaryPageSample.entries] 차례의 기분 얼굴
 */
@Composable
fun DiaryDecoratedPage(
    sample: DiaryPageSample,
    header: String,
    typeface: DiaryTypeface,
    modifier: Modifier = Modifier,
    face: @Composable (index: Int, size: Dp) -> Unit
) {
    val family = typeface.family
    // 글자가 얼굴 가운데에 오게
    val heading = style(family, DECORATED_HEADING_SIZE, DECORATED_HEADING_LINE, FontWeight.SemiBold, diaryPageDateColor())
        .centeredTo(typeface.metrics)
    Box(modifier.size(PAGE_WIDTH, PAGE_HEIGHT)) {
        Column(Modifier.padding(horizontal = SIDE).padding(top = HEADER_TOP, bottom = BODY_BOTTOM)) {
            BasicText(header, style = style(family, DETAILS_SIZE, DETAILS_LINE, FontWeight.Normal, INK_SECONDARY), maxLines = 1)
            Spacer(Modifier.height(AFTER_HEADER))
            Box(Modifier.fillMaxWidth().height(RULE).background(INK_RULE))
            Spacer(Modifier.height(AFTER_RULE))
            sample.entries.forEachIndexed { index, entry ->
                if (index > 0) Spacer(Modifier.height(ENTRY_GAP))
                Entry(entry, family, heading) { PageFace { face(index, FACE_DRAWN) } }
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            BasicText(
                "1",
                Modifier.padding(bottom = FOOTER_BOTTOM),
                style = style(family, FOOTER_SIZE, FOOTER_LINE, FontWeight.Normal, INK_FOOTER, TextAlign.Center)
            )
        }
    }
}

/** 얼굴 선은 작은 얼굴일수록 상대적으로 두꺼움. 눈과 입이 붙지 않게 [FACE_DRAWN]으로 그려 통째로 줄임 */
@Composable
private fun PageFace(face: @Composable () -> Unit) {
    val page = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(page.density * (FACE / FACE_DRAWN), page.fontScale), content = face)
}

/** 기본 PDF 첫 쪽 */
@Composable
fun DiaryBasicPage(sample: DiaryPageSample, footer: String, icon: Painter?, modifier: Modifier = Modifier) {
    val family = pretendardFamily()
    Box(modifier.size(PAGE_WIDTH, PAGE_HEIGHT)) {
        BasicPageBody(sample, family)
        Footer(footer, icon, family)
    }
}

@Composable
private fun BasicPageBody(sample: DiaryPageSample, family: FontFamily) {
    Column(Modifier.padding(horizontal = SIDE).padding(top = SIDE, bottom = BODY_BOTTOM)) {
        BasicText(sample.title, style = style(family, TITLE_SIZE, TITLE_LINE, FontWeight.Bold, INK), maxLines = 1)
        Spacer(Modifier.height(GAP_1))
        BasicText(sample.subtitle, style = style(family, DETAILS_SIZE, DETAILS_LINE, FontWeight.Normal, INK_SECONDARY), maxLines = 1)
        Spacer(Modifier.height(GAP_4))
        Box(Modifier.fillMaxWidth().height(RULE).background(INK_RULE))
        Spacer(Modifier.height(AFTER_RULE))
        sample.entries.forEachIndexed { index, entry ->
            if (index > 0) Spacer(Modifier.height(ENTRY_GAP))
            Entry(entry, family, style(family, HEADING_SIZE, HEADING_LINE, FontWeight.SemiBold, INK))
        }
    }
}

/** 텍스트 파일 첫 쪽. .txt에는 굵기·크기·색이 없어 한 가지 글자 */
@Composable
fun DiaryTextPage(text: String, modifier: Modifier = Modifier) {
    WholeLinesText(
        AnnotatedString(text),
        style(pretendardFamily(), PLAIN_SIZE, PLAIN_LINE, FontWeight.Normal, INK_BODY),
        modifier.padding(SIDE)
    )
}

/** 날짜와 본문 첫 두 줄이 함께 들어가지 않으면 통째로 다음 쪽. 실제 파일과 같음(`PdfMetrics.KEEP_WITH_HEADING`) */
@Composable
private fun Entry(entry: DiaryPageSampleEntry, family: FontFamily, heading: TextStyle, face: (@Composable () -> Unit)? = null) = Column {
    val body = style(family, BODY_SIZE, BODY_LINE, FontWeight.Normal, INK_BODY)
    val measurer = rememberTextMeasurer()
    val opening = entry.blocks.firstOrNull()?.opening()
    val openingHeight = { width: Int ->
        opening?.let { measurer.measure(it, body, maxLines = KEEP_WITH_HEADING, constraints = Constraints(maxWidth = width)) }?.size?.height
            ?: 0
    }
    Column(Modifier.wholeOrNextPage(openingHeight)) {
        entry.heading?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FACE_GAP)) {
                face?.invoke()
                BasicText(it, style = heading, maxLines = 1)
            }
            Spacer(Modifier.height(if (face != null) AFTER_FACE_HEADING else GAP_1))
        }
        entry.details?.let {
            BasicText(it, style = style(family, DETAILS_SIZE, DETAILS_LINE, FontWeight.Normal, INK_SECONDARY), maxLines = 1)
            Spacer(Modifier.height(AFTER_DETAILS))
        }
    }
    entry.blocks.forEachIndexed { index, block ->
        if (index > 0) Spacer(Modifier.height(if (entry.blocks[index - 1] is DiaryPageBlock.Lines) AFTER_LIST else BLOCK_GAP))
        when (block) {
            is DiaryPageBlock.Paragraph -> WholeLinesText(block.text, body)

            is DiaryPageBlock.Lines -> block.lines.forEach { BasicText(it, Modifier.wholeOrNextPage(), style = body, maxLines = 1) }

            is DiaryPageBlock.Photos -> Row(Modifier.wholeOrNextPage(), horizontalArrangement = Arrangement.spacedBy(PHOTO_GAP)) {
                if (block.photos.isEmpty()) {
                    repeat(2) { SamplePhoto(block.tall) }
                } else {
                    block.photos.forEach { PagePhoto(it, block.tall) }
                }
            }
        }
    }
}

/** 날짜와 함께 둘 첫 글. 사진부터 시작하면 없음 */
private fun DiaryPageBlock.opening(): AnnotatedString? = when (this) {
    is DiaryPageBlock.Paragraph -> text
    is DiaryPageBlock.Lines -> AnnotatedString(lines.joinToString("\n"))
    is DiaryPageBlock.Photos -> null
}

/**
 * 쪽 끝에 걸린 줄은 반만 보이지 않게 뺌
 * 다 들어가면 자르지 않음. 마지막 줄 아래로 내려오는 손글씨 획이 남음
 */
@Composable
private fun WholeLinesText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier) {
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        text,
        modifier.drawWithContent {
            val end = lines?.run { (0 until lineCount).firstOrNull { getLineBottom(it) > size.height }?.let(::getLineTop) }
            if (end == null) drawContent() else clipRect(bottom = end) { this@drawWithContent.drawContent() }
        },
        style = style,
        onTextLayout = { lines = it }
    )
}

/**
 * [next]까지 남은 자리에 들어가지 않으면 그리지 않음. 실제 파일은 다음 쪽으로 넘김
 * 뒤에 오는 작은 것이 앞질러 들어가지 않게 남은 자리를 모두 차지함
 * [next]는 떨어지면 안 되는 뒤 내용의 높이. 놓을 폭을 받음
 */
private fun Modifier.wholeOrNextPage(next: (width: Int) -> Int = { 0 }): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
    val fits = placeable.height + next(constraints.maxWidth) <= constraints.maxHeight
    layout(placeable.width, if (fits) placeable.height else constraints.maxHeight) { if (fits) placeable.place(0, 0) }
}

@Composable
private fun PagePhoto(photo: Painter, tall: Boolean) {
    Image(
        photo,
        contentDescription = null,
        modifier = Modifier.size(PHOTO_WIDTH, if (tall) PHOTO_TALL else PHOTO_HEIGHT).clip(PHOTO_SHAPE).background(SKY_BOTTOM),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun SamplePhoto(tall: Boolean) {
    Canvas(Modifier.size(PHOTO_WIDTH, if (tall) PHOTO_TALL else PHOTO_HEIGHT).clip(PHOTO_SHAPE)) {
        drawRect(Brush.verticalGradient(listOf(SKY_TOP, SKY_BOTTOM)))
        // 견본 사진 비율대로 해와 언덕 둘
        val w = size.width
        val h = size.height
        drawCircle(SUN, radius = w * SUN_RADIUS, center = Offset(w * SUN_X, h * SUN_Y))
        drawOval(HILL_BACK, topLeft = Offset(w * HILL_BACK_X, h * HILL_BACK_Y), size = Size(w * HILL_BACK_W, h * HILL_H))
        drawOval(HILL_FRONT, topLeft = Offset(w * HILL_FRONT_X, h * HILL_FRONT_Y), size = Size(w * HILL_FRONT_W, h * HILL_H))
    }
}

@Composable
private fun Footer(text: String, icon: Painter?, family: FontFamily) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Row(Modifier.padding(bottom = FOOTER_BOTTOM), verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Image(it, contentDescription = null, Modifier.size(FOOTER_ICON).clip(ICON_SHAPE))
                Spacer(Modifier.width(FOOTER_ICON_GAP))
            }
            BasicText(text, style = style(family, FOOTER_SIZE, FOOTER_LINE, FontWeight.SemiBold, INK_FOOTER, TextAlign.Center))
        }
    }
}

private fun style(family: FontFamily, size: Float, line: Float, weight: FontWeight, color: Color, align: TextAlign = TextAlign.Start) =
    TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, color = color, textAlign = align)

// Figma "쪽 견본"(폭 120) 값
private val PAGE_WIDTH = 120.dp
private val PAGE_HEIGHT = 170.dp
private val PAGE_SHAPE = RoundedCornerShape(2.dp)
private val BOOK_WIDTH = 228.dp
private const val COVER_TILT = -2f
private const val PAGE_TILT = 3f
private val HEADER_TOP = 12.dp
private val AFTER_HEADER = 3.dp
private val FACE = 8.dp

/** 앱에서 쓰는 가장 작은 얼굴. 이 크기까지는 표정이 구별됨 */
private val FACE_DRAWN = 18.dp
private val FACE_GAP = 3.dp
private val AFTER_FACE_HEADING = 2.dp
private val SHADOW = 4.dp

// 그림자 번짐까지 담는 투명 여백
private val TILT_MARGIN = SHADOW * 2

/** 기울일 그림을 화면보다 크게 그리는 배수. 더 키우면 줄일 때 가는 획이 빠짐 */
private const val TILT_DETAIL = 2
private val SHADOW_COLOR = Color(0x1A1A1A26)
private val STACK_X = 12.dp
private val STACK_Y = 6.dp
private val SIDE = 14.dp
private val GAP_1 = 1.dp
private val GAP_4 = 4.dp
private val RULE = 0.3.dp
private val AFTER_RULE = 6.dp
private val AFTER_DETAILS = 2.5.dp
private val BLOCK_GAP = 4.dp
private val AFTER_LIST = 2.4.dp
private val ENTRY_GAP = 10.dp
private val PHOTO_WIDTH = 44.5.dp
private val PHOTO_HEIGHT = 24.dp
private val PHOTO_TALL = 33.dp
private val PHOTO_GAP = 3.dp
private val PHOTO_SHAPE = RoundedCornerShape(2.dp)
private val FOOTER_BOTTOM = 10.5.dp

/** 본문이 끝나는 자리. 꼬리 글자 위로 조금 띄움 */
private val BODY_BOTTOM = 19.dp
private val FOOTER_ICON = 3.6.dp
private val FOOTER_ICON_GAP = 1.2.dp
private val ICON_SHAPE = RoundedCornerShape(0.8.dp)

/** 날짜와 함께 둘 본문 줄 수 */
private const val KEEP_WITH_HEADING = 2

private const val TITLE_SIZE = 6f
private const val TITLE_LINE = 8f
private const val HEADING_SIZE = 4.2f
private const val HEADING_LINE = 6f
private const val DECORATED_HEADING_SIZE = 5f
private const val DECORATED_HEADING_LINE = 8f
private const val DETAILS_SIZE = 3.2f
private const val DETAILS_LINE = 4.5f
private const val BODY_SIZE = 3.6f
private const val BODY_LINE = 5.6f
private const val PLAIN_SIZE = 3.4f
private const val PLAIN_LINE = 5f
private const val FOOTER_SIZE = 3f
private const val FOOTER_LINE = 4.5f

private const val SUN_RADIUS = 0.07f
private const val SUN_X = 0.62f
private const val SUN_Y = 0.34f
private const val HILL_BACK_X = -0.2f
private const val HILL_BACK_Y = 0.6f
private const val HILL_BACK_W = 1.05f
private const val HILL_FRONT_X = 0.32f
private const val HILL_FRONT_Y = 0.68f
private const val HILL_FRONT_W = 0.95f
private const val HILL_H = 0.62f

// 인쇄한 종이처럼 보이게 테마와 상관없이 고정
private val INK = Color(0xFF1F2023)
private val INK_SECONDARY = Color(0xFF8A8D95)
private val INK_BODY = Color(0xFF3A3C42)
private val INK_RULE = Color(0xFFE6E7EA)
private val INK_FOOTER = Color(0xFFA8ABB2)
private val SKY_TOP = Color(0xFFD9D0F5)
private val SKY_BOTTOM = Color(0xFFF6DCCB)
private val SUN = Color(0xFFFCE7B0)
private val HILL_BACK = Color(0xFFA996D9)
private val HILL_FRONT = Color(0xFF8C77C7)
