package org.sjhstudio.diary.core.database

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.executeSQL
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import androidx.room3.useWriterConnection
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 일기 DB `diary.db`
 * 버전 2에서 백업 표 셋 추가
 * 버전 3에서 임시 저장본에 복원 표시 열 추가
 * 시험 기기에 깔린 DB가 일기를 잃지 않고 넘어오도록 자동 이전을 둠
 * 표를 바꾸면 반드시 버전을 올림
 * 올리지 않으면 앱이 켜지다 죽음
 */
@Database(
    entities = [
        EntryEntity::class,
        MediaEntity::class,
        DraftEntity::class,
        DraftMediaEntity::class,
        BackupMediaEntity::class,
        SyncBaseEntity::class,
        MergeMarkEntity::class
    ],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    exportSchema = true
)
@ConstructedBy(DiaryDatabaseConstructor::class)
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
abstract class DiaryDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao

    abstract fun mediaDao(): MediaDao

    abstract fun draftDao(): DraftDao

    abstract fun backupDao(): BackupDao
}

/** 전원이 끊겨도 남게 커밋하는 설정. `fullfsync`는 애플 기기에서만 쓰임(그 밖에서는 아무 일도 하지 않음) */
private val DURABLE_COMMIT = mapOf("synchronous" to 2L, "fullfsync" to 1L)

/**
 * 끝나면 전원이 갑자기 끊겨도 되돌아가지 않는 쓰기 트랜잭션
 * WAL의 보통 커밋은 디스크까지 내리지 않음
 * 커밋한 뒤 따로 내리면 그 단계만 실패할 수 있어 커밋할 때 함께 내림
 */
suspend fun <R> DiaryDatabase.withDurableTransaction(block: suspend () -> R): R = useWriterConnection { connection ->
    val usual =
        DURABLE_COMMIT.mapValues { (name, _) ->
            connection.usePrepared("PRAGMA $name") {
                it.step()
                it.getLong(0)
            }
        }
    try {
        DURABLE_COMMIT.forEach { (name, value) -> connection.executeSQL("PRAGMA $name = $value") }
        withWriteTransaction { block() }
    } finally {
        withContext(NonCancellable) { usual.forEach { (name, value) -> connection.executeSQL("PRAGMA $name = $value") } }
    }
}

// Room 컴파일러가 플랫폼마다 actual을 만듦
@Suppress("KotlinNoActualForExpect")
expect object DiaryDatabaseConstructor : RoomDatabaseConstructor<DiaryDatabase> {
    override fun initialize(): DiaryDatabase
}
