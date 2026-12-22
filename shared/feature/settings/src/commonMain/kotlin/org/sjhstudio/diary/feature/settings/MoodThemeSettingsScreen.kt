package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryIcon
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryPlusChip
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsChoiceRow
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsRow
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsSwitchRow
import org.sjhstudio.diary.core.designsystem.component.DiaryTag
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.diaryPageScroll
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryIconSize
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.ui.LocalMoodLook
import org.sjhstudio.diary.core.ui.MoodFace
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.ui.moodArtBleed
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.clay_look_value
import org.sjhstudio.diary.feature.settings.resources.mood_theme_apply
import org.sjhstudio.diary.feature.settings.resources.mood_theme_basic
import org.sjhstudio.diary.feature.settings.resources.mood_theme_bubble
import org.sjhstudio.diary.feature.settings.resources.mood_theme_clay
import org.sjhstudio.diary.feature.settings.resources.mood_theme_clay_custom
import org.sjhstudio.diary.feature.settings.resources.mood_theme_clay_tag
import org.sjhstudio.diary.feature.settings.resources.mood_theme_current
import org.sjhstudio.diary.feature.settings.resources.mood_theme_doodle
import org.sjhstudio.diary.feature.settings.resources.mood_theme_dot
import org.sjhstudio.diary.feature.settings.resources.mood_theme_gouache
import org.sjhstudio.diary.feature.settings.resources.mood_theme_line
import org.sjhstudio.diary.feature.settings.resources.mood_theme_preview_body
import org.sjhstudio.diary.feature.settings.resources.mood_theme_shape
import org.sjhstudio.diary.feature.settings.resources.mood_theme_sticker
import org.sjhstudio.diary.feature.settings.resources.mood_theme_sticker_body
import org.sjhstudio.diary.feature.settings.resources.mood_theme_veggie
import org.sjhstudio.diary.feature.settings.resources.plus_badge
import org.sjhstudio.diary.feature.settings.resources.settings_mood_theme
import org.sjhstudio.diary.feature.settings.resources.settings_plus_action

/**
 * 설정 > 일기 > 기분 테마(Figma "기분 테마 (G5)")
 * 줄마다 고름 표시, 테마 이름, 그 테마로 그린 얼굴 다섯. 무료 사용자에게만 Plus 테마에 Plus 칩
 * 고른 테마에 설정이 있으면 그 줄 바로 아래에 둠. 모든 테마는 미리보기에서 확인
 */
@Composable
fun MoodThemeSettingsScreen(
    look: MoodLook,
    canPlus: Boolean?,
    onTheme: (MoodTheme) -> Unit,
    onSticker: (Boolean) -> Unit,
    onClayLook: () -> Unit,
    onPlus: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shown = look.shownTheme(canPlus == true)
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    DiaryPageScaffold(bar = {
        DiaryTopBar(title = stringResource(Res.string.settings_mood_theme), onBack = onBack)
    }, modifier = modifier) { top ->
        Column(
            Modifier
                .widthIn(max = DiaryWriteSize.settingsMax)
                .fillMaxWidth()
                .diaryPageScroll(top)
                .padding(top = DiarySpacing.x5, bottom = DiarySpacing.x2)
                .selectableGroup()
        ) {
            for (theme in MoodTheme.entries) {
                val locked = theme.plus && canPlus == false
                MoodThemeRow(theme, look, selected = shown == theme, locked = locked) {
                    if (!theme.plus || canPlus != null) preview = theme.id
                }
                if (theme == shown) ThemeOptions(theme, look, onSticker, onClayLook)
            }
        }
    }
    MoodTheme.fromId(preview)?.let { theme ->
        MoodThemePreviewSheet(
            theme = theme,
            look = look,
            canPlus = canPlus,
            onApply = {
                preview = null
                onTheme(theme)
            },
            onPlus = {
                preview = null
                onPlus()
            },
            onDismiss = { preview = null }
        )
    }
}

/** 고른 테마에 딸린 설정. 위 테마 이름 글줄에 맞춰 들여 어느 테마 것인지 읽힘 */
@Composable
private fun ThemeOptions(theme: MoodTheme, look: MoodLook, onSticker: (Boolean) -> Unit, onClayLook: () -> Unit) {
    // 고름 표시 24 + 사이 12
    val indent = Modifier.padding(start = DiaryIconSize.i24 + DiarySpacing.x3)
    when (theme) {
        MoodTheme.SHAPE ->
            DiarySettingsSwitchRow(
                stringResource(Res.string.mood_theme_sticker),
                checked = look.sticker,
                onCheckedChange = onSticker,
                modifier = indent,
                description = stringResource(Res.string.mood_theme_sticker_body)
            )

        MoodTheme.CLAY ->
            DiarySettingsRow(
                stringResource(Res.string.mood_theme_clay_custom),
                onClick = onClayLook,
                modifier = indent,
                value = stringResource(Res.string.clay_look_value, stringResource(look.hair.label()), stringResource(look.skin.label()))
            )

        else -> Unit
    }
}

