package org.sjhstudio.diary.core.widget

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.data.lock.DefaultLockRepository
import org.sjhstudio.diary.core.data.photo.ThumbnailRepository
import org.sjhstudio.diary.core.datastore.LockStore
import org.sjhstudio.diary.core.testing.FakePinKeyStore
import org.sjhstudio.diary.core.testing.FakePlanRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.TestClock

/** 읽지 못한 뒤에는 앱을 다시 열 때 그릴 수 있게 기억함 */
@OptIn(ExperimentalCoroutinesApi::class)
class IosWidgetHostTest {
    private val folder = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "widget-${Random.nextLong()}"
    private var broken = true
    private var reloads = 0

    private val repository = WidgetRepository(
        db = lazy { error("열면 안 됨") },
        thumbnails = ThumbnailRepository(FakeFileSystem(), "/media".toPath(), "/thumbs".toPath(), { _, _, _, _ -> error("사진 없음") }),
        mediaDir = "/media".toPath(),
        settings = FakeSettingsRepository(),
        plans = lazy { FakePlanRepository() },
        lock = DefaultLockRepository(LockStore(InMemoryDataStore<Preferences>(emptyPreferences())), FakePinKeyStore()),
        today = Today(TestClock(Instant.parse("2026-12-28T03:00:00Z")), { TimeZone.UTC }),
        migrated = { if (broken) error("일기를 읽지 못함") else false }
    )

    @BeforeTest
    fun prepare() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun clean() {
        Dispatchers.resetMain()
        FileSystem.SYSTEM.deleteRecursively(folder)
    }

    @Test
    fun a_failed_read_is_remembered_until_it_is_drawn() = runTest {
        val host = IosWidgetHost(repository, reload = { reloads++ }, folder = { folder })
        assertFalse(host.missed)

        assertFailsWith<IllegalStateException> { host.refresh() }
        assertTrue(host.missed)

        broken = false
        host.refresh()
        assertFalse(host.missed)
        assertEquals(2, reloads)
    }
}
