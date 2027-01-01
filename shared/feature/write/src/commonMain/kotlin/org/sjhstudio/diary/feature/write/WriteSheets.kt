package org.sjhstudio.diary.feature.write

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.data.autofill.AutoFillFailure
import org.sjhstudio.diary.core.designsystem.component.DiaryActionDivider
import org.sjhstudio.diary.core.designsystem.component.DiaryBottomSheet
import org.sjhstudio.diary.core.designsystem.component.DiaryButton
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonKind
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonPair
import org.sjhstudio.diary.core.designsystem.component.DiaryButtonSize
import org.sjhstudio.diary.core.designsystem.component.DiaryChip
import org.sjhstudio.diary.core.designsystem.component.DiaryChipLabel
import org.sjhstudio.diary.core.designsystem.component.DiaryLoadingDots
import org.sjhstudio.diary.core.designsystem.component.DiaryNoteLine
import org.sjhstudio.diary.core.designsystem.component.DiarySheetButton
import org.sjhstudio.diary.core.designsystem.component.DiarySheetTextButton
import org.sjhstudio.diary.core.designsystem.component.DiaryTimeWheel
import org.sjhstudio.diary.core.designsystem.component.PasteMenu
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.component.SteadyMenu
import org.sjhstudio.diary.core.designsystem.component.fieldName
import org.sjhstudio.diary.core.designsystem.component.fitsWords
import org.sjhstudio.diary.core.designsystem.component.keepFirst
import org.sjhstudio.diary.core.designsystem.icon.DiaryIcons
import org.sjhstudio.diary.core.designsystem.theme.DiaryMotion
import org.sjhstudio.diary.core.designsystem.theme.DiaryShapes
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.model.currentDate
import org.sjhstudio.diary.core.model.takeWhole
import org.sjhstudio.diary.core.platform.PlaceLookup
import org.sjhstudio.diary.core.ui.DaySaver
import org.sjhstudio.diary.core.ui.DiaryMonthBody
import org.sjhstudio.diary.core.ui.DiaryMonthDays
import org.sjhstudio.diary.core.ui.DiaryMonthHeader
import org.sjhstudio.diary.core.ui.DiaryMoodGrid
import org.sjhstudio.diary.core.ui.DiaryWeatherGrid
import org.sjhstudio.diary.core.ui.MonthSaver
import org.sjhstudio.diary.core.ui.diaryLastMonth
import org.sjhstudio.diary.core.ui.moodName
import org.sjhstudio.diary.core.ui.photoCount
import org.sjhstudio.diary.core.ui.rememberDiaryDateFormat
import org.sjhstudio.diary.core.ui.rememberDiaryMonthPicker
import org.sjhstudio.diary.core.ui.rememberReduceMotion
import org.sjhstudio.diary.core.ui.withPlainBoxes
import org.sjhstudio.diary.feature.write.resources.Res
import org.sjhstudio.diary.feature.write.resources.write_auto_offline
import org.sjhstudio.diary.feature.write.resources.write_discard
import org.sjhstudio.diary.feature.write.resources.write_done
import org.sjhstudio.diary.feature.write.resources.write_mood_body
import org.sjhstudio.diary.feature.write.resources.write_mood_title
import org.sjhstudio.diary.feature.write.resources.write_new_entry
import org.sjhstudio.diary.feature.write.resources.write_none
import org.sjhstudio.diary.feature.write.resources.write_place
import org.sjhstudio.diary.feature.write.resources.write_place_body
import org.sjhstudio.diary.feature.write.resources.write_place_current
import org.sjhstudio.diary.feature.write.resources.write_place_current_short
import org.sjhstudio.diary.feature.write.resources.write_place_denied
import org.sjhstudio.diary.feature.write.resources.write_place_fetching
import org.sjhstudio.diary.feature.write.resources.write_place_finding
import org.sjhstudio.diary.feature.write.resources.write_place_hint
import org.sjhstudio.diary.feature.write.resources.write_place_not_found
import org.sjhstudio.diary.feature.write.resources.write_place_off
import org.sjhstudio.diary.feature.write.resources.write_place_recent
import org.sjhstudio.diary.feature.write.resources.write_place_settings
import org.sjhstudio.diary.feature.write.resources.write_resume_body
import org.sjhstudio.diary.feature.write.resources.write_resume_continue
import org.sjhstudio.diary.feature.write.resources.write_resume_mood
import org.sjhstudio.diary.feature.write.resources.write_resume_title
import org.sjhstudio.diary.feature.write.resources.write_time
import org.sjhstudio.diary.feature.write.resources.write_weather_body
import org.sjhstudio.diary.feature.write.resources.write_weather_title

