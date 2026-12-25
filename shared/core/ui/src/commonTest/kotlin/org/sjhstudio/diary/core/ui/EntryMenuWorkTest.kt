package org.sjhstudio.diary.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.data.diary.EntryRepository
import org.sjhstudio.diary.core.model.EntryDetail
import org.sjhstudio.diary.core.testing.FakeEntryRepository

class EntryMenuWorkTest {
    /** 눌렀는데 아무 일도 일어나지 않는 것처럼 보이지 않게 실패를 화면에 알림 */
    @Test
    fun sharing_an_unreadable_entry_tells_the_screen() = runTest {
        val unreadable =
            object : EntryRepository by FakeEntryRepository() {
                override fun entry(id: String): Flow<EntryDetail?> = flow { error("읽지 못함") }
            }
        val menu = EntryMenuWork(backgroundScope, unreadable)

        menu.share("a")

        assertEquals(EntryMenuEvent.ShareFailed, menu.events.first())
    }
}
