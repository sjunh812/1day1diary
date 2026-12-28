package org.sjhstudio.diary.feature.settings

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize
import org.sjhstudio.diary.core.widget.HomeScreenStyle
import org.sjhstudio.diary.core.widget.WidgetAdder

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetSettingsViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class Adder(override val canAdd: Boolean, private val shows: Boolean = true) : WidgetAdder {
        override val style = HomeScreenStyle.ANDROID
        val asked = mutableListOf<Pair<WidgetKind, WidgetSize>>()

        override suspend fun add(kind: WidgetKind, size: WidgetSize): Boolean {
            asked += kind to size
            return shows
        }
    }

    @Test
    fun the_chosen_widget_is_added_without_the_guide() {
        val adder = Adder(canAdd = true)
        val model = WidgetSettingsViewModel(adder)
        assertEquals(WidgetKind.TODAY, model.state.value.kind)

        model.select(WidgetKind.MONTH)
        model.add()

        assertEquals(listOf(WidgetKind.MONTH to WidgetSize.MEDIUM), adder.asked)
        assertFalse(model.state.value.showsGuide)
    }

    /** 고른 크기는 다른 위젯을 골라도 남음 */
    @Test
    fun the_chosen_size_is_added_and_kept_across_widgets() {
        val adder = Adder(canAdd = true)
        val model = WidgetSettingsViewModel(adder)

        model.selectSize(WidgetSize.SMALL)
        model.add()
        model.select(WidgetKind.MEMORY)
        model.add()

        assertEquals(listOf(WidgetKind.TODAY to WidgetSize.SMALL, WidgetKind.MEMORY to WidgetSize.SMALL), adder.asked)
    }

    /** 고른 크기가 없는 위젯은 중으로 추가 */
    @Test
    fun a_size_the_next_widget_lacks_becomes_medium() {
        val adder = Adder(canAdd = true)
        val model = WidgetSettingsViewModel(adder)

        model.select(WidgetKind.MONTH)
        model.selectSize(WidgetSize.LARGE)
        model.select(WidgetKind.TODAY)
        model.add()

        assertEquals(listOf(WidgetKind.TODAY to WidgetSize.MEDIUM), adder.asked)
    }

    @Test
    fun a_home_screen_that_cannot_add_shows_the_guide_without_asking() {
        val adder = Adder(canAdd = false)
        val model = WidgetSettingsViewModel(adder)

        model.add()

        assertEquals(emptyList(), adder.asked)
        assertTrue(model.state.value.showsGuide)

        model.closeGuide()
        assertFalse(model.state.value.showsGuide)
    }

    /** 지원한다던 홈 화면 앱이 창을 띄우지 않음 */
    @Test
    fun a_refused_request_shows_the_guide() {
        val model = WidgetSettingsViewModel(Adder(canAdd = true, shows = false))

        model.add()

        assertTrue(model.state.value.showsGuide)
    }
}