/** 같은 칸을 다시 누르면 풀림 */
@Composable
internal fun MoodGrid(selected: Mood?, onSelect: (Mood) -> Unit, modifier: Modifier = Modifier) {
    DiaryMoodGrid({ it == selected }, onSelect, modifier, popOnSelect = true)
}

@Composable
internal fun WeatherGrid(selected: Weather?, onSelect: (Weather) -> Unit, modifier: Modifier = Modifier) {
    DiaryWeatherGrid({ it == selected }, onSelect, modifier)
}

/** 이미 고른 값을 지우는 버튼. 고르기 전에는 할 일이 없어 두지 않음 */
@Composable
private fun ClearButton(onClick: () -> Unit) {
    DiarySheetTextButton(stringResource(Res.string.write_none), onClick, Modifier.fillMaxWidth(), DiaryButtonKind.QuietText)
}

/**
 * 기분 칩에서 여는 시트. 날씨는 날씨 칩에서 따로 고름
 * 하나만 고르는 시트라 누르면 바로 들어가고 닫힘. 완료를 한 번 더 누르게 하지 않음
 */
@Composable
internal fun MoodSheet(mood: Mood?, onMood: (Mood) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    // 한 번 고르면 시트가 닫히는 중. 그사이 또 눌러 같은 기분이 풀리지 않게 받지 않음
    var closing by remember { mutableStateOf(false) }
    // 고르는 순간 지우기 버튼이 생기면 닫히기 전에 시트가 한 번 커짐. 연 때의 값으로 둠
    val clearable = remember { mood != null }
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.write_mood_title),
        description = stringResource(Res.string.write_mood_body),
        actions = if (clearable) {
            {
                ClearButton {
                    onClear()
                    close()
                }
            }
        } else {
            null
        }
    ) {
        MoodGrid(mood, { picked ->
            if (!closing) {
                closing = true
                onMood(picked)
                // 칸이 커지는 순간을 본 뒤 닫음
                scope.launch {
                    delay(DiaryMotion.EXIT_MILLIS.toLong())
                    this@DiaryBottomSheet.close()
                }
            }
        })
    }
}

/** 날씨 칩에서 여는 시트. [autoLine]은 칩 아래 자동 입력 한 줄(가져오는 중·자동으로 넣은 값·못 가져온 까닭) */
@Composable
internal fun WeatherSheet(
    weather: Weather?,
    autoLine: @Composable () -> Unit,
    onWeather: (Weather) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    // 고르는 순간 지우기 버튼이 생기면 닫히며 시트가 한 번 커짐. 연 때의 값으로 둠
    val clearable = remember { weather != null }
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.write_weather_title),
        description = stringResource(Res.string.write_weather_body),
        actions = if (clearable) {
            {
                ClearButton {
                    onClear()
                    close()
                }
            }
        } else {
            null
        }
    ) {
        WeatherGrid(weather, { picked ->
            onWeather(picked)
            close()
        })
        autoLine()
    }
}

