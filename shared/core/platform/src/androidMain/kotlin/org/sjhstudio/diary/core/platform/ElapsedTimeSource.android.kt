package org.sjhstudio.diary.core.platform

import android.os.SystemClock
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

actual val elapsedTimeSource: TimeSource.WithComparableMarks =
    object : AbstractLongTimeSource(DurationUnit.NANOSECONDS) {
        override fun read(): Long = SystemClock.elapsedRealtimeNanos()
    }
