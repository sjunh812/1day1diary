package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.data.BackupList
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveErrorMapper
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.platform.ErrorArea
import org.sjhstudio.diary.core.platform.ErrorReporter
import org.sjhstudio.diary.core.testing.FakeDrive

/** 백업 목록을 읽지 못하면 까닭을 화면까지 넘기고, 고칠 수 있는 실패만 오류 보고에 남김 */
class RestoreListFailureTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var drive: FakeDrive
    private lateinit var phone: TestPhone
    private val reported = mutableListOf<Triple<ErrorArea, String, Long>>()
    private val errors = ErrorReporter { area, domain, code -> reported += Triple(area, domain, code) }

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "restore-list-${Random.nextLong()}"
        drive = FakeDrive(fs)
        phone = TestPhone(dir, drive, connected = true)
    }

    @AfterTest
    fun tearDown() {
        phone.close()
        fs.deleteRecursively(dir)
    }

    private fun failingWith(error: Exception) = object : DriveApi by drive {
        override suspend fun list(query: DriveQuery, pageToken: String?) = throw error
    }

    @Test
    fun a_refused_permission_says_account_and_is_reported() = runTest {
        val controller = phone.controller(
            backgroundScope,
            api = failingWith(DriveErrorMapper.map(403, "insufficientPermissions")),
            errors = errors
        )

        assertEquals(BackupList.Failed(BackupFailure.AUTH), controller.backups())
        assertEquals(listOf(Triple(ErrorArea.RESTORE_LIST, "drive.AUTH", 403L)), reported)
    }

    @Test
    fun a_refused_permission_asks_to_reconnect_on_the_backup_screen() = runTest {
        val controller = phone.controller(
            backgroundScope,
            api = failingWith(DriveErrorMapper.map(403, "insufficientPermissions")),
            errors = errors
        )

        controller.backups()

        assertEquals(BackupFailure.AUTH, phone.store.current().lastFailure)
    }

    @Test
    fun being_offline_is_not_reported() = runTest {
        val controller = phone.controller(backgroundScope, api = failingWith(DriveException(BackupFailure.OFFLINE)), errors = errors)

        assertEquals(BackupList.Failed(BackupFailure.OFFLINE), controller.backups())
        assertTrue(reported.isEmpty())
    }

    /** 목록 파일을 받다가 끊김. 드라이브에서 곧 정리될 백업이면 다시 받을 일이 없음 */
    @Test
    fun a_list_cut_midway_leaves_no_partial_file() = runTest {
        TestPhone(dir / "other", drive, name = "B").apply {
            write("one")
            clock.advance(1.days)
            assertIs<BackupOutcome.Done>(runner().run())
            close()
        }
        val cut =
            object : DriveApi by drive {
                override suspend fun download(fileId: String, to: Path): Long {
                    fs.write(to) { writeUtf8("{") }
                    throw DriveException(BackupFailure.OFFLINE)
                }
            }

        assertEquals(BackupList.Failed(BackupFailure.OFFLINE), phone.controller(backgroundScope, api = cut, errors = errors).backups())

        assertTrue(fs.listRecursively(phone.work).none { it.name.endsWith(".tmp") })
    }

    @Test
    fun an_unexpected_error_is_unknown_without_its_message() = runTest {
        val controller = phone.controller(backgroundScope, api = failingWith(IllegalStateException("user@example.com 일기")), errors = errors)

        assertEquals(BackupList.Failed(BackupFailure.UNKNOWN), controller.backups())
        assertEquals("IllegalStateException.UNKNOWN", reported.single().second)
    }
}