@Composable
internal fun PlaceSheet(
    initial: String,
    recent: List<String>,
    locating: PlaceLocating,
    /** [내 위치 가져오기]로 찾은 이름. 찾을 때마다 한 번 와서 입력 칸에 넣음 */
    found: Flow<String>,
    /** 자동 입력 장소 칸. 받는 중이면 입력 칸이 "현재 위치를 찾고 있어요"로 바뀜 */
    auto: AutoSlot,
    /** 일기의 지금 장소. 시트를 연 채로 자동 입력이 채우면 손대지 않은 입력 칸에 넣음 */
    autoName: String,
    onType: () -> Unit,
    onLocate: () -> Unit,
    location: LocationFix,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val text = rememberTextFieldState(initial)
    var typed by rememberSaveable { mutableStateOf(false) }
    val typedFirst by rememberUpdatedState(onType)
    // 사용자가 친 글만 거침. 찾은 이름과 자동 입력은 지나지 않음
    val input =
        remember {
            InputTransformation {
                if (!typed) {
                    typed = true
                    typedFirst()
                }
            }.then(InputTransformation.keepFirst(MAX_PLACE))
        }
    // 찾은 이름은 입력 칸에 넣어 고칠 수 있게 둠
    // 완료를 눌러야 일기에 들어감
    LaunchedEffect(found) { found.collect { text.setTextAndPlaceCursorAtEnd(it.takeWhole(MAX_PLACE)) } }
    // 시트를 연 채로 자동 입력이 장소를 넣으면 손대지 않은 입력 칸에도 보임
    LaunchedEffect(autoName) {
        if (!typed && text.text.isEmpty() && autoName.isNotEmpty()) text.setTextAndPlaceCursorAtEnd(autoName)
    }
    val autoFinding = auto == AutoSlot.Finding && locating == PlaceLocating.Idle
    val finish: (String) -> Unit = {
        onDone(it)
        onDismiss()
    }
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.write_place),
        description = stringResource(Res.string.write_place_body),
        actions = {
            DiarySheetButton(stringResource(Res.string.write_done), { finish(text.text.toString()) })
            if (initial.isNotEmpty()) ClearButton { finish("") }
        }
    ) {
        Column {
            PlaceField(
                text,
                finding = locating == PlaceLocating.Asking || locating == PlaceLocating.Finding || autoFinding,
                findingText = stringResource(if (autoFinding) Res.string.write_place_fetching else Res.string.write_place_finding),
                input = input,
                onLocate = onLocate
            )
            // 내 위치를 누르면 그 결과가, 아니면 자동 입력의 까닭이 칸 아래에 붙음
            if (locating ==
                PlaceLocating.Idle
            ) {
                AutoPlaceResult(auto, location)
            } else {
                PlaceResult((locating as? PlaceLocating.Done)?.result, location.openSettings)
            }
        }
        // 전에 쓴 곳은 한 번에 고름
        // 적는 글자에 맞는 곳만 남김
        val current = text.text.toString()
        val typedText = current.trim()
        PlaceChips(
            stringResource(Res.string.write_place_recent),
            recent.filter {
                it.contains(typedText, ignoreCase = true) && it != current
            },
            finish
        )
    }
}

/**
 * 장소를 적는 칸
 * 직접 적기와 내 위치 가져오기는 같은 값을 채우는 일이라 한 칸에 둠
 * 위치는 누를 때만 읽음
 */
@Composable
private fun PlaceField(text: TextFieldState, finding: Boolean, findingText: String, input: InputTransformation, onLocate: () -> Unit) {
    val colors = DiaryTheme.colors
    val style = DiaryTheme.typography.body
    val hint = stringResource(Res.string.write_place_hint)
    val name = stringResource(Res.string.write_place)
    PlaceFieldLayout(
        hint,
        style,
        Modifier
            .fillMaxWidth()
            .heightIn(min = DiarySpacing.minTouchTarget)
            .clip(DiaryShapes.r12)
            .background(colors.sheetPanel)
            .padding(start = DiarySpacing.x4, end = DiarySpacing.x2)
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            if (text.text.isEmpty()) BasicText(if (finding) findingText else hint, style = style.copy(color = colors.placeholder))
            PasteMenu { menu ->
                BasicTextField(
                    state = text,
                    modifier = Modifier.fillMaxWidth().fieldName(name) { text.text.isEmpty() }.then(menu),
                    inputTransformation = input,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = style.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accentIcon),
                    decorator = { SteadyMenu(it) }
                )
            }
        }
        val description = stringResource(Res.string.write_place_current)
        DiaryButton(
            stringResource(Res.string.write_place_current_short),
            onLocate,
            Modifier.semantics { contentDescription = description },
            size = DiaryButtonSize.Small,
            kind = DiaryButtonKind.Weak,
            leadingIcon = DiaryIcons.Locate
        )
        if (finding) {
            Box(
                Modifier.padding(horizontal = DiarySpacing.x3).semantics { contentDescription = findingText },
                contentAlignment = Alignment.Center
            ) {
                DiaryLoadingDots(colors.textSecondary)
            }
        }
    }
}

/**
 * [content]는 적는 곳, 버튼, 찾는 동안의 점 순서. 점이 있으면 버튼 자리에 점을 놓음
 * [hint]가 버튼 옆 한 줄에 안 들어가면 버튼을 아랫줄로 내려 적을 자리를 남김
 * 찾는 동안에도 버튼 폭으로 재어 칸 높이가 바뀌지 않음
 */
