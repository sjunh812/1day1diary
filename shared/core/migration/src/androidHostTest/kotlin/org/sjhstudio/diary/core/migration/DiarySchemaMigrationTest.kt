package org.sjhstudio.diary.core.migration

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class DiarySchemaMigrationTest {
    @Test
    fun schemaOneKeepsEntriesAndDrafts() = checkUpgrade(1)

    @Test
    fun schemaTwoAlsoKeepsMergeBases() = checkUpgrade(2)

    private fun checkUpgrade(version: Int) = runTest {
        TempDir().use { dir ->
            val env = MigrationEnv(dir)
            val path = (dir.root / "old.db").toString()
            val resource = "/org.sjhstudio.diary.core.database.DiaryDatabase/$version.json"
            val text = checkNotNull(DiarySchemaMigrationTest::class.java.getResourceAsStream(resource)).bufferedReader().use {
                it.readText()
            }
            val schema = Json.parseToJsonElement(text).jsonObject.getValue("database").jsonObject
            BundledSQLiteDriver().open(path).use { connection ->
                for (entity in schema.getValue("entities").jsonArray) {
                    val table = entity.jsonObject
                    val name = table.getValue("tableName").jsonPrimitive.content
                    for (definition in listOf(entity) + table["indices"]?.jsonArray.orEmpty()) {
                        val sql = definition.jsonObject.getValue("createSql").jsonPrimitive.content
                        connection.execSQL(sql.replace("\${TABLE_NAME}", name))
                    }
                }
                schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
                connection.execSQL("PRAGMA user_version = $version")
                connection.execSQL(
                    "INSERT INTO entry (id,date,time,body_html,plain_text,is_favorite,created_at,updated_at) " +
                        "VALUES ('a','2020-02-01','12:00','post','post',0,1,2)"
                )
                connection.execSQL("INSERT INTO draft VALUES ('new','2020-02-02','13:00','draft',NULL,NULL,NULL,0,0,3)")
                connection.execSQL("INSERT INTO draft_media VALUES ('new','a.jpg','hash',1,1,1,0)")
                if (version == 2) connection.execSQL("INSERT INTO sync_base VALUES ('a',2)")
            }
            val db = env.open(path)
            try {
                assertEquals("post", db.entryDao().get("a")?.plainText)
                val draft = assertNotNull(db.draftDao().get("new"))
                assertEquals("draft", draft.bodyHtml)
                assertFalse(draft.entryChanged)
                assertEquals("a.jpg", db.draftDao().media("new").single().fileName)
                assertEquals(if (version == 2) listOf(2L) else emptyList(), db.backupDao().bases().map { it.baseUpdatedAt })
            } finally {
                db.close()
            }
        }
    }
}
