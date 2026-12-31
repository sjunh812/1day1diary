package org.sjhstudio.diary.core.model

import kotlin.math.roundToLong

/**
 * 위경도. 메모리에서만 쓰고 파일·DB·로그에 남기지 않음(헌법 II)
 * 로그에 섞여도 값이 보이지 않게 [toString]을 가림
 */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    /** 0.05도(약 5km) 칸으로 뭉갬. 밖으로 보낼 때만 씀 */
    fun rounded(): GeoPoint = GeoPoint(latitude.toStep(), longitude.toStep())

    override fun toString(): String = "GeoPoint"

    private fun Double.toStep(): Double = (this * STEPS).roundToLong() / STEPS

    private companion object {
        /** 1도를 나누는 칸 수 */
        const val STEPS = 20.0
    }
}
