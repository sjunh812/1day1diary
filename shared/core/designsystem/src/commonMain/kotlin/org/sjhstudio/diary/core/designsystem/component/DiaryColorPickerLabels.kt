package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.runtime.Composable

/**
 * 화면에 보이지 않고 스크린 리더가 읽는 말
 * [padState]는 채도와 밝기(0~100)를 받아 지금 값을 읽음
 */
class DiaryColorPickerLabels(
    val pad: String,
    val padState: @Composable (saturation: String, brightness: String) -> String,
    val brighter: String,
    val darker: String,
    val hue: String,
    val hex: String
)
