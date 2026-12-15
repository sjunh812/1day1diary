package org.sjhstudio.diary.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest

class BadgeStoreTest {
    /** 공간이 차 다시 쓰는 일이 있어도 수정 한 번은 한 번으로 셈 */
    @Test
    fun an_edit_applied_twice_counts_once() = runTest {
        val store = BadgeStore(Twice())
        repeat(3) { store.editSaved() }
        assertEquals(3, store.current().progress.editSaves)
    }

    /** 같은 쓰기를 두 번 반영하는 기록 */
    private class Twice : DataStore<Preferences> {
        private val saved = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = saved

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(transform(saved.value)).also { saved.value = it }
    }
}
