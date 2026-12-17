package org.sjhstudio.diary.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassChip
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconButton
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconChip
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassTextButton
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsSwitchRow
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.diaryPageContentPadding
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons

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
