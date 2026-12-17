package org.sjhstudio.diary.core.designsystem.component

import android.os.Build
import androidx.compose.runtime.Composable

// Android 12 이하는 흐림이 없거나 원본 글자가 비쳐 보임. 투명 효과를 끄는 공개 설정은 없음
@Composable
actual fun rememberOpaqueGlass(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
