package org.sjhstudio.diary.core.platform

import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.BufferedSink
import okio.IOException
import okio.Sink
import okio.buffer
import okio.use
import org.sjhstudio.diary.core.model.orElseOnFailure

/**
 * 저장할 자리 하나
 * 저장 창이 방금 만든 빈 파일일 수도, 덮어쓰려고 고른 옛 파일일 수도, 앱 안의 임시 파일일 수도 있음
 * [open]은 비우고 엶. 닫기까지 끝나야 다 쓴 것
 * [isEmpty]는 아직 아무것도 들지 않은 파일인지, [delete]는 지우지 못하면 예외
 * [room]은 이 자리에 쓸 수 있는 크기. 덮어쓸 파일을 비우면 생기는 공간도 넣음. 잴 수 없으면 null
 * [stagedPath]는 앱 안에 먼저 쓰는 파일. 사용자는 다 쓴 뒤에 둘 곳을 고름. 고른 곳에 바로 쓰면 null
 */
class SaveTarget(
    private val open: () -> Sink,
    private val isEmpty: suspend () -> Boolean,
    private val delete: suspend () -> Unit,
    private val room: suspend () -> Long? = { null },
    val stagedPath: String? = null
) {
    /** 공간이 모자라 열지 않음. 덮어쓰려던 옛 파일이 그대로 남음 */
    var noRoom = false
        private set

    /** 이미 내용이 있는 파일이라 열지 않음 */
    var occupied = false
        private set

    /** 비우고 새로 쓰기 시작함 */
    var opened = false
        private set

    /** 어림값이 아니라 실제로 쓴 크기 */
    var written = 0L
        private set

    /** 끝까지 쓰고 닫힘. 이때부터 사용자의 파일이라 지우지 않음 */
    var saved = false
        private set

    /** 앱 안에 먼저 쓰는 자리 */
    val staged get() = stagedPath != null

    /** 앱 안에 다 써서 사용자가 둘 곳을 고르기를 기다림 */
    val waiting get() = staged && saved

    private var deleted = false

    /** 쓰다 만 파일을 지우지 못함. 사용자가 지워야 함 */
    var left = false
        private set

    /**
     * 하나뿐일 수 있는 파일을 덮어쓰지 않으려면 열기 전에 부름
     * 열면 옛 파일이 비워져, 쓰다 멈추거나 앱이 꺼지면 옛것도 새것도 남지 않음
     * 저장 앱이 알려주지 않으면 저장 창이 방금 만든 파일로 봄
     */
    suspend fun requireEmpty() {
        occupied = !orElseOnFailure(true) { isEmpty() }
        if (occupied) throw IOException("이미 내용이 있는 파일")
    }

    /** 열기 전에 부름. 열면 옛 파일이 비워져, 쓰다 공간이 모자라면 옛것도 새것도 남지 않음 */
    suspend fun requireRoom(bytes: Long) {
        val room = orElseOnFailure(null) { room() } ?: return
        noRoom = room < bytes + ROOM_MARGIN
        if (noRoom) throw IOException("저장할 곳에 공간이 모자람")
    }

    suspend fun write(block: suspend (BufferedSink) -> Unit) {
        val sink = open()
        opened = true
        Counting(sink).buffer().use { block(it) }
        // 닫는 사이 멈추라고 했으면 저장하지 않은 것
        currentCoroutineContext().ensureActive()
        saved = true
    }

    /**
     * 끝까지 쓰지 못한 파일을 지움. 멈추는 중에도 끝까지 지움
     * 열기 전이면 덮어쓰려던 옛 파일일 수 있어 빈 파일만 지움
     */
    suspend fun discard() = withContext(NonCancellable) {
        if (saved || deleted) return@withContext
        if (opened || orElseOnFailure(false) { isEmpty() }) {
            deleted =
                orElseOnFailure(false) {
                    delete()
                    true
                }
            left = !deleted && !staged
        }
    }

    private inner class Counting(private val delegate: Sink) : Sink by delegate {
        override fun write(source: Buffer, byteCount: Long) {
            delegate.write(source, byteCount)
            written += byteCount
        }
    }

    private companion object {
        // 파일 말고 저장 장치가 따로 쓰는 만큼
        const val ROOM_MARGIN = 4L * 1024 * 1024
    }
}

/** 저장 창이 돌려준 파일을 쓸 자리로 */
expect fun PlatformFile.saveTarget(): SaveTarget