@Composable
private fun PlaceFieldLayout(hint: String, style: TextStyle, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    Layout(content, modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val gap = DiarySpacing.x2.roundToPx()
        val button = measurables[1].measure(loose)
        val end = measurables.getOrNull(2)?.measure(loose) ?: button
        val below = !measurer.fitsWords(hint, style, width - button.width - gap, maxLines = 1, layoutDirection)
        val field = measurables[0].measure(Constraints.fixedWidth((width - gap - if (below) 0 else end.width).coerceAtLeast(0)))
        val top = if (below) DiarySpacing.x3.roundToPx() else 0
        val row = if (below) top + field.height + gap else 0
        val height = maxOf(constraints.minHeight, if (below) row + button.height + gap else maxOf(field.height, end.height))
        layout(width, height) {
            field.placeRelative(0, if (below) top else (height - field.height) / 2)
            end.placeRelative(width - end.width, if (below) row + (button.height - end.height) / 2 else (height - end.height) / 2)
        }
    }
}

/** 찾지 못해도 쓰기는 그대로고 칸 아래 한 줄로 알림 */
@Composable
private fun PlaceResult(result: PlaceLookup?, onOpenSettings: (locationOff: Boolean) -> Unit) {
    when (result) {
        PlaceLookup.Denied -> PlaceNote(stringResource(Res.string.write_place_denied)) { onOpenSettings(false) }
        PlaceLookup.LocationOff -> PlaceNote(stringResource(Res.string.write_place_off)) { onOpenSettings(true) }
        PlaceLookup.NotFound -> PlaceNote(stringResource(Res.string.write_place_not_found), onAction = null)
        is PlaceLookup.Found -> if (result.name == null) PlaceNote(stringResource(Res.string.write_place_not_found), onAction = null)
        null -> Unit
    }
}

/** 자동 입력이 장소를 못 가져온 까닭(prototype "못 가져올 때 문구"). 다시 찾기는 [내 위치]가 맡음 */
@Composable
private fun AutoPlaceResult(auto: AutoSlot, location: LocationFix) {
    val failed = auto as? AutoSlot.Failed ?: return
    when (failed.reason) {
        AutoFillFailure.OFFLINE -> PlaceNote(stringResource(Res.string.write_auto_offline), onAction = null)

        AutoFillFailure.LOCATION_OFF -> PlaceNote(stringResource(Res.string.write_place_off)) { location.openSettings(true) }

        AutoFillFailure.PERMISSION -> location.permissionFix().let { fix ->
            PlaceNote(stringResource(fix.text), stringResource(fix.action), fix.onAction)
        }

        AutoFillFailure.NOT_FOUND, AutoFillFailure.FAILED -> PlaceNote(
            stringResource(Res.string.write_place_not_found),
            onAction = null
        )
    }
}

/** 입력 칸 바로 아래 8, 시작은 제목과 같은 시트 가장자리. 글 뒤에 [action], 없으면 [설정 열기] */
@Composable
private fun PlaceNote(text: String, action: String? = null, onAction: (() -> Unit)?) {
    DiaryNoteLine(
        text,
        Modifier.fillMaxWidth().padding(top = DiarySpacing.x2),
        action = onAction?.let { action ?: stringResource(Res.string.write_place_settings) },
        onAction = { onAction?.invoke() }
    )
}

@Composable
private fun PlaceChips(title: String, places: List<String>, onPick: (String) -> Unit) {
    if (places.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(DiarySpacing.x2)) {
        BasicText(title, style = DiaryTheme.typography.label.copy(color = DiaryTheme.colors.textSecondary))
        // 줄 사이 16이면 누르는 곳 48끼리 겹치지 않음
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x2),
            verticalArrangement = Arrangement.spacedBy(DiarySpacing.x4)
        ) {
            for (place in places) DiaryChip(place, selected = false, onClick = { onPick(place) }, fitVisible = true)
        }
    }
}

@Composable
private fun SheetButtons(secondary: String, onSecondary: () -> Unit, primary: String, onPrimary: () -> Unit) {
    DiaryButtonPair(secondary, onSecondary, primary, onPrimary, size = DiaryButtonSize.XLarge)
}

/**
 * "쓰던 일기가 있어요"(Figma "S2 · 쓰던 일기")
 * 버리기는 한 번 더 물음
 */
