package org.sjhstudio.diary.feature.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryEmptyArea
import org.sjhstudio.diary.core.designsystem.component.DiaryEmptyState
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassChip
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconButton
import org.sjhstudio.diary.core.designsystem.component.DiaryGlassIconChip
import org.sjhstudio.diary.core.designsystem.component.DiaryMonthHeader
import org.sjhstudio.diary.core.designsystem.component.DiaryNotice
import org.sjhstudio.diary.core.designsystem.component.DiaryPageEdge
import org.sjhstudio.diary.core.designsystem.component.DiaryPageScaffold
import org.sjhstudio.diary.core.designsystem.component.DiarySearchField
import org.sjhstudio.diary.core.designsystem.component.diaryPress
import org.sjhstudio.diary.core.designsystem.component.diarySelectedFill
import org.sjhstudio.diary.core.designsystem.component.glassContentLayer
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.DateRange
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.SearchFilter
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.ui.DiaryEntryLine
import org.sjhstudio.diary.core.ui.DiaryRangeDone
import org.sjhstudio.diary.core.ui.DiaryRangePicker
import org.sjhstudio.diary.core.ui.LoadFailed
import org.sjhstudio.diary.core.ui.SkeletonEntryRows
import org.sjhstudio.diary.core.ui.diaryPreviewTextStyle
import org.sjhstudio.diary.core.ui.entryMarks
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.loadMoreFailed
import org.sjhstudio.diary.core.ui.monthHeader
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberDiaryRangeDraft
import org.sjhstudio.diary.core.ui.rememberFileFontFamily
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.rememberToday
import org.sjhstudio.diary.core.ui.weatherName
import org.sjhstudio.diary.feature.search.resources.Res
import org.sjhstudio.diary.feature.search.resources.search_back
import org.sjhstudio.diary.feature.search.resources.search_chip_favorite
import org.sjhstudio.diary.feature.search.resources.search_chip_mood
import org.sjhstudio.diary.feature.search.resources.search_chip_more
import org.sjhstudio.diary.feature.search.resources.search_chip_period
import org.sjhstudio.diary.feature.search.resources.search_chip_photo
import org.sjhstudio.diary.feature.search.resources.search_chip_weather
import org.sjhstudio.diary.feature.search.resources.search_clear
import org.sjhstudio.diary.feature.search.resources.search_clear_conditions
import org.sjhstudio.diary.feature.search.resources.search_empty_body
import org.sjhstudio.diary.feature.search.resources.search_empty_title
import org.sjhstudio.diary.feature.search.resources.search_hint
import org.sjhstudio.diary.feature.search.resources.search_idle
import org.sjhstudio.diary.feature.search.resources.search_period_custom
import org.sjhstudio.diary.feature.search.resources.search_result_count

private val SheetSaver = Saver<SheetRequest?, String>(save = { it?.name }, restore = SheetRequest::valueOf)

/** 조건을 바꾼 뒤 결과가 자리 잡을 때까지 맨 위를 지키는 시간. 그 뒤로는 사용자 스크롤을 따름 */
private const val RESULTS_SETTLE_MILLIS = 1_000L

/**
 * 찾기(Figma "찾기 (S1-a)"). 넓은 화면에서는 왼쪽 칸, 고른 줄은 [selectedId]
 * 조건 없이 들어오면 입력 칸에 바로 포커스
 */
