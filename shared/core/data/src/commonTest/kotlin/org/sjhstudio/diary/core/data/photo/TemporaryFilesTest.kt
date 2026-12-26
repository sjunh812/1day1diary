package org.sjhstudio.diary.core.data.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class TemporaryFilesTest {
    private var now = Instant.parse("2026-12-24T00:00:00Z")
    private val files = FakeFileSystem(object : Clock {
        override fun now() = this@TemporaryFilesTest.now
    })
    private val caches = "/data/cache".toPath()
    private val temporary = "/tmp".toPath()
    private var networkCleared = 0

    private fun TestScope.cleaner() =
        DefaultTemporaryFiles(files, listOf(caches, temporary), { networkCleared++ }, StandardTestDispatcher(testScheduler))

    private fun write(path: Path): Path {
        files.createDirectories(path.parent!!)
        files.write(path) { writeUtf8("사진") }
        return path
    }

    @Test
    fun day_old_camera_and_picker_copies_are_deleted() = runTest {
        val shot = write(caches / "0e958b20-219f-4b4d-a418-4e938ac8f094.jpg")
        val picked = write(temporary / "41807556-6CB3-41AA-BFF0-D5F7AB669884" / "0" / "IMG_0001.HEIC")
        now += 25.hours

        cleaner().clean(now)

        assertFalse(files.exists(shot))
        assertFalse(files.exists(picked.parent!!.parent!!))
        assertEquals(1, networkCleared)
    }

    /** 찍는 동안 앱이 꺼졌다가 이어지면 방금 찍은 파일을 아직 읽지 않았을 수 있음(헌법 I) */
    @Test
    fun a_photo_just_taken_stays() = runTest {
        val shot = write(caches / "0e958b20-219f-4b4d-a418-4e938ac8f094.jpg")
        now += 23.hours

        cleaner().clean(now)

        assertTrue(files.exists(shot))
    }

    /** 옛 앱은 사진 원본을 캐시 폴더에 두었음(헌법 I) */
    @Test
    fun old_app_photos_and_other_files_are_never_touched() = runTest {
        val others =
            listOf(
                write(caches / "temp_file_20211010_213045.jpg"),
                write(caches / "temp_file_20211010_213045.png"),
                write(caches / "share" / "export" / "1일 1일기.pdf"),
                write(caches / "0e958b20-219f-4b4d-a418-4e938ac8f094.jpg.tmp")
            )
        now += 9_000.hours

        cleaner().clean(now)

        others.forEach { assertTrue(files.exists(it), it.toString()) }
    }

    @Test
    fun missing_folders_are_fine() = runTest {
        cleaner().clean(now)

        assertEquals(1, networkCleared)
    }
}
