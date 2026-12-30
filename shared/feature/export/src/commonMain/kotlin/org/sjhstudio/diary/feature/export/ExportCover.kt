package org.sjhstudio.diary.feature.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryCover
import org.sjhstudio.diary.core.designsystem.component.DiaryCoverFrame
import org.sjhstudio.diary.core.designsystem.component.DiaryCoverOption
import org.sjhstudio.diary.core.designsystem.component.DiaryCoverOptions
import org.sjhstudio.diary.core.designsystem.component.DiaryCoverPickMark
import org.sjhstudio.diary.core.designsystem.component.DiaryCoverSceneThumb
import org.sjhstudio.diary.core.designsystem.component.DiaryNotice
import org.sjhstudio.diary.core.designsystem.component.DiarySheetButton
import org.sjhstudio.diary.core.designsystem.component.PasteMenu
import org.sjhstudio.diary.core.designsystem.component.SteadyMenu
import org.sjhstudio.diary.core.designsystem.component.fieldName
import org.sjhstudio.diary.core.designsystem.component.keepFirst
import org.sjhstudio.diary.core.designsystem.component.revealWhenShown
import org.sjhstudio.diary.core.designsystem.illustration.DiaryCoverScene
import org.sjhstudio.diary.core.designsystem.theme.DiaryFontMetrics
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.pretendardFamily
import org.sjhstudio.diary.core.ui.LocalChosenFont
import org.sjhstudio.diary.core.ui.export.exportFooterIcon
import org.sjhstudio.diary.core.ui.export.exportFooterName
import org.sjhstudio.diary.core.ui.metrics
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_cover
import org.sjhstudio.diary.feature.export.resources.export_cover_art
import org.sjhstudio.diary.feature.export.resources.export_cover_done
import org.sjhstudio.diary.feature.export.resources.export_cover_flowers
import org.sjhstudio.diary.feature.export.resources.export_cover_hills
import org.sjhstudio.diary.feature.export.resources.export_cover_night
import org.sjhstudio.diary.feature.export.resources.export_cover_photo
import org.sjhstudio.diary.feature.export.resources.export_cover_photo_failed
import org.sjhstudio.diary.feature.export.resources.export_cover_pick
import org.sjhstudio.diary.feature.export.resources.export_cover_snow
import org.sjhstudio.diary.feature.export.resources.export_cover_sunset
import org.sjhstudio.diary.feature.export.resources.export_cover_title

/** 고른 표지. 제목을 비우면 [period]가 제목이고 그 아래 기간 줄은 뺌. 글자는 고른 글꼴 */
@Composable
internal fun ExportCoverArt(cover: ExportCover, period: String, accent: Color, spine: Boolean, modifier: Modifier = Modifier) {
    DiaryCover(
        title = cover.title.ifBlank { period },
        period = period.takeIf { cover.title.isNotBlank() },
        scene = (cover.art as? CoverArt.Scene)?.scene ?: DiaryCoverScene.SUNSET,
        accent = accent,
        family = exportTypeface().family,
        footer = exportFooterName(),
        icon = exportFooterIcon(),
        modifier = modifier,
        photo = (cover.art as? CoverArt.Photo)?.image,
        spine = spine
    )
}

/** 꾸민 PDF 글꼴. 파일에 넣지 못하는 글꼴은 PDF와 같이 Pretendard로 보임 */
@Composable
internal fun exportTypeface(): DiaryTypeface {
    val font = LocalChosenFont.current
    val family = DiaryTheme.typography.body.fontFamily
    return if (font.exportable && family != null) {
        DiaryTypeface(family, font.metrics)
    } else {
        DiaryTypeface(pretendardFamily(), DiaryFontMetrics.Pretendard)
    }
}

/** 표지 이름 줄 값: "제목 · 그림" */
@Composable
internal fun coverArtName(art: CoverArt): String = stringResource(
    when (art) {
        is CoverArt.Photo -> Res.string.export_cover_photo
        is CoverArt.Scene -> art.scene.label
    }
)

