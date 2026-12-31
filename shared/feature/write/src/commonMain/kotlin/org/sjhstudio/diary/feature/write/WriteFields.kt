package org.sjhstudio.diary.feature.write

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.data.autofill.AutoField
import org.sjhstudio.diary.core.data.autofill.AutoFillUpdate
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.takeWhole

internal class WriteFields(
    private val state: MutableStateFlow<WriteUiState>,
    private val auto: AutoFillSession,
    private val today: () -> LocalDate,
    private val moodTouched: () -> Unit,
    private val changed: () -> Unit
) {
    /** 같은 기분을 다시 누르면 해제 */
    fun selectMood(mood: Mood?) = pick {
        moodTouched()
        state.update { it.copy(mood = if (it.mood == mood) null else mood) }
    }

    /**
     * 같은 날씨를 다시 누르면 해제. [선택 안 함]은 null
     * 시트([fromSheet])는 자동으로 넣은 날씨를 다시 누르면 그대로 둠
     * 태블릿 옆 칸은 [선택 안 함]이 없어 다시 누르기가 유일한 해제라 시트 규칙을 쓰지 않음
     */
    fun selectWeather(weather: Weather?, fromSheet: Boolean = false) {
        val now = state.value
        if (fromSheet && now.weatherAuto && weather == now.weather) return
        pick {
            auto.touched(AutoField.WEATHER)
            state.update { it.copy(weather = if (it.weather == weather) null else weather, weatherAuto = false) }
        }
    }

    fun setPlace(name: String) = pick {
        auto.touched(AutoField.PLACE)
        state.update { it.copy(placeName = name.takeWhole(MAX_PLACE)) }
    }

    /** 오늘이 아닌 날로 바꾸면 자동으로 채운 날씨만 지우고 받기를 멈춤 */
    fun setDate(date: LocalDate) = pick {
        val today = today()
        if (date != today) auto.end()
        state.update {
            val clearWeather = it.weatherAuto && date != today
            it.copy(
                date = date,
                weather = if (clearWeather) null else it.weather,
                weatherAuto = it.weatherAuto && !clearWeather
            )
        }
    }

    fun setTime(time: LocalTime) = pick {
        state.update { it.copy(time = time) }
    }

    /** 저장하거나 닫는 동안에는 바꾸지 않음. 글을 저장한 뒤 바꾼 것은 남지 않음 */
    private inline fun pick(change: () -> Unit) {
        if (state.value.leaving) return
        change()
        changed()
    }

    /** 자동 입력이 받은 값을 넣음. 빈 칸인지는 [AutoFillSession]이 이미 봄 */
    fun fillAuto(update: AutoFillUpdate) {
        when (update) {
            is AutoFillUpdate.PlaceFound -> state.update { it.copy(placeName = update.name.takeWhole(MAX_PLACE)) }

            is AutoFillUpdate.WeatherFound -> {
                state.update { it.copy(weather = update.weather, weatherAuto = true) }
            }

            is AutoFillUpdate.Failed -> return
        }
        changed()
    }

    /** 날씨 칸의 [다시 시도]. 실패한 장소는 다시 받지 않음 */
    fun retryWeather() {
        auto.refresh(retry = AutoField.WEATHER)
    }

    /** 칩 줄 아래 권한 꺼짐 팁을 닫음. 이 화면에서는 다시 띄우지 않음 */
    fun closeAutoTip() = auto.closeTip()
}