@Composable
internal fun MoodThemePreviewSheet(
    theme: MoodTheme,
    look: MoodLook,
    canPlus: Boolean?,
    onApply: () -> Unit,
    onPlus: () -> Unit,
    onDismiss: () -> Unit
) {
    val locked = theme.plus && canPlus == false
    val current = theme == look.shownTheme(canPlus == true)
    DiaryBottomSheet(
        onDismiss = onDismiss,
        wideDialogWidth = DiaryWriteSize.moodPreviewWidth,
        header = { MoodPreviewHeader(theme, locked, current) }
    ) {
        // 맞춤 헤더 아래 8에 2를 더해 고르기 시트와 같은 10
        Column(Modifier.fillMaxWidth().padding(top = DiarySpacing.x0_5), verticalArrangement = Arrangement.spacedBy(DiarySpacing.x6)) {
            CompositionLocalProvider(LocalMoodLook provides ShownMoodLook(theme, look.sticker, look.hair, look.skin, look.glasses)) {
                MoodThemeFaces(Modifier.align(Alignment.CenterHorizontally))
            }
            if (locked) {
                Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x3)) {
                    PhraseText(
                        stringResource(Res.string.mood_theme_preview_body),
                        style = DiaryTheme.typography.body.copy(color = DiaryTheme.colors.textSecondary)
                    )
                    if (theme == MoodTheme.CLAY) DiaryTag(stringResource(Res.string.mood_theme_clay_tag))
                }
                DiaryButton(stringResource(Res.string.settings_plus_action), onPlus, Modifier.fillMaxWidth())
            } else if (!current && (!theme.plus || canPlus == true)) {
                DiaryButton(stringResource(Res.string.mood_theme_apply), onApply, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MoodPreviewHeader(theme: MoodTheme, locked: Boolean, current: Boolean) {
    val typography = DiaryTheme.typography
    val colors = DiaryTheme.colors
    FlowRow(
        modifier = Modifier.padding(vertical = DiarySpacing.x2),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        PhraseText(stringResource(theme.label()), style = typography.title2.copy(color = colors.textPrimary))
        if (locked) DiaryPlusChip(stringResource(Res.string.plus_badge))
        if (current) BasicText(stringResource(Res.string.mood_theme_current), style = typography.body.copy(color = colors.textSecondary))
    }
}

@Composable
private fun MoodThemeFaces(modifier: Modifier = Modifier) {
    val face = DiaryWriteSize.moodPreviewFace
    val bleed = moodArtBleed(face)
    val rowWidth = (face + bleed * 2) * PREVIEW_COLUMNS + PREVIEW_GAP * (PREVIEW_COLUMNS - 1)
    // 좁은 화면에서는 얼굴 크기를 유지하고 그림 사이의 가로 간격만 줄임
    Column(
        modifier.widthIn(max = rowWidth).fillMaxWidth().padding(bleed),
        verticalArrangement = Arrangement.spacedBy(PREVIEW_GAP + bleed * 2)
    ) {
        for (row in Mood.ordered.chunked(PREVIEW_COLUMNS)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (mood in row) MoodFace(mood, face)
            }
        }
    }
}

private const val PREVIEW_COLUMNS = 5
private val PREVIEW_GAP = DiarySpacing.x3

/** 테마 줄: 고름 표시, 이름(Plus 칩), 오른쪽 그 테마로 그린 얼굴 다섯 */
@Composable
private fun MoodThemeRow(theme: MoodTheme, look: MoodLook, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val colors = DiaryTheme.colors
    val typography = DiaryTheme.typography
    val name = stringResource(theme.label())
    val plus = stringResource(Res.string.plus_badge)
    DiarySettingsChoiceRow(
        label = if (locked) "$name, $plus" else name,
        selected = selected,
        onClick = onClick,
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3), verticalAlignment = Alignment.CenterVertically) {
                ChoiceMark(selected)
                Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        name,
                        Modifier.weight(1f, fill = false),
                        style = (if (selected) typography.bodyStrong else typography.body).copy(color = colors.textPrimary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (locked) DiaryPlusChip(plus)
                }
            }
        },
        trailing = {
            // 그 테마로 그림. 앱 전체 테마와 상관없이 이 줄 안에서만
            // 그림끼리 보이는 간격 4(Figma 테마 줄)
            val face = DiaryWriteSize.moodThemeFace
            CompositionLocalProvider(LocalMoodLook provides ShownMoodLook(theme, look.sticker, look.hair, look.skin, look.glasses)) {
                Row(horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x1 + moodArtBleed(face) * 2)) {
                    for (mood in SAMPLE_MOODS) MoodFace(mood, face)
                }
            }
        }
    )
}

/**
 * 고름 표시(TDS Checkbox.Line, SEED Checkbox ghost)
 * 자리는 24로 두어 이름 글줄을 맞추고 체크는 20(SEED 큰 칸 24에 체크 18)
 * 줄마다 원을 두면 회색 원이 되풀이돼 고른 줄만 색을 바꿈
 */
@Composable
private fun ChoiceMark(selected: Boolean) {
    val colors = DiaryTheme.colors
    Box(Modifier.size(DiaryIconSize.i24), contentAlignment = Alignment.Center) {
        // 같은 체크에 색만 바꿈(SEED ghost)
        DiaryIcon(
            DiaryIcons.CheckSelected,
            contentDescription = null,
            tint = if (selected) colors.accentText else colors.lineStrong,
            size = DiaryIconSize.i20
        )
    }
}

/** 테마 줄과 클레이 꾸미기 미리보기에 그리는 기분 다섯 */
internal val SAMPLE_MOODS = listOf(Mood.GOOD, Mood.LAUGH, Mood.COOL, Mood.SAD, Mood.ANGRY)

internal fun MoodTheme.label(): StringResource = when (this) {
    MoodTheme.BASIC -> Res.string.mood_theme_basic
    MoodTheme.SHAPE -> Res.string.mood_theme_shape
    MoodTheme.GOUACHE -> Res.string.mood_theme_gouache
    MoodTheme.LINE -> Res.string.mood_theme_line
    MoodTheme.DOT -> Res.string.mood_theme_dot
    MoodTheme.BUBBLE -> Res.string.mood_theme_bubble
    MoodTheme.DOODLE -> Res.string.mood_theme_doodle
    MoodTheme.VEGGIE -> Res.string.mood_theme_veggie
    MoodTheme.CLAY -> Res.string.mood_theme_clay
}
