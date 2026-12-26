package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable

// iOS는 보임 값을 주지 않아 키보드가 차지하는 자리로 봄
@Composable
internal actual fun imeVisible(): Boolean = imeTakesSpace()

// iOS는 멈출 자리를 주지 않아 지금 높이로 봄
@Composable
internal actual fun imeTarget(): WindowInsets = WindowInsets.ime