@Composable
fun SearchRoute(initial: SearchFilter, selectedId: String?, onBack: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val viewModel = koinViewModel<SearchViewModel> { parametersOf(initial) }
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.period.collectAsStateWithLifecycle()
    val period = selectedPeriod?.displayedAs(filter.period, rememberToday())
    val results = viewModel.results.collectAsLazyPagingItems()
    val look by viewModel.look.collectAsStateWithLifecycle()
    val family = rememberFileFontFamily(look.fontPath)
    var sheet by rememberSaveable(stateSaver = SheetSaver) { mutableStateOf<SheetRequest?>(null) }
    val list = rememberLazyListState()
    // 상세에서 돌아올 때는 현재 조건과 보던 자리를 그대로 사용
    var listedFilter by remember { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (filter == listedFilter) return@LaunchedEffect
        listedFilter = filter
        // 찾기는 잠깐 멈춘 뒤 돌아 결과가 늦게 옴
        // 목록이 보던 줄을 따라가려 해 새 결과가 와도 맨 위로 되돌림
        withTimeoutOrNull(RESULTS_SETTLE_MILLIS) {
            snapshotFlow { results.itemCount to results.itemCount.takeIf { it > 0 }?.let { results.peek(0)?.row?.id } }
                .collect { list.scrollToItem(0) }
        }
    }
    // 긴 검색어와 편집 기록이 화면 저장 상태에 중복되지 않도록 화면 모델에서만 복원
    val query = remember { TextFieldState(filter.query) }
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.collect(viewModel::setQuery) }
    val focus = remember { FocusRequester() }
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused && initial.isEmpty) {
            // 검색창을 먼저 그리고 키보드 요청은 다음 프레임으로 분리
            withFrameNanos {}
            focus.requestFocus()
        }
        focused = true
    }
    SearchScreen(
        filter = filter,
        period = period,
        results = results,
        selectedId = selectedId,
        previewStyle = diaryPreviewTextStyle(look.font, look.size) { family },
        list = list,
        query = query,
        focus = focus,
        onBack = onBack,
        onOpen = {
            viewModel.opened()
            onOpen(it)
        },
        onSheet = { sheet = it },
        sheetOpen = { sheet != null },
        onPhoto = viewModel::togglePhoto,
        onFavorites = viewModel::toggleFavorites,
        onClear = viewModel::clearConditions,
        modifier = modifier
    )
    when (sheet) {
        SheetRequest.Mood -> MoodSheet(filter.moods, viewModel::setMoods) { sheet = null }

        SheetRequest.Weather -> WeatherSheet(filter.weathers, viewModel::setWeathers) { sheet = null }

        SheetRequest.Period ->
            PeriodSheet(
                selected = period,
                range = filter.period,
                onPick = viewModel::setPeriod,
                onDone = viewModel::setCustomPeriod,
                onDismiss = { sheet = null }
            )

        null -> Unit
    }
}

@Composable
private fun PeriodSheet(
    selected: SearchPeriod?,
    range: DateRange?,
    onPick: (SearchPeriod?) -> Unit,
    onDone: (DateRange) -> Unit,
    onDismiss: () -> Unit
) {
    var custom by rememberSaveable { mutableStateOf(false) }
    // 유리 바탕은 한 번만 배치하고 달력만 부드럽게 나타냄
    val reveal = animateFloatAsState(
        targetValue = if (custom) 1f else 0f,
        animationSpec = tween(DiaryMotion.QUICK_MILLIS, easing = DiaryMotion.decelerate)
    )
    val appear = if (rememberReduceMotion()) Modifier else Modifier.graphicsLayer { alpha = reveal.value }
    val today = rememberToday()
    val draft = rememberDiaryRangeDraft(range, today)
    val title = if (custom) Res.string.search_period_custom else Res.string.search_chip_period
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(title),
        listContent = !custom,
        actions = if (custom) {
            {
                DiaryRangeDone(
                    draft,
                    onDone = {
                        onDone(it)
                        close()
                    },
                    modifier = appear
                )
            }
        } else {
            null
        }
    ) {
        if (custom) {
            DiaryRangePicker(draft, today, appear)
        } else {
            PeriodChoices(
                selected = selected,
                customRange = range?.takeIf { selected == SearchPeriod.Custom }?.let { rangeLabel(it, today) },
                onPick = {
                    onPick(it)
                    close()
                },
                onCustom = { custom = true }
            )
        }
    }
}

