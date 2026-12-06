package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Android 위치 권한 창의 답 가르기
class LocationAnswerTest {
    @Test
    fun cancelledRequestIsNoAnswer() {
        // 창이 떠 있는 동안 다시 물으면 그 요청은 빈 결과로 취소됨
        assertNull(locationAnswer(emptyMap(), granted = false, rationaleBefore = false, rationaleAfter = false))
    }

    @Test
    fun grantedWinsWhateverTheRationale() {
        assertEquals(LocationAnswer.GRANTED, locationAnswer(ASKED, granted = true, rationaleBefore = false, rationaleAfter = false))
        assertEquals(LocationAnswer.GRANTED, locationAnswer(ASKED, granted = true, rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun deniedInTheWindowIsDenied() {
        // 처음 묻거나 "이번만 허용"이 끝난 뒤 창에서 거부: 설명 표시가 켜짐
        assertEquals(LocationAnswer.DENIED, locationAnswer(ASKED, granted = false, rationaleBefore = false, rationaleAfter = true))
        // 두 번째 거부로 다시 묻지 않음을 고름: 창은 떴음
        assertEquals(LocationAnswer.DENIED, locationAnswer(ASKED, granted = false, rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun noWindowIsBlocked() {
        // 이미 다시 묻지 않음이라 창 없이 바로 거부로 끝남
        assertEquals(LocationAnswer.BLOCKED, locationAnswer(ASKED, granted = false, rationaleBefore = false, rationaleAfter = false))
    }
}

private val ASKED = mapOf("android.permission.ACCESS_FINE_LOCATION" to false, "android.permission.ACCESS_COARSE_LOCATION" to false)
