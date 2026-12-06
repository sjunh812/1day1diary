package org.sjhstudio.diary.feature.write

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.data.autofill.AutoFillFailure
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_auto_allow
import org.sjhstudio.diary.feature.write.resources.write_auto_offline
import org.sjhstudio.diary.feature.write.resources.write_auto_permission_needed
import org.sjhstudio.diary.feature.write.resources.write_auto_permission_off
import org.sjhstudio.diary.feature.write.resources.write_auto_retry
import org.sjhstudio.diary.feature.write.resources.write_place_settings
import org.sjhstudio.diary.feature.write.resources.write_weather_auto
import org.sjhstudio.diary.feature.write.resources.write_weather_fetching

// 날씨 시트의 자동 입력 한 줄: 가져오는 중, 자동으로 넣은 값, 못 가져온 까닭과 할 일
@OptIn(ExperimentalTestApi::class)
class WeatherAutoLineUiTest {
    @Test
    fun line_follows_slot_and_actions_do_what_they_say() = runComposeUiTest {
        var slot by mutableStateOf<AutoSlot>(AutoSlot.Finding)
        var auto by mutableStateOf(false)
        var canAsk by mutableStateOf(true)
        var retried = 0
        var allowed = 0
        var opened: Boolean? = null
        val text = mutableMapOf<String, String>()
        setContent {
            DiaryTheme(darkTheme = false) {
                text["fetching"] = stringResource(Res.string.write_weather_fetching)
                text["auto"] = stringResource(Res.string.write_weather_auto)
                text["offline"] = stringResource(Res.string.write_auto_offline)
                text["needed"] = stringResource(Res.string.write_auto_permission_needed)
                text["allow"] = stringResource(Res.string.write_auto_allow)
                text["permission"] = stringResource(Res.string.write_auto_permission_off)
                text["retry"] = stringResource(Res.string.write_auto_retry)
                text["settings"] = stringResource(Res.string.write_place_settings)
                val location = LocationFix(canAsk, allow = { allowed++ }, openSettings = { opened = it })
                Column { WeatherAutoLine(slot, auto, onRetry = { retried++ }, location = location) }
            }
        }
        onNodeWithText(text.getValue("fetching")).assertIsDisplayed()

        slot = AutoSlot.Failed(AutoFillFailure.OFFLINE)
        onNodeWithText(text.getValue("offline")).assertIsDisplayed()
        onNodeWithText(text.getValue("retry")).performClick()
        assertEquals(1, retried)

        // "이번만 허용"이 끝나 다시 물을 수 있으면 꺼졌다고 하지 않고 앱 안에서 허용
        slot = AutoSlot.Failed(AutoFillFailure.PERMISSION)
        onNodeWithText(text.getValue("needed")).assertIsDisplayed()
        onNodeWithText(text.getValue("allow")).performClick()
        assertEquals(1, allowed)
        assertEquals(null, opened)

        canAsk = false
        onNodeWithText(text.getValue("permission")).assertIsDisplayed()
        onNodeWithText(text.getValue("settings")).performClick()
        assertEquals(false, opened)

        slot = AutoSlot.Idle
        auto = true
        onNodeWithText(text.getValue("auto")).assertIsDisplayed()
    }
}
