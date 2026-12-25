package org.sjhstudio.diary.core.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import okio.Path
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.model.RESTORE_FROM_FILE
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.RestorePreparation
import org.sjhstudio.diary.core.model.RestoreState

/** 복원하면 화면에 보인 그 백업이 들어오는지 확인. 드라이브 찾기나 앞 화면 정리가 끼어들어도 바뀌지 않아야 함 */
internal class PreviewedBackupTest : RestoreFixture() {
    /** 일기 하나가 든 백업 파일 */
    private suspend fun fileWith(id: String): Path {
        val other = TestPhone(dir / "other", drive, name = "C")
        other.write(id)
        return (dir / "$id.zip").also {
            other.exportTo(it)
            other.close()
        }
    }

    /** 받아 둔 일기 사본 */
    private fun copies() = listOf("incoming", "looked").filter { fs.exists(b.work / it) }

    @Test
    fun a_drive_search_does_not_swap_the_previewed_file() = runTest {
        a.write("drive")
        a.backUp()
        val file = fileWith("file")
        val restore = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(restore.prepareFile(fs.source(file)))

        assertNotNull(findBackupToOffer(restore, migrated = false))
        restore.mergedResult()

        assertEquals(setOf("file"), b.ids())
    }

    /** 권할 것이 없는 찾기도 준비한 백업을 비우지 않음. 비우면 [합치기]를 눌러도 아무 일이 없음 */
    @Test
    fun a_search_with_nothing_to_offer_keeps_the_preview() = runTest {
        a.write("same")
        a.backUp()
        b.write("same")
        val file = fileWith("file")
        val restore = b.controller(backgroundScope)
        restore.prepareFile(fs.source(file))

        assertNull(findBackupToOffer(restore, migrated = false))
        restore.mergedResult()

        assertEquals(setOf("same", "file"), b.ids())
    }

    @Test
    fun a_search_with_nothing_to_offer_leaves_no_copy() = runTest {
        a.write("same")
        a.backUp()
        b.write("same")

        assertNull(findBackupToOffer(b.controller(backgroundScope), migrated = false))

        assertEquals(emptyList(), copies())
    }

    /** 권한 백업을 열지 않으면 앱을 다시 열 때 받아 둔 일기 사본을 지움 */
    @Test
    fun an_offer_not_taken_is_cleared_on_the_next_open() = runTest {
        a.write("one")
        a.backUp()
        val restore = b.controller(backgroundScope)
        assertNotNull(findBackupToOffer(restore, migrated = false))
        assertTrue(copies().isNotEmpty())

        restore.resumePhotos()

        assertEquals(emptyList(), copies())
    }

    /** 앞 미리보기는 밀려 나간 뒤에 닫힘. 그사이 연 백업까지 지우지 않음 */
    @Test
    fun closing_the_last_preview_keeps_the_next_one() = runTest {
        a.write("one")
        a.backUp()
        a.write("two")
        a.backUp()
        val gate = CompletableDeferred<Unit>()
        val receiving = CompletableDeferred<Unit>()
        var slow = false
        val api = object : DriveApi by drive {
            override suspend fun download(fileId: String, to: Path): Long {
                if (slow) {
                    receiving.complete(Unit)
                    gate.await()
                }
                return drive.download(fileId, to)
            }
        }
        val restore = b.controller(backgroundScope, api = api)
        val backups = restore.backups().entriesOrNull.orEmpty()
        val closing = restore.ready(backups.first().snapshotName)

        slow = true
        val next = async { restore.ready(backups.last().snapshotName) }
        receiving.await()
        restore.discard(closing)
        gate.complete(Unit)
        next.await()
        // 정리가 뒤에서 돌 틈을 줌. 겹치지 않게 줄을 서므로 이 찾기가 끝나면 정리도 끝나 있음
        restore.look(backups.last().snapshotName)
        restore.mergedResult()

        assertFalse("two" in b.ids())
        assertEquals(setOf("one"), b.ids())
    }

