package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import org.sjhstudio.diary.core.designsystem.component.LocalReduceMotion

/**
 * 기기의 "동작 줄이기"가 켜졌는지
 * 켜졌으면 장식 움직임을 건너뛰고 끝 모습만 보임(`docs/design.md` 동작 줄이기)
 */
@Composable
@ReadOnlyComposable
fun rememberReduceMotion(): Boolean = LocalReduceMotion.current

/** 기기 설정을 지켜봄. 앱 뿌리가 한 번만 부르고 [LocalReduceMotion]으로 내려 줌 */
@Composable
expect fun observeReduceMotion(): Boolean
