package org.sjhstudio.diary.core.platform

/** 사용자가 사는 나라(ISO 3166). 앱이나 기기의 언어가 아니라 지역으로 봄. 기기 안에서만 쓰고 남기지 않음 */
fun interface DeviceRegion {
    fun country(): String?
}