@Composable
internal fun SearchScreen(
    filter: SearchFilter,
    period: SearchPeriod?,
    results: LazyPagingItems<SearchHit>,
    selectedId: String?,
    previewStyle: TextStyle,
    list: LazyListState,
    query: TextFieldState,
    focus: FocusRequester,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onSheet: (SheetRequest) -> Unit,
    onPhoto: () -> Unit,
    onFavorites: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    sheetOpen: () -> Boolean = { false }
) {
    // 안내 문구와 로딩 화면은 검색창 아래에 고정. 결과 목록만 바 뒤로 스크롤
    // 새 조건으로 읽다 실패하면 앞 결과가 남아 있어도 결과로 보지 않음
    val hasResults by remember(results) { derivedStateOf { results.itemCount > 0 && results.loadState.refresh !is LoadState.Error } }
    DiaryPageScaffold(
        contentBehindBar = !filter.isEmpty && hasResults,
        bar = {
            // 칩 아래 안쪽 여백을 검색창과 칩 사이와 같은 12로. 칩의 누르는 곳이 이미 6을 차지함
            Column(
                Modifier.glassContentLayer(
                    sheetOpen
                ).widthIn(max = DiaryWriteSize.bodyMax).fillMaxWidth().padding(bottom = DiarySpacing.x1_5)
            ) {
                Row(
                    Modifier
                        .heightIn(min = DiarySpacing.x14)
                        // 유리는 누르는 곳 48보다 2씩 안쪽이라 그만큼 당겨 화면 여백에 맞춤
                        .padding(start = LocalScreenGutter.current - DiarySpacing.x0_5, end = LocalScreenGutter.current),
                    horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2_5),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DiaryGlassIconButton(DiaryIcons.ChevronLeft, stringResource(Res.string.search_back), onBack)
                    DiarySearchField(
                        state = query,
                        hint = stringResource(Res.string.search_hint),
                        clearLabel = stringResource(Res.string.search_clear),
                        modifier = Modifier.weight(1f).focusRequester(focus)
                    )
                }
                FilterChips(filter, period, onSheet, onPhoto, onFavorites, onClear)
            }
        },
        modifier = modifier
    ) { bar ->
        // 칩과 첫 내용 사이 16. 바 안쪽 여백이 12를 차지함
        val top = bar + DiarySpacing.x1
        Box(Modifier.imePadding().widthIn(max = DiaryWriteSize.bodyMax).fillMaxSize()) {
            // 없는 글자를 이어 칠 때 스켈레톤이 깜빡이지 않게, 없었으면 다 읽을 때까지 없음 유지
            val refresh = results.loadState.refresh
            var wasEmpty by remember { mutableStateOf(false) }
            LaunchedEffect(refresh, filter.isEmpty) {
                if (filter.isEmpty) {
                    wasEmpty = false
                } else if (refresh is LoadState.NotLoading) {
                    wasEmpty = results.itemCount == 0
                }
            }
            when {
                filter.isEmpty ->
                    DiaryNotice(
                        stringResource(Res.string.search_idle),
                        Modifier.padding(top = top).padding(horizontal = LocalScreenGutter.current),
                        icon = DiaryIcons.Search
                    )

                hasResults -> Results(results, selectedId, previewStyle, list, top, onOpen)

                refresh is LoadState.Error -> Box(Modifier.padding(top = top)) { LoadFailed(results::retry) }

                refresh is LoadState.NotLoading || wasEmpty -> Box(Modifier.padding(top = top)) { Empty() }

                else -> SkeletonEntryRows(Modifier.padding(top = top))
            }
        }
    }
}

private fun <T> chipMotion() = tween<T>(DiaryMotion.QUICK_MILLIS, easing = DiaryMotion.decelerate)

/** [SearchScreen]이 여는 시트 */
internal enum class SheetRequest { Mood, Weather, Period }

@Composable
private fun FilterChips(
    filter: SearchFilter,
    period: SearchPeriod?,
    onSheet: (SheetRequest) -> Unit,
    onPhoto: () -> Unit,
    onFavorites: () -> Unit,
    onClear: () -> Unit
) {
    val gutter = LocalScreenGutter.current
    val reduceMotion = rememberReduceMotion()
    LazyRow(
        Modifier.fillMaxWidth(),
        // 초기화 칩 자리는 접혀 있어도 칩 사이 간격을 받음. 그만큼 앞 여백에서 뺌
        // 입력창 줄과 칩 터치 영역의 남는 높이가 있어 위는 4만 둠. 보이는 간격 16
        contentPadding = PaddingValues(start = gutter - DiarySpacing.x2, end = gutter, top = DiarySpacing.x1),
        horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2)
    ) {
        // 조건이 있을 때만 맨 앞에 펼침. 끝에 두면 칩이 많을 때 밀어야 보임(eBay Playbook 칩 가로 스크롤)
        // 자리를 늘 두고 키로 잡음. 줄은 보이는 첫 칩 기준으로 섬
        // 맨 앞이면 펼쳐져 보이고, 밀어 둔 줄은 누른 칩이 제자리
        item(key = "clear") {
            AnimatedVisibility(
                visible = filter.hasConditions,
                enter = if (reduceMotion) EnterTransition.None else fadeIn(chipMotion()) + expandHorizontally(chipMotion()),
                exit = if (reduceMotion) ExitTransition.None else fadeOut(chipMotion()) + shrinkHorizontally(chipMotion())
            ) {
                DiaryGlassIconChip(
                    DiaryIcons.Reset,
                    stringResource(Res.string.search_clear_conditions),
                    onClear,
                    Modifier.padding(start = DiarySpacing.x2)
                )
            }
        }
        item(key = "mood") {
            DiaryGlassChip(
                // 고른 기분을 칩에 씀. 기간 칩처럼 무엇으로 걸렀는지 시트를 열지 않고 보이게
                chosenLabel(Mood.ordered.filter { it in filter.moods }.map { moodName(it) }) ?: stringResource(Res.string.search_chip_mood),
                filter.moods.isNotEmpty(),
                { onSheet(SheetRequest.Mood) },
                leadingIcon = DiaryIcons.Smile,
                trailingIcon = DiaryIcons.ChevronDown
            )
        }
        item(key = "weather") {
            DiaryGlassChip(
                chosenLabel(Weather.entries.filter { it in filter.weathers }.map { weatherName(it) })
                    ?: stringResource(Res.string.search_chip_weather),
                filter.weathers.isNotEmpty(),
                { onSheet(SheetRequest.Weather) },
                leadingIcon = DiaryIcons.WeatherSunny,
                trailingIcon = DiaryIcons.ChevronDown
            )
        }
        item(key = "period") {
            DiaryGlassChip(
                // 직접 선택했으면 "직접 선택" 대신 그 기간을 칩에 씀(돌아보기에서 넘어와도 무엇으로 걸렀는지 보이게)
                filter.period?.takeIf { period == SearchPeriod.Custom }?.let { rangeLabel(it, rememberToday()) }
                    ?: period?.let { periodLabel(it) }
                    ?: stringResource(Res.string.search_chip_period),
                period != null,
                { onSheet(SheetRequest.Period) },
                leadingIcon = DiaryIcons.TabCalendar,
                trailingIcon = DiaryIcons.ChevronDown
            )
        }
        item(key = "photo") {
            DiaryGlassChip(stringResource(Res.string.search_chip_photo), filter.hasPhoto, onPhoto, leadingIcon = DiaryIcons.Image)
        }
        item(key = "favorite") {
            DiaryGlassChip(
                stringResource(Res.string.search_chip_favorite),
                filter.favoritesOnly,
                onFavorites,
                leadingIcon = DiaryIcons.StarOutline
            )
        }
    }
}

