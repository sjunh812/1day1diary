package org.sjhstudio.diary.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.keyframes

/** 움직임과 상태 오버레이(`docs/design.md` 상태, 움직임, M3 motion·state layer) */
object DiaryMotion {
    /** 누름, 켜고 끄기 같은 반응 */
    const val QUICK_MILLIS = 200

    /** 더보기 버튼 쪽에서 펼쳐지는 메뉴 */
    const val MENU_MILLIS = 140
    const val MENU_FROM = 0.96f

    /** 화면 전환, 시트 */
    const val STANDARD_MILLIS = 300

    /** 사라짐. 나타날 때보다 짧게(M3 motion: 나갈 때가 더 빠름) */
    const val EXIT_MILLIS = 150

    /** 칩이 채워지는 순간 [POP_FROM]배에서 시작 */
    const val POP_FROM = 0.94f

    /** 자동 입력 칩은 쓰는 중에 보여 짧게 0.42초 */
    const val POP_MILLIS = 420

    /** 연속 기록 칩은 하루 한 번이라 조금 길게 0.5초 */
    const val STREAK_POP_MILLIS = 500

    /** [POP_FROM]배에서 [POP_PEAK_AT] 지점 [POP_PEAK]배를 거쳐 1배로 */
    fun pop(durationMillis: Int = POP_MILLIS): KeyframesSpec<Float> = keyframes {
        this.durationMillis = durationMillis
        POP_PEAK at (durationMillis * POP_PEAK_AT).toInt()
    }

    private const val POP_PEAK = 1.05f
    private const val POP_PEAK_AT = 0.6f

    /** 감속 곡선 */
    val decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /**
     * Plus 배지 둘레 떠 있는 아이콘이 한 번 오가는 주기와 시작 엇갈림(`docs/design.md` 결제 화면)
     * 넷이 함께 출렁이지 않게 주기와 시작을 조금씩 다르게 둠
     */
    val floatPeriodsMillis: List<Int> = listOf(2600, 3000, 2800, 3200)
    val floatDelaysMillis: List<Int> = listOf(0, 600, 1100, 300)
}

/** 내용 위에 `textPrimary`를 덮는 비율 */
object DiaryStateAlpha {
    const val PRESSED = 0.04f
    const val HOVERED = 0.03f
    const val DRAGGED = 0.16f
    const val DISABLED_CONTENT = 0.38f
    const val DISABLED_CONTAINER = 0.12f
}
