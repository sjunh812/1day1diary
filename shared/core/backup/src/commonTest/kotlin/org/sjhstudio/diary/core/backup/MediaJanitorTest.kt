package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.sjhstudio.diary.core.drive.DriveApi
import org.sjhstudio.diary.core.drive.DriveException
import org.sjhstudio.diary.core.drive.DriveFile
import org.sjhstudio.diary.core.drive.DriveNotFound
import org.sjhstudio.diary.core.drive.DrivePage
import org.sjhstudio.diary.core.drive.DriveQuery
import org.sjhstudio.diary.core.drive.NewFile
import org.sjhstudio.diary.core.model.BackupEntryState
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.testing.FakeDrive

/**
 * 어느 백업도 가리키지 않는 드라이브 사진 정리(contracts/backup-format.md "보관과 정리")
 * 가리키는 사진은 하나도 휴지통에 넣지 않음(헌법 I)
 */
class MediaJanitorTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path

    /** 드라이브 시계. 기기 시계와 따로 움직임 */
    private var serverNow = Instant.parse("2026-11-05T01:00:00Z")
    private lateinit var drive: FakeDrive
    private lateinit var phone: TestPhone
    private lateinit var other: TestPhone

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "media-janitor-${Random.nextLong()}"
        drive = FakeDrive(fs, time = { serverNow.toEpochMilliseconds() })
        phone = TestPhone(dir / "phone", drive, connected = true)
        other = TestPhone(dir / "other", drive, name = "Pixel 9", connected = true)
    }

    @AfterTest
    fun tearDown() {
        phone.close()
        other.close()
        fs.deleteRecursively(dir)
    }

    private fun photos(hash: String) = drive.visible.filter {
        it.props[DriveLayout.KEY_KIND] == DriveLayout.KIND_PHOTO &&
            it.name.startsWith(hash)
    }

    private fun onDrive(hash: String) = photos(hash).isNotEmpty()

    private fun markOf(hash: String) = photos(hash).single().props[DriveLayout.KEY_UNREF_SINCE]

    private fun inTrash(hash: String) = drive.trashedNames.any { it.startsWith(hash) }

    /** 백업 이름은 기기 시각이라 1분씩 띄워 같은 이름이 생기지 않게 함 */
    private suspend fun TestPhone.backUp(api: DriveApi = drive): BackupOutcome.Done {
        clock.advance(1.minutes)
        return assertIs<BackupOutcome.Done>(runner(api).run())
    }

    /** 같은 달에 여섯 번 더 백업해 앞선 백업을 보관 규칙(최근 5개 + 달마다 1개) 밖으로 밂 */
    private suspend fun TestPhone.pushOutOlderBackups() = repeat(6) { backUp() }

    /** 일기 하나에 사진을 붙여 백업한 뒤 그 일기를 지우고, 사진을 가리키던 백업이 밀려날 때까지 백업함 */
    private suspend fun TestPhone.unreferencedPhoto(entryId: String, content: String): String {
        write(KEEP)
        write(entryId)
        val hash = photo(entryId, 0, content)
        backUp()
        db.entryDao().deletePermanently(entryId)
        pushOutOlderBackups()
        return hash
    }

    /** 드라이브에 목록 파일 하나를 직접 둠 */
    private suspend fun plantManifest(name: String, text: String): DriveFile =
        phone.plant(name, text.encodeToByteArray(), mapOf(DriveLayout.KEY_KIND to DriveLayout.KIND_MANIFEST))

    @Test
    fun a_photo_a_backup_still_points_to_is_never_marked_or_trashed() = runTest {
        phone.write(KEEP)
        val hash = phone.photo(KEEP, 0, "남은 사진")
        phone.backUp()

        serverNow += 100.days
        phone.backUp()

        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
    }

    /** 사진 B의 파일을 잃고, B가 정상이던 백업은 모두 밀려난 휴대폰 */
    private suspend fun losesPhoto(): String {
        phone.write("e")
        phone.photo("e", 0, "A")
        val lost = phone.photo("e", 1, "B")
        phone.backUp()
        val row = phone.db.mediaDao().forEntry("e").single { it.sha256 == lost }
        phone.db.mediaDao().update(row.copy(status = MediaStatus.MISSING.id))
        fs.delete(phone.media / requireNotNull(row.fileName))
        phone.pushOutOlderBackups()
        return lost
    }

    /** 잃은 기기가 백업할 때는 드라이브에 없던 사진. 다른 기기가 나중에 올린 사본이 마지막 하나일 수 있음 */
    @Test
    fun a_lost_photo_another_phone_uploads_later_stays() = runTest {
        phone.write("e")
        phone.db.mediaDao().insertAll(listOf(TestPhone.photoRow("e", 0, "나중에 오른 사진").copy(status = MediaStatus.MISSING.id)))
        phone.backUp()
        val hash = other.unreferencedPhoto("theirs", "나중에 오른 사진")

        serverNow += 31.days
        other.backUp()

        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
    }

    /** 이 기기의 파일이 깨져 찾을 수 없다고 적힌 사진. 드라이브의 사본이 마지막 하나일 수 있음 */
    @Test
    fun a_photo_this_phone_lost_stays() = runTest {
        val lost = losesPhoto()
        serverNow += 31.days
        phone.backUp()

        assertTrue(onDrive(lost))
        assertNull(markOf(lost))
    }

    /** 같은 사진의 사본이 여럿이면 어느 것이 온전한지 모름. 목록을 올리기 전에 모두 지킴 */
    @Test
    fun every_copy_of_a_lost_photo_is_kept_before_the_list_is_uploaded() = runTest {
        val lost = losesPhoto()
        val good = drive.setProperties(photos(lost).single().id, mapOf(DriveLayout.KEY_UNREF_SINCE to "1"))
        drive.omitSha256 = true
        phone.plant(good.name, "깨진 사본".encodeToByteArray(), good.props, good.parents.single())
        drive.omitSha256 = false
        var marks = emptyList<String?>()
        drive.onUpload = { if (it.name.endsWith(".json")) marks = photos(lost).map { copy -> copy.props[DriveLayout.KEY_UNREF_SINCE] } }

        phone.backUp()

        assertEquals(listOf(null, null), marks)
    }

    @Test
    fun a_photo_with_another_copy_left_is_still_in_the_backup() = runTest {
        val lost = losesPhoto()
        val good = photos(lost).single()
        val gone = phone.plant(good.name, "B".encodeToByteArray(), good.props, good.parents.single())
        for (file in listOf(good, gone)) drive.setProperties(file.id, mapOf(DriveLayout.KEY_UNREF_SINCE to "1"))
        val deletedMeanwhile = object : DriveApi by drive {
            override suspend fun setProperties(fileId: String, props: Map<String, String?>): DriveFile =
                if (fileId == gone.id) throw DriveNotFound() else drive.setProperties(fileId, props)
        }

        phone.backUp(deletedMeanwhile)

        assertEquals(2, phone.catalog().list().maxBy { it.entry.createdAt }.entry.photoCount)
    }

    /** 2.8.1이 마지막으로 백업한 뒤 일기가 그대로여도, 잃은 사진을 적은 목록을 한 번 올림 */
    @Test
    fun an_updated_phone_names_its_lost_photos_once() = runTest {
        losesPhoto()
        phone.store.update { it.copy(lastSuccessFingerprint = it.lastSuccessFingerprint?.substringBeforeLast("|lost")) }

        assertIs<BackupOutcome.Done>(phone.runner().runIfChanged())
        assertEquals(BackupOutcome.Unchanged, phone.runner().runIfChanged())
    }

    @Test
    fun a_photo_another_phone_lost_stays() = runTest {
        val lost = losesPhoto()
        other.write("other")
        other.backUp()

        serverNow += 31.days
        other.backUp()

        assertTrue(onDrive(lost))
        assertNull(markOf(lost))
    }

    /** 2.8.1까지의 목록은 잃은 사진이 있다고만 하고 어느 사진인지 알리지 않음. 그 뒤에 오른 사진은 정리함 */
    @Test
    fun a_list_that_does_not_name_lost_photos_protects_only_older_photos() = runTest {
        val old = phone.unreferencedPhoto("old", "앞서 오른 사진")
        serverNow += 1.days
        val list = Manifest(
            snapshot = ManifestSnapshot(fileName = "snapshot.db", sha256 = "a".repeat(64)),
            counts = ManifestCounts(mediaRows = 2, mediaMissing = 1),
            media = listOf(ManifestMedia("b".repeat(64), "jpg", 40, inBackup = true))
        )
        val file = plantManifest("old-app.json", ManifestCodec.encode(list))
        serverNow += 1.days
        phone.write("new")
        val new = phone.photo("new", 0, "뒤에 오른 사진")
        phone.backUp()
        phone.db.entryDao().deletePermanently("new")
        phone.pushOutOlderBackups()

        serverNow += 31.days
        phone.backUp()
        assertTrue(onDrive(old))
        assertFalse(onDrive(new))

        drive.deleteByUser(file.id)
        phone.backUp()
        assertFalse(onDrive(old))
    }

    @Test
    fun an_unreferenced_photo_stays_on_day_29_and_goes_to_the_trash_after_30() = runTest {
        val hash = phone.unreferencedPhoto("gone", "지운 사진")
        val marked = serverNow
        assertNotNull(markOf(hash))

        serverNow = marked + 29.days
        phone.backUp()
        assertTrue(onDrive(hash))

        serverNow = marked + 30.days
        phone.backUp()
        assertFalse(onDrive(hash))
        assertTrue(inTrash(hash))
    }

    @Test
    fun a_photo_only_another_device_points_to_stays() = runTest {
        other.write("theirs")
        val hash = other.photo("theirs", 0, "다른 기기 사진")
        other.backUp()
        phone.write(KEEP)
        phone.backUp()

        serverNow += 40.days
        phone.backUp()
        phone.backUp()

        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
    }

    /** 다시 가리키면 기다린 날을 지우고, 다시 안 가리키게 된 날부터 30일을 새로 셈 */
    @Test
    fun pointing_again_clears_the_mark_and_restarts_the_wait() = runTest {
        val hash = phone.unreferencedPhoto("first", "같은 사진")
        val firstMark = serverNow

        serverNow = firstMark + 20.days
        phone.write("again")
        phone.photo("again", 0, "같은 사진")
        assertEquals(0, phone.backUp().photosUploaded)
        assertNull(markOf(hash))

        phone.db.entryDao().deletePermanently("again")
        phone.pushOutOlderBackups()
        val secondMark = serverNow
        assertNotNull(markOf(hash))

        serverNow = firstMark + 31.days
        phone.backUp()
        assertTrue(onDrive(hash))

        serverNow = secondMark + 30.days
        phone.backUp()
        assertFalse(onDrive(hash))
    }

    /** 복원한 기기가 아직 받지 못한 사진은 그 기기의 백업이 가리킴 */
    @Test
    fun a_photo_a_restored_device_is_still_fetching_stays() = runTest {
        phone.write(KEEP)
        phone.write("e1")
        val hash = phone.photo("e1", 0, "받는 중인 사진")
        phone.backUp()
        val latest = other.catalog().list().first { it.entry.state == BackupEntryState.Ready }
        other.applier().apply(other.planner().prepare(latest).plan, "drive")
        other.backUp()

        phone.db.entryDao().deletePermanently("e1")
        phone.pushOutOlderBackups()
        serverNow += 40.days
        phone.backUp()

        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
        other.fetcher().fetch()
        assertTrue(fs.exists(other.media / "$hash.jpg"))
    }

    /** 복원한 기기의 백업은 아직 받지 못한 사진의 시각도 목록 파일보다 먼저 지움 */
    @Test
    fun a_photo_a_restored_device_is_still_fetching_stays_while_its_backup_is_still_going() = runTest {
        phone.write(KEEP)
        phone.write("e1")
        val hash = phone.photo("e1", 0, "받는 중인 사진")
        phone.backUp()
        val latest = other.catalog().list().first { it.entry.state == BackupEntryState.Ready }
        other.applier().apply(other.planner().prepare(latest).plan, "drive")
        phone.db.entryDao().deletePermanently("e1")
        phone.pushOutOlderBackups()
        assertNotNull(markOf(hash))
        serverNow += 30.days
        var raced = false
        val slow =
            object : DriveApi by drive {
                override suspend fun uploadSmall(meta: NewFile, body: Path): DriveFile {
                    if (!raced && meta.name.endsWith(".json")) {
                        raced = true
                        phone.backUp()
                    }
                    return drive.uploadSmall(meta, body)
                }
            }

        other.backUp(slow)

        assertTrue(raced)
        assertTrue(onDrive(hash))
        other.fetcher().fetch()
        assertTrue(fs.exists(other.media / "$hash.jpg"))
    }

    /** 백업에 없다고 적힌 사진도 나중에 드라이브에 오르면 복원한 기기가 받아 감 */
    @Test
    fun a_photo_listed_as_not_in_the_backup_stays() = runTest {
        val hash = phone.unreferencedPhoto("gone", "적어만 둔 사진")
        plantManifest("listed.json", ManifestCodec.encode(Manifest(media = listOf(ManifestMedia(hash, "jpg", 1, inBackup = false)))))

        serverNow += 40.days
        phone.backUp()

        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
    }

    @Test
    fun a_broken_list_file_keeps_every_photo_until_it_is_gone() = runTest {
        val old = phone.unreferencedPhoto("old", "기다리던 사진")
        val broken = plantManifest("broken.json", "{깨진 목록")
        phone.write("new")
        val new = phone.photo("new", 0, "새로 안 가리키는 사진")
        phone.backUp()
        phone.db.entryDao().deletePermanently("new")
        phone.pushOutOlderBackups()

        serverNow += 40.days
        phone.backUp()
        assertTrue(onDrive(old))
        assertNull(markOf(new))

        drive.deleteByUser(broken.id)
        phone.backUp()
        assertFalse(onDrive(old))
        assertNotNull(markOf(new))
    }

    @Test
    fun a_list_file_that_cannot_be_downloaded_keeps_every_photo() = runTest {
        val hash = phone.unreferencedPhoto("gone", "기다리던 사진")
        other.write("theirs")
        other.backUp()
        val offline =
            object : DriveApi by drive {
                override suspend fun download(fileId: String, to: Path): Long = throw DriveException(BackupFailure.OFFLINE)
            }

        serverNow += 40.days
        phone.backUp(offline)
        assertTrue(onDrive(hash))

        phone.backUp()
        assertFalse(onDrive(hash))
    }

    /** 더 새 앱의 목록 파일은 사진을 다른 꼴로 가리킬 수 있음 */
    @Test
    fun a_list_file_from_a_newer_app_keeps_every_photo() = runTest {
        val hash = phone.unreferencedPhoto("gone", "기다리던 사진")
        val newer = plantManifest("newer.json", ManifestCodec.encode(Manifest(formatVersion = Manifest.FORMAT_VERSION + 1)))

        serverNow += 40.days
        phone.backUp()
        assertTrue(onDrive(hash))

        drive.deleteByUser(newer.id)
        phone.backUp()
        assertFalse(onDrive(hash))
    }

    @Test
    fun a_cut_while_marking_leaves_the_backup_done() = runTest {
        phone.write(KEEP)
        phone.write("gone")
        val hash = phone.photo("gone", 0, "지운 사진")
        phone.backUp()
        phone.db.entryDao().deletePermanently("gone")
        repeat(5) { phone.backUp() }
        val cut =
            object : DriveApi by drive {
                override suspend fun setProperties(fileId: String, props: Map<String, String?>): DriveFile =
                    throw DriveException(BackupFailure.OFFLINE)
            }

        phone.backUp(cut)

        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
        assertNull(phone.store.current().lastFailure)
        assertNull(markOf(hash))
        phone.backUp()
        assertNotNull(markOf(hash))
    }

    @Test
    fun a_cut_while_trashing_photos_leaves_the_backup_done() = runTest {
        val hash = phone.unreferencedPhoto("gone", "지운 사진")
        val photoIds = photos(hash).map { it.id }.toSet()
        val cut =
            object : DriveApi by drive {
                override suspend fun trash(fileId: String) {
                    if (fileId in photoIds) throw DriveException(BackupFailure.OFFLINE)
                    drive.trash(fileId)
                }
            }

        serverNow += 30.days
        phone.backUp(cut)

        assertEquals(phone.clock.now(), phone.store.current().lastSuccessAt)
        assertNull(phone.store.current().lastFailure)
        assertTrue(onDrive(hash))
        phone.backUp()
        assertFalse(onDrive(hash))
    }

    /** 날을 드라이브 시계로 적어 기기 시계가 틀린 기기가 적어도 다른 기기가 30일을 덜 기다리지 않음 */
    @Test
    fun a_phone_clock_set_back_does_not_shorten_the_wait() = runTest {
        phone.clock.setWallClock(Instant.parse("2025-01-01T00:00:00Z"))
        val hash = phone.unreferencedPhoto("gone", "지운 사진")
        other.write("theirs")

        serverNow += 1.days
        other.backUp()

        assertTrue(onDrive(hash))
    }

    /** 다른 기기가 먼저 휴지통에 넣었어도 남은 사진 정리는 이어 감 */
    @Test
    fun a_photo_another_device_already_trashed_does_not_stop_the_rest() = runTest {
        val first = phone.unreferencedPhoto("first", "첫째 사진")
        phone.write("second")
        val second = phone.photo("second", 0, "둘째 사진")
        phone.backUp()
        phone.db.entryDao().deletePermanently("second")
        phone.pushOutOlderBackups()
        val firstIds = photos(first).map { it.id }.toSet()
        val raced =
            object : DriveApi by drive {
                override suspend fun trash(fileId: String) {
                    if (fileId !in firstIds) return drive.trash(fileId)
                    drive.deleteByUser(fileId)
                    throw DriveNotFound()
                }
            }

        serverNow += 31.days
        phone.backUp(raced)

        assertFalse(onDrive(first))
        assertFalse(onDrive(second))
    }

    /** 다른 기기가 다시 쓰는 사진은 그 기기의 목록 파일이 오르기 전에 정리가 돌아도 남음 */
    @Test
    fun a_photo_another_device_reuses_stays_while_its_backup_is_still_going() = runTest {
        val hash = phone.unreferencedPhoto("gone", "다시 쓰는 사진")
        serverNow += 30.days
        other.write("again")
        other.photo("again", 0, "다시 쓰는 사진")
        var raced = false
        val slow =
            object : DriveApi by drive {
                override suspend fun uploadSmall(meta: NewFile, body: Path): DriveFile {
                    if (!raced && meta.name.endsWith(".json")) {
                        raced = true
                        phone.backUp()
                    }
                    return drive.uploadSmall(meta, body)
                }
            }

        assertEquals(0, other.backUp(slow).photosUploaded)

        assertTrue(raced)
        assertTrue(onDrive(hash))
        assertNull(markOf(hash))
    }

    /** 정리가 목록 파일을 읽은 뒤 다른 기기가 사진을 다시 가리켜도 휴지통에 넣지 않음 */
    @Test
    fun a_photo_pointed_to_again_after_the_lists_were_read_stays() = runTest {
        val hash = phone.unreferencedPhoto("gone", "다시 쓰는 사진")
        serverNow += 30.days
        other.write("again")
        other.photo("again", 0, "다시 쓰는 사진")
        var raced = false
        val stale =
            object : DriveApi by drive {
                override suspend fun list(query: DriveQuery, pageToken: String?): DrivePage {
                    val page = drive.list(query, pageToken)
                    if (!raced && query == MANIFEST_FILES) {
                        raced = true
                        other.backUp()
                    }
                    return page
                }
            }

        phone.backUp(stale)

        assertTrue(raced)
        assertTrue(onDrive(hash))
    }

    /** 사진 목록을 읽은 뒤 다른 기기가 휴지통에 넣은 사진은 같은 회차에 다시 올림 */
    @Test
    fun a_photo_trashed_after_the_list_was_read_is_uploaded_again() = runTest {
        val hash = phone.unreferencedPhoto("gone", "다시 쓰는 사진")
        serverNow += 30.days
        other.write("again")
        other.photo("again", 0, "다시 쓰는 사진")
        var raced = false
        val late =
            object : DriveApi by drive {
                override suspend fun setProperties(fileId: String, props: Map<String, String?>): DriveFile {
                    if (!raced && props == mapOf(DriveLayout.KEY_UNREF_SINCE to null)) {
                        raced = true
                        phone.backUp()
                    }
                    return drive.setProperties(fileId, props)
                }
            }

        assertEquals(1, other.backUp(late).photosUploaded)

        assertTrue(raced)
        assertTrue(inTrash(hash))
        assertTrue(onDrive(hash))
    }

    @Test
    fun a_list_without_photo_fields_is_not_proof_that_no_photos_were_saved() = runTest {
        val hash = phone.unreferencedPhoto("old", "사진")
        plantManifest("partial.json", """{"snapshot":{"fileName":"db","sha256":"hash"}}""")
        serverNow += 40.days
        phone.backUp()

        assertTrue(onDrive(hash))
    }

    @Test
    fun a_nonempty_list_claiming_zero_rows_cannot_authorize_cleanup() = runTest {
        val hash = phone.unreferencedPhoto("old", "기다리던 사진")
        val inconsistent = Manifest(
            snapshot = ManifestSnapshot(fileName = "snapshot.db", sha256 = "a".repeat(64)),
            counts = ManifestCounts(mediaRows = 0),
            media = listOf(ManifestMedia("b".repeat(64), "jpg", 40, inBackup = true))
        )
        val file = plantManifest("inconsistent.json", ManifestCodec.encode(inconsistent))
        serverNow += 40.days
        phone.backUp()
        assertTrue(onDrive(hash))

        drive.deleteByUser(file.id)
        phone.backUp()
        assertFalse(onDrive(hash))
    }

    @Test
    fun duplicated_hashes_do_not_authorize_cleanup() = runTest {
        val hash = phone.unreferencedPhoto("old", "기다리던 사진")
        val repeated = ManifestMedia("b".repeat(64), "jpg", 40, inBackup = true)
        val inconsistent = Manifest(
            snapshot = ManifestSnapshot(fileName = "snapshot.db", sha256 = "a".repeat(64)),
            counts = ManifestCounts(mediaRows = 2),
            media = listOf(repeated, repeated)
        )
        plantManifest("duplicate.json", ManifestCodec.encode(inconsistent))
        serverNow += 40.days
        phone.backUp()
        assertTrue(onDrive(hash))
    }

    @Test
    fun invalid_counts_are_not_evidence_that_no_photos_were_saved() = runTest {
        val hash = phone.unreferencedPhoto("old", "사진")
        val snapshot = """"snapshot":{"fileName":"db","sha256":"hash"}"""
        plantManifest("null.json", """{$snapshot,"counts":{"mediaRows":null,"mediaMissing":null},"media":[]}""")
        serverNow += 40.days
        phone.backUp()

        assertTrue(onDrive(hash))
    }

    @Test
    fun an_incomplete_list_does_not_authorize_photo_cleanup() = runTest {
        val hash = phone.unreferencedPhoto("old", "사진")
        plantManifest("incomplete.json", """{"counts":{"mediaRows":1},"media":null}""")
        serverNow += 40.days
        phone.backUp()

        assertTrue(onDrive(hash))
    }

    private companion object {
        const val KEEP = "keep"
    }
}
