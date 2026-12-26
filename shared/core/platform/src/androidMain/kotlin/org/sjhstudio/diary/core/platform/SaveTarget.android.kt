package org.sjhstudio.diary.core.platform

import android.content.ContentResolver
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.context
import io.github.vinceglb.filekit.delete
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.sink

actual fun PlatformFile.saveTarget(): SaveTarget = when (val picked = androidFile) {
    is AndroidFile.UriWrapper -> FileKit.context.contentResolver.saveTarget(picked.uri)

    is AndroidFile.FileWrapper -> SaveTarget(
        open = { SyncedOutputStream(FileOutputStream(picked.file)).sink() },
        isEmpty = { picked.file.length() == 0L },
        delete = { delete(mustExist = false) }
    )
}

fun ContentResolver.saveTarget(uri: Uri, deleteDocument: () -> Boolean = { deleteLoosely(uri) }) = SaveTarget(
    open = { openToSave(uri).sink() },
    isEmpty = { withContext(Dispatchers.IO) { isEmpty(uri) } },
    delete = { withContext(Dispatchers.IO) { delete(uri, deleteDocument) } },
    room = { withContext(Dispatchers.IO) { room(uri) } }
)

/** 클라우드 앱은 열기만 해도 파일을 내려받을 수 있어 휴대폰 저장소와 SD 카드만 잼 */
private fun ContentResolver.room(uri: Uri): Long? {
    if (uri.authority !in DEVICE_STORAGE) return null
    return openFileDescriptor(uri, "r")?.use { file ->
        val storage = Os.fstatvfs(file.fileDescriptor)
        storage.f_bavail * storage.f_frsize + file.statSize.coerceAtLeast(0)
    }
}

private val DEVICE_STORAGE = setOf("com.android.externalstorage.documents", "com.android.providers.downloads.documents")

/** FileKit의 삭제는 저장 앱이 지우지 못한 것을 알리지 않아 직접 지움 */
private fun ContentResolver.delete(uri: Uri, deleteDocument: () -> Boolean) {
    try {
        // 지우다 꺼진 저장 앱은 지웠다고 나옴
        if (!deleteDocument() || (uri.authority in DEVICE_STORAGE && exists(uri))) throw IOException("저장 앱이 지우지 않음")
    } catch (error: IllegalStateException) {
        // 막 닫은 파일을 시스템이 살피는 중이면 지우고도 지우지 못했다고 함
        // 저장소가 빠지면 파일을 찾지 못했다는 다른 예외라 여기로 오지 않음
        if (exists(uri)) throw error
    }
}

/**
 * 지우다 저장 앱이 꺼지면 시스템은 그 앱에 묶인 이 앱도 끔. 느슨하게 이어 두면 끄지 않음
 * 휴대폰의 다운로드 저장 앱도 막 닫은 파일을 살피는 중에 지우면 꺼질 때가 있음
 * 안드로이드 9까지는 시스템이 늘 느슨하게 이어 지움
 */
private fun ContentResolver.deleteLoosely(uri: Uri): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        acquireUnstableContentProviderClient(uri)?.use { storage ->
            return DocumentsContract.deleteDocument(ContentResolver.wrap(storage), uri)
        }
    }
    return DocumentsContract.deleteDocument(this, uri)
}

private fun ContentResolver.exists(uri: Uri): Boolean = try {
    query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.count > 0 } == true
} catch (_: SecurityException) {
    // 저장 앱은 지운 문서의 권한을 바로 거둠
    false
}

/** 크기를 모를 때 비워 두거나 0, -1이라고 하는 저장 앱이 있어 한 바이트를 읽어봄. 읽지 못하면 던짐 */
private fun ContentResolver.isEmpty(uri: Uri): Boolean {
    val size = query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
    if (size > 0) return false
    val content = openInputStream(uri) ?: throw IOException("저장 앱이 파일을 열지 않음")
    return content.use { it.read() } == -1
}

/** 공용 저장소의 [uri]를 비우고 씀. 닫기까지 끝나야 저장 장치에 다 적힌 것 */
fun ContentResolver.openToSave(uri: Uri): OutputStream {
    val file = openFileDescriptor(uri, "wt") ?: throw IOException("저장 앱이 파일을 열지 않음")
    val out = ParcelFileDescriptor.AutoCloseOutputStream(file)
    try {
        // 구글 드라이브는 "wt"로 열어도 앞의 내용이 남음
        if (out.channel.size() > 0) out.channel.truncate(0)
    } catch (error: IOException) {
        runCatching { out.close() }.onFailure(error::addSuppressed)
        throw error
    }
    return SyncedOutputStream(out)
}

/**
 * 닫기 전에 저장 장치까지 다 적음
 * 공용 저장소는 쓰기를 미뤄 두었다가 적고, 그때 공간이 모자라도 닫기는 알리지 않음
 */
private class SyncedOutputStream(private val file: FileOutputStream) : FilterOutputStream(file) {
    // FilterOutputStream은 한 바이트씩 씀
    override fun write(bytes: ByteArray, offset: Int, count: Int) = file.write(bytes, offset, count)

    override fun close() = file.use { it.sync() }

    private fun FileOutputStream.sync() {
        // 두 번째 닫기
        if (!fd.valid()) return
        try {
            Os.fsync(fd)
        } catch (error: ErrnoException) {
            if (error.errno in UNSUPPORTED) return
            throw IOException("저장 장치에 다 적지 못함", error)
        }
        if (isStorageFull()) throw IOException("저장 장치가 가득 참")
    }

    /** 마지막 조각만 잘리면 [Os.fsync]도 성공이라고 함. 남은 공간이 하나도 없으면 잘린 것으로 봄 */
    private fun FileOutputStream.isStorageFull(): Boolean = try {
        val storage = Os.fstatvfs(fd)
        storage.f_blocks > 0 && storage.f_bavail == 0L
    } catch (_: ErrnoException) {
        // 공간을 알려주지 않는 저장 앱
        false
    }

    private companion object {
        // 파일 대신 통로(파이프)를 주는 클라우드 앱과, 파일을 흉내 내면서 적기 확인은 만들지 않은 앱
        val UNSUPPORTED = setOf(OsConstants.EINVAL, OsConstants.ENOSYS, OsConstants.EOPNOTSUPP, OsConstants.EBADF)
    }
}
