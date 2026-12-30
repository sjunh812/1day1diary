package org.sjhstudio.diary.core.platform

import kotlin.time.TimeSource

/** 애플 기기의 단조 시계는 잠든 동안에도 감 */
actual val elapsedTimeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic
