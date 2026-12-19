package org.sjhstudio.diary.feature.write

import kotlinx.coroutines.flow.Flow
import org.sjhstudio.diary.core.data.autofill.AutoField

internal class WriteLocation(private val auto: AutoFillSession, private val placeSearch: PlaceSearch) {
    /** [내 위치 가져오기]로 권한 창을 띄우기 전에 부름. 답이 오면 [locationAnswered]가 찾음 */
    fun askingToLocate() {
        // 찾기를 누르면 자동 입력이 장소 칸을 덮지 않음
        auto.touched(AutoField.PLACE)
        placeSearch.asking()
    }

    fun findPlace() {
        auto.touched(AutoField.PLACE)
        placeSearch.find()
    }

    fun stopFindingPlace() = placeSearch.stop()

    /** [내 위치 가져오기]로 찾은 이름. 장소 시트 입력 칸에 넣음 */
    val placeFound: Flow<String> get() = placeSearch.found

    /** 장소 시트 입력 칸에 글자를 침. 받는 중이던 장소는 더 넣지 않음 */
    fun placeTyped() = auto.touched(AutoField.PLACE)

    /** 권한 창이 닫힘. 창은 화면을 가리지 않아 복귀 신호가 없어 여기서 팁과 빈 칸을 다시 맞춤 */
    fun locationAnswered() {
        auto.refresh()
        placeSearch.answered()
    }
}
