package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/** 위치 권한 창에 대한 답 */
enum class LocationAnswer {
    GRANTED,
    DENIED,

    /** 창을 띄울 수 없었음. 설정에서만 풀 수 있음 */
    BLOCKED
}

/** 위치 허용을 묻는 시스템 창과 기기 설정 열기 */
@Stable
interface LocationAccess {
    /** 물을 수 있으면 시스템 창을 띄우고 답을 알림. 이미 허용했으면 창 없이 [LocationAnswer.GRANTED] */
    fun request(onResult: (LocationAnswer) -> Unit)

    /**
     * 묻지 않아도 창을 띄울 수 없다고 아는지(iOS 거부·제한)
     * Android는 "이번만 허용"이 끝난 때와 영영 거부를 미리 가를 수 없어 false. 물어본 답으로 앎
     */
    fun cannotAsk(): Boolean

    /** [locationOff]면 기기 위치 설정, 아니면 이 앱의 설정 열기 */
    fun openSettings(locationOff: Boolean)
}

/**
 * Android 권한 창의 답을 가름
 * 거부인데 묻기 전후 모두 설명 표시(rationale)가 없으면 창 없이 끝난 것
 * 창에서 거부하면 설명 표시가 켜지고, 창에서 영영 거부를 고르려면 그 전에 설명 표시가 켜져 있어야 함
 */
internal fun locationAnswer(granted: Boolean, rationaleBefore: Boolean, rationaleAfter: Boolean): LocationAnswer = when {
    granted -> LocationAnswer.GRANTED
    !rationaleBefore && !rationaleAfter -> LocationAnswer.BLOCKED
    else -> LocationAnswer.DENIED
}

@Composable
expect fun rememberLocationAccess(): LocationAccess
