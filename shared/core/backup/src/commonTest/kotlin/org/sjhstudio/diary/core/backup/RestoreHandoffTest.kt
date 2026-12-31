package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.FileHandle
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.buffer
import okio.openZip
import okio.use
import org.sjhstudio.diary.core.data.diary.DefaultTrashRepository
import org.sjhstudio.diary.core.database.DraftMediaEntity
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

    /** 2.8.1까지 보관하던 자리 */
    private val single = target.work / "unpacking" / "bundle.zip"

    @AfterTest
    fun close() {
        source.close()
        target.close()
        fs.deleteRecursively(dir)
    }

    /** 글을 고치고 사진을 더한 채 닫음. 돌려주는 것은 더한 사진의 파일 이름 */
    private suspend fun TestPhone.leaveEdit(entryId: String): String {
        val drafts = db.draftDao()
        val opened = requireNotNull(drafts.openEdit(entryId, 1, db.entryDao(), db.mediaDao())).draft
        drafts.upsert(opened.copy(bodyHtml = "<p>v2</p>"))
        val photo = TestPhone.photoRow(entryId, 0, "p")
        val name = requireNotNull(photo.fileName)
        drafts.appendMedia(DraftMediaEntity(entryId, name, requireNotNull(photo.sha256), 1, 1, photo.byteSize, 0))
        return name
    }

    private val Path.isHeld get() = parent?.name == "unpacking"

    private suspend fun prepare(controller: RestoreController) {
        val zip = dir / "source.zip"
        if (!fs.exists(zip)) {
            source.write("entry")
            source.photo("entry", 0, "사진")
            source.exportTo(zip)
        }
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(zip)))
    }

    /** 일기를 들인 직후, 묶음 파일을 옮기기 전에 앱이 꺼짐 */
    @Test
    fun closing_before_the_bundle_moves_still_brings_the_photo() = runTest {
        for (replacing in listOf(true, false)) {
            val phone = TestPhone(dir / "$replacing", drive)
            val app = CoroutineScope(currentCoroutineContext() + Job())
            val cut = object : ForwardingFileSystem(fs) {
                override fun atomicMove(source: Path, target: Path) {
                    if (target.isHeld) throw CancellationException("cut")
                    super.atomicMove(source, target)
                }
            }
            try {
                val controller = phone.controller(app, files = cut)
                prepare(controller)
                if (replacing) controller.replace() else controller.merge()
                until { phone.ids() == setOf("entry") }
                until { phone.gate.tryEnter().also { if (it) phone.gate.leave() } }
            } finally {
                app.coroutineContext.job.cancelAndJoin()
            }

            phone.controller(backgroundScope).resumePhotos()

            assertEquals(listOf(MediaStatus.NORMAL.id), phone.photoStates().values.toList())
            phone.close()
        }
    }

    /** 고치던 일기가 백업에서는 휴지통에 있음. 휴지통을 비울 때 쓰던 글까지 지워지면 안 됨 */
    @Test
    fun an_edit_goes_on_as_a_new_entry_when_the_backup_has_it_in_the_trash() = runTest {
        for (replacing in listOf(true, false)) {
            val phone = TestPhone(dir / "$replacing", drive)
            phone.write("e")
            val name = phone.leaveEdit("e")
            val trashed = MergeEntry(TestPhone.entry("e", updated = 50, deletedAt = phone.clock.now().toEpochMilliseconds()), emptyList())

            if (replacing) {
                phone.manager().replace(listOf(trashed), "drive")
            } else {
                phone.applier().run {
                    apply(plan(listOf(trashed)), "drive")
                }
            }
            assertEquals(1, phone.db.draftDao().newDrafts().size)
            DefaultTrashRepository(phone.db, phone.media, phone.clock).purgeExpired(phone.clock.now() + 31.days)

            val left = phone.db.draftDao().newDrafts().single()
            assertEquals("<p>v2</p>", left.bodyHtml)
            assertEquals(listOf(name), phone.db.draftDao().media(left.key).map { it.fileName })
            phone.close()
        }
    }

    /** 복원이 도는 동안 열려 있던 쓰기 화면은 같은 저장본에 이어 씀 */
    @Test
    fun an_open_editor_keeps_text_and_photos_together_after_the_restore() = runTest {
        target.write("e")
        val name = target.leaveEdit("e")
        val drafts = target.db.draftDao()
        val opened = requireNotNull(drafts.get("e"))
        val trashed = MergeEntry(TestPhone.entry("e", updated = 50, deletedAt = target.clock.now().toEpochMilliseconds()), emptyList())
        target.manager().replace(listOf(trashed), "drive")

        drafts.upsert(opened.copy(bodyHtml = "<p>v3</p>"))

        val kept = drafts.newDrafts().single()
        assertEquals("<p>v3</p>", kept.bodyHtml)
        assertEquals(listOf(name), drafts.media(kept.key).map { it.fileName })
    }

    /** 수정 화면을 열어만 본 일기. 되돌리면 이어 쓸 글이 남지 않음 */
    @Test
    fun an_untouched_edit_is_not_offered_after_rolling_back() = runTest {
        target.write("e")
        val drafts = target.db.draftDao()
        drafts.openEdit("e", 1, target.db.entryDao(), target.db.mediaDao())
        val trashed = MergeEntry(TestPhone.entry("e", deletedAt = target.clock.now().toEpochMilliseconds()), emptyList())
        val manager = target.manager()
        manager.replace(listOf(trashed), "drive")

        assertTrue(manager.rollBack())

        assertEquals(emptyList(), drafts.newDrafts())
    }

    /** 열어만 본 수정본은 휴지통을 비울 때 일기와 함께 지움. 지운 일기가 새 일기로 돌아오지 않음 */
    @Test
    fun an_untouched_edit_goes_when_the_trash_is_emptied() = runTest {
        target.write("e")
        val drafts = target.db.draftDao()
        drafts.openEdit("e", 1, target.db.entryDao(), target.db.mediaDao())
        val trashed = MergeEntry(TestPhone.entry("e", deletedAt = target.clock.now().toEpochMilliseconds()), emptyList())
        target.manager().replace(listOf(trashed), "drive")

        DefaultTrashRepository(target.db, target.media, target.clock).empty()

        assertEquals(emptyList(), drafts.newDrafts())
    }

    /** 다시 열었을 때 공간이 없으면 파일을 두고, 비운 뒤 마저 꺼냄 */
    @Test
    fun an_unmoved_file_waits_until_there_is_room() = runTest {
        cutBeforeMoving()
        target.storeFull = true
        target.freeBytes = 0
        target.controller(backgroundScope).resumePhotos()
        assertEquals(listOf(MediaStatus.PENDING.id), target.photoStates().values.toList())

        target.storeFull = false
        target.freeBytes = 1_000_000_000L
        target.controller(backgroundScope).resumePhotos()

        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
        assertEquals(emptyList(), target.heldFiles())
    }

    /** 공간이 끝내 나지 않아도 일기 사본은 이레 넘게 두지 않음 */
    @Test
    fun an_unmoved_file_is_not_kept_forever() = runTest {
        cutBeforeMoving()
        target.freeBytes = 0
        target.controller(backgroundScope).resumePhotos()
        assertEquals(1, target.heldFiles().size)

        target.clock.advance(3650.days)
        target.controller(backgroundScope).resumePhotos()

        assertEquals(emptyList(), target.heldFiles())
    }

    private suspend fun cutBeforeMoving() {
        val app = CoroutineScope(currentCoroutineContext() + Job())
        val cut = object : ForwardingFileSystem(fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target.isHeld) throw CancellationException("cut")
                super.atomicMove(source, target)
            }
        }
        try {
            val controller = target.controller(app, files = cut)
            prepare(controller)
            controller.merge()
            until { target.ids() == setOf("entry") }
            until { target.gate.tryEnter().also { if (it) target.gate.leave() } }
        } finally {
            app.coroutineContext.job.cancelAndJoin()
        }
    }

    /** 사진 X, Y가 든 2.8.1의 보관 파일에서 이어 꺼내야 하는 휴대폰. 돌려주는 것은 X만 든 다른 백업 */
    private suspend fun leaveHeldFile(): Path {
        source.write("entry")
        source.photo("entry", 0, "X")
        val onlyFirst = dir / "one.zip"
        source.exportTo(onlyFirst)
        source.photo("entry", 1, "Y")
        fs.createDirectories(requireNotNull(single.parent))
        source.exportTo(single)
        target.write("entry")
        target.db.mediaDao().insertAll(
            listOf("X", "Y").mapIndexed { i, content -> TestPhone.photoRow("entry", i, content).copy(status = MediaStatus.PENDING.id) }
        )
        target.store.update { it.copy(unpackUntil = target.clock.now() + 1.days) }
        return onlyFirst
    }

    /** 미리보기만 한 파일이 먼저 보관한 파일을 밀어내지 않음 */
    @Test
    fun a_file_only_previewed_does_not_replace_the_held_one() = runTest {
        val second = leaveHeldFile()
        assertIs<RestorePreparation.Ready>(target.controller(backgroundScope).prepareFile(fs.source(second)))

        target.controller(backgroundScope).resumePhotos()

        assertEquals(List(2) { MediaStatus.NORMAL.id }, target.photoStates().values.toList())
        assertEquals(emptyList(), target.heldFiles())
    }

    /** 다른 백업을 실제로 합쳐도 먼저 보관한 파일의 사진을 마저 꺼냄 */
    @Test
    fun merging_another_file_keeps_the_held_one() = runTest {
        val second = leaveHeldFile()
        val controller = target.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(controller.prepareFile(fs.source(second)))
        controller.merge()
        assertIs<RestoreState.Done>(controller.finished())
        target.dismiss(controller)
        assertEquals(1, target.photoStates().values.count { it == MediaStatus.PENDING.id })

        target.controller(backgroundScope).resumePhotos()

        assertEquals(setOf(MediaStatus.NORMAL.id), target.photoStates().values.toSet())
        assertEquals(emptyList(), target.heldFiles())
    }

    /** 먼저 보관한 파일에서 깨진 사진이 다른 파일에는 멀쩡함 */
    @Test
    fun a_photo_broken_in_one_held_file_comes_from_another() = runTest {
        cutBeforeMoving()
        val archive = fs.openZip(dir / "source.zip")
        val root = "/".toPath()
        val items = listOf(BundleExporter.MANIFEST, BundleExporter.SNAPSHOT).mapIndexed { index, name ->
            val path = dir / "item$index"
            fs.write(path) { write(archive.read(root / name) { readByteArray() }) }
            BundleItem(name, path)
        }
        val damaged = dir / "damaged".also { fs.write(dir / it) { writeUtf8("깨진 사진") } }
        fs.createDirectories(requireNotNull(single.parent))
        fs.sink(single).buffer().use {
            BundleWriter(fs).write(it, items + BundleItem("media/${TestPhone.hashOf("사진")}.jpg", damaged))
        }
        target.store.update { it.copy(unpackUntil = target.clock.now() + 1.days) }

        target.controller(backgroundScope).resumePhotos()

        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
    }

    /** 옮기지도 꺼내지도 못한 채 결과 화면을 닫음. 공간을 비우면 이어 꺼내야 함 */
    @Test
    fun closing_the_result_keeps_the_file_that_could_not_be_moved() = runTest {
        val jammed = object : ForwardingFileSystem(fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target.isHeld) throw IOException("묶음을 옮길 수 없음")
                super.atomicMove(source, target)
            }
        }
        val controller = target.controller(backgroundScope, files = jammed)
        prepare(controller)
        target.freeBytes = 0
        controller.merge()
        assertIs<RestoreState.Done>(controller.finished())
        controller.dismiss()

        target.freeBytes = 1_000_000_000L
        target.controller(backgroundScope).resumePhotos()

        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
    }

    /** 파일을 잠깐 읽지 못했다고 지우지 않음 */
    @Test
    fun a_file_that_could_not_be_read_once_is_read_next_time() = runTest {
        cutBeforeMoving()
        val unreadable = object : ForwardingFileSystem(fs) {
            override fun openReadOnly(file: Path): FileHandle {
                if (file.isHeld) throw IOException("읽을 수 없음")
                return super.openReadOnly(file)
            }
        }
        target.controller(backgroundScope, files = unreadable).resumePhotos()
        assertEquals(listOf(MediaStatus.PENDING.id), target.photoStates().values.toList())

        target.controller(backgroundScope).resumePhotos()

        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
    }

    /** 공간이 없어 같은 백업을 거듭 골라도 사본이 쌓이지 않음 */
    @Test
    fun picking_the_same_file_again_keeps_one_copy() = runTest {
        target.freeBytes = 10_000
        repeat(3) {
            target.clock.advance(1.days)
            val controller = target.controller(backgroundScope)
            target.freeBytes = 1_000_000_000L
            prepare(controller)
            target.freeBytes = 0
            controller.merge()
            assertIs<RestoreState.Done>(controller.finished())
            target.dismiss(controller)
        }

        assertEquals(1, target.heldFiles().size)
    }

    /** 목록과 크기가 같아도 사진이 깨진 사본. 먼저 보관한 멀쩡한 파일을 밀어내면 안 됨 */
    @Test
    fun a_damaged_copy_of_the_same_file_does_not_replace_the_good_one() = runTest {
        val first = target.controller(backgroundScope)
        prepare(first)
        target.freeBytes = 0
        first.merge()
        assertIs<RestoreState.Done>(first.finished())
        target.dismiss(first)

        val whole = fs.read(dir / "source.zip") { readByteString() }
        val at = whole.lastIndexOf("사진".encodeUtf8())
        assertTrue(at > 0)
        val damaged = whole.toByteArray().also { it[at] = 0 }
        target.clock.advance(1.days)
        val second = target.controller(backgroundScope)
        target.freeBytes = 1_000_000_000L
        assertIs<RestorePreparation.Ready>(second.prepareFile(Buffer().write(damaged)))
        second.merge()
        assertIs<RestoreState.Done>(second.finished())
        target.dismiss(second)

        target.controller(backgroundScope).resumePhotos()

        assertEquals(listOf(MediaStatus.NORMAL.id), target.photoStates().values.toList())
    }

    /** 스스로 휴지통에 넣은 일기의 글은 복원해도 이어 쓰라고 하지 않고, 휴지통을 비우면 함께 지움 */
    @Test
    fun an_edit_of_an_entry_the_user_trashed_goes_with_it() = runTest {
        target.write("e")
        target.leaveEdit("e")
        val now = target.clock.now().toEpochMilliseconds()
        target.db.entryDao().setDeletedAt("e", now, 20)

        target.applier().run { apply(plan(listOf(MergeEntry(TestPhone.entry("e", updated = 50, deletedAt = now), emptyList()))), "drive") }

        assertEquals(emptyList(), target.db.draftDao().newDrafts())
        assertEquals("<p>v2</p>", target.db.draftDao().get("e")?.bodyHtml)

        DefaultTrashRepository(target.db, target.media, target.clock).empty()
        assertEquals(null, target.db.draftDao().get("e"))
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
        assertEquals(emptyList(), target.heldFiles())
    }

    @Test
    fun a_failed_move_still_reads_the_selected_copy() = failedMove(loseCopy = false)

    @Test
    fun a_missing_copy_does_not_use_an_older_bundle() = failedMove(loseCopy = true)

    private fun failedMove(loseCopy: Boolean) = runTest {
        lateinit var selected: Path
        val until = target.clock.now() + 1.days
        val held = target.work / "unpacking" / "${until.toEpochMilliseconds()}.merged.zip"
        val jammed = object : ForwardingFileSystem(fs) {
            override fun atomicMove(source: Path, target: Path) {
                if (target.isHeld) {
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
        controller.merge()
        val result = assertIs<RestoreState.Done>(controller.finished()).result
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