    /** 넓은 화면에서는 두 탭에 확인 화면을 하나씩 열 수 있음 */
    private suspend fun RestoreController.previewedInTwoTabs(): Pair<RestorePreparation.Ready, RestorePreparation.Ready> {
        a.write("drive")
        a.backUp()
        b.write("mine")
        return ready() to assertIs<RestorePreparation.Ready>(prepareFile(fs.source(fileWith("file"))))
    }

    @Test
    fun closing_the_other_tabs_preview_keeps_this_one() = runTest {
        val restore = b.controller(backgroundScope)
        val (other, here) = restore.previewedInTwoTabs()

        restore.discard(other)
        // 정리가 먼저 줄을 서게 함. 이 찾기가 끝나면 정리도 끝나 있음
        testScheduler.runCurrent()
        restore.look(other.entry.snapshotName)

        assertEquals(here, restore.prepared)
        restore.mergedResult()
        assertEquals(setOf("mine", "file"), b.ids())
    }

    @Test
    fun a_backup_pushed_out_by_another_never_brings_the_other() = runTest {
        val restore = b.controller(backgroundScope)
        val (other, _) = restore.previewedInTwoTabs()

        restore.replace(other)
        assertEquals(RestoreState.Failed(RestoreFailure.GONE), restore.finished())
        restore.retry()
        assertEquals(RestoreState.Failed(RestoreFailure.GONE), restore.finished())

        assertEquals(setOf("mine"), b.ids())
    }

    @Test
    fun a_backup_pushed_out_by_another_is_restored_after_receiving_it_again() = runTest {
        val restore = b.controller(backgroundScope)
        val (other, _) = restore.previewedInTwoTabs()

        assertEquals(other, restore.ready(other.entry.snapshotName))
        restore.mergedResult()

        assertEquals(setOf("mine", "drive"), b.ids())
    }

    /** 공간을 비우고 다시 시도하면 고른 방식 그대로 이어 감 */
    @Test
    fun a_failed_replace_is_tried_again_as_a_replace() = runTest {
        a.write("drive")
        a.backUp()
        b.write("mine")
        val restore = b.controller(backgroundScope)
        val shown = restore.ready()
        b.freeBytes = 0
        restore.replace(shown)
        assertEquals(RestoreState.Failed(RestoreFailure.NO_SPACE), restore.finished())
        assertEquals(setOf("mine"), b.ids())

        b.freeBytes = Long.MAX_VALUE
        restore.retry()

        assertIs<RestoreState.Done>(restore.finished())
        assertEquals(setOf("drive"), b.ids())
    }

    /** 고른 파일은 다시 받을 길이 없어 다시 고르게 함 */
    @Test
    fun a_picked_file_pushed_out_by_another_asks_to_pick_again() = runTest {
        val restore = b.controller(backgroundScope)
        assertIs<RestorePreparation.Ready>(restore.prepareFile(fs.source(fileWith("file"))))
        a.write("drive")
        a.backUp()
        restore.ready()

        val again = assertIs<RestorePreparation.Failed>(restore.prepare(RESTORE_FROM_FILE))

        assertEquals(RestoreFailure.GONE, again.reason)
    }

    /** 앞 복원의 결과를 닫아도 그사이 다른 탭에서 연 확인 화면은 남음 */
    @Test
    fun closing_a_result_keeps_the_backup_opened_since() = runTest {
        a.write("drive")
        a.backUp()
        val restore = b.controller(backgroundScope)
        restore.ready()
        restore.mergedResult()
        val next = assertIs<RestorePreparation.Ready>(restore.prepareFile(fs.source(fileWith("file"))))

        restore.dismiss()
        restore.look(a.catalog().list().first().entry.snapshotName)

        assertEquals(next, restore.prepared)
        restore.mergedResult()
        assertEquals(setOf("drive", "file"), b.ids())
    }
}