@Composable
internal fun ResumeSheet(offer: ResumeOffer, onContinue: () -> Unit, onFresh: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    val dates = rememberDiaryDateFormat()
    DiaryBottomSheet(
        onDismiss = onDismiss,
        title = stringResource(Res.string.write_resume_title),
        description = stringResource(Res.string.write_resume_body, dates.fullDate(offer.date), dates.time(offer.time)),
        actions = {
            SheetButtons(stringResource(Res.string.write_new_entry), onFresh, stringResource(Res.string.write_resume_continue), onContinue)
            DiarySheetTextButton(stringResource(Res.string.write_discard), onDiscard, Modifier.fillMaxWidth(), DiaryButtonKind.DangerText)
        }
    ) {
        val colors = DiaryTheme.colors
        val preview = offer.summary()
        if (preview.isNotBlank()) {
            BasicText(
                preview,
                modifier = Modifier.fillMaxWidth().clip(DiaryShapes.r12).background(colors.sheetPanel).padding(DiarySpacing.x4),
                style = DiaryTheme.typography.body.copy(color = colors.textPrimary),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        offer.failed?.let {
            PhraseText(stringResource(it.message), style = DiaryTheme.typography.body.copy(color = colors.danger))
        }
    }
}

/** 쓴 글이 없으면 남긴 기분과 사진 수 */
@Composable
private fun ResumeOffer.summary(): String {
    // 목록 앞뒤에 생기는 빈 줄은 미리보기에서 줄여 세 줄 안에 글이 더 보이게 함
    if (preview.isNotBlank()) return Checklist.forPreview(preview).withPlainBoxes()
    return listOfNotNull(
        mood?.let {
            stringResource(Res.string.write_resume_mood, moodName(it))
        },
        photos.takeIf { it > 0 }?.let { photoCount(it) }
    ).joinToString(" · ")
}

private const val CALENDAR_TIME_ROWS = 3

/** 날짜와 시각 고르기. 과거·미래 어느 날이든 고를 수 있음 */
@Composable
internal fun DateTimeSheet(date: LocalDate, time: LocalTime, onDone: (LocalDate, LocalTime) -> Unit, onDismiss: () -> Unit) {
    val dates = rememberDiaryDateFormat()
    // 화면을 돌려도 고르던 날짜와 시각이 처음 값으로 돌아가지 않게
    var picked by rememberSaveable(stateSaver = DaySaver) { mutableStateOf(date) }
    var month by rememberSaveable(stateSaver = MonthSaver) { mutableStateOf(date.yearMonth) }
    var minute by rememberSaveable { mutableIntStateOf(time.hour * 60 + time.minute) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    val calendar = rememberDiaryMonthPicker(month, onChange = { month = it }, last = diaryLastMonth(currentDate(), date.yearMonth))
    val pickedTime = LocalTime(minute / 60, minute % 60)
    DiaryBottomSheet(
        onDismiss = onDismiss,
        header = {
            DiaryMonthHeader(calendar, titleStyle = DiaryTheme.typography.title2) {
                showTime = false
                calendar.choosingMonth = !calendar.choosingMonth
            }
        },
        actions = {
            DiarySheetButton(
                stringResource(Res.string.write_done),
                onClick = {
                    onDone(picked, pickedTime)
                    close()
                }
            )
        }
    ) {
        DiaryMonthBody(calendar) { shown ->
            DiaryMonthDays(shown, isPicked = { it == picked }, onPick = { picked = it })
        }
        TimePickerRow(
            label = dates.time(pickedTime),
            expanded = showTime,
            onToggle = {
                calendar.choosingMonth = false
                showTime = !showTime
            }
        ) {
            DiaryTimeWheel(minuteOfDay = minute, onChange = { minute = it }, is24Hour = dates.is24Hour, rows = CALENDAR_TIME_ROWS)
        }
    }
}

@Composable
private fun TimePickerRow(label: String, expanded: Boolean, onToggle: () -> Unit, wheel: @Composable () -> Unit) {
    val colors = DiaryTheme.colors
    val type = DiaryTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val motion = if (rememberReduceMotion()) Modifier else Modifier.animateContentSize(tween(DiaryMotion.QUICK_MILLIS))
    val scope = rememberCoroutineScope()
    val reveal = remember { BringIntoViewRequester() }
    Column(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(reveal)
            // 작은 폰에서 펼친 휠이 아래 버튼에 가리지 않게 늘어나는 만큼 따라 올림
            .onSizeChanged { if (expanded) scope.launch { reveal.bringIntoView() } }
            .then(motion)
    ) {
        DiaryActionDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = DiarySpacing.minTouchTarget)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onToggle)
                .semantics {
                    val toggle = {
                        onToggle()
                        true
                    }
                    if (expanded) collapse(action = toggle) else expand(action = toggle)
                }
                .padding(top = DiarySpacing.x2),
            horizontalArrangement = Arrangement.spacedBy(DiarySpacing.x3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                stringResource(Res.string.write_time),
                Modifier.weight(1f),
                style = type.body.copy(color = colors.textPrimary)
            )
            DiaryChipLabel(label, expanded, interaction)
        }
        if (expanded) wheel()
    }
}
