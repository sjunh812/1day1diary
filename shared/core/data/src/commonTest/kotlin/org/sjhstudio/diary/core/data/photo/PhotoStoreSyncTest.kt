package org.sjhstudio.diary.core.data.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.data.diary.MEDIA_DIR
import org.sjhstudio.diary.core.data.diary.bytesImage
import org.sjhstudio.diary.core.data.diary.photoStore

class PhotoStoreSyncTest {
    /** 이름을 바꾼 뒤에 쓰면 그사이 기기가 꺼졌을 때 빈 사진이 남음. 바꾼 이름은 폴더를 써야 남음 */
    @Test
    fun a_photo_reaches_the_disk_before_it_gets_its_name() = runTest {
        val files = FakeFileSystem()
        val synced = mutableListOf<String>()
        val store = photoStore(files) { path ->
            assertTrue(files.exists(path.toPath()))
            synced += path
            val named = files.list(MEDIA_DIR).any { it.name.endsWith(".jpg") }
            assertEquals(path == MEDIA_DIR.toString(), named)
        }

        val stored = store.store(bytesImage { byteArrayOf(1, 2, 3) })

        assertEquals(3, stored?.byteSize)
        assertEquals(2, synced.size)
        assertEquals(MEDIA_DIR.toString(), synced.last())
    }

    @Test
    fun a_photo_is_kept_when_only_its_folder_cannot_be_synced() = runTest {
        val files = FakeFileSystem()
        val store = photoStore(files) { if (it == MEDIA_DIR.toString()) throw okio.IOException("folder") }

        assertEquals(3, store.store(bytesImage { byteArrayOf(1, 2, 3) })?.byteSize)
    }
}
