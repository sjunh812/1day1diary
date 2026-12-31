package org.sjhstudio.diary.core.data.diary

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Sink
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.model.AddPhotosResult
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.PhotoLimit
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.testing.TestClock

/** 임시 저장본에 사진을 더할 때 한도, 읽지 못한 그림, 저장 공간 */
class DraftPhotoAddTest {
    private val db = memoryDatabase()
    private val files = FakeFileSystem()
    private val clock = TestClock(T0)
    private var limit = PhotoLimit.FREE
    private val repository = DefaultDraftRepository(db, photoStore(files), clock) { limit }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun image(text: String) = bytesImage { text.encodeToByteArray() }

    @Test
    fun photo_limit_adds_only_what_fits_and_saving_still_works() = runTest {
        limit = 2
        repository.save(newDraft())

        val result = repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c")))

        assertEquals(AddPhotosResult.LimitReached(2, canUpgrade = true, added = 2), result)
        assertEquals(2, repository.draft(DraftKey.New()).first()?.photos?.size)
        assertTrue(assertNotNull(repository.draft(DraftKey.New()).first()).canSave())
    }

    @Test
    fun adding_exactly_up_to_the_limit_shows_no_notice() = runTest {
        limit = 3
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("b")))

        val result = repository.addPhotos(DraftKey.New(), listOf(image("c")))

        assertEquals(AddPhotosResult.Added(1), result)
    }

    @Test
    fun plus_limit_is_not_offered_an_upgrade() = runTest {
        limit = PhotoLimit.PLUS
        repository.save(newDraft())
        repeat(PhotoLimit.PLUS) { repository.addPhotos(DraftKey.New(), listOf(image("p$it"))) }

        assertEquals(
            AddPhotosResult.LimitReached(PhotoLimit.PLUS, canUpgrade = false, added = 0),
            repository.addPhotos(DraftKey.New(), listOf(image("more")))
        )
    }

    /** 복원이 일기를 휴지통에 넣어 새 일기로 저장할 글. 원래 일기의 찾을 수 없는 사진은 따라오지 않음 */
    @Test
    fun photos_of_an_entry_that_will_not_be_saved_over_do_not_fill_the_limit() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(*Array(PhotoLimit.FREE) { photo("p$it", "e1", it).copy(status = MediaStatus.MISSING) })
        repository.openEdit("e1")
        assertEquals(0, assertIs<AddPhotosResult.LimitReached>(repository.addPhotos(DraftKey.Edit("e1"), listOf(image("a")))).added)

        db.entryDao().setDeletedAt("e1", 1, 1)
        db.draftDao().markEntryChanged("e1")

        assertEquals(AddPhotosResult.Added(1), repository.addPhotos(DraftKey.Edit("e1"), listOf(image("a"))))
    }

    @Test
    fun an_entry_already_over_the_limit_keeps_its_photos_and_only_blocks_adding() = runTest {
        db.seed(entry("e1"))
        db.seedPhotos(*Array(12) { photo("p$it", "e1", it) })
        repository.openEdit("e1")

        val result = repository.addPhotos(DraftKey.Edit("e1"), listOf(image("a")))

        assertIs<AddPhotosResult.LimitReached>(result)
        repository.commit(DraftKey.Edit("e1"))
        assertEquals(12, db.mediaDao().forEntry("e1").size)
    }

    @Test
    fun same_photo_twice_is_one_file_and_two_rows() = runTest {
        repository.save(newDraft())

        repository.addPhotos(DraftKey.New(), listOf(image("a"), image("a")))

        val jpgs = files.list(MEDIA_DIR).filter { it.name.endsWith(".jpg") }
        assertEquals(1, jpgs.size)
        assertEquals(2, repository.draft(DraftKey.New()).first()?.photos?.size)
    }

    @Test
    fun an_unreadable_image_is_counted_and_leaves_no_files() = runTest {
        repository.save(newDraft())

        val result = repository.addPhotos(DraftKey.New(), listOf(bytesImage { ByteArray(0) }, image("a")))

        assertEquals(AddPhotosResult.Added(1, failed = 1), result)
        assertEquals(1, files.list(MEDIA_DIR).size)
    }

    /** 읽지 못한 그림이 자리를 차지해 한도 전에 멈추지 않음 */
    @Test
    fun an_unreadable_image_does_not_use_up_a_place() = runTest {
        limit = 2
        repository.save(newDraft())

        val result = repository.addPhotos(DraftKey.New(), listOf(bytesImage { ByteArray(0) }, image("a"), image("b")))

        assertEquals(AddPhotosResult.Added(2, failed = 1), result)
        val more = repository.addPhotos(DraftKey.New(), listOf(bytesImage { ByteArray(0) }, image("c")))
        assertEquals(AddPhotosResult.LimitReached(2, canUpgrade = true, added = 0), more)
    }

    /** 넣는 사이 뺀 사진은 되돌릴 수 있게 자리를 남김 */
    @Test
    fun a_photo_removed_while_adding_can_still_come_back() = runTest {
        limit = 2
        repository.save(newDraft())
        repository.addPhotos(DraftKey.New(), listOf(image("old")))
        val old = repository.draft(DraftKey.New()).first()!!.photos.single().fileName
        var removed: RemovedPhoto? = null
        val removing = PickedImage { write ->
            removed = repository.removePhoto(DraftKey.New(), old, 0)
            "a".encodeToByteArray().let { write(it, it.size) }
        }

        val result = repository.addPhotos(DraftKey.New(), listOf(removing, image("b")))

        assertEquals(AddPhotosResult.LimitReached(2, canUpgrade = true, added = 1), result)
        assertTrue(repository.restorePhoto(DraftKey.New(), assertNotNull(removed)))
        assertEquals(2, repository.draft(DraftKey.New()).first()?.photos?.size)
    }

    @Test
    fun no_space_stops_and_keeps_what_was_added() = runTest {
        var left = 2
        val full = FullDisk(files) { left-- <= 0 }
        val small = DefaultDraftRepository(db, photoStore(full, freeBytes = 0), clock) { limit }
        small.save(newDraft())

        assertEquals(AddPhotosResult.NoSpace(1), small.addPhotos(DraftKey.New(), listOf(image("a"), image("b"), image("c"))))
        assertEquals(1, small.draft(DraftKey.New()).first()?.photos?.size)
    }

    /** 공간이 넉넉한데 쓰지 못한 것을 공간 부족이라 하면 사용자가 엉뚱한 일을 하게 됨 */
    @Test
    fun a_failed_write_with_room_left_is_not_called_no_space() = runTest {
        val store = photoStore(files) { throw okio.IOException("sync failed") }
        val failing = DefaultDraftRepository(db, store, clock) { limit }
        failing.save(newDraft())

        val result = failing.addPhotos(DraftKey.New(), listOf(image("a"), image("b")))

        assertEquals(AddPhotosResult.NotStored(0), result)
        assertEquals(0, files.list(MEDIA_DIR).size)
    }

    /** 공간이 있으면 한 장을 쓰지 못해도 뒤에 고른 사진까지 버리지 않음 */
    @Test
    fun one_failed_write_does_not_drop_the_photos_after_it() = runTest {
        var reading = ""
        val store = photoStore(files) { if (reading == "b") throw okio.IOException("sync failed") }
        val failing = DefaultDraftRepository(db, store, clock) { limit }
        failing.save(newDraft())

        val picked = listOf("a", "b", "c").map { name -> bytesImage { name.also { reading = it }.encodeToByteArray() } }
        val result = failing.addPhotos(DraftKey.New(), picked)

        assertEquals(AddPhotosResult.NotStored(2), result)
        assertEquals(2, failing.draft(DraftKey.New()).first()?.photos?.size)
    }

    /**
     * 그림을 읽다 실패한 것은 공간 문제가 아님
     * 멈추지 않고 나머지를 더함
     */
    @Test
    fun an_image_that_cannot_be_read_is_counted_and_the_rest_are_added() = runTest {
        repository.save(newDraft())
        val io = bytesImage { throw okio.IOException("읽기 실패") }
        val other = bytesImage { throw IllegalStateException("파일이 사라짐") }

        val result = repository.addPhotos(DraftKey.New(), listOf(image("a"), io, other, image("b")))

        assertEquals(AddPhotosResult.Added(2, failed = 2), result)
        assertEquals(listOf(0, 1), db.draftDao().media(DraftKey.New().value).map { it.sortOrder })
    }
}

/**
 * 쓰기를 [full]이 참일 때부터 실패시킴
 * 저장 공간이 다 찬 기기
 */
private class FullDisk(delegate: FileSystem, private val full: () -> Boolean) : ForwardingFileSystem(delegate) {
    override fun sink(file: Path, mustCreate: Boolean): Sink {
        if (full()) throw okio.IOException("no space")
        return super.sink(file, mustCreate)
    }
}
