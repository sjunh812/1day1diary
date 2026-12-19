package org.sjhstudio.diary.feature.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.diaryScrollFade
import org.sjhstudio.diary.core.designsystem.theme.CenteredLineBreak
import org.sjhstudio.diary.core.designsystem.theme.DiaryArtSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.feature.welcome.resources.Res
import org.sjhstudio.diary.feature.welcome.resources.onboarding_album_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_backup_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_backup_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_drive_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_drive_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_insight_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_insight_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_journal_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_journal_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_month_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_month_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_next
import org.sjhstudio.diary.feature.welcome.resources.onboarding_skip
import org.sjhstudio.diary.feature.welcome.resources.onboarding_start
import org.sjhstudio.diary.feature.welcome.resources.onboarding_tablet_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_tablet_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_trash_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_trash_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_updated_album_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_updated_album_title
import org.sjhstudio.diary.feature.welcome.resources.onboarding_weather_body
import org.sjhstudio.diary.feature.welcome.resources.onboarding_weather_title

private enum class Page(val title: StringResource, val body: StringResource, val art: OnboardingArt) {
    JOURNAL(Res.string.onboarding_journal_title, Res.string.onboarding_journal_body, OnboardingArt.JOURNAL),
    ALBUM(Res.string.onboarding_album_title, Res.string.onboarding_album_body, OnboardingArt.ALBUM),
    MONTH(Res.string.onboarding_month_title, Res.string.onboarding_month_body, OnboardingArt.MONTH),
    DRIVE(Res.string.onboarding_drive_title, Res.string.onboarding_drive_body, OnboardingArt.BACKUP),
    BACKUP(Res.string.onboarding_backup_title, Res.string.onboarding_backup_body, OnboardingArt.BACKUP),
    UPDATED_ALBUM(Res.string.onboarding_updated_album_title, Res.string.onboarding_updated_album_body, OnboardingArt.ALBUM),
    WEATHER(Res.string.onboarding_weather_title, Res.string.onboarding_weather_body, OnboardingArt.WEATHER),
    INSIGHT(Res.string.onboarding_insight_title, Res.string.onboarding_insight_body, OnboardingArt.INSIGHT),
    TRASH(Res.string.onboarding_trash_title, Res.string.onboarding_trash_body, OnboardingArt.TRASH),
    TABLET(Res.string.onboarding_tablet_title, Res.string.onboarding_tablet_body, OnboardingArt.TABLET)
}

private val UpdatedPages = listOf(Page.BACKUP, Page.UPDATED_ALBUM, Page.WEATHER, Page.INSIGHT, Page.TRASH)
private val NewPages = listOf(Page.JOURNAL, Page.ALBUM, Page.MONTH, Page.DRIVE)

/** 처음 설치하거나 기존 기록을 옮긴 뒤 한 번 보여주는 소개 */
@Composable
fun OnboardingScreen(updated: Boolean, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= DiaryWriteSize.twoPaneMin
        val pages = remember(updated, wide) {
            val base = if (updated) UpdatedPages else NewPages
            if (wide) base + Page.TABLET else base
        }
        OnboardingPager(pages, onFinish)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun OnboardingPager(pages: List<Page>, onFinish: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val current = pager.currentPage.coerceAtMost(pages.lastIndex)
    val last = current == pages.lastIndex
    var finishing by remember { mutableStateOf(false) }
    val finish: () -> Unit = {
        if (!finishing) {
            finishing = true
            onFinish()
        }
    }
    val next: () -> Unit = {
        if (!pager.isScrollInProgress && !finishing) {
            if (last) finish() else scope.launch { pager.animateScrollToPage(current + 1) }
        }
    }
    BackHandler(enabled = current > 0) {
        scope.launch { pager.animateScrollToPage(current - 1) }
    }
    val colors = DiaryTheme.colors
    Column(Modifier.fillMaxSize().background(colors.canvas).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        // 마지막 장은 아래 버튼이 곧 끝이라 건너뛸 것이 없음
        // 칸은 남겨 그림이 움직이지 않게 함
        // 글자 끝을 상단 바와 같은 화면 여백에 맞춤
        // 글자 버튼 안쪽이 16
        Box(
            Modifier.fillMaxWidth().heightIn(min = DiarySpacing.x14).padding(end = LocalScreenGutter.current - DiarySpacing.x4),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (!last) DiaryButton(stringResource(Res.string.onboarding_skip), finish, kind = DiaryButtonKind.Text)
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { pages[it].name }) { index ->
            val page = pages[index]
            ArtPage(page.title, page.body) {
                OnboardingIllustration(page.art, active = index == pager.settledPage)
            }
        }
        Dots(pages.size, current)
        Spacer(Modifier.height(DiarySpacing.x6))
        DiaryButton(
            stringResource(if (last) Res.string.onboarding_start else Res.string.onboarding_next),
            next,
            Modifier
                .widthIn(max = DiaryWriteSize.bodyMax)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x3),
            size = DiaryButtonSize.XLarge
        )
    }
}

/** 장마다 글 길이가 달라도 그림과 제목은 같은 높이에서 시작한다. */
@Composable
private fun ArtPage(title: StringResource, body: StringResource, art: @Composable () -> Unit) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    BoxWithConstraints(Modifier.fillMaxSize().padding(vertical = DiarySpacing.x4)) {
        // 제목 한 줄과 설명 두 줄을 가운데에 맞추되, 줄이 바뀔 때를 위해 아래 한 줄을 더 비워 둔다.
        val density = LocalDensity.current
        val bodyLine = with(density) { typography.body.lineHeight.toDp() }
        val copyHeight = with(density) { typography.title1.lineHeight.toDp() } + DiarySpacing.x2 + bodyLine * 2
        val available = maxHeight - copyHeight - bodyLine - DiarySpacing.x8
        val gap = (available - DiaryArtSize.height).coerceIn(DiarySpacing.x4, DiarySpacing.x10)
        val artHeight = (available - gap).coerceIn(DiaryArtSize.height / 2, DiaryArtSize.height)
        val centered = (maxHeight - copyHeight - gap - artHeight) / 2
        val top = minOf(centered, available - gap - artHeight).coerceAtLeast(DiarySpacing.x1)
        val scroll = rememberScrollState()
        Column(
            Modifier
                .fillMaxWidth()
                .diaryScrollFade(scroll, colors.canvas)
                .verticalScroll(scroll)
                .padding(horizontal = LocalScreenGutter.current)
                .padding(top = top),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.height(artHeight), contentAlignment = Alignment.Center) { art() }
            Spacer(Modifier.height(gap))
            PhraseText(
                stringResource(title),
                style = typography.title1.copy(
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    lineBreak = CenteredLineBreak
                )
            )
            Spacer(Modifier.height(DiarySpacing.x2))
            PhraseText(
                stringResource(body),
                style = typography.body.copy(
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    lineBreak = CenteredLineBreak
                ),
                modifier = Modifier.widthIn(max = DiaryWriteSize.bodyMax)
            )
        }
    }
}

@Composable
private fun Dots(count: Int, current: Int) {
    val colors = DiaryTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(DiarySpacing.x2)
                    .clip(DiaryShapes.full)
                    .background(if (index == current) colors.textPrimary else colors.textTertiary)
            )
        }
    }
}
