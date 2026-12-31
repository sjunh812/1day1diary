package org.sjhstudio.diary.core.database

import androidx.room3.useWriterConnection

/** 두 차례를 함께 담은 값 */
private const val ARRIVAL_STAMP = "PRAGMA application_id"

/**
 * 지난 일기를 한꺼번에 들인 차례. 2.8.1까지 만든 DB는 0
 * DB 파일 머리에 있어 일기와 한 트랜잭션으로 바뀜
 * 시작하며 적어 둔 차례와 견줘, 도중에 앱이 꺼졌을 때 일기가 실제로 들어갔는지 가림
 */
enum class Arrival(private val shift: Int) {
    /** 백업으로 바꾸기와 되돌리기 */
    REPLACE(0),

    /** 미룬 이전과 일부만 옮긴 이전 */
    MIGRATION(16);

    /** 끝까지 세면 0부터 다시 */
    fun after(turn: Int): Int = (turn + 1) and TURNS

    fun before(turn: Int): Int = (turn - 1) and TURNS

    internal fun turnIn(stamp: Int): Int = (stamp ushr shift) and TURNS

    /** 다른 쪽의 차례는 그대로 둠 */
    internal fun next(stamp: Int): Int = (stamp and (TURNS shl shift).inv()) or (after(turnIn(stamp)) shl shift)

    private companion object {
        const val TURNS = 0xFFFF
    }
}

suspend fun DiaryDatabase.turnOf(arrival: Arrival): Int = arrival.turnIn(arrivalStamp())

/** 일기를 들이는 쓰기 트랜잭션 안에서 부름 */
suspend fun DiaryDatabase.nextTurn(arrival: Arrival) {
    val next = arrival.next(arrivalStamp())
    useWriterConnection { transactor -> transactor.usePrepared("$ARRIVAL_STAMP = $next") { it.step() } }
}

private suspend fun DiaryDatabase.arrivalStamp(): Int = useWriterConnection { transactor ->
    transactor.usePrepared(ARRIVAL_STAMP) { statement ->
        statement.step()
        statement.getInt(0)
    }
}
