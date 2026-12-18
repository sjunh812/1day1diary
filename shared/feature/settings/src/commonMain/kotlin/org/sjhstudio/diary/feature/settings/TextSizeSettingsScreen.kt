package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryStepSlider
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.diaryPageScroll
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.ui.BodyLook
import org.sjhstudio.diary.core.ui.diaryBodyTextStyle
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberFileFontFamily
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.settings_text_size
import org.sjhstudio.diary.feature.settings.resources.text_size_note
import org.sjhstudio.diary.feature.settings.resources.text_size_sample_body
import org.sjhstudio.diary.feature.settings.resources.text_size_sample_glyph

/**
 * 본문 글자 크기(Figma "본문 글자 크기 (G2)")
 * 위 견본 글이 고른 크기로 바로 바뀌고 고른 본문 글꼴로 그림
 * 일기 본문에만 걸리고 앱 틀 글자는 기기 글자 크기를 따름
 */
@Composable
fun TextSizeSettingsScreen(
    selected: BodyTextSize,
    sampleDate: LocalDate,
    look: BodyLook,
    onSelect: (BodyTextSize) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DiaryTheme.colors
    val dates = rememberDiaryDateFormat()
    val installed = rememberFileFontFamily(look.fontPath)
    DiaryPageScaffold(bar = {
        DiaryTopBar(title = stringResource(Res.string.settings_text_size), onBack = onBack)
    }, modifier = modifier) { top ->
        Column(
            Modifier
                .widthIn(max = DiaryWriteSize.settingsMax)
                .fillMaxWidth()
                .diaryPageScroll(top)
                .padding(horizontal = LocalScreenGutter.current),
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x6)
        ) {
            val sizes = BodyTextSize.entries
            val sample = stringResource(Res.string.text_size_sample_body)
            val glyph = stringResource(Res.string.text_size_sample_glyph)
            DiaryStepSlider(
                labels = sizes.map { stringResource(it.label()) },
                selected = selected.ordinal,
                onSelect = { onSelect(sizes[it]) },
                preview = { index ->
                    PreviewBox(dates.dayWithWeekday(sampleDate), Modifier.padding(top = DiarySpacing.x4)) {
                        Box {
                            // 가장 큰 글자가 들어갈 자리를 미리 잡아 드래그 중에도 막대가 제자리에 머문다.
                            PhraseText(
                                sample,
                                modifier = Modifier.clearAndSetSemantics {}.alpha(0f),
                                style = diaryBodyTextStyle(look.font, sizes.last()) { installed }
                            )
                            PhraseText(
                                sample,
                                style = diaryBodyTextStyle(look.font, sizes[index]) {
                                    installed
                                }.copy(color = colors.textPrimary)
                            )
                        }
                    }
                }
            ) { index, active ->
                val size = sizes[index].fontSizeSp.sp
                BasicText(
                    glyph,
                    style = DiaryTheme.typography.reading.copy(
                        color = if (active) colors.accentText else colors.textPrimary,
                        fontSize = size,
                        lineHeight = size
                    )
                )
            }
            PhraseText(stringResource(Res.string.text_size_note), style = DiaryTheme.typography.caption.copy(color = colors.textSecondary))
        }
    }
}
