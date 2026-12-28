package org.sjhstudio.diary.feature.welcome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryFileArt
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.theme.DiaryArtSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.widget.WidgetGroupPicture
import org.sjhstudio.diary.core.widget.rememberWidgetSample
import org.sjhstudio.diary.feature.welcome.resources.Res
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_body
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_open
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_point_hidden
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_point_tiers
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_title
import org.sjhstudio.diary.feature.welcome.resources.intro_badges_title_none
import org.sjhstudio.diary.feature.welcome.resources.intro_close
import org.sjhstudio.diary.feature.welcome.resources.intro_export_body
import org.sjhstudio.diary.feature.welcome.resources.intro_export_file_pdf
import org.sjhstudio.diary.feature.welcome.resources.intro_export_file_text
import org.sjhstudio.diary.feature.welcome.resources.intro_export_open
import org.sjhstudio.diary.feature.welcome.resources.intro_export_point_book
import org.sjhstudio.diary.feature.welcome.resources.intro_export_point_range
import org.sjhstudio.diary.feature.welcome.resources.intro_export_title
import org.sjhstudio.diary.feature.welcome.resources.intro_mood_body
import org.sjhstudio.diary.feature.welcome.resources.intro_mood_open
import org.sjhstudio.diary.feature.welcome.resources.intro_mood_point_moods
import org.sjhstudio.diary.feature.welcome.resources.intro_mood_point_themes
import org.sjhstudio.diary.feature.welcome.resources.intro_mood_title
import org.sjhstudio.diary.feature.welcome.resources.intro_widgets_body
import org.sjhstudio.diary.feature.welcome.resources.intro_widgets_open
import org.sjhstudio.diary.feature.welcome.resources.intro_widgets_title

/** 안내 하나의 내용. 새 안내는 [content]에 한 줄 더함 */
private class IntroContent(
    val title: @Composable () -> String,
    val body: StringResource,
    val points: List<StringResource>,
    val open: StringResource,
    val art: @Composable () -> Unit
)

/** 안내 제목. 개발자 모드가 안내 목록을 그릴 때 씀 */
@Composable
fun FeatureIntro.title(): String = content(earnedBadges = 0).title()

/** [earnedBadges]는 배지 안내 제목에만 씀. 받은 배지가 있으면 그 수 */
private fun FeatureIntro.content(earnedBadges: Int): IntroContent = when (this) {
    FeatureIntro.MOOD_THEMES ->
        IntroContent(
            title = { stringResource(Res.string.intro_mood_title) },
            body = Res.string.intro_mood_body,
            points = listOf(Res.string.intro_mood_point_moods, Res.string.intro_mood_point_themes),
            open = Res.string.intro_mood_open,
            art = { IntroFaces(MOOD_FACES) }
        )

    FeatureIntro.EXPORT ->
        IntroContent(
            title = { stringResource(Res.string.intro_export_title) },
            body = Res.string.intro_export_body,
            points = listOf(Res.string.intro_export_point_range, Res.string.intro_export_point_book),
            open = Res.string.intro_export_open,
            art = { IntroFiles() }
        )

    FeatureIntro.BADGES ->
        IntroContent(
            title = {
                if (earnedBadges > 0) {
                    pluralStringResource(Res.plurals.intro_badges_title, earnedBadges, earnedBadges)
                } else {
                    stringResource(Res.string.intro_badges_title_none)
                }
            },
            body = Res.string.intro_badges_body,
            points = listOf(Res.string.intro_badges_point_tiers, Res.string.intro_badges_point_hidden),
            open = Res.string.intro_badges_open,
            art = { IntroBadges() }
        )

    FeatureIntro.WIDGETS ->
        IntroContent(
            title = { stringResource(Res.string.intro_widgets_title) },
            body = Res.string.intro_widgets_body,
            points = emptyList(),
            open = Res.string.intro_widgets_open,
            art = { IntroWidgets() }
        )
}

// 테마 다섯과 좋은 기분 다섯. 색이 겹치지 않게 고름
private val MOOD_FACES =
    listOf(
        MoodTheme.DOODLE to Mood.EXCITED,
        MoodTheme.SHAPE to Mood.LAUGH,
        MoodTheme.VEGGIE to Mood.COOL,
        MoodTheme.GOUACHE to Mood.CALM,
        MoodTheme.BUBBLE to Mood.GOOD
    )

/**
 * 업데이트 뒤 한 번 띄우는 새 기능 안내 시트(Figma "새 기능 안내 (W6)")
 * 광고·가격·결제 버튼 없음. 주 버튼은 그 기능을 여는 것 하나
 */
@Composable
fun FeatureIntroSheet(
    intro: FeatureIntro,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    earnedBadges: Int = 0
) {
    val content = remember(intro, earnedBadges) { intro.content(earnedBadges) }
    val type = DiaryTheme.typography
    DiaryBottomSheet(
        onDismiss = onDismiss,
        modifier = modifier,
        title = content.title(),
        description = stringResource(content.body),
        art = content.art,
        actions = {
            // 버튼 아래가 32라 위도 32. 24면 버튼이 점 줄에 붙어 보임
            DiaryButtonPair(
                secondary = stringResource(Res.string.intro_close),
                onSecondary = onDismiss,
                primary = stringResource(content.open),
                onPrimary = onOpen,
                modifier = Modifier.padding(top = DiarySpacing.x2),
                size = DiaryButtonSize.XLarge
            )
        }
    ) {
        if (content.points.isEmpty()) return@DiaryBottomSheet
        val colors = DiaryTheme.colors
        val line = with(LocalDensity.current) { type.body.lineHeight.toDp() }
        // 제목·설명과 점 줄은 다른 묶음이라 사이를 24로 넓히고, 점 줄끼리는 8로 붙임
        Column(Modifier.padding(top = DiarySpacing.x3), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
            content.points.forEach { point ->
                Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2_5)) {
                    Box(Modifier.height(line), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(DiaryArtSize.introDot).clip(DiaryShapes.full).background(colors.accentIcon))
                    }
                    PhraseText(text = stringResource(point), style = type.body.copy(color = colors.textPrimary))
                }
            }
        }
    }
}

