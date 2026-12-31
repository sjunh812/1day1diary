package org.sjhstudio.diary.core.widget

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.Room
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.lock.DefaultLockRepository
import org.sjhstudio.diary.core.data.photo.ThumbnailEncoder
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.database.DiaryDatabase
import org.sjhstudio.diary.core.database.DiaryDatabaseConstructor
import org.sjhstudio.diary.core.database.EntryEntity
import org.sjhstudio.diary.core.database.MediaEntity
import org.sjhstudio.diary.core.database.configured
import org.sjhstudio.diary.core.datastore.LockStore
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.testing.FakePinKeyStore
import org.sjhstudio.diary.core.testing.FakePlanRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.TestClock

private val MEDIA = "/files/media".toPath()
private val THUMBS = "/files/thumbs".toPath()

/** 실제 일기 DB에서 위젯 내용을 모음 */
class WidgetRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(DiaryDatabaseConstructor::initialize).configured().build()
    private val files = FakeFileSystem()
    private val today = Today(TestClock(Instant.parse("2026-12-28T03:00:00Z")), { TimeZone.UTC })
    private val saved = InMemoryDataStore<Preferences>(emptyPreferences())
    private val lock = LockStore(saved)
    private val entries = DefaultWidgetEntries(lazy { db }, today)
    private var opened = false

    private fun repository(
        migrated: Boolean = true,
        settings: SettingsRepository = FakeSettingsRepository(),
        lock: LockStore = this.lock,
        diary: Lazy<DiaryDatabase> =
            lazy {
                opened = true
                db
            }
    ) = WidgetRepository(
        db = diary,
        thumbnails = ThumbnailRepository(files, MEDIA, THUMBS, Shrink()),
        mediaDir = MEDIA,
        settings = settings,
        plans = lazy { FakePlanRepository() },
        lock = DefaultLockRepository(lock, FakePinKeyStore()),
        today = today,
        migrated = { migrated }
    )

    @AfterTest
    fun close() = db.close()

    @Test
    fun before_the_old_diary_is_moved_the_database_is_not_opened() = runTest {
        assertNull(repository(migrated = false).read(0..0))
        assertFalse(opened)
    }

    /** 신호가 없으면 앱 잠금을 켜도 위젯에 지난 일기가 남음 */
    @Test
    fun a_diary_that_cannot_be_opened_still_signals_once() = runTest {
        repository(diary = lazy { error("일기 DB를 열지 못함") }).diaryChanges.first()
    }

    @Test
    fun the_sample_does_not_open_the_diary() = runTest {
        val content = repository().sample()!!

        assertEquals(listOf(content.sample), content.days)
        assertFalse(opened)
    }

    @Test
    fun today_shows_only_the_mood_of_the_last_entry() = runTest {
        photoFile("b1")
        db.write(diary("a", "2026-12-28", "09:00", "아침 글", Mood.SAD), diary("b", "2026-12-28", "21:40", "저녁 글", Mood.GOOD))
        db.mediaDao().insertAll(listOf(photo("b1", "b", 0)))

        val day = repository().read(0..0)!!.days.single()
        val written = assertIs<WidgetToday.Written>(day.today)

        assertEquals(Mood.GOOD, written.mood)
        assertEquals("b", entries.today())
        val all = Json.encodeToString(WidgetDay.serializer(), day)
        assertFalse("아침 글" in all || "저녁 글" in all || "b1" in all)
    }

    @Test
    fun entries_in_the_trash_are_never_shown() = runTest {
        db.write(
            diary("a", "2026-12-28", deleted = true),
            diary("b", "2025-12-28", deleted = true),
            diary("c", "2026-12-27", deleted = true)
        )

        val day = repository().read(0..0)!!.days.single()

        assertIs<WidgetToday.Before>(day.today)
        assertIs<WidgetMemory.None>(day.memory)
        assertTrue(day.month.days.none { it.state == WidgetCellState.WRITTEN || it.state == WidgetCellState.MOOD })
        assertNull(entries.today())
        assertNull(entries.memory())
        assertFalse(entries.exists("a"))
    }

    @Test
    fun memory_is_the_closest_year() = runTest {
        photoFile("y2")
        db.write(diary("old", "2024-12-28", text = "2년 전"), diary("year", "2025-12-28", text = "1년 전"))
        db.mediaDao().insertAll(listOf(photo("y1", "year", 0, MediaStatus.PENDING), photo("y2", "year", 1)))

        val memory = assertIs<WidgetMemory.Entry>(repository().read(0..0)!!.days.single().memory)

        assertEquals("year", memory.entry)
        assertEquals("1년 전", memory.text)
        assertEquals((MEDIA / "y2.jpg").toString(), memory.photo)
        assertEquals("year", entries.memory())
        assertTrue(entries.exists("year"))
    }

    @Test
    fun memory_goes_back_when_last_year_has_no_entry() = runTest {
        photoFile("p")
        db.write(
            diary("oldest", "2021-12-28", text = "5년 전"),
            diary("morning", "2023-12-28", "08:00", "아침"),
            diary("night", "2023-12-28", "22:00", "밤", Mood.CALM),
            diary("deleted", "2025-12-28", deleted = true),
            diary("tomorrow", "2024-12-29", text = "2년 전 내일")
        )
        db.mediaDao().insertAll(listOf(photo("p", "night", 0)))

        val (first, second) = repository().read(0..1)!!.days
        val memory = assertIs<WidgetMemory.Entry>(first.memory)

        assertEquals("night", memory.entry)
        assertEquals("밤", memory.text)
        assertEquals(Mood.CALM, memory.mood)
        assertTrue(memory.photo != null)
        assertEquals("night", entries.memory())
        assertEquals("tomorrow", assertIs<WidgetMemory.Entry>(second.memory).entry)
    }

    /** 잠그면 글, 기분, 사진, 일기 번호가 내용에 아예 없음 */
    @Test
    fun a_locked_diary_leaves_nothing_to_read() = runTest {
        photoFile("p")
        lock.update { it.copy(enabled = true) }
        db.write(
            diary("secret-today", "2026-12-28", text = "비밀 오늘", mood = Mood.SAD),
            diary("secret-year", "2025-12-28", text = "비밀 작년", mood = Mood.SAD)
        )
        db.mediaDao().insertAll(listOf(photo("p", "secret-year", 0)))

        val day = repository().read(0..0)!!.days.single()
        val written = assertIs<WidgetToday.Written>(day.today)

        assertNull(written.mood)
        assertIs<WidgetMemory.Hidden>(day.memory)
        val all = Json.encodeToString(WidgetDay.serializer(), day)
        assertFalse("비밀" in all || "secret" in all || "\"${Mood.SAD.id}\"" in all)
    }

    /** 잠금을 저장하는 동안 이미 가림. 저장하지 못하면 다시 보임 */
    @Test
    fun the_diary_is_hidden_while_the_lock_is_being_saved() = runTest {
        db.write(diary("year", "2025-12-28", text = "작년"))
        val repository = repository()

        assertFailsWith<IllegalStateException> {
            repository.whileLocking {
                assertIs<WidgetMemory.Hidden>(repository.read(0..0)!!.days.single().memory)
                assertTrue(repository.setup.first().locked)
                error("저장하지 못함")
            }
        }

        assertIs<WidgetMemory.Entry>(repository.read(0..0)!!.days.single().memory)
        assertFalse(repository.setup.first().locked)
    }

    /** 저장한 잠금이 늦게 전해져도, 저장을 마친 순간 풀린 것으로 읽지 않음 */
    @Test
    fun the_diary_is_not_shown_right_after_the_lock_is_saved() = runTest {
        val late = object : DataStore<Preferences> by saved {
            override val data = saved.data.onEach { delay(100) }
        }
        val repository = repository(lock = LockStore(late))
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { repository.setup.collect { seen += it.locked } }
        delay(1_000)

        repository.whileLocking {
            delay(1_000)
            lock.update { it.copy(enabled = true) }
        }
        delay(1_000)

        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun later_days_are_ready_before_they_come() = runTest {
        db.write(diary("a", "2026-12-28", text = "오늘"), diary("b", "2025-12-29", text = "작년 내일"))

        val (first, second) = repository().read(0..1)!!.days

        assertIs<WidgetToday.Written>(first.today)
        assertIs<WidgetToday.Before>(second.today)
        assertEquals("작년 내일", assertIs<WidgetMemory.Entry>(second.memory).text)
    }

    /** 설정을 한 번 못 읽었다고 그 뒤의 테마와 앱 잠금이 위젯에 닿지 않으면 안 됨 */
    @Test
    fun a_failed_read_does_not_end_the_watch() = runTest {
        val broken =
            object : SettingsRepository by FakeSettingsRepository() {
                private var reads = 0
                override val settings = flow {
                    check(reads++ > 0) { "읽지 못함" }
                    emit(AppSettings())
                }
            }

        assertFalse(repository(settings = broken).setup.first().locked)
    }

    /** 서쪽 나라로 가면 날짜가 하루 되돌아감 */
    @Test
    fun yesterday_is_ready_too() = runTest {
        db.write(diary("a", "2026-12-27", text = "어제"), diary("b", "2025-12-27", text = "작년 어제"))

        val yesterday = repository().read(-1..0)!!.days.first()

        assertEquals("2026-12-27", yesterday.date.toString())
        assertIs<WidgetToday.Written>(yesterday.today)
        assertEquals("작년 어제", assertIs<WidgetMemory.Entry>(yesterday.memory).text)
    }

    @Test
    fun the_sample_never_carries_my_diary() = runTest {
        db.write(diary("a", "2026-12-28", text = "내 글"), diary("b", "2025-12-28", text = "내 옛 글"))

        val sample = Json.encodeToString(WidgetDay.serializer(), repository().read(0..0)!!.sample)

        assertFalse("내 글" in sample || "내 옛 글" in sample)
    }

    private fun photoFile(name: String) {
        files.createDirectories(MEDIA)
        files.write(MEDIA / "$name.jpg") { writeUtf8("사진") }
    }

    private inner class Shrink : ThumbnailEncoder {
        override fun encode(source: String, target: String, maxSide: Int, quality: Int): Boolean {
            files.copy(source.toPath(), target.toPath())
            return true
        }
    }
}

private suspend fun DiaryDatabase.write(vararg entries: EntryEntity) = entryDao().insertAll(entries.toList())

private fun diary(id: String, date: String, time: String = "12:00", text: String = "글", mood: Mood? = null, deleted: Boolean = false) =
    EntryEntity(
        id = id,
        date = date,
        time = time,
        bodyHtml = "<p>$text</p>",
        plainText = text,
        mood = mood?.id,
        weather = null,
        placeName = null,
        isFavorite = false,
        createdAt = 0,
        updatedAt = 0,
        deletedAt = if (deleted) 1 else null,
        legacyId = null,
        legacyCreateDate = null,
        legacyLocation = null
    )

private fun photo(id: String, entry: String, order: Int, status: MediaStatus = MediaStatus.NORMAL) = MediaEntity(
    id = id,
    entryId = entry,
    sortOrder = order,
    status = status.id,
    fileName = if (status == MediaStatus.NORMAL) "$id.jpg" else null,
    sha256 = null,
    width = null,
    height = null,
    byteSize = null,
    legacyPath = null,
    createdAt = 0
)
