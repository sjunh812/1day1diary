package org.sjhstudio.diary.core.migration

import kotlin.test.Test
import kotlin.test.assertFalse
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Source
import org.sjhstudio.diary.core.testing.TestClock

class MediaImporterTest {
    /** 읽히지 않는 사진 한 장 때문에 이전 전체가 멈추지 않게 깨진 사진으로 봄 */
    @Test
    fun an_unreadable_copy_counts_as_broken() = TempDir().use { dir ->
        val name = "0".repeat(64) + ".jpg"
        dir.write("media/$name", "photo".encodeToByteArray())
        val unreadable =
            object : ForwardingFileSystem(dir.fs) {
                override fun source(file: Path): Source = throw IOException("읽지 못함")
            }

        assertFalse(MediaImporter(unreadable, dir.root / "media", { null }, TestClock(), newId = { "id" }).verify(name))
    }
}
