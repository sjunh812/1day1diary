package org.sjhstudio.diary.feature.write

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import okio.IOException
import org.sjhstudio.diary.core.data.diary.DraftRepository
import org.sjhstudio.diary.core.model.Draft
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.RemovedPhoto
import org.sjhstudio.diary.core.testing.FakeDraftRepository
import org.sjhstudio.diary.core.testing.TestClock

// 앱이 종료되거나 잠겼다 돌아와도, 연타해도 쓴 글을 잃지 않는지(헌법 I)
@OptIn(ExperimentalCoroutinesApi::class)
class WriteDraftSafetyTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = TestClock(Instant.parse("2026-11-01T12:00:00Z"))
    private val today = LocalDate(2026, 11, 1)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(repository: FakeDraftRepository, target: WriteTarget = WriteTarget.New()) =
        testWriteViewModel(target, repository, clock, TimeZone.UTC)

    private fun draft(key: DraftKey = DraftKey.New(), body: String = "<p>쓰던 글</p>") =
        Draft(key, today, LocalTime(9, 0), body, null, null, null, false, false, clock.now())

    private fun TestScope.events(vm: WriteViewModel): MutableList<WriteEvent> {
        val out = mutableListOf<WriteEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.toList(out) }
        return out
    }

    /** 첫 자동 저장이 도는 중에 다 지우고 닫음. 저장소는 같은 저장본의 일을 한 줄로 세움 */
    @Test
    fun clearing_and_closing_during_the_first_autosave_leaves_no_draft() = runTest(dispatcher) {
        val release = CompletableDeferred<Unit>()
        val fake = FakeDraftRepository()
        val order = Mutex()
        val slow = object : DraftRepository by fake {
            override suspend fun save(draft: Draft) = order.withLock {
                release.await()
                fake.save(draft)
            }

            override suspend fun discard(key: DraftKey) = order.withLock { fake.discard(key) }
        }
        val model = testWriteViewModel(WriteTarget.New(), slow, clock, TimeZone.UTC)
        val received = events(model)
        advanceUntilIdle()

        val editor = FakeEditor(model)
        editor.type("<p>v1</p>")
        advanceUntilIdle()
        editor.type("", hasText = false)
        model.close()
        advanceUntilIdle()
        release.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), received)
        assertNull(fake.latestNew())
    }

    @Test
    fun a_photo_arriving_before_the_draft_is_read_keeps_the_draft() = runTest(dispatcher) {
        val key = DraftKey.New("new-1")
        val repository = FakeDraftRepository(listOf(draft(key, body = "<p>남겨 둔 글</p>")))
        // 카메라에서 돌아온 결과가 화면 모델이 글을 읽기 전에 들어옴
        val vm = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC, restored = RestoredDraft(key.value))
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        val saved = repository.saved.single()
        assertEquals("<p>남겨 둔 글</p>", saved.bodyHtml)
        assertEquals(today, saved.date)
        assertEquals(1, saved.photos.size)
        assertEquals(null, vm.state.value.resume)
    }

    /** 글을 다 지운 채 앱이 꺼지면 빈 저장본이 지난 날짜로 남음 */
    @Test
    fun a_blank_page_does_not_take_the_date_of_an_old_empty_draft() = runTest(dispatcher) {
        val repository = FakeDraftRepository(listOf(draft(body = "").copy(date = LocalDate(2026, 10, 30))))
        val opened = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC)
        advanceUntilIdle()

        val restored =
            testWriteViewModel(
                WriteTarget.New(),
                repository,
                clock,
                TimeZone.UTC,
                restored = RestoredDraft(opened.state.value.draftKey.orEmpty())
            )
        advanceUntilIdle()

        assertEquals(today, restored.state.value.date)
    }

    @Test
    fun closing_an_unchanged_draft_keeps_the_last_edit_time() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        val closed = events(vm)
        advanceUntilIdle()
        vm.opening.continueDraft()
        advanceUntilIdle()
        clock.advance(60.seconds)

        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), closed)
        val saved = repository.saved.single()
        assertEquals(offered.updatedAt, saved.updatedAt)
        assertEquals(offered, saved)
    }

    @Test
    fun closing_immediately_after_typing_keeps_the_last_letter_and_edit_time() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        val closed = events(vm)
        advanceUntilIdle()
        vm.opening.continueDraft()
        advanceUntilIdle()
        clock.advance(60.seconds)

        val text = "<p>쓰던 글에 이어 한글</p>"
        FakeEditor(vm).type(text)
        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), closed)
        val saved = repository.saved.single()
        assertEquals(offered.key, saved.key)
        assertEquals(text, saved.bodyHtml)
        assertEquals(clock.now(), saved.updatedAt)
    }

    @Test
    fun a_restored_screen_continues_without_asking_again() = runTest(dispatcher) {
        val key = DraftKey.New("new-1")
        val repository = FakeDraftRepository(listOf(draft(key), draft(DraftKey.New("new-2"))))

        val vm = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC, restored = RestoredDraft(key.value))
        advanceUntilIdle()

        assertEquals(null, vm.state.value.resume)
        assertEquals(key.value, vm.state.value.draftKey)
    }

    /** 고치던 일기가 복원으로 사라졌으면 새 일기를 쓸 때 그 글을 이어 쓸 수 있음 */
    @Test
    fun an_edit_whose_entry_is_gone_can_be_continued_as_a_new_entry() = runTest(dispatcher) {
        val lost = DraftKey.Edit("gone")
        val repository = FakeDraftRepository(listOf(draft(lost, body = "<p>고치던 글</p>"))).apply { changedByRestore += "gone" }
        val vm = vm(repository)
        advanceUntilIdle()
        assertEquals("고치던 글", vm.state.value.resume?.preview)

        vm.opening.continueDraft()
        advanceUntilIdle()
        assertFalse(vm.state.value.isEdit)
        vm.save()
        advanceUntilIdle()

        assertEquals(listOf<DraftKey>(lost), repository.committed)
    }

    @Test
    fun discarding_from_the_offer_does_not_overwrite_another_draft() = runTest(dispatcher) {
        clock.advance(1.seconds)
        val older = draft(DraftKey.New(), body = "<p>글 A</p>")
        clock.advance(1.seconds)
        val newer = draft(DraftKey.New("new-2"), body = "<p>글 B</p>")
        val repository = FakeDraftRepository(listOf(older, newer))
        val vm = vm(repository)
        advanceUntilIdle()

        vm.opening.discardOffered()
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>새 글</p>")
        advanceTimeBy(2_000)
        advanceUntilIdle()

        assertEquals(setOf("<p>글 A</p>", "<p>새 글</p>"), repository.saved.map { it.bodyHtml }.toSet())
    }

    @Test
    fun starting_fresh_empties_the_editor() = runTest(dispatcher) {
        val repository = FakeDraftRepository(listOf(draft()))
        val vm = vm(repository)
        advanceUntilIdle()
        val before = vm.state.value.bodyVersion

        vm.opening.startFresh()

        assertEquals(before + 1, vm.state.value.bodyVersion)
        assertEquals("", vm.editor.currentBody())
    }

    @Test
    fun closing_twice_closes_once() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")

        vm.close()
        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
    }

    @Test
    fun a_left_edit_that_matches_the_entry_is_not_kept() = runTest(dispatcher) {
        val key = DraftKey.Edit("e1")
        val repository = FakeDraftRepository(editable = mapOf("e1" to draft(key)))
        // 앱이 다시 떠서 전에 만든 저장본을 이어 연 때
        repository.openEdit("e1")
        val vm = vm(repository, WriteTarget.Edit("e1"))
        val events = events(vm)
        advanceUntilIdle()

        vm.close()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), events)
        assertEquals(listOf<DraftKey>(key), repository.discarded)
    }

    @Test
    fun closing_waits_for_photos_being_added() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeDraftRepository().apply { addGate = gate }
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()
        assertTrue(vm.state.value.addingPhotos)

        vm.close()
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, repository.saved.single().photos.size)
        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
        assertFalse(vm.state.value.addingPhotos)
    }

    /** 사진을 기다리는 사이 앱이 꺼져도 마지막에 쓴 글이 남음 */
    @Test
    fun leaving_writes_the_text_before_waiting_for_photos() = runTest(dispatcher) {
        val leave = mapOf<String, (WriteViewModel) -> Unit>("닫기" to { it.close() }, "저장" to { it.save() })
        for ((name, tap) in leave) {
            val gate = CompletableDeferred<Unit>()
            val repository = FakeDraftRepository().apply { addGate = gate }
            val vm = vm(repository)
            advanceUntilIdle()
            val editor = FakeEditor(vm)
            editor.type("<p>글</p>")
            vm.photos.addPhotos(listOf(pickedPhoto(1)))
            advanceUntilIdle()

            editor.type("<p>글과 뒤에 쓴 글</p>")
            tap(vm)
            runCurrent()

            assertEquals("<p>글과 뒤에 쓴 글</p>", repository.saved.single().bodyHtml, name)
            gate.complete(Unit)
            advanceUntilIdle()
        }
    }

    /** Room은 사진을 적은 뒤 조금 늦게 알림. 화면이 아직 모른다고 빈 글로 보면 사진을 잃음 */
    @Test
    fun a_photo_the_screen_has_not_seen_yet_is_kept_on_closing() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeDraftRepository().apply { addGate = gate }
        var reads = 0
        val slow =
            object : DraftRepository by fake {
                override fun draft(key: DraftKey): Flow<Draft?> = if (reads++ == 0) emptyFlow() else fake.draft(key)
            }
        val vm = testWriteViewModel(WriteTarget.New(), slow, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()
        vm.photos.addPhotos(listOf(pickedPhoto(1)))
        advanceUntilIdle()

        vm.close()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = true)), events)
    }

    @Test
    fun a_double_tap_on_remove_takes_one_photo() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1), pickedPhoto(2)))
        advanceUntilIdle()

        // 화면이 아직 바뀌기 전이라 같은 사진을 두 번 누름
        val first = vm.state.value.photos[0]
        vm.photos.removePhoto(first, 0)
        vm.photos.removePhoto(first, 0)
        advanceUntilIdle()
        assertEquals(1, repository.saved.single().photos.size)

        vm.photos.removePhoto(vm.state.value.photos[0], 0)
        advanceUntilIdle()
        assertEquals(0, repository.saved.single().photos.size)
    }

    // 앞 사진을 뺀 소식이 화면에 닿기 전에 다음 사진을 빼도 고른 두 장이 빠짐
    @Test
    fun removing_two_photos_quickly_removes_the_two_chosen() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1), pickedPhoto(2), pickedPhoto(3)))
        advanceUntilIdle()
        val (a, b, c) = vm.state.value.photos

        vm.photos.removePhoto(a, 0)
        vm.photos.removePhoto(b, 1)
        advanceUntilIdle()

        assertEquals(listOf(c), repository.saved.single().photos)
    }

    // 잘못 뺀 사진은 토스트의 [되돌리기]로 원래 자리에 돌아옴
    @Test
    fun undo_puts_a_removed_photo_back_in_place() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()
        val editor = FakeEditor(vm)
        editor.type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1), pickedPhoto(2), pickedPhoto(3)))
        advanceUntilIdle()
        val before = repository.saved.single().photos

        val removals = mutableListOf<RemovedPhoto>()
        backgroundScope.launch { vm.photoRemovals.collect { removals += it } }
        vm.photos.removePhoto(vm.state.value.photos[1], 1)
        advanceUntilIdle()
        assertEquals(1, removals.size)
        assertEquals(2, repository.saved.single().photos.size)

        vm.photos.undoRemovePhoto(removals.single())
        advanceUntilIdle()
        assertEquals(before, repository.saved.single().photos)
    }

    /** 연달아 빼도 토스트마다 자기 사진을 되돌림 */
    @Test
    fun each_undo_brings_back_its_own_photo() = runTest(dispatcher) {
        val repository = FakeDraftRepository()
        val vm = vm(repository)
        advanceUntilIdle()
        FakeEditor(vm).type("<p>글</p>")
        vm.photos.addPhotos(listOf(pickedPhoto(1), pickedPhoto(2), pickedPhoto(3)))
        advanceUntilIdle()
        val before = repository.saved.single().photos
        val removals = mutableListOf<RemovedPhoto>()
        backgroundScope.launch { vm.photoRemovals.collect { removals += it } }

        vm.photos.removePhoto(before[1], 1)
        vm.photos.removePhoto(before[2], 1)
        advanceUntilIdle()
        vm.photos.undoRemovePhoto(removals.first())
        advanceUntilIdle()

        assertEquals(listOf(before[0], before[1]), repository.saved.single().photos)
    }

    @Test
    fun discarding_shows_only_for_a_draft_left_before() = runTest(dispatcher) {
        val key = DraftKey.Edit("e1")
        val fresh = vm(FakeDraftRepository(editable = mapOf("e1" to draft(key))), WriteTarget.Edit("e1"))
        advanceUntilIdle()
        fresh.fields.selectMood(Mood.entries.first())
        assertFalse(fresh.state.value.canDiscard)

        val repository = FakeDraftRepository(editable = mapOf("e1" to draft(key)))
        repository.openEdit("e1")
        val left = vm(repository, WriteTarget.Edit("e1"))
        advanceUntilIdle()
        assertTrue(left.state.value.canDiscard)
    }

    /** 닫히는 전환 중에 뒤로 가기가 또 오면 닫힘이 두 번 나가 밑의 화면까지 닫혔음 */
    @Test
    fun leaving_the_resume_sheet_and_pressing_back_again_closes_once() = runTest(dispatcher) {
        val repository = FakeDraftRepository(listOf(draft()))
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()

        vm.opening.leaveOffer()
        vm.close()
        vm.opening.leaveOffer()
        advanceUntilIdle()

        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), events)
    }

    @Test
    fun discard_applies_only_to_the_offered_draft_even_after_a_second_tap() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        advanceUntilIdle()
        clock.advance(1.seconds)
        val other = draft(DraftKey.New("new-2"))
        repository.save(other)

        vm.opening.discardOffered()
        vm.opening.discardOffered()
        advanceUntilIdle()

        assertEquals(listOf(other.key), repository.saved.map { it.key })
    }

    @Test
    fun continuing_a_draft_removed_elsewhere_opens_a_blank_page() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        advanceUntilIdle()
        repository.discard(offered.key)

        vm.opening.continueDraft()
        advanceUntilIdle()

        assertEquals(null, vm.state.value.resume)
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.draftKey != offered.key.value)
    }

    @Test
    fun a_missing_draft_does_not_reopen_the_writer_after_closing() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        val events = events(vm)
        advanceUntilIdle()
        repository.discard(offered.key)

        val before = vm.state.value.bodyVersion
        vm.opening.continueDraft()
        vm.close()
        advanceUntilIdle()

        assertEquals(before, vm.state.value.bodyVersion)
        assertEquals(1, events.filterIsInstance<WriteEvent.Closed>().size)
    }

    @Test
    fun continue_uses_the_draft_shown_in_the_offer() = runTest(dispatcher) {
        val offered = draft(DraftKey.New("new-1"))
        val repository = FakeDraftRepository(listOf(offered))
        val vm = vm(repository)
        advanceUntilIdle()
        clock.advance(1.seconds)
        repository.save(draft(DraftKey.New("new-2")))

        vm.opening.continueDraft()
        advanceUntilIdle()

        assertEquals(offered.key.value, vm.state.value.draftKey)
    }

    @Test
    fun leaving_while_the_offered_draft_is_discarded_closes_once() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeDraftRepository(listOf(draft(DraftKey.New("new-1"))))
        val slow =
            object : DraftRepository by fake {
                override suspend fun discard(key: DraftKey) {
                    gate.await()
                    fake.discard(key)
                }
            }
        val vm = testWriteViewModel(WriteTarget.New(), slow, clock, TimeZone.UTC)
        val events = events(vm)
        advanceUntilIdle()

        vm.opening.discardOffered()
        vm.close()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()
        vm.close()
        advanceUntilIdle()

        assertTrue(fake.saved.isEmpty())
        assertTrue(vm.state.value.leaving)
        assertEquals(listOf<WriteEvent>(WriteEvent.Closed(keptDraft = false)), events)
    }

    @Test
    fun a_continued_draft_stays_open_for_reading_after_the_app_restarts() = runTest(dispatcher) {
        val key = DraftKey.New("new-1")
        val repository = FakeDraftRepository(listOf(draft(key)))
        val vm = testWriteViewModel(WriteTarget.New(), repository, clock, TimeZone.UTC, restored = RestoredDraft(key.value, resumed = true))
        advanceUntilIdle()

        assertFalse(vm.state.value.startsWriting)
        assertTrue(vm.state.value.canDiscard)
    }

    @Test
    fun a_draft_that_cannot_be_read_says_so_and_is_offered_again() = runTest(dispatcher) {
        val fake = FakeDraftRepository(listOf(draft(DraftKey.New("new-1"))))
        val broken =
            object : DraftRepository by fake {
                override fun draft(key: DraftKey): Flow<Draft?> = flow { throw IOException("읽기 실패") }
            }
        val vm = testWriteViewModel(WriteTarget.New(), broken, clock, TimeZone.UTC)
        advanceUntilIdle()

        vm.opening.continueDraft()
        advanceUntilIdle()

        assertEquals(WriteFailure.CONTINUE, vm.state.value.resume?.failed)
        assertEquals("new-1", vm.state.value.resume?.key?.value)
    }
}