@Composable
private fun Empty() {
    DiaryEmptyArea {
        DiaryEmptyState(
            DiaryIcons.Search,
            stringResource(Res.string.search_empty_title),
            description = stringResource(Res.string.search_empty_body)
        )
    }
}

/** 달이 바뀌면 달 머리를 넣음. 결과는 최신순 */
@Composable
private fun Results(
    rows: LazyPagingItems<SearchHit>,
    selectedId: String?,
    previewStyle: TextStyle,
    list: LazyListState,
    top: Dp,
    onOpen: (String) -> Unit
) {
    val colors = DiaryTheme.colors
    val dates = rememberDiaryDateFormat()
    val today = rememberToday()
    // 마지막 줄이 시스템 내비게이션에 가리지 않게 아래 여백
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + DiarySpacing.x6
    DiaryPageEdge(list)
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(top = top, bottom = bottom)) {
        item {
            BasicText(
                pluralStringResource(Res.plurals.search_result_count, rows.itemCount, rows.itemCount.grouped()),
                modifier = Modifier.padding(horizontal = LocalScreenGutter.current, vertical = DiarySpacing.x1),
                style = DiaryTheme.typography.captionStrong.copy(color = colors.textSecondary)
            )
        }
        loadMoreFailed(rows.loadState.prepend is LoadState.Error, rows::retry, "prepend_failed")
        items(count = rows.itemCount, key = rows.itemKey { it.row.id }, contentType = { "entry" }) { index ->
            // 아직 읽지 않은 줄은 자리만 잡음. 앞 줄은 읽기를 부르지 않게 엿보기만
            val hit = rows[index]
            if (hit == null) {
                Spacer(Modifier.fillMaxWidth().height(DiarySpacing.x14 + DiarySpacing.x14))
                return@items
            }
            val row = hit.row
            val previous = if (index > 0) rows.peek(index - 1)?.row else null
            val (newMonth, newDay) = entryMarks(index, row, previous)
            Column {
                if (newMonth) DiaryMonthHeader(dates.monthHeader(row.date, today.year, previous?.date))
                val interaction = remember { MutableInteractionSource() }
                DiaryEntryLine(
                    row = row,
                    dates = dates,
                    showDate = newDay,
                    dividerAbove = index > 0 && !newMonth,
                    previewStyle = previewStyle,
                    highlight = hit.query,
                    modifier =
                        Modifier
                            .diaryPress(interaction, colors.textPrimary, DiaryShapes.r12)
                            .diarySelectedFill(row.id == selectedId, colors.canvas)
                            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onOpen(row.id) }
                )
            }
        }
        loadMoreFailed(rows.loadState.append is LoadState.Error, rows::retry)
    }
}

/** 고른 것이 하나면 그 이름, 여럿이면 "좋음 외 1"처럼. 아무것도 고르지 않았으면 null */
@Composable
private fun chosenLabel(names: List<String>): String? = when (names.size) {
    0 -> null
    1 -> names.first()
    else -> stringResource(Res.string.search_chip_more, names.first(), names.size - 1)
}
