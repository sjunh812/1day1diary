package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import okio.FileSystem
import okio.IOException

class FileSyncIosTest {
    private val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "sync-test"

    @Test
    fun syncing_keeps_the_content() {
        FileSystem.SYSTEM.write(file) { writeUtf8("사진") }
        syncToDisk(file.toString())
        assertEquals("사진", FileSystem.SYSTEM.read(file) { readUtf8() })
        FileSystem.SYSTEM.delete(file)
    }

    /** 바꾼 이름은 폴더에 적힘 */
    @Test
    fun a_folder_can_be_synced() = syncToDisk(FileSystem.SYSTEM_TEMPORARY_DIRECTORY.toString())

    @Test
    fun a_missing_file_is_a_failure() {
        assertFailsWith<IOException> { syncToDisk(file.toString()) }
    }
}
