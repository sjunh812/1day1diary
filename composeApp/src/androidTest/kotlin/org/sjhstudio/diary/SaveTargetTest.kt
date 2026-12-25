package org.sjhstudio.diary

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.platform.saveTarget

/** 저장 앱을 흉내 내, 고른 자리에 쓰고 지우는 길을 봄 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
class SaveTargetTest {
    @get:Rule
    val folder = TemporaryFolder(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)

    private lateinit var file: File
    private lateinit var storage: FakeStorage
    private lateinit var target: SaveTarget

    // 휴대폰 저장소의 이름. 남은 공간을 재는 자리
    private val uri = Uri.parse("content://com.android.externalstorage.documents/document/backup.zip")

    @Before
    fun setUp() {
        file = folder.newFile("backup.zip")
        storage = FakeStorage(file)
        val resolver = ContentResolver.wrap(storage)
        target = resolver.saveTarget(uri) { DocumentsContract.deleteDocument(resolver, uri) }
    }

    @Test
    fun writing_replaces_what_was_there() {
        file.writeText("the older and longer backup")
        runBlocking { target.write { it.writeUtf8("new") } }
        assertTrue(target.saved)
        assertEquals("new", file.readText())
        runBlocking { target.discard() }
        assertTrue(file.exists())
    }

    @Test
    fun a_file_deleted_despite_the_error_is_not_left() {
        storage.onDelete = {
            file.delete()
            throw IllegalStateException("Failed to delete")
        }
        stopWhileWriting()
        assertFalse(target.left)
    }

    /** 저장 앱은 지운 문서의 권한을 바로 거둬, 남았는지 물으면 거절함 */
    @Test
    fun a_deleted_file_that_can_no_longer_be_asked_about_is_not_left() {
        storage.onDelete = {
            file.delete()
            storage.isAllowed = false
        }
        stopWhileWriting()
        assertFalse(target.left)
    }

    /** 지우다 꺼진 저장 앱은 지웠다고 나옴 */
    @Test
    fun a_file_still_there_after_a_quiet_failure_is_left() {
        storage.onDelete = {}
        stopWhileWriting()
        assertTrue(target.left)
    }

    @Test
    fun a_file_that_could_not_be_deleted_is_left() {
        storage.onDelete = { throw IllegalStateException("Failed to delete") }
        stopWhileWriting()
        assertTrue(target.left)
    }

    @Test
    fun a_file_on_removed_storage_is_left() {
        storage.onDelete = { throw FileNotFoundException("Missing file") }
        stopWhileWriting()
        assertTrue(target.left)
    }

    @Test
    fun the_older_backup_stays_when_it_cannot_be_opened() {
        file.writeText("older backup")
        storage.canWrite = false
        stopWhileWriting()
        assertFalse(target.opened)
        assertEquals("older backup", file.readText())
        assertFalse(target.left)
    }

    @Test
    fun the_older_backup_stays_when_there_is_no_room_for_the_new_one() {
        file.writeText("older backup")
        val room = file.usableSpace
        val failure = runCatching { runBlocking { target.requireRoom(room) } }
        assertTrue(failure.exceptionOrNull() is IOException)
        assertTrue(target.noRoom)
        runBlocking { target.discard() }
        assertEquals("older backup", file.readText())
        runBlocking { target.requireRoom(room / 2) }
        assertFalse(target.noRoom)
    }

    @Test
    fun the_older_backup_stays_when_its_size_is_unknown() {
        file.writeText("older backup")
        for (unknown in UNKNOWN_SIZES) {
            storage.size = unknown
            runBlocking { target.discard() }
            assertEquals("older backup", file.readText())
        }
    }

    @Test
    fun only_an_older_backup_is_refused() {
        for (size in UNKNOWN_SIZES + File::length) {
            storage.size = size
            file.writeText("")
            runBlocking { target.requireEmpty() }
            assertFalse(target.occupied)

            file.writeText("older backup")
            assertTrue(runCatching { runBlocking { target.requireEmpty() } }.exceptionOrNull() is IOException)
            assertTrue(target.occupied)
            assertEquals("older backup", file.readText())
        }
    }

    /** 저장 앱이 꺼지는 등으로 볼 수 없으면 방금 만든 파일로 봄. 이미 있는 파일이라고 하면 이름을 바꿔도 저장하지 못함 */
    @Test
    fun a_file_that_cannot_be_looked_at_is_taken_as_new() {
        storage.canRead = false
        runBlocking { target.requireEmpty() }
        assertFalse(target.occupied)
    }

    @Test
    fun the_empty_file_made_by_the_picker_is_deleted() {
        storage.canWrite = false
        stopWhileWriting()
        assertFalse(file.exists())
        assertFalse(target.left)
    }

    /** 지우는 동안 저장 앱에 단단히 묶여 있으면 시스템이 이 앱도 함께 끔 */
    @Test
    fun a_storage_app_that_dies_while_deleting_does_not_take_this_app_down() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        runBlocking { resolver.saveTarget(Uri.parse("content://org.sjhstudio.diary.test.dying/backup.zip")).discard() }
        // 시스템이 끄기까지 잠깐 걸림
        SystemClock.sleep(1_000)
    }

    private fun stopWhileWriting() = runBlocking {
        val failure = runCatching {
            target.write {
                it.writeUtf8("part")
                throw IOException("No space left")
            }
        }
        assertTrue(failure.exceptionOrNull() is IOException)
        target.discard()
    }

    private companion object {
        val UNKNOWN_SIZES = listOf<(File) -> Long?>({ null }, { 0 }, { -1 })
    }

    private class FakeStorage(private val file: File) : ContentProvider() {
        var canWrite = true
        var canRead = true
        var size: (File) -> Long? = File::length
        var isAllowed = true
        var onDelete: () -> Unit = { file.delete() }

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? {
            if (!isAllowed) throw SecurityException("Permission Denial")
            if (!file.exists()) return null
            val columns = projection.orEmpty()
            val row = columns.map { if (it == OpenableColumns.SIZE) size(file) else file.name }
            return MatrixCursor(columns).apply { addRow(row) }
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            if (mode == "r" && !canRead) return null
            if (mode != "r" && !canWrite) throw FileNotFoundException("Read only")
            // 구글 드라이브처럼 "wt"로 열어도 앞의 내용을 비우지 않음
            val access = if (mode == "r") ParcelFileDescriptor.MODE_READ_ONLY else ParcelFileDescriptor.MODE_WRITE_ONLY
            return ParcelFileDescriptor.open(file, access)
        }

        /** 저장 앱에는 지우기가 이 이름으로 옴 */
        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            check(method == "android:deleteDocument")
            onDelete()
            return Bundle()
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }
}
