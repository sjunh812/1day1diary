package org.sjhstudio.diary.core.platform

import kotlin.time.TimeSource

/**
 * 기기가 잠든 시간까지 세는 단조 시계
 * 안드로이드의 [TimeSource.Monotonic]은 화면을 끄고 깊은 잠에 든 동안 멈춤
 */
expect val elapsedTimeSource: TimeSource.WithComparableMarks