/**
 * 표지 시트(Figma "표지 시트")
 * 견본, 제목 칸, 그림 줄([사진 고르기]와 기본 그림 다섯), [완료]
 */
@Composable
internal fun ExportCoverSheet(
    draft: CoverDraft,
    period: String,
    accent: Color,
    onTitle: (String) -> Unit,
    onScene: (DiaryCoverScene) -> Unit,
    onPickPhoto: () -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val cover = draft.cover
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.export_cover),
        actions = { DiarySheetButton(stringResource(Res.string.export_cover_done), onDone, loading = draft.readingPhoto) }
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = DiarySpacing.x2), contentAlignment = Alignment.Center) {
            DiaryCoverFrame { ExportCoverArt(cover, period, accent, spine = true, Modifier.fillMaxSize()) }
        }
        Label(Res.string.export_cover_title)
        TitleField(cover.title, period, onTitle)
        Label(Res.string.export_cover_art)
        DiaryCoverOptions {
            val pickLabel = stringResource(Res.string.export_cover_pick)
            DiaryCoverOption(pickLabel, cover.art is CoverArt.Photo, onPickPhoto) {
                val art = cover.art
                if (art is CoverArt.Photo) {
                    Image(art.image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    DiaryCoverPickMark(null)
                }
            }
            DiaryCoverScene.entries.forEach { scene ->
                DiaryCoverOption(stringResource(scene.label), (cover.art as? CoverArt.Scene)?.scene == scene, { onScene(scene) }) {
                    DiaryCoverSceneThumb(scene, accent)
                }
            }
        }
        if (draft.photoFailed) {
            DiaryNotice(
                stringResource(Res.string.export_cover_photo_failed),
                Modifier.revealWhenShown().padding(top = DiarySpacing.x2),
                failure = true
            )
        }
    }
}

@Composable
private fun Label(text: StringResource) {
    BasicText(
        stringResource(text),
        Modifier.padding(top = DiarySpacing.x2),
        style = DiaryTheme.typography.caption.copy(color = DiaryTheme.colors.textSecondary)
    )
}

/**
 * 장소 칸과 같은 입력 칸(48, 모서리 12, `body`). 비우면 기간이 자리 글
 * 글은 이 칸이 들고 바뀐 값만 [onChange]로 넘김
 */
@Composable
private fun TitleField(initial: String, hint: String, onChange: (String) -> Unit) {
    val colors = DiaryTheme.colors
    val title = rememberTextFieldState(initial)
    val name = stringResource(Res.string.export_cover_title)
    val report by rememberUpdatedState(onChange)
    LaunchedEffect(title) { snapshotFlow { title.text.toString() }.collect { report(it) } }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DiarySpacing.minTouchTarget)
            .clip(DiaryShapes.r12)
            .background(colors.sheetPanel)
            .padding(horizontal = DiarySpacing.x4),
        contentAlignment = Alignment.CenterStart
    ) {
        if (title.text.isEmpty()) BasicText(hint, style = DiaryTheme.typography.body.copy(color = colors.placeholder), maxLines = 1)
        PasteMenu { menu ->
            BasicTextField(
                state = title,
                modifier = Modifier.fillMaxWidth().fieldName(name) { title.text.isEmpty() }.then(menu),
                inputTransformation = InputTransformation.keepFirst(TITLE_MAX),
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = DiaryTheme.typography.body.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accentIcon),
                decorator = { SteadyMenu(it) }
            )
        }
    }
}

private val DiaryCoverScene.label: StringResource
    get() = when (this) {
        DiaryCoverScene.SUNSET -> Res.string.export_cover_sunset
        DiaryCoverScene.HILLS -> Res.string.export_cover_hills
        DiaryCoverScene.NIGHT -> Res.string.export_cover_night
        DiaryCoverScene.FLOWERS -> Res.string.export_cover_flowers
        DiaryCoverScene.SNOW -> Res.string.export_cover_snow
    }

// 표지에서 세 줄 안에 드는 길이
private const val TITLE_MAX = 30
