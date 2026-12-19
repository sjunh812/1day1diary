package org.sjhstudio.diary.app.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.dev_already
import org.sjhstudio.diary.app.resources.dev_apply
import org.sjhstudio.diary.app.resources.dev_busy
import org.sjhstudio.diary.app.resources.dev_clear
import org.sjhstudio.diary.app.resources.dev_confirm
import org.sjhstudio.diary.app.resources.dev_crash_note
import org.sjhstudio.diary.app.resources.dev_denied
import org.sjhstudio.diary.app.resources.dev_done
import org.sjhstudio.diary.app.resources.dev_empty
import org.sjhstudio.diary.app.resources.dev_error
import org.sjhstudio.diary.app.resources.dev_preview
import org.sjhstudio.diary.app.resources.dev_sample
import org.sjhstudio.diary.app.resources.dev_search
import org.sjhstudio.diary.app.resources.dev_seed_note
import org.sjhstudio.diary.app.resources.dev_send_note
import org.sjhstudio.diary.app.resources.dev_sent
import org.sjhstudio.diary.app.resources.dev_theme_note
import org.sjhstudio.diary.app.resources.dev_title
import org.sjhstudio.diary.core.designsystem.component.DiaryDialog
import org.sjhstudio.diary.core.designsystem.component.DiarySearchField
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsHeader
import org.sjhstudio.diary.core.designsystem.component.DiarySettingsRow
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.component.DiaryTopBar
import org.sjhstudio.diary.core.designsystem.component.PhraseText
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryWriteSize
import org.sjhstudio.diary.core.designsystem.theme.LocalScreenGutter
import org.sjhstudio.diary.core.model.orElseOnFailure
import org.sjhstudio.diary.feature.welcome.OnboardingScreen

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DeveloperScreen(tools: DeveloperTools, close: () -> Unit, modifier: Modifier = Modifier) {
    val rows = devRows(tools.android)
    val plan by tools.plan.collectAsStateWithLifecycle()
    val update by tools.update.collectAsStateWithLifecycle()
    val selected = setOf(DevChoice.Tier(plan), DevChoice.Update(update))
    val search = rememberTextFieldState()
    var group by rememberSaveable { mutableStateOf<DevGroup?>(null) }
    var updated by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(DisplayMode.CURRENT) }
    var page by rememberSaveable { mutableStateOf<Int?>(null) }
    var sample by rememberSaveable { mutableStateOf<String?>(null) }
    var intro by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<DevRow?>(null) }
    val scope = rememberCoroutineScope()
    val toast = remember { DiaryToastState() }
    val holder = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    val leave = {
        page = null
        sample = null
        intro = null
    }
    val select: (DevRow) -> Unit = { row ->
        focus.clearFocus()
        when (val choice = row.choice) {
            is DevChoice.Example -> {
                sample = choice.screen
                intro = choice.intro?.id
            }

            else -> pending = row
        }
    }
    val start = page
    val example = sample
    BoxWithConstraints(modifier.fillMaxSize().background(DiaryTheme.colors.canvas)) {
        val wide = maxWidth >= DiaryWriteSize.twoPaneMin
        val active = group ?: DevGroup.ONBOARDING
        val previewing = start != null || example != null
        val back: () -> Unit = {
            when {
                previewing -> leave()
                group != null && !wide -> group = null
                else -> close()
            }
        }
        BackHandler(onBack = back)
        when {
            start != null -> OnboardingScreen(updated, leave, initialPage = start, includeTablet = mode.tablet)

            example != null -> SamplePage(example, intro, leave) {
                updated = true
                mode = DisplayMode.CURRENT
                sample = null
                page = 0
            }

            else -> Row(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                if (wide || group == null) {
                    holder.SaveableStateProvider("menu") {
                        Column(if (wide) Modifier.width(DiaryWriteSize.listPane) else Modifier.fillMaxWidth()) {
                            DiaryTopBar(stringResource(Res.string.dev_title), onBack = close)
                            DiarySearchField(
                                search,
                                stringResource(Res.string.dev_search),
                                stringResource(Res.string.dev_clear),
                                Modifier.fillMaxWidth().padding(
                                    horizontal = LocalScreenGutter.current,
                                    vertical = DiarySpacing.x2
                                )
                            )
                            DevIndex(rows, search.text.toString(), selected, if (wide) active else null, select) {
                                focus.clearFocus()
                                group = it
                            }
                        }
                    }
                }
                if (wide || group != null) {
                    holder.SaveableStateProvider(active.name) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            Column(Modifier.widthIn(max = DiaryWriteSize.bodyMax).fillMaxSize()) {
                                DiaryTopBar(stringResource(active.label), onBack = if (wide) null else back)
                                if (active == DevGroup.ONBOARDING) {
                                    DevOnboarding(updated, mode, wide, { updated = it }, { mode = it }, { page = it })
                                } else {
                                    Column(Modifier.verticalScroll(rememberScrollState())) {
                                        val heading = when {
                                            active.section == Res.string.dev_preview -> Res.string.dev_sample
                                            active == DevGroup.NOTIFICATION -> Res.string.dev_send_note
                                            else -> Res.string.dev_confirm
                                        }
                                        DiarySettingsHeader(stringResource(heading))
                                        rows.filter { it.group == active }.forEach { r ->
                                            DiarySettingsRow(r.label, { select(r) }, selected = r.choice in selected)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        DiaryToastHost(toast, Modifier.align(Alignment.BottomCenter).systemBarsPadding())
    }
    pending?.let { row ->
        ConfirmTool(row, tools, { pending = null }) { result ->
            pending = null
            scope.launch { toast.show(getString(result)) }
        }
    }
}

@Composable
private fun DevIndex(
    rows: List<DevRow>,
    query: String,
    selected: Set<DevChoice>,
    active: DevGroup?,
    select: (DevRow) -> Unit,
    open: (DevGroup) -> Unit
) {
    val term = query.trim()
    val scroll = key(term.isEmpty()) { rememberScrollState() }
    Column(Modifier.verticalScroll(scroll)) {
        if (term.isEmpty()) {
            DevGroup.entries.groupBy { it.section }.forEach { (heading, groups) ->
                DiarySettingsHeader(stringResource(heading))
                groups.forEach { g ->
                    val value = rows.firstOrNull { it.group == g && it.choice in selected }?.label
                    DiarySettingsRow(stringResource(g.label), { open(g) }, value = value, selected = g == active)
                }
            }
        } else {
            var found = false
            DevGroup.entries.forEach { g ->
                val name = stringResource(g.label)
                val hits = rows.filter { it.group == g && it.label.contains(term, true) }
                if (hits.isNotEmpty() || name.contains(term, true)) {
                    found = true
                    if (hits.isNotEmpty()) DiarySettingsHeader(name)
                    if (hits.isEmpty()) {
                        DiarySettingsRow(name, { open(g) })
                    } else {
                        hits.forEach { r -> DiarySettingsRow(r.label, { select(r) }) }
                    }
                }
            }
            if (!found) {
                Box(Modifier.fillMaxWidth().padding(vertical = DiarySpacing.x14), contentAlignment = Alignment.Center) {
                    PhraseText(
                        stringResource(Res.string.dev_empty),
                        DiaryTheme.typography.headline.copy(color = DiaryTheme.colors.textPrimary)
                    )
                }
            }
        }
    }
}

@Composable
private fun SamplePage(screen: String, intro: String?, close: () -> Unit, afterLetter: () -> Unit) {
    val standalone = screen in listOf(
        DevSamples.BACKUP_NUDGE,
        DevSamples.BACKUP_LINES,
        DevSamples.RESTORE_RUNNING,
        DevSamples.RESTORE_RESULT,
        DevSamples.RESTORE_LEGACY_RESULT,
        DevSamples.RESTORE_FAILED
    )
    Column(Modifier.fillMaxSize()) {
        if (standalone) DiaryTopBar(stringResource(Res.string.dev_sample), Modifier.systemBarsPadding(), onBack = close)
        DevSamples.Show(screen, intro, close, afterLetter = afterLetter)
    }
}

@Composable
private fun ConfirmTool(
    row: DevRow,
    tools: DeveloperTools,
    dismiss: () -> Unit,
    completed: (org.jetbrains.compose.resources.StringResource) -> Unit
) {
    val tool = (row.choice as? DevChoice.Tool)?.value
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val message = when (tool) {
        DevTool.SEED -> Res.string.dev_seed_note
        DevTool.CRASH -> Res.string.dev_crash_note
        DevTool.THEME -> Res.string.dev_theme_note
        else -> if (row.group == DevGroup.NOTIFICATION) Res.string.dev_send_note else Res.string.dev_confirm
    }
    val title = stringResource(Res.string.dev_title)
    DiaryDialog(row.label, stringResource(if (busy) Res.string.dev_busy else Res.string.dev_apply), onConfirm = {
        if (!busy) {
            busy = true
            scope.launch {
                val result = orElseOnFailure(ToolResult.FAILED) {
                    when (val c = row.choice) {
                        is DevChoice.Tier -> {
                            tools.choosePlan(c.value)
                            ToolResult.DONE
                        }

                        is DevChoice.Update -> {
                            tools.chooseUpdate(c.value)
                            ToolResult.DONE
                        }

                        is DevChoice.Tool -> tools.execute(c.value, title, row.label)

                        is DevChoice.Example -> ToolResult.FAILED
                    }
                }
                completed(
                    when (result) {
                        ToolResult.SENT -> Res.string.dev_sent
                        ToolResult.DENIED -> Res.string.dev_denied
                        ToolResult.ALREADY -> Res.string.dev_already
                        ToolResult.DONE -> Res.string.dev_done
                        ToolResult.FAILED -> Res.string.dev_error
                    }
                )
            }
        }
    }, onDismiss = { if (!busy) dismiss() }, message = stringResource(message), destructive = row.group == DevGroup.RESET)
}
