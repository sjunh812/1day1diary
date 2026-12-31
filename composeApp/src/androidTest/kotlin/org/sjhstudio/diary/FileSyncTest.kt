package org.sjhstudio.diary

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.platform.syncToDisk

/** 폴더는 쓰기로 열 수 없어 실제 저장소에서 확인 */
@RunWith(AndroidJUnit4::class)
class FileSyncTest {
    private val folder = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
    private val file = File(folder, "sync-test")

    @Test
    fun a_file_and_its_folder_reach_the_disk() {
        try {
            file.writeText("사진")
            syncToDisk(file.path)
            syncToDisk(folder.path)
            assertEquals("사진", file.readText())
        } finally {
            file.delete()
        }
    }

    @Test
    fun a_missing_file_is_a_failure() {
        assertThrows(IOException::class.java) { syncToDisk(file.path) }
    }
}
