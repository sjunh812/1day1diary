package org.sjhstudio.diary.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.cellsSpeech
import org.sjhstudio.diary.core.widget.rememberWidgetSample
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.widget_add
import org.sjhstudio.diary.feature.settings.resources.widget_guide
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_17_2
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_2
import org.sjhstudio.diary.feature.settings.resources.widget_guide_ios_3
import org.sjhstudio.diary.feature.settings.resources.widget_month
import org.sjhstudio.diary.feature.settings.resources.widget_month_body

// 설정의 위젯 화면: 고르면 설명이 바뀌고, 추가할 수 없는 홈 화면에는 방법을 보임
@OptIn(ExperimentalTestApi::class)
class WidgetSettingsUiTest {
    @Test
    fun choosing_a_widget_changes_the_description() = runComposeUiTest {
        var month = ""
        var body = ""
        var state by mutableStateOf(WidgetSettingsUiState(HomeScreenStyle.ANDROID, canAdd = true))
        setContent {
            month = stringResource(Res.string.widget_month)
            body = stringResource(Res.string.widget_month_body)
            DiaryTheme(darkTheme = false) {
                WidgetSettingsScreen(state, rememberWidgetSample(), { state = state.copy(kind = it) }, {}, {}, {}, {})
            }
        }
        onAllNodesWithText(body).assertCountEquals(0)

        onNode(isSelectable() and hasText(month)).performScrollTo().performClick()

        onNode(isSelectable() and hasText(month)).assertIsSelected()
        onNodeWithText(body, substring = true).assertExists()
        assertEquals(WidgetKind.MONTH, state.kind)
    }

    @Test
    fun a_phone_that_cannot_add_offers_the_guide_even_with_the_largest_text() = runComposeUiTest {
        var add = ""
        var guide = ""
        var lastStep = ""
        var state by mutableStateOf(WidgetSettingsUiState(HomeScreenStyle.IOS, canAdd = false))
        setContent {
            add = stringResource(Res.string.widget_add)
            guide = stringResource(Res.string.widget_guide)
            lastStep = stringResource(Res.string.widget_guide_ios_3)
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                DiaryTheme(darkTheme = false) {
                    WidgetSettingsScreen(state, rememberWidgetSample(), {}, {}, { state = state.copy(showsGuide = true) }, {}, {})
                }
            }
        }
        onAllNodesWithText(add).assertCountEquals(0)

        onNodeWithText(guide).performClick()

        onNodeWithText(lastStep).performScrollTo().assertIsDisplayed()
    }

    /** iOS 17에는 편집 메뉴가 없어 다른 버튼을 안내 */
    @Test
    fun ios_17_is_guided_to_the_button_it_has() = runComposeUiTest {
        var editMenu = ""
        var addButton = ""
        setContent {
            editMenu = stringResource(Res.string.widget_guide_ios_2)
            addButton = stringResource(Res.string.widget_guide_ios_17_2)
            DiaryTheme(darkTheme = false) { WidgetGuideSheet(HomeScreenStyle.IOS_17) {} }
        }

        onNodeWithText(addButton).assertIsDisplayed()
        onAllNodesWithText(editMenu).assertCountEquals(0)
    }

    /** 추가할 수 있는 홈 화면에서만 크기를 고름. 추가할 수 없으면 크기도 운영체제 화면에서 고름 */
    @Test
    fun the_size_is_chosen_only_where_the_app_can_add() = runComposeUiTest {
        var small = ""
        var medium = ""
        var state by mutableStateOf(WidgetSettingsUiState(HomeScreenStyle.ANDROID, canAdd = true))
        setContent {
            small = WidgetSize.SMALL.cellsSpeech()
            medium = WidgetSize.MEDIUM.cellsSpeech()
            DiaryTheme(darkTheme = false) {
                WidgetSettingsScreen(state, rememberWidgetSample(), {}, { state = state.copy(size = it) }, {}, {}, {})
            }
        }
        onNode(isSelectable() and hasContentDescription(medium)).assertIsSelected()

        onNode(isSelectable() and hasContentDescription(small)).performScrollTo().performClick()

        onNode(isSelectable() and hasContentDescription(small)).assertIsSelected()
        assertEquals(WidgetSize.SMALL, state.size)

        state = state.copy(canAdd = false)
        waitForIdle()
        onAllNodesWithContentDescription(small).assertCountEquals(0)
    }

    /** 가로 태블릿에서도 크기 고르기가 버튼에 가리지 않음 */
    @Test
    fun a_low_wide_screen_shows_everything_without_scrolling() = runComposeUiTest {
        val heights = listOf(760.dp, 800.dp, 834.dp, 1024.dp)
        var height by mutableStateOf(heights.first())
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                DiaryTheme(darkTheme = false) {
                    Box(Modifier.requiredSize(836.dp, height)) {
                        WidgetSettingsScreen(WidgetSettingsUiState(HomeScreenStyle.ANDROID, canAdd = true), rememberWidgetSample(), {
                        }, {}, {}, {}, {})
                    }
                }
            }
        }
        for (shown in heights) {
            height = shown
            waitForIdle()
            val scroll = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNode()
            assertEquals(0f, scroll.config[SemanticsProperties.VerticalScrollAxisRange].maxValue(), "$shown")
        }
    }
}
