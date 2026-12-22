package org.sjhstudio.diary.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

/**
 * 백업 설정은 기기에만 두는 폴더에서 엶(iOS는 iCloud 백업에서 뺀 폴더)
 * 기기 ID가 기기 백업으로 새 기기에 복사되면 두 기기가 하나로 보임
 */
class BackupStoreDeviceTest {
    private val root: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "diary-device-${Random.nextLong().toULong()}"
    private val shared = root / "datastore"
    private val device = root / "device"
    private val legacyFile = shared / DataStoreFactory.BACKUP_FILE
    private val deviceFile = device / DataStoreFactory.BACKUP_FILE
    private val scopes = mutableListOf<CoroutineScope>()

    init {
        FileSystem.SYSTEM.createDirectories(shared)
        FileSystem.SYSTEM.createDirectories(device)
    }

    @AfterTest
    fun cleanUp() {
        scopes.forEach { it.cancel() }
        FileSystem.SYSTEM.deleteRecursively(root)
    }

    @Test
    fun update_moves_old_file_and_keeps_device_id_and_connection() = runTest {
        val old = open(deviceDirectory = shared)
        val id = old.deviceId()
        old.update { it.copy(accountKey = "account", autoEnabled = true) }
        close()

        val moved = open(deviceDirectory = device)

        assertEquals(id, moved.deviceId())
        assertEquals("account", moved.current().accountKey)
        assertTrue(moved.current().autoEnabled)
        assertFalse(FileSystem.SYSTEM.exists(legacyFile))
        assertTrue(FileSystem.SYSTEM.exists(deviceFile))
    }

    @Test
    fun moves_even_before_device_folder_is_made() = runTest {
        val old = open(deviceDirectory = shared)
        val id = old.deviceId()
        close()
        FileSystem.SYSTEM.deleteRecursively(device)

        assertEquals(id, open(deviceDirectory = device).deviceId())
        assertTrue(FileSystem.SYSTEM.exists(deviceFile))
    }

    @Test
    fun device_restored_from_backup_without_the_file_gets_new_id() = runTest {
        val first = open(deviceDirectory = device)
        val id = first.deviceId()
        close()
        // 기기 백업에는 백업에 들어가는 폴더만 옮겨 옴
        FileSystem.SYSTEM.deleteRecursively(device)
        FileSystem.SYSTEM.createDirectories(device)

        val restored = open(deviceDirectory = device)

        assertNotEquals(id, restored.deviceId())
        assertFalse(FileSystem.SYSTEM.exists(legacyFile))
    }

    @Test
    fun file_already_in_device_folder_wins_over_old_copy() = runTest {
        val current = open(deviceDirectory = device)
        val id = current.deviceId()
        close()
        val stale = open(deviceDirectory = shared)
        val staleId = stale.deviceId()
        close()

        val reopened = open(deviceDirectory = device)

        assertNotEquals(staleId, id)
        assertEquals(id, reopened.deviceId())
        assertTrue(FileSystem.SYSTEM.exists(legacyFile))
    }

    private fun open(deviceDirectory: Path): BackupStore {
        val scope = CoroutineScope(Dispatchers.Default + SupervisorJob()).also { scopes += it }
        return BackupStore(DataStoreFactory(shared.toString(), scope, deviceDirectory = deviceDirectory.toString()).backup())
    }

    // 한 파일에 DataStore가 둘 열리지 않게 앞 것을 닫음
    private suspend fun close() {
        scopes.forEach { it.coroutineContext.job.cancelAndJoin() }
        scopes.clear()
    }

    @Test
    fun a_read_error_is_not_permission_to_delete_restore_files() = runTest {
        val unreadable =
            object : DataStore<Preferences> {
                override val data = flow<Preferences> { throw IOException("읽기 실패") }

                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = error("쓰기")
            }
        val store = BackupStore(unreadable)

        assertEquals(BackupPrefs(), store.prefs.first())
        assertFailsWith<IOException> { store.readOrThrow() }
    }
}
