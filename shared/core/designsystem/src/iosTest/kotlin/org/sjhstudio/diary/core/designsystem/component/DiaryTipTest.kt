package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme

// 팁 글은 낱말 가운데서 줄이 끊기지 않게 그릴 때만 붙임 글자를 넣음
// 화면 읽기와 시험에는 원래 글이 가야 함
@OptIn(ExperimentalTestApi::class)
class DiaryTipTest {
    @Test
    fun screen_readers_get_the_original_text_and_close_still_works() = runComposeUiTest {
        val text = "기분을 누르면 해당 일기를 모아 볼 수 있어요."
        var closed = false
        setContent {
            DiaryTheme(darkTheme = false) {
                // 390 폭 휴대폰처럼 두 줄로 넘어가는 폭
                Box(Modifier.width(350.dp)) { DiaryTip(text, "닫기", onClose = { closed = true }) }
            }
        }
        onNodeWithText(text).assertIsDisplayed()
        onNodeWithContentDescription("닫기").performClick()
        assertTrue(closed)
    }

    @Test
    fun long_action_moves_below_the_message_at_large_text() = runComposeUiTest {
        val text = "Wetter und Ort lassen sich automatisch eintragen."
        var enabled = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DiaryTheme(darkTheme = true) {
                    DiaryTip(text, "Schließen", {}, Modifier.width(280.dp), "Einschalten") { enabled = true }
                }
            }
        }
        val message = onNodeWithText(text).getUnclippedBoundsInRoot()
        val action = onNodeWithText("Einschalten")
        assertTrue(action.getUnclippedBoundsInRoot().top >= message.bottom)
        assertTrue(onNodeWithContentDescription("Schließen").getUnclippedBoundsInRoot().top >= message.bottom)
        action.performClick()
        assertTrue(enabled)
    }

    @Test
    fun short_action_stays_beside_the_message() = runComposeUiTest {
        val text = "날씨와 장소를 자동으로 넣을 수 있어요."
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                DiaryTheme(darkTheme = false) {
                    DiaryTip(text, "닫기", {}, Modifier.width(350.dp), "켜기")
                }
            }
        }
        val message = onNodeWithText(text).getUnclippedBoundsInRoot()
        val action = onNodeWithText("켜기").getUnclippedBoundsInRoot()
        assertTrue(action.left >= message.right && action.top < message.bottom)
    }

    @Test
    fun long_settings_action_moves_below_the_note_and_remains_clickable() = runComposeUiTest {
        val text = "Der Standortzugriff ist aus, daher konnte es nicht eingeschaltet werden."
        val label = "Einstellungen öffnen"
        var opened = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DiaryTheme(darkTheme = false) {
                    DiaryNoteLine(text, Modifier.width(320.dp), action = label, onAction = { opened = true })
                }
            }
        }
        val message = onNodeWithText(text).getUnclippedBoundsInRoot()
        val action = onNodeWithText(label)
        val bounds = action.getUnclippedBoundsInRoot()
        assertTrue(bounds.top >= message.bottom)
        assertTrue(bounds.right <= message.left + 320.dp)
        action.performClick()
        assertTrue(opened)
    }

    @Test
    fun short_settings_action_stays_next_to_the_note() = runComposeUiTest {
        val text = "위치 권한이 필요해요."
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                DiaryTheme(darkTheme = true) {
                    DiaryNoteLine(text, Modifier.width(320.dp), action = "설정 열기")
                }
            }
        }
        val message = onNodeWithText(text).getUnclippedBoundsInRoot()
        val action = onNodeWithText("설정 열기").getUnclippedBoundsInRoot()
        assertTrue(action.left >= message.right && action.top < message.bottom)
    }
}