/**
 * 테마마다 얼굴 하나씩 왼쪽부터 차례로 튀어 오르듯 나타남. 2초 안에 멈춤
 * 동작 줄이기에서는 처음부터 다 보임
 */
@Composable
private fun IntroFaces(faces: List<Pair<MoodTheme, Mood>>) {
    val reduceMotion = rememberReduceMotion()
    val shown = remember(faces) { faces.map { Animatable(if (reduceMotion) 1f else 0f) } }
    LaunchedEffect(shown) {
        shown.forEachIndexed { index, value ->
            launch {
                delay(FACE_STAGGER_MILLIS * index)
                value.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(DiaryArtSize.introHeight)
            .clip(DiaryShapes.r20)
            .background(DiaryTheme.colors.sheetArt)
            .padding(horizontal = DiarySpacing.x6),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        faces.forEachIndexed { index, (theme, mood) ->
            CompositionLocalProvider(LocalMoodLook provides ShownMoodLook(theme = theme)) {
                MoodFace(
                    mood,
                    if (theme == MoodTheme.GOUACHE) DiaryArtSize.introFace * GOUACHE_SCALE else DiaryArtSize.introFace,
                    Modifier.graphicsLayer {
                        val progress = shown[index].value
                        alpha = progress.coerceIn(0f, 1f)
                        scaleX = FACE_START_SCALE + (1f - FACE_START_SCALE) * progress
                        scaleY = scaleX
                    }
                )
            }
        }
    }
}

/** PDF와 텍스트 파일 두 장을 같은 격자로 나란히 */
@Composable
private fun IntroFiles() {
    Row(
        Modifier
            .fillMaxWidth()
            .height(DiaryArtSize.introHeight)
            .clip(DiaryShapes.r20)
            .background(DiaryTheme.colors.sheetArt),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x6, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DiaryFileArt(label = stringResource(Res.string.intro_export_file_pdf), photo = true)
        DiaryFileArt(label = stringResource(Res.string.intro_export_file_text), photo = false)
    }
}

/** 위젯 네 가지를 자르지 않고 한 번에 */
@Composable
private fun IntroWidgets() = WidgetGroupPicture(rememberWidgetSample(), DiaryTheme.colors.sheetArt)

/**
 * 고른 배지 10개가 왼쪽으로 흐르는 띠. 양 끝은 바탕색으로 흐림
 * 동작 줄이기에서는 멈춤
 */
@Composable
private fun IntroBadges() {
    val reduceMotion = rememberReduceMotion()
    val sheetArt = DiaryTheme.colors.sheetArt
    val shift =
        if (reduceMotion) {
            null
        } else {
            rememberInfiniteTransition().animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(BADGE_CYCLE_MILLIS, easing = LinearEasing))
            )
        }
    Box(
        Modifier
            .fillMaxWidth()
            .height(DiaryArtSize.introHeight)
            .clip(DiaryShapes.r20)
            .background(sheetArt),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -(shift?.value ?: 0f) * DiaryArtSize.introBadge.toPx() * INTRO_BADGES.size }
        ) {
            // 한 바퀴 뒤 이어 붙게 두 번 그림
            repeat(2) {
                INTRO_BADGES.forEach { (badge, tier) ->
                    Image(
                        rememberBadgePainter(badge, tier, size = DiaryArtSize.introBadge),
                        contentDescription = null,
                        modifier = Modifier.size(DiaryArtSize.introBadge)
                    )
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(DiaryArtSize.introFade)
                .background(Brush.horizontalGradient(listOf(sheetArt, Color.Transparent)))
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(DiaryArtSize.introFade)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, sheetArt)))
        )
    }
}

// 묶음과 색이 고루 섞이게 고름. 숨은 배지는 받기 전 물음표 그림(단계 0)
private val INTRO_BADGES =
    listOf(
        Badge.RAINY to 1,
        Badge.FIRST_ENTRY to 1,
        Badge.CHATTY_DAY to 0,
        Badge.PHOTO_ENTRIES to 1,
        Badge.NIGHT to 1,
        Badge.SPRING to 1,
        Badge.DAILY_STREAK to 1,
        Badge.SHORT_ENTRIES to 0,
        Badge.SNOWY to 1,
        Badge.MOOD_ALL to 1
    )

/** 띠 한 바퀴(배지 10개)를 도는 시간 */
private const val BADGE_CYCLE_MILLIS = 24_000

private const val FACE_STAGGER_MILLIS = 80L
private const val FACE_START_SCALE = 0.6f

/** 과슈 붓 그림은 칸 안 여백이 적어 다른 테마보다 커 보임(Figma 그림 칸과 같게 줄임) */
private const val GOUACHE_SCALE = 0.85f
