package org.sjhstudio.diary.core.widget

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import okio.Path
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.diary.rejoining
import org.sjhstudio.diary.core.data.diary.toDayMoods
import org.sjhstudio.diary.core.data.diary.toShownEntries
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.datastore.rejoiningOr
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.model.DayEntry
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.ui.brand

/** 위젯이 앱에서 따르는 설정. 바뀌면 위젯을 다시 만듦 */
data class WidgetSetup(val look: ShownMoodLook, val brand: DiaryBrand, val locked: Boolean)

/** 오늘(중)에서 고르는 기분 */
data class WidgetMoodName(val mood: Mood, val name: String)

/** 네 위젯을 그리는 데 필요한 것 모두 */
data class WidgetContent(
    val setup: WidgetSetup,
    /** 고르는 순서대로 */
    val moods: List<WidgetMoodName>,
    val more: String,
    val written: String,
    /** 오늘부터 하루씩 */
    val days: List<WidgetDay>,
    /** 위젯을 고르는 화면에 보임 */
    val sample: WidgetDay
)

/**
 * 위젯이 보일 내용을 일기, 설정, 요금제, 앱 잠금에서 모음
 * 기록 이전이 끝나기 전에는 일기 DB를 열지 않음
 */
class WidgetRepository(
    private val db: Lazy<DiaryDatabase>,
    private val thumbnails: ThumbnailRepository,
    private val mediaDir: Path,
    private val settings: SettingsRepository,
    private val plans: Lazy<PlanRepository>,
    private val lock: LockRepository,
    private val today: Today,
    private val migrated: suspend () -> Boolean,
    private val compute: CoroutineDispatcher = Dispatchers.Default
) {
    /** 앱 잠금을 켜는 중. 아직 저장하지 않았어도 잠긴 모습으로 읽음 */
    private val locking = MutableStateFlow(false)

    /** 저장을 마치면 잠금 값을 새로 읽음. 두 값을 나란히 보면 저장하기 전 값과 섞여 잠깐 풀린 것으로 읽음 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val locked: Flow<Boolean> = locking.flatMapLatest { if (it) flowOf(true) else lock.settings.map { saved -> saved.enabled } }

    /** 고른 모양과 앱 잠금 */
    val setup: Flow<WidgetSetup> =
        flow {
            emitAll(
                combine(settings.settings, plans.value.plan, locked) { app, plan, locked ->
                    WidgetSetup(ShownMoodLook.of(app.moodLook, plan.moodThemes), app.theme.brand(plan.customTheme), locked)
                }
            )
        }.rejoining().distinctUntilChanged()

    /**
     * 일기, 사진, 날짜 가운데 무엇이든 바뀔 때마다. 처음에도, 일기를 읽지 못해도 한 번
     * 무엇이 바뀌었는지는 가리지 않음. 저장 한 번에 여러 번 올 수 있어 모으는 것은 받는 쪽이 함
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val diaryChanges: Flow<Unit> =
        flow {
            emitAll(
                today.date.flatMapLatest { day ->
                    combine(db.value.entryDao().writtenDates(day.toString()), db.value.mediaDao().observeUnsettled()) { _, _ -> }
                }
            )
        }.rejoiningOr(Unit)

    /** [block]이 앱 잠금을 저장하는 동안 일기를 가림. 저장하지 못하면 다시 보임 */
    suspend fun whileLocking(block: suspend () -> Unit) {
        locking.value = true
        try {
            block()
        } finally {
            locking.value = false
        }
    }

    /** 오늘에서 [days]만큼 떨어진 날들(0이 오늘). 기록 이전 전이면 null */
    suspend fun read(days: IntRange): WidgetContent? = content { setup, words, _ ->
        val now = today.read()
        val range = days.map { now.plus(DatePeriod(days = it)) }
        val builder = WidgetDayBuilder(diary(range, setup.locked), words, setup.locked)
        range.map { builder.build(it) }
    }

    /** 견본 하루만. 일기를 읽지 않음 */
    suspend fun sample(): WidgetContent? = content { _, _, sample -> listOf(sample) }

    private suspend fun content(days: suspend (WidgetSetup, WidgetWords, WidgetDay) -> List<WidgetDay>): WidgetContent? =
        withContext(compute) {
            if (!migrated()) return@withContext null
            val setup = setup.first()
            val words = WidgetWords.read()
            val sample = widgetSample(words).chooser
            WidgetContent(setup, words.moodNames(), words.more, words.todayWritten, days(setup, words, sample), sample)
        }

    private suspend fun diary(range: List<LocalDate>, locked: Boolean): WidgetDiary {
        val entries = db.value.entryDao()
        val last = range.last()
        val written = writtenDays(entries, last)
        // 이번 달과 최근 7일은 한 달 안에 듦
        val from = range.first().minus(DatePeriod(months = 1))
        val rows = entries.dayMoods(from.toString(), last.yearMonth().let { it.onDay(it.numberOfDays) }.toString()).first()
        val memories = toShownEntries(entries.dayMoodsOn(range.mapNotNull { it.memoryDay(written)?.toString() }))
        return WidgetDiary(
            writtenDays = written,
            moods = toDayMoods(rows),
            shown = toShownEntries(rows) + memories,
            details = if (locked) emptyMap() else details(memories.values)
        )
    }

    private suspend fun details(shown: Collection<DayEntry>): Map<String, WidgetEntry> {
        val ids = shown.map { it.id }.distinct()
        val texts = db.value.entryDao().previewTexts(ids, PREVIEW_SOURCE_CHARS)
        val photos = db.value.mediaDao().forEntries(ids).groupBy { it.entryId }
        return texts.associate { row ->
            // 받는 중이거나 못 찾은 사진은 건너뛰고 보이는 첫 사진
            // 썸네일은 위젯에 작아, 읽을 수 있는 사진인지만 보고 원본을 넘김
            val photo = photos[row.id].orEmpty().firstNotNullOfOrNull { media ->
                media.fileName?.let { mediaDir / it }?.takeIf { thumbnails.ensure(it) }
            }
            row.id to WidgetEntry(row.text, photo?.toString())
        }
    }
}
