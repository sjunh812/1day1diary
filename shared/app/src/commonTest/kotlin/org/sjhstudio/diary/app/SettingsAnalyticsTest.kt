package org.sjhstudio.diary.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.IOException
import org.sjhstudio.diary.core.data.DefaultSettingsRepository
import org.sjhstudio.diary.core.datastore.SettingsStore
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.ListStyle
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.RecordingTelemetrySink

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsAnalyticsTest {
    private val sink = RecordingTelemetrySink()
    private val telemetry = Telemetry(sink, strict = true)

    @Test
    fun wait_for_language_then_follow_saved_choices_without_logging_user_actions() = runTest {
        val repository = DefaultSettingsRepository(SettingsStore(InMemoryDataStore<Preferences>(emptyPreferences())))
        val fonts = repository.fontPreferences
        fonts.select("ko", DiaryFont.GOWUN_BATANG)
        repository.setListStyle(ListStyle.CARD)
        backgroundScope.launch { telemetry.watchSettings(repository) }
        runCurrent()
        assertTrue(sink.properties.isEmpty())
        fonts.language.value = "ko"
        runCurrent()
        assertEquals("card", sink.properties.toMap()["pref_list_style"])
        assertEquals("gowun_batang", sink.properties.toMap()["pref_font"])
        sink.properties.clear()

        repository.setListStyle(ListStyle.PHOTO_GRID)
        fonts.select("en", DiaryFont.SYSTEM)
        runCurrent()
        assertEquals(listOf("pref_list_style" to "photo_grid"), sink.properties)
        fonts.language.value = "en"
        runCurrent()
        assertEquals("pref_font" to "system", sink.properties.last())
        assertTrue(sink.events.isEmpty())
    }

    @Test
    fun failed_read_does_not_replace_the_last_known_preferences_with_defaults() = runTest {
        val store = object : DataStore<Preferences> by InMemoryDataStore(emptyPreferences()) {
            override val data = flow<Preferences> { throw IOException("read") }
        }
        val repository = DefaultSettingsRepository(SettingsStore(store))
        repository.fontPreferences.language.value = "ko"
        assertEquals(AppSettings(), repository.settings.first())
        assertFailsWith<IOException> { telemetry.watchSettings(repository) }
        assertTrue(sink.properties.isEmpty())
    }
}
