package org.sjhstudio.diary.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import org.sjhstudio.diary.core.platform.AppFiles

actual class DatabaseFactory(private val files: AppFiles, private val report: (Throwable) -> Unit) {
    actual fun create(): DiaryDatabase = Room
        .databaseBuilder(files.databasePath, DiaryDatabaseConstructor::initialize)
        .configured(report)
        .build()

    actual fun createAt(path: String): DiaryDatabase = Room
        .databaseBuilder(path, DiaryDatabaseConstructor::initialize)
        .configured(report)
        .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
        .build()
}
