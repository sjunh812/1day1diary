package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.PhotoStop
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreState
import org.sjhstudio.diary.core.testing.FakeDrive

class RestoreHandoffTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "handoff-${Random.nextLong()}"
    private val drive = FakeDrive(fs)
    private val source = TestPhone(dir / "source", drive, name = "A")
    private val target = TestPhone(dir / "target", drive, name = "B")
    private val held = target.work / "unpacking" / "bundle.zip"

    @AfterTest
    fun close() {
        source.close()
        target.close()
        fs.deleteRecursively(dir)
    }

    private suspend fun prepare(controller: RestoreController) {
        source.write("entry")
        source.photo("entry", 0, "사진")
        val zip = dir / "source.zip"
        source.exportTo(zip)
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(zip)))
    }

    @Test
    fun closing_during_settings_after_merge_keeps_the_photo() = interrupted { merge() }

    @Test
    fun closing_during_settings_after_replace_keeps_the_photo() = interrupted { replace() }

    private fun interrupted(start: RestoreController.() -> Unit) = runTest {
        val app = CoroutineScope(currentCoroutineContext() + Job())
        try {
            val controller = target.controller(app)
            prepare(controller)
            target.settingsFailure = CancellationException("설정을 적용하다 앱 종료")
            controller.start()
            until { target.ids() == setOf("entry") }
            until { target.gate.tryEnter().also { if (it) target.gate.leave() } }
        } finally {
            app.coroutineContext.job.cancelAndJoin()
        }
        target.controller(backgroundScope).resumePhotos()
        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
        assertFalse(fs.exists(held))
    }

    @Test
    fun a_failed_move_still_reads_the_selected_copy() = failedMove(loseCopy = false)

    @Test
    fun a_missing_copy_does_not_use_an_older_bundle() = failedMove(loseCopy = true)

    private fun failedMove(loseCopy: Boolean) = runTest {
        lateinit var selected: Path
        val jammed = object : ForwardingFileSystem(fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target == held) {
                    selected = source
                    if (loseCopy) fs.delete(source)
                    throw IOException("묶음을 옮길 수 없음")
                }
                super.atomicMove(source, target)
            }
        }
        val controller = target.controller(backgroundScope, files = jammed)
        prepare(controller)
        fs.createDirectories(requireNotNull(held.parent))
        if (loseCopy) fs.copy(dir / "source.zip", held) else fs.write(held) { writeUtf8("이전 묶음") }
        val previous = fs.read(held) { readByteString() }
        val expires = target.clock.now() + 1.days
        target.store.update { it.copy(unpackUntil = expires) }
        controller.merge()
        val result = assertIs<RestoreState.Done>(controller.finished()).result
        assertEquals(expires, target.store.readOrThrow().unpackUntil)
        assertEquals(previous, fs.read(held) { readByteString() })
        if (loseCopy) {
            assertEquals(PhotoStop.INTERRUPTED, result.photosStop)
            assertEquals(1, result.photosPending)
        } else {
            assertEquals(null, result.photosStop)
            assertEquals(0, result.photosPending)
            assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
            assertEquals("사진", fs.read(fs.list(target.media).single()) { readUtf8() })
        }
        assertFalse(fs.exists(selected))
    }

    @Test
    fun cancelled_download_removes_the_partial_manifest() = runTest {
        val file = source.plant("manifest", byteArrayOf(1), emptyMap())
        val interrupted = object : DriveApi by drive {
            override suspend fun download(fileId: String, to: Path): Long {
                fs.write(to) { writeUtf8("일부") }
                throw CancellationException("목록 받기 취소")
            }
        }
        val cache = ManifestCache(interrupted, fs, target.work)
        assertFailsWith<CancellationException> { cache.readAll(listOf(file)) }
        assertFalse(fs.exists(target.work / "manifest-${file.id}.tmp"))
    }

    @Test
    fun failed_cache_move_removes_only_the_new_copy() = runTest {
        val file = source.plant("manifest", byteArrayOf(1), emptyMap())
        val kept = target.work / "manifests" / "${file.id}.json"
        val jammed = object : ForwardingFileSystem(fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target == kept) throw IOException("목록을 옮길 수 없음")
                super.atomicMove(source, target)
            }
        }
        fs.createDirectories(requireNotNull(kept.parent))
        fs.write(kept) { writeUtf8("이전 목록") }
        val next = dir / "new.json"
        fs.write(next) { writeUtf8("새 목록") }
        val cache = ManifestCache(drive, jammed, target.work)
        assertFailsWith<IOException> { cache.keep(file, next) }
        assertEquals("이전 목록", fs.read(kept) { readUtf8() })
        assertFalse(fs.exists(target.work / "manifest-${file.id}.keep.tmp"))
    }
}
