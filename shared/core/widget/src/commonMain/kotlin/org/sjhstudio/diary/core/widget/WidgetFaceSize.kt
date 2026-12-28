package org.sjhstudio.diary.core.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * 얼굴 그림을 만들어 두는 크기
 * 작은 얼굴일수록 선이 굵어야 해서 한 장을 줄여 쓰면 선이 얇아짐
 */
object WidgetFaceSize {
    /** 달력과 줄인 얼굴 */
    val small: List<Dp> = listOf(16.dp, 23.dp)

    /** 고르는 얼굴과 최근 7일 */
    val regular: List<Dp> = listOf(36.dp, 44.dp)

    val all: List<Dp> = small + regular

    /** 기분 색을 채운 위젯의 큰 표정. 중에 맞춘 크기이고 소는 [SMALL_PORTRAIT]배 */
    val portrait: Dp = 156.dp
    const val SMALL_PORTRAIT: Float = 120f / 156f

    fun nearest(size: Dp): Dp = all.minBy { abs((it - size).value) }
}
