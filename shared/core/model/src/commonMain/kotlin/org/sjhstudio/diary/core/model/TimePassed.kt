package org.sjhstudio.diary.core.model

import kotlin.time.Duration
import kotlin.time.Instant

/**
 * 적은 적이 없거나 [interval]이 지났는지
 * 기기 시각을 되돌려 앞날이 된 기록도 지난 것으로 봄. 아니면 그날까지 다시 하지 않음
 */
fun Instant?.passed(interval: Duration, now: Instant): Boolean = this == null || now - this !in Duration.ZERO..<interval
