package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals

// Android 위치 권한 창의 답 가르기
class LocationAnswerTest {
    @Test
    fun grantedWinsWhateverTheRationale() {
        assertEquals(LocationAnswer.GRANTED, locationAnswer(granted = true, rationaleBefore = false, rationaleAfter = false))
        assertEquals(LocationAnswer.GRANTED, locationAnswer(granted = true, rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun deniedInTheWindowIsDenied() {
        // 처음 묻거나 "이번만 허용"이 끝난 뒤 창에서 거부: 설명 표시가 켜짐
        assertEquals(LocationAnswer.DENIED, locationAnswer(granted = false, rationaleBefore = false, rationaleAfter = true))
        // 두 번째 거부로 다시 묻지 않음을 고름: 창은 떴음
        assertEquals(LocationAnswer.DENIED, locationAnswer(granted = false, rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun noWindowIsBlocked() {
        // 이미 다시 묻지 않음이라 창 없이 바로 거부로 끝남
        assertEquals(LocationAnswer.BLOCKED, locationAnswer(granted = false, rationaleBefore = false, rationaleAfter = false))
    }
}
