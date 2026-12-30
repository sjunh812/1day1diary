package org.sjhstudio.diary.core.platform

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.IOException

// 폴더는 쓰기로 열 수 없음. 읽기로 열어도 fsync는 됨
actual fun syncToDisk(path: String) = try {
    val file = Os.open(path, OsConstants.O_RDONLY, 0)
    try {
        Os.fsync(file)
    } finally {
        Os.close(file)
    }
} catch (error: ErrnoException) {
    throw IOException("fsync failed", error)
}
