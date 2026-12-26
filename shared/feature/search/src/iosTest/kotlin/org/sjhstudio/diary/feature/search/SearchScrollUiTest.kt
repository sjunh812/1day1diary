package org.sjhstudio.diary.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.SearchFilter
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeEntryRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.fakeEntryRow
import org.sjhstudio.diary.core.ui.loadFailedRetryLabel
import org.sjhstudio.diary.feature.search.resources.Res
import org.sjhstudio.diary.feature.search.resources.search_chip_period
import org.sjhstudio.diary.feature.search.resources.search_empty_title
import org.sjhstudio.diary.feature.search.resources.search_idle
import org.sjhstudio.diary.feature.search.resources.search_period_custom

private object NoFonts : FontInstaller {
    override fun installedPath(id: String): String? = null

    override fun install(id: String) = emptyFlow<FontInstallState>()
}

private object Unreadable : PagingSource<Int, EntryRow>() {
    override suspend fun load(params: LoadParams<Int>) = LoadResult.Error<Int, EntryRow>(IllegalStateException("읽지 못함"))

    override fun getRefreshKey(state: PagingState<Int, EntryRow>): Int? = null
}

/** 조건이 바뀌면 맨 위로, 상세에 다녀왔을 때는 보던 자리로 */
@OptIn(ExperimentalTestApi::class)
class SearchScrollUiTest {
    private val filter = SearchFilter(moods = setOf(Mood.GOOD))
    private lateinit var model: SearchViewModel

    /** 사진 조건을 켜면 앞 줄이 빠지고 끄면 돌아옴. 맨 위 줄이 달라짐 */
    private val entries =
        object : EntryRepository by FakeEntryRepository() {
            override fun search(filter: SearchFilter): Flow<PagingData<EntryRow>> {
                if (filter.hasPhoto && photosFail) return Pager(PagingConfig(ROWS)) { Unreadable }.flow
                val range = if (filter.hasPhoto) FIRST_WITH_PHOTO until ROWS else 0 until ROWS
                val rows = range.filter { filter.query in label(it) }.map { fakeEntryRow("e$it", DAY, label(it)) }
                val done = LoadState.NotLoading(endOfPaginationReached = true)
                return flowOf(PagingData.from(rows, LoadStates(refresh = done, prepend = before, append = done)))
            }
        }

    /** 앞쪽을 읽지 못한 때 */
    private var before: LoadState = LoadState.NotLoading(endOfPaginationReached = true)

    /** 사진 조건으로 읽지 못한 때 */
    private var photosFail = false

    private var retry = ""

    private fun label(index: Int) = "줄-$index-끝"

    @AfterTest
    fun tearDown() = stopKoin()

    private fun ComposeUiTest.search(initial: SearchFilter = filter, shown: () -> Boolean = { true }) {
        startKoin {
            modules(
                module {
                    viewModel { (initial: SearchFilter) ->
                        SearchViewModel(entries, initial, FakeSettingsRepository(), NoFonts, saved = SavedStateHandle()).also { model = it }
                    }
                }
            )
        }
        setContent {
            retry = loadFailedRetryLabel()
            val holder = rememberSaveableStateHolder()
            DiaryTheme(darkTheme = false) {
                Box(Modifier.size(400.dp, 800.dp)) {
                    if (shown()) holder.SaveableStateProvider("search") { SearchRoute(initial, null, {}, {}) }
                }
            }
        }
        if (initial.isEmpty) waitForIdle() else waitShown(0)
    }

    private fun ComposeUiTest.waitShown(index: Int) = waitUntil(timeoutMillis = TIMEOUT) {
        onAllNodes(hasText(label(index), substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.scrollFar(lastIndex: Int = ROWS) {
        // 조건 칩 줄도 스크롤돼 세로 목록만 고름
        onNode(
            hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        ).performScrollToIndex(lastIndex)
        waitShown(ROWS - 1)
    }

    @Test
    fun empty_search_requests_focus_only_on_first_entry() = runComposeUiTest {
        var visible by mutableStateOf(true)
        search(SearchFilter()) { visible }
        onNode(hasSetTextAction()).assertIsFocused()

        visible = false
        waitForIdle()
        visible = true
        waitForIdle()

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun opening_search_with_filters_does_not_request_focus() = runComposeUiTest {
        search()
        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun clearing_and_reloading_results_preserves_search_focus() = runComposeUiTest {
        val idle = getString(Res.string.search_idle)
        val empty = getString(Res.string.search_empty_title)
        search(SearchFilter())
        val field = onNode(hasSetTextAction())
        field.performTextReplacement("줄-")
        waitShown(0)
        field.assertIsFocused()
        scrollFar()

        field.performTextReplacement("없는 글")
        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText(empty)).fetchSemanticsNodes().isNotEmpty() }
        field.assertIsFocused()

        field.performTextReplacement("-1-")
        waitShown(1)
        field.assertIsFocused()

        field.performTextReplacement("")
        onNode(hasText(idle)).assertExists()
        field.assertIsFocused()
    }

    @Test
    fun a_narrower_filter_goes_to_the_top() = runComposeUiTest {
        search()
        scrollFar()

        model.togglePhoto()

        waitShown(FIRST_WITH_PHOTO)
    }

    /** 첫 줄이 뒤로 밀려도 그 줄을 따라가지 않고 맨 위로 */
    @Test
    fun a_wider_filter_goes_to_the_top() = runComposeUiTest {
        search()
        model.togglePhoto()
        waitShown(FIRST_WITH_PHOTO)
        scrollFar(ROWS - FIRST_WITH_PHOTO)

        model.togglePhoto()

        waitShown(0)
    }

    @Test
    fun coming_back_from_a_detail_stays_where_you_were() = runComposeUiTest {
        var visible by mutableStateOf(true)
        search { visible }
        scrollFar()

        visible = false
        waitForIdle()
        visible = true
        waitForIdle()

        waitShown(ROWS - 1)
        assertEquals(0, onAllNodes(hasText(label(0), substring = true)).fetchSemanticsNodes().size)
    }

    /** 앞쪽을 읽지 못하면 빈 자리로 두지 않고 다시 시도를 보임 */
    @Test
    fun a_failed_earlier_page_can_be_tried_again() = runComposeUiTest {
        before = LoadState.Error(IllegalStateException("읽지 못함"))
        search()

        onNode(hasText(retry)).assertExists()
    }

    /** 새 조건으로 읽지 못하면 앞 조건의 결과를 그대로 두지 않음 */
    @Test
    fun results_of_the_last_filter_do_not_stay_when_the_new_one_fails() = runComposeUiTest {
        search()
        photosFail = true

        model.togglePhoto()

        waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText(retry)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, onAllNodes(hasText(label(0), substring = true)).fetchSemanticsNodes().size)
    }

    @Test
    fun custom_period_stays_open_when_search_is_restored() = runComposeUiTest {
        val period = getString(Res.string.search_chip_period)
        val custom = getString(Res.string.search_period_custom)
        var visible by mutableStateOf(true)
        search { visible }

        onNode(hasText(period) and hasClickAction()).performClick()
        onNode(hasText(custom) and hasClickAction()).performClick()
        val title = hasText(custom) and !hasClickAction()
        onNode(title).assertExists()

        visible = false
        waitForIdle()
        visible = true
        waitForIdle()
        onNode(title).assertExists()
    }

    private companion object {
        const val ROWS = 40
        const val FIRST_WITH_PHOTO = 10
        const val TIMEOUT = 5_000L
        val DAY = LocalDate(2026, 11, 1)
    }
}
