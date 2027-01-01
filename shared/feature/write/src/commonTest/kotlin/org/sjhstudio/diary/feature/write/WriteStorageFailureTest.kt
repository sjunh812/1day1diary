package org.sjhstudio.diary.feature.write

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.sjhstudio.diary.core.data.diary.DraftRepository
import org.sjhstudio.diary.core.model.AddPhotosResult
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.Draft
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.DraftPhoto
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.PickedImage
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.testing.FakeContextTips
import org.sjhstudio.diary.core.testing.FakeDraftRepository
import org.sjhstudio.diary.core.testing.TestClock

// 저장 공간이 차서 임시 저장본을 쓰지 못해도 앱이 꺼지지 않고 쓴 글이 화면에 남는지(헌법 I)
@OptIn(ExperimentalCoroutinesApi::class)
class WriteStorageFailureTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = TestClock(Instant.parse("2026-11-01T12:00:00Z"))
    private val repository = FakeDraftRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(target: WriteTarget = WriteTarget.New(), drafts: FakeDraftRepository = repository) =
        testWriteViewModel(target, drafts, clock, TimeZone.UTC)

    private fun TestScope.events(vm: WriteViewModel): MutableList<WriteEvent> {
        val out = mutableListOf<WriteEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(out) }
        return out
    }

    private fun TestScope.failures(vm: WriteViewModel): MutableList<WriteFailure> {
        val out = mutableListOf<WriteFailure>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.failures.toList(out) }
        return out
    }

    private fun photo(name: String) = DraftPhoto("$name.jpg", name, 10, 10, 1)

    private fun draft(key: DraftKey, vararg photos: DraftPhoto) = Draft(
        key,
        LocalDate(2026, 11, 1),
        LocalTime(9, 0),
        "<p>글</p>",
        null,
        null,
        null,
        false,
        false,
        clock.now(),
        photos.toList()
    )

    @Test
    fun an_entry_that_cannot_be_read_is_never_overwritten() = runTest(dispatcher) {
        val drafts = FakeDraftRepository().apply { failReads = true }
        val vm = vm(WriteTarget.Edit("a"), drafts)
        advanceUntilIdle()

        assertTrue(vm.state.value.openFailed)
        val editor = FakeEditor(vm)
        editor.type("<p>빈 화면에 친 글</p>")
        advanceUntilIdle()
        vm.save()
        advanceUntilIdle()

        // 빈 화면에서 친 글로 원래 일기를 덮어쓰지 않음
        assertEquals(false, vm.state.value.canSave)
        assertTrue(drafts.committed.isEmpty())
    }

    @Test
    fun a_new_entry_opens_blank_when_the_old_draft_cannot_be_read() = runTest(dispatcher) {
        val original = draft(DraftKey.New(), photo("a"))
        val drafts = FakeDraftRepository(listOf(original)).apply { failReads = true }
        val vm = vm(WriteTarget.New(), drafts)
        val failures = failures(vm)
        advanceUntilIdle()

        assertEquals(false, vm.state.value.loading)
        assertEquals(false, vm.state.value.openFailed)
        // 쓰던 글이 사라진 것으로 보이지 않게 알림
        assertEquals(listOf(WriteFailure.CONTINUE), failures)
        drafts.failReads = false
        val editor = FakeEditor(vm)
        editor.type("<p>바로 쓴다</p>")
        advanceUntilIdle()
        assertEquals(true, vm.state.value.canSave)
        assertEquals(2, drafts.saved.size)
        assertTrue(original in drafts.saved)
        assertTrue(drafts.saved.single { it.key != original.key }.photos.isEmpty())
    }

    @Test
    fun a_failed_autosave_keeps_the_text_and_says_so() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.failWrites = true

        val editor = FakeEditor(vm)
        editor.type("<p>날아가면 안 되는 글</p>")
        advanceUntilIdle()

        assertTrue(vm.state.value.saveFailed)
        assertEquals("<p>날아가면 안 되는 글</p>", vm.editor.currentBody())
    }

    @Test
    fun a_later_autosave_writes_what_failed_and_clears_the_notice() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.failWrites = true
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        advanceUntilIdle()

        repository.failWrites = false
        editor.type("<p>글 더</p>")
        advanceUntilIdle()

        assertFalse(vm.state.value.saveFailed)
        assertEquals("<p>글 더</p>", repository.saved.single().bodyHtml)
    }

    @Test
    fun going_to_the_background_with_a_full_disk_stays_quiet() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        repository.failWrites = true

        vm.onStop()
        advanceUntilIdle()

        assertTrue(vm.state.value.saveFailed)
    }

    @Test
    fun closing_stays_on_the_screen_when_the_draft_cannot_be_kept() = runTest(dispatcher) {
        val vm = vm()
        val events = events(vm)
        val failures = failures(vm)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        repository.failWrites = true

        vm.close()
        assertTrue(vm.state.value.leaving)
        vm.fields.selectMood(Mood.entries.first())
        assertNull(vm.state.value.mood, "닫는 동안 고른 기분은 남지 않아 화면에도 보이지 않는다")
        advanceUntilIdle()

        assertFalse(vm.state.value.leaving)
        assertTrue(events.isEmpty(), "저장본이 없는데 닫으면 글을 잃는다")
        assertEquals(listOf(WriteFailure.CLOSE), failures)
        assertFalse(vm.state.value.saveFailed, "[저장]을 누르지 않았는데 저장 실패라고 하지 않는다")

        repository.failWrites = false
        vm.close()
        advanceUntilIdle()
        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
    }

    @Test
    fun adding_photos_with_a_full_disk_says_there_is_no_room() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.nextAddResult = AddPhotosResult.NoSpace(0)

        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        assertEquals(PhotoNotice.NoSpace, vm.state.value.photoNotice)
    }

    /** 까닭을 모르면 공간 이야기를 꺼내지 않음 */
    @Test
    fun photos_that_cannot_be_stored_with_room_left_only_say_they_failed() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.nextAddResult = AddPhotosResult.NotStored(0)

        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        assertEquals(PhotoNotice.Failed, vm.state.value.photoNotice)
    }

    /** 들어간 사진이 보이는데 모두 실패했다고 하지 않음 */
    @Test
    fun photos_that_were_partly_added_say_only_some_failed() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.nextAddResult = AddPhotosResult.NotStored(1)

        vm.photos.addPhotos(listOf(pickedPhoto(1), pickedPhoto(2)))
        advanceUntilIdle()

        assertEquals(PhotoNotice.SomeFailed, vm.state.value.photoNotice)
    }

    /** 사진을 넣는 중에 떠나도 못 넣은 사진을 조용히 빼지 않음. 알린 뒤 다시 누르면 그대로 떠남 */
    @Test
    fun a_photo_that_fails_while_leaving_keeps_the_screen_open() = runTest(dispatcher) {
        val leave = mapOf<String, (WriteViewModel) -> Unit>("닫기" to { it.close() }, "저장" to { it.save() })
        for ((name, tap) in leave) {
            val gate = CompletableDeferred<Unit>()
            val drafts = FakeDraftRepository().apply {
                addGate = gate
                nextAddResult = AddPhotosResult.NoSpace(0)
            }
            val vm = vm(drafts = drafts)
            val events = events(vm)
            advanceUntilIdle()
            FakeEditor(vm).type("<p>글</p>")
            vm.photos.addPhotos(listOf(pickedPhoto(1)))
            advanceUntilIdle()

            tap(vm)
            gate.complete(Unit)
            advanceUntilIdle()

            assertTrue(events.isEmpty(), name)
            assertEquals(PhotoNotice.NoSpace, vm.state.value.photoNotice, name)
            assertFalse(vm.state.value.leaving, name)
            assertFalse(vm.state.value.saving, name)

            tap(vm)
            advanceUntilIdle()
            assertEquals(1, events.size, name)
        }
    }

    @Test
    fun a_photo_change_that_fails_while_leaving_keeps_the_screen_open() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val drafts = object : DraftRepository by fake {
            override suspend fun reorderPhotos(key: DraftKey, order: List<Int>) {
                gate.await()
                error("순서를 적지 못함")
            }
        }
        val vm = testWriteViewModel(WriteTarget.Edit("e1"), drafts, clock, TimeZone.UTC)
        val events = events(vm)
        val failures = failures(vm)
        advanceUntilIdle()

        vm.photos.movePhoto(0, 1)
        vm.save()
        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertEquals(listOf(WriteFailure.PHOTO_MOVE), failures)
        assertFalse(vm.state.value.leaving)
    }

    /** 연달아 고른 사진 가운데 앞의 것만 실패해도 까닭이 남음. 지워지면 저장이 말없이 멈춘 것으로 보임 */
    @Test
    fun a_later_photo_that_succeeds_keeps_the_earlier_failure() = runTest(dispatcher) {
        val gates = List(2) { CompletableDeferred<AddPhotosResult>() }
        var calls = 0
        val drafts = object : DraftRepository by repository {
            override suspend fun addPhotos(key: DraftKey, picked: List<PickedImage>) = gates[calls++].await()
        }
        val vm = testWriteViewModel(WriteTarget.New(), drafts, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()
        FakeEditor(vm).type("<p>글</p>")
        repeat(2) { vm.photos.addPhotos(listOf(pickedPhoto(it + 1))) }
        advanceUntilIdle()

        vm.save()
        gates[0].complete(AddPhotosResult.NoSpace(0))
        gates[1].complete(AddPhotosResult.Added(added = 1, failed = 0))
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertEquals(PhotoNotice.NoSpace, vm.state.value.photoNotice)
        assertFalse(vm.state.value.saving)
    }

    /** 버리지 못해 남은 화면에서 앞서 실패한 사진 때문에 저장이 말없이 멈추지 않음 */
    @Test
    fun a_photo_that_failed_before_a_failed_discard_does_not_block_saving() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val drafts = FakeDraftRepository().apply {
            addGate = gate
            nextAddResult = AddPhotosResult.NoSpace(0)
        }
        val vm = vm(drafts = drafts)
        val events = events(vm)
        advanceUntilIdle()
        FakeEditor(vm).type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()
        drafts.failWrites = true
        vm.discard()
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.leaving)

        drafts.failWrites = false
        vm.save()
        advanceUntilIdle()

        assertEquals(1, events.size)
    }

    /** 자리가 난 뒤에도 "10장까지"가 남지 않음 */
    @Test
    fun removing_a_photo_clears_the_last_notice() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val vm = vm(WriteTarget.Edit("e1"), drafts)
        advanceUntilIdle()
        drafts.nextAddResult = AddPhotosResult.LimitReached(added = 0, limit = 2, canUpgrade = false)
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()
        assertEquals(PhotoNotice.Limit(2, canUpgrade = false), vm.state.value.photoNotice)

        vm.photos.removePhoto(vm.state.value.photos[0], 0)
        advanceUntilIdle()

        assertEquals(null, vm.state.value.photoNotice)
    }

    /** 까닭을 모르는 실패에 공간 부족이라고 하지 않음 */
    @Test
    fun adding_photos_that_fail_for_an_unknown_reason_does_not_blame_storage() = runTest(dispatcher) {
        val drafts = object : DraftRepository by repository {
            override suspend fun addPhotos(key: DraftKey, picked: List<PickedImage>): AddPhotosResult = error("모르는 실패")
        }
        val vm = testWriteViewModel(WriteTarget.New(), drafts, clock, TimeZone.UTC)
        advanceUntilIdle()

        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        assertEquals(PhotoNotice.Failed, vm.state.value.photoNotice)
        assertFalse(vm.state.value.saveFailed)
    }

    /** 넣는 중에 저장했는데 한도에 닿으면 빠진 사진부터 알림. 다시 누르면 그대로 저장 */
    @Test
    fun reaching_the_photo_limit_while_saving_is_told_before_the_screen_closes() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val drafts = FakeDraftRepository().apply {
            addGate = gate
            nextAddResult = AddPhotosResult.LimitReached(added = 0, limit = 10, canUpgrade = true)
        }
        val vm = vm(drafts = drafts)
        val events = events(vm)
        advanceUntilIdle()
        FakeEditor(vm).type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        vm.save()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(events.isEmpty())
        assertEquals(PhotoNotice.Limit(10, canUpgrade = true), vm.state.value.photoNotice)

        vm.save()
        advanceUntilIdle()
        assertEquals(1, events.size)
    }

    /** 사진을 붙일 임시 저장본을 쓰지 못하면 저장 실패로 알리고 사진도 못 넣었다고 함 */
    @Test
    fun adding_photos_when_the_draft_cannot_be_written_says_both() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repository.failWrites = true

        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        assertEquals(PhotoNotice.Failed, vm.state.value.photoNotice)
        assertTrue(vm.state.value.saveFailed)
    }

    @Test
    fun removing_or_moving_a_photo_that_cannot_be_written_keeps_the_photos() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val vm = vm(WriteTarget.Edit("e1"), drafts)
        advanceUntilIdle()
        val failures = failures(vm)
        drafts.failWrites = true

        vm.photos.removePhoto(vm.state.value.photos[0], 0)
        advanceUntilIdle()

        var restored = false
        vm.photos.movePhoto(0, 1) { restored = true }
        advanceUntilIdle()

        assertTrue(restored)
        assertEquals(listOf(WriteFailure.PHOTO_REMOVE, WriteFailure.PHOTO_MOVE), failures)
        assertFalse(vm.state.value.saveFailed, "저장하던 것이 없어 저장 실패라고 하지 않는다")

        assertEquals(listOf("a", "b"), vm.state.value.photos.map { it.sha256 })
    }

    /** 되돌리지 못하면 조용히 넘어가지 않고 알림 */
    @Test
    fun an_undo_that_cannot_be_written_is_announced() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val vm = vm(WriteTarget.Edit("e1"), drafts)
        advanceUntilIdle()
        val failures = failures(vm)
        val removals = mutableListOf<RemovedPhoto>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.photoRemovals.toList(removals) }
        vm.photos.removePhoto(vm.state.value.photos[0], 0)
        advanceUntilIdle()

        drafts.failWrites = true
        vm.photos.undoRemovePhoto(removals.single())
        advanceUntilIdle()

        assertEquals(listOf(WriteFailure.PHOTO_UNDO), failures)
    }

    @Test
    fun a_failed_discard_stays_on_the_screen() = runTest(dispatcher) {
        val vm = vm()
        val events = events(vm)
        val failures = failures(vm)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        advanceTimeBy(2_000)
        repository.failWrites = true

        vm.discard()
        advanceUntilIdle()

        assertTrue(events.isEmpty())
        assertEquals(listOf(WriteFailure.DISCARD), failures)
        assertFalse(vm.state.value.saveFailed)
    }

    @Test
    fun a_failed_discard_of_the_offered_draft_keeps_the_offer() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(listOf(draft(DraftKey.New())))
        val vm = vm(drafts = drafts)
        advanceUntilIdle()
        assertTrue(vm.state.value.resume != null)
        drafts.failWrites = true

        vm.opening.discardOffered()
        advanceUntilIdle()

        assertEquals(WriteFailure.DISCARD, vm.state.value.resume?.failed, "지우지 못했으면 시트가 까닭과 함께 남는다")
    }

    @Test
    fun removing_the_last_photo_during_save_does_not_commit_an_empty_entry() = runTest(dispatcher) {
        val release = CompletableDeferred<Unit>()
        val only = photo("a")
        val original = draft(DraftKey.Edit("e1"), only).copy(bodyHtml = "")
        val fake = FakeDraftRepository(editable = mapOf("e1" to original))
        val drafts = object : DraftRepository by fake {
            override suspend fun removePhoto(key: DraftKey, fileName: String, near: Int): RemovedPhoto? {
                release.await()
                return fake.removePhoto(key, fileName, near)
            }
        }
        val vm = testWriteViewModel(WriteTarget.Edit("e1"), drafts, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()
        assertTrue(vm.state.value.canSave)
        vm.photos.removePhoto(only, 0)
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.state.value.saving)
        release.complete(Unit)
        advanceUntilIdle()
        assertTrue(events.isEmpty())
        assertFalse(vm.state.value.leaving)
        assertFalse(vm.state.value.canSave)
    }

    @Test
    fun leaving_waits_for_a_photo_reorder() = runTest(dispatcher) {
        val release = CompletableDeferred<Unit>()
        val fake = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val drafts = object : DraftRepository by fake {
            override suspend fun reorderPhotos(key: DraftKey, order: List<Int>) {
                release.await()
                fake.reorderPhotos(key, order)
            }
        }
        val vm = testWriteViewModel(WriteTarget.Edit("e1"), drafts, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()
        vm.photos.movePhoto(0, 1)
        vm.discard()
        advanceUntilIdle()
        assertTrue(events.isEmpty())
        release.complete(Unit)
        advanceUntilIdle()
        assertEquals(WriteEvent.Discarded, events.single())
    }

    /** 화면은 옮긴 칸 수만 넘김. 끝을 넘겨 끌면 지금 목록의 맨 끝에 놓임 */
    @Test
    fun dragging_a_photo_past_the_end_puts_it_last() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"), photo("c"))))
        val vm = vm(WriteTarget.Edit("e1"), drafts)
        advanceUntilIdle()

        vm.photos.movePhoto(0, 5)
        advanceUntilIdle()

        assertEquals(listOf("b", "c", "a"), vm.state.value.photos.map { it.sha256 })
    }

    /** 사진 순서 팁이 알리려던 끌어 옮기기를 이미 했으면 팁을 끝냄 */
    @Test
    fun moving_a_photo_ends_the_reorder_tip() = runTest(dispatcher) {
        val drafts = FakeDraftRepository(editable = mapOf("e1" to draft(DraftKey.Edit("e1"), photo("a"), photo("b"))))
        val tips = FakeContextTips()
        val vm = testWriteViewModel(WriteTarget.Edit("e1"), drafts, clock, TimeZone.UTC, tips = tips)
        advanceUntilIdle()

        vm.photos.movePhoto(0, 1)
        advanceUntilIdle()

        assertEquals(listOf(ContextTip.PHOTO_REORDER), tips.done)
    }

    @Test
    fun finishing_an_earlier_autosave_does_not_mark_a_later_edit_saved() = runTest(dispatcher) {
        val release = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val slow = object : DraftRepository by repository {
            override suspend fun save(draft: Draft) {
                started.complete(Unit)
                release.await()
                repository.save(draft)
            }
        }
        val model = testWriteViewModel(WriteTarget.New(), slow, clock, TimeZone.UTC)
        advanceUntilIdle()
        FakeEditor(model).type("<p>글</p>")
        model.fields.selectMood(Mood.entries.first())
        advanceTimeBy(1_100)
        assertTrue(started.isCompleted)
        model.fields.selectMood(Mood.entries.last())
        release.complete(Unit)
        advanceUntilIdle()
        assertEquals(Mood.entries.last(), repository.saved.single().mood)
    }

    @Test
    fun saving_stops_editing_until_the_screen_closes_or_the_write_fails() = runTest(dispatcher) {
        val release = CompletableDeferred<Unit>()
        val slow = object : DraftRepository by repository {
            override suspend fun save(draft: Draft) {
                release.await()
                repository.save(draft)
            }
        }
        val model = testWriteViewModel(WriteTarget.New(), slow, clock, TimeZone.UTC)
        advanceUntilIdle()
        FakeEditor(model).type("<p>기록</p>")
        model.save()
        advanceUntilIdle()
        assertTrue(model.state.value.leaving)
        repository.failWrites = true
        release.complete(Unit)
        advanceUntilIdle()
        assertTrue(model.state.value.saveFailed)
        assertFalse(model.state.value.leaving)
    }
}
