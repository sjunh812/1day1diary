package org.sjhstudio.diary.core.platform

import okio.IOException
import platform.posix.F_FULLFSYNC
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.fcntl
import platform.posix.open

/** 애플의 fsync는 저장 장치에 넘기기만 해 전원이 꺼지면 잃을 수 있음. F_FULLFSYNC는 다 쓸 때까지 기다림 */
actual fun syncToDisk(path: String) {
    // 폴더는 쓰기로 열 수 없음
    val file = open(path, O_RDONLY)
    if (file < 0) throw IOException("open failed")
    val synced = fcntl(file, F_FULLFSYNC) != -1
    close(file)
    if (!synced) throw IOException("fsync failed")
}
