package org.sjhstudio.diary.feature.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.backup_done_body
import org.sjhstudio.diary.feature.backup.resources.backup_done_left
import org.sjhstudio.diary.feature.backup.resources.backup_done_left_space
import org.sjhstudio.diary.feature.backup.resources.backup_photos_next
import org.sjhstudio.diary.feature.backup.resources.backup_photos_on_wifi

/** 앱을 나가 있는 동안 끝난 백업의 알림. 남은 사진의 까닭마다 할 일이 다름 */
class BackupDoneTextTest {
    private suspend fun body(left: Int = 2, driveFull: Boolean = false, waiting: Boolean = false, auto: Boolean = true) =
        backupDoneText(left, driveFull, waiting, auto).second

    @Test
    fun each_reason_has_its_own_words() = runTest {
        assertEquals(getString(Res.string.backup_done_body), body(left = 0))
        assertEquals(getPluralString(Res.plurals.backup_done_left_space, 2, "2"), body(driveFull = true))
        assertEquals(getString(Res.string.backup_done_left, "2"), body(waiting = true))
        assertEquals(getPluralString(Res.plurals.backup_photos_on_wifi, 2, "2"), body(waiting = true, auto = false))
        assertEquals(getPluralString(Res.plurals.backup_photos_next, 2, "2"), body())
    }

    @Test
    fun photos_without_room_are_told_apart() = runTest {
        suspend fun text(waiting: Boolean) =
            backupDoneText(photosLeft = 3, driveFull = false, waitingForWifi = waiting, auto = true, withoutRoom = 2).second
        val noRoom = getPluralString(Res.plurals.backup_done_left_space, 2, "2")
        assertEquals(getString(Res.string.backup_done_left, "1") + "\n" + noRoom, text(waiting = true))
        assertEquals(getPluralString(Res.plurals.backup_photos_next, 1, "1") + "\n" + noRoom, text(waiting = false))
    }
}
