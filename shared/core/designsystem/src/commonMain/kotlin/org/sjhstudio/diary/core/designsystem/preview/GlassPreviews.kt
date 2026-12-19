package org.sjhstudio.diary.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.component.DiaryActionDivider
import org.sjhstudio.diary.core.designsystem.component.DiaryActionMenu
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassActions
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassChip
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconButton
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconChip
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassTextButton
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiaryPresentationHost
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsSwitchRow
import org.sjhstudio.diary.core.designsystem.component.DiarySheetAction
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.diaryPageContentPadding
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

@Composable
private fun GlassParts() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DiaryGlassIconButton(DiaryIcons.Close, "닫기", {})
        DiaryGlassTextButton("오늘", {})
        DiaryGlassTextButton("저장", {}, emphasized = true)
        DiaryGlassTextButton("저장", {}, emphasized = true, enabled = false)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DiaryGlassChip("좋음", selected = true, onClick = {}, leadingIcon = DiaryIcons.Smile)
        DiaryGlassChip("날씨", selected = false, onClick = {}, leadingIcon = DiaryIcons.Smile)
        DiaryGlassIconChip(DiaryIcons.Close, "거르기 지우기", {})
    }
}

@Preview(name = "유리 버튼·칩 · 라이트", locale = "ko", widthDp = 390)
@Composable
private fun GlassPartsLight() = PreviewCanvas(dark = false) { GlassParts() }

@Preview(name = "유리 버튼·칩 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun GlassPartsDark() = PreviewCanvas(dark = true) { GlassParts() }

@Composable
private fun GlassPage() = Box(Modifier.height(320.dp)) {
    DiaryPageScaffold(bar = { DiaryTopBar("편의 기능", onBack = {}) }) { top ->
        LazyColumn(contentPadding = diaryPageContentPadding(top)) {
            items(12) { DiarySettingsSwitchRow("자동 입력 $it", checked = it % 2 == 0, onCheckedChange = {}) }
        }
    }
}

@Preview(name = "유리 상단 바 · 라이트", locale = "ko", widthDp = 390)
@Composable
private fun GlassPageLight() = PreviewCanvas(dark = false) { GlassPage() }

@Preview(name = "유리 상단 바 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun GlassPageDark() = PreviewCanvas(dark = true) { GlassPage() }

@Composable
private fun EntryActions(dark: Boolean, longLabel: Boolean = false) {
    DiaryTheme(darkTheme = dark) {
        val colors = DiaryTheme.colors
        var open by remember { mutableStateOf(true) }
        DiaryPresentationHost(darkTheme = dark) {
            Box(Modifier.fillMaxSize().background(colors.canvas).padding(16.dp), contentAlignment = Alignment.TopEnd) {
                DiaryGlassActions {
                    Action(DiaryIcons.EditText, "수정", {})
                    Box {
                        this@DiaryGlassActions.Action(DiaryIcons.More, "더보기", { open = true })
                        if (open) {
                            DiaryActionMenu(onDismiss = { open = false }) {
                                DiarySheetAction(DiaryIcons.Share, "공유하기", colors.textPrimary, onClick = { open = false })
                                DiarySheetAction(
                                    DiaryIcons.Download,
                                    if (longLabel) "사진을 포함해 일기를 PDF 파일로 내보내기" else "파일로 내보내기",
                                    colors.textPrimary,
                                    onClick = { open = false }
                                )
                                DiaryActionDivider()
                                DiarySheetAction(DiaryIcons.Trash, "휴지통으로 옮기기", colors.danger, onClick = { open = false })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "일기 더보기 · 라이트", locale = "ko", widthDp = 390, heightDp = 320)
@Composable
private fun EntryActionsLight() = EntryActions(dark = false)

@Preview(name = "일기 더보기 · 다크", locale = "ko", widthDp = 390, heightDp = 320)
@Composable
private fun EntryActionsDark() = EntryActions(dark = true)

@Preview(name = "일기 더보기 · 넓은 화면", locale = "ko", widthDp = 900, heightDp = 420)
@Composable
private fun EntryActionsWide() = EntryActions(dark = false)

@Preview(name = "일기 더보기 · 낮은 가로 화면", locale = "ko", widthDp = 780, heightDp = 172, fontScale = 1.5f)
@Composable
private fun EntryActionsShort() = EntryActions(dark = true, longLabel = true)
