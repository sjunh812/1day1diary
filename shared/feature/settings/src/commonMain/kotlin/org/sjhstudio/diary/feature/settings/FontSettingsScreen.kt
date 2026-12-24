package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsChoiceRow
import org.sjhstudio.diary.core.designsystem.component.DiaryTag
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.diaryPageScroll
import org.sjhstudio.diary.core.designsystem.component.shrinkToFit
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.designsystem.theme.diaryLanguage
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.ui.diaryBodyTextStyle
import org.sjhstudio.diary.core.ui.rememberFileFontFamily
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.font_download
import org.sjhstudio.diary.feature.settings.resources.font_downloading
import org.sjhstudio.diary.feature.settings.resources.font_failed
import org.sjhstudio.diary.feature.settings.resources.font_new_tag
import org.sjhstudio.diary.feature.settings.resources.font_no_space
import org.sjhstudio.diary.feature.settings.resources.font_not_from_store
import org.sjhstudio.diary.feature.settings.resources.font_offline
import org.sjhstudio.diary.feature.settings.resources.font_preview_label
import org.sjhstudio.diary.feature.settings.resources.font_preview_sample
import org.sjhstudio.diary.feature.settings.resources.settings_downloading
import org.sjhstudio.diary.feature.settings.resources.settings_font

/**
 * 글꼴(Figma "글꼴 (G1)", "글꼴 상태")
 * 설정 > 글꼴
 * 맨 위 미리보기 상자는 고른 글꼴과 본문 글자 크기로 일기 문장을 보임
 * 줄 이름은 그 글꼴로 그리고, 받기 전 글꼴은 이름 그림과 "받기 · 크기"를 보임
 * 누르면 받고, 다 받으면 바로 바뀜
 */
@Composable
fun FontSettingsScreen(
    state: FontUiState,
    onSelect: (DiaryFont) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    newFonts: Set<DiaryFont> = emptySet()
) {
    DiaryPageScaffold(bar = {
        DiaryTopBar(title = stringResource(Res.string.settings_font), onBack = onBack)
    }, modifier = modifier) { top ->
        // 읽기 전에는 상단 바만
        val settings = state.settings ?: return@DiaryPageScaffold
        val language = diaryLanguage()
        val selected = settings.fontFor(language).takeIf(state::isReady) ?: DiaryFont.defaultFor(language)
        Column(Modifier.widthIn(max = DiaryWriteSize.settingsMax).fillMaxWidth().diaryPageScroll(top)) {
            val installedFamily = rememberFileFontFamily(state.installedPaths[selected])
            PreviewBox(
                stringResource(Res.string.font_preview_label),
                stringResource(Res.string.font_preview_sample),
                diaryBodyTextStyle(selected, settings.bodyTextSize) { installedFamily },
                Modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x4)
            )
            for (font in DiaryFont.forLanguage(language)) FontRow(font, state, selected == font, font in newFonts) { onSelect(font) }
        }
    }
}

@Composable
private fun FontRow(font: DiaryFont, state: FontUiState, selected: Boolean, new: Boolean, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val name = stringResource(font.label())
    val newTag = stringResource(Res.string.font_new_tag)
    val downloading = font in state.downloading
    val status =
        when {
            selected -> null

            downloading -> state.downloading[font]?.let { stringResource(Res.string.font_downloading, "${(it * 100).roundToInt()}%") }
                ?: stringResource(Res.string.settings_downloading)

            !state.isReady(font) -> stringResource(Res.string.font_download, fontDownloadSize(font))

            else -> null
        }
    DiarySettingsChoiceRow(
        label = if (new) "$name, $newTag" else name,
        selected = selected,
        onClick = onClick,
        status = status,
        title = {
            // 큰 글자에서 받기 표시가 이름과 나란히 들어가지 않으면 이름이 잘리지 않게 아랫줄로 내림
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(DiarySpacing.x0_5),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                // 새로 들어온 글꼴은 옆에 회색 꼬리표. 다음 기능 업데이트 때 저절로 빠짐
                FlowRow(
                    if (status != null) Modifier.padding(end = DiarySpacing.x3) else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1_5),
                    verticalArrangement = Arrangement.spacedBy(DiarySpacing.x0_5),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    FontName(font, name)
                    if (new) DiaryTag(newTag)
                }
                if (status != null) {
                    val color = if (downloading) colors.textSecondary else colors.accentText
                    BasicText(status, style = DiaryTheme.typography.caption.copy(color = color))
                }
            }
        }
    )
}

/** 목록을 열 때마다 글꼴 파일을 모두 읽지 않도록 이름 그림을 사용 */
@Composable
internal fun FontName(font: DiaryFont, name: String) {
    val colors = DiaryTheme.colors
    val preview = font.namePreview(korean = diaryLanguage() == "ko")
    if (preview != null) {
        // 이름 그림은 본문 기본 크기(17/28)의 줄 상자. 기기 글자 크기를 따라 같이 커짐
        // Android 14부터 큰 sp는 덜 커져, 줄 높이도 글자 크기에서 구해야 글자로 그린 이름과 크기가 맞음
        val text = BodyTextSize.DEFAULT
        val height = with(LocalDensity.current) { text.fontSizeSp.sp.toDp() * text.lineHeightSp / text.fontSizeSp }
        val picture = painterResource(preview)
        val ratio = picture.intrinsicSize.run { width / this.height }
        Image(
            picture,
            contentDescription = null,
            // 줄보다 길면 끝이 잘리지 않게 통째로 줄임
            modifier = Modifier.heightIn(max = height).aspectRatio(ratio, matchHeightConstraintsFirst = true),
            contentScale = ContentScale.FillBounds,
            colorFilter = ColorFilter.tint(colors.textPrimary)
        )
    } else {
        // 그 글꼴의 본문 기본 크기. 앱 글자 스타일은 고른 글꼴에 맞춰 크기가 바뀌어 쓰지 않음
        val nameStyle = diaryBodyTextStyle(font, BodyTextSize.DEFAULT) { null }.copy(color = colors.textPrimary)
        BasicText(
            name,
            style = nameStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFit(nameStyle, NAME_MIN_SCALE)
        )
    }
}

/** 글자를 200%로 키운 작은 폰에서도 가장 긴 이름이 한 줄에 들어감 */
private const val NAME_MIN_SCALE = 0.5f

/**
 * 글꼴 화면과 받기 실패 알림을 이음
 * 앱 틀은 이것만 부름
 */
@Composable
fun FontSettingsRoute(onBack: () -> Unit, modifier: Modifier = Modifier, appVersion: String = "") {
    val viewModel = koinViewModel<FontSettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toast = remember { DiaryToastState() }
    LaunchedEffect(viewModel) {
        viewModel.notice.collect { notice ->
            val message =
                when (notice) {
                    FontNotice.Offline -> Res.string.font_offline
                    FontNotice.NoSpace -> Res.string.font_no_space
                    FontNotice.NotFromStore -> Res.string.font_not_from_store
                    FontNotice.Failed -> Res.string.font_failed
                }
            toast.show(getString(message))
        }
    }
    Box(modifier.fillMaxSize()) {
        val newFonts = remember(appVersion) { newFontsIn(appVersion) }
        val language = diaryLanguage()
        FontSettingsScreen(state, onSelect = { viewModel.select(language, it) }, onBack = onBack, newFonts = newFonts)
        DiaryToastHost(
            toast,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = DiarySpacing.x4),
            reduceMotion = rememberReduceMotion()
        )
    }
}
