package org.sjhstudio.diary.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.AutoFillSettings
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.ListPreferences
import org.sjhstudio.diary.core.model.ListStyle
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.PreviewLength
import org.sjhstudio.diary.core.model.ThemeChoice

class TelemetryTest {
    private class RecordingSink : TelemetrySink {
        val events = mutableListOf<Pair<String, Map<String, String>>>()
        val properties = mutableListOf<Pair<String, String>>()

        override fun setUserProperty(name: String, value: String) {
            properties += name to value
        }

        val keys = mutableMapOf<String, String>()
        val errors = mutableListOf<Pair<String, Long>>()

        override fun log(event: String, params: Map<String, String>) {
            events += event to params
        }

        override fun setCustomKey(key: String, value: String) {
            keys[key] = value
        }

        override fun recordError(domain: String, code: Long) {
            errors += domain to code
        }
    }

    @Test
    fun an_error_is_reported_by_area_kind_and_code() {
        val sink = RecordingSink()

        Telemetry(sink, strict = true).report(ErrorArea.DRIVE_CONNECT, "com.google.GIDSignIn", -4)

        assertEquals(listOf("drive.connect.com.google.GIDSignIn" to -4L), sink.errors)
        assertTrue(sink.events.isEmpty() && sink.keys.isEmpty())
    }

    @Test
    fun an_error_name_keeps_only_safe_characters() {
        val sink = RecordingSink()

        Telemetry(sink, strict = true).report(ErrorArea.DRIVE_TOKEN, "user@example.com failed: " + "x".repeat(200), 1)

        val name = sink.errors.single().first
        assertTrue(name.startsWith("drive.token.user_example.com_failed__"), name)
        assertTrue(name.length <= "drive.token.".length + 80, name)
        assertTrue(name.none { it == '@' || it == ' ' || it == ':' }, name)
    }

    @Test
    fun a_crash_report_shows_the_screen_and_the_path_to_it() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = true)

        listOf("HomeKey", "EntryDetailKey", "WriteKey").forEach(telemetry::screen)

        assertEquals("WriteKey", sink.keys["screen"])
        assertEquals("HomeKey > EntryDetailKey > WriteKey", sink.keys["recent_screens"])
    }

    @Test
    fun the_path_keeps_only_the_latest_screens() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = true)

        repeat(10) { telemetry.screen(if (it % 2 == 0) "HomeKey" else "SearchKey") }

        assertEquals(8, sink.keys.getValue("recent_screens").split(" > ").size)
    }

    @Test
    fun a_screen_outside_the_table_never_reaches_the_keys() {
        val sink = RecordingSink()

        Telemetry(sink, strict = false).screen("EntryDetailKey(entryId=abc)")

        assertTrue(sink.keys.isEmpty())
        assertTrue(sink.events.isEmpty())
    }

    @Test
    fun preferences_use_the_current_language_and_never_send_raw_values() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = true)
        val settings = AppSettings(
            list = ListPreferences(listStyle = ListStyle.CARD, previewLength = PreviewLength.FULL, showFormatting = true),
            theme = ThemeChoice("custom", "#987654"),
            moodLook = MoodLook(themeId = "clay", clayHair = "private"),
            autoFill = AutoFillSettings(weather = true, permissionTipDay = "private"),
            reminderEnabled = true,
            streakReminderEnabled = false,
            fontReplacedFrom = "private"
        ).withFont("ko", DiaryFont.GOWUN_BATANG).withFont("en", DiaryFont.SYSTEM)
        telemetry.preferences(settings, "ko")
        assertEquals(
            mapOf(
                "pref_list_style" to "card", "pref_preview_length" to "full", "pref_list_formatting" to "true",
                "pref_font" to "gowun_batang", "pref_text_size" to "medium", "pref_mood_theme" to "clay",
                "pref_theme_mode" to "system", "pref_theme_color" to "custom", "pref_auto_weather" to "true",
                "pref_auto_place" to "false", "pref_reminder" to "true", "pref_streak_reminder" to "false"
            ),
            sink.properties.toMap()
        )
        telemetry.preferences(settings.copy(reminderMinuteOfDay = 480, theme = ThemeChoice("custom", "#123456")), "ko")
        assertEquals(12, sink.properties.size)
        sink.properties.clear()
        telemetry.preferences(settings, "en")
        assertEquals(listOf("pref_font" to "system"), sink.properties)
        sink.properties.clear()
        telemetry.preferences(settings.copy(theme = ThemeChoice("private"), moodLook = MoodLook(themeId = "private")), "en")
        assertEquals(mapOf("pref_theme_color" to "lavender", "pref_mood_theme" to "basic"), sink.properties.toMap())
        assertTrue(sink.events.isEmpty() && sink.keys.isEmpty())
    }

    @Test
    fun a_new_run_counts_each_visible_guide_once_and_keeps_separate_taps() {
        val sink = RecordingSink()
        repeat(2) {
            val telemetry = Telemetry(sink, strict = true)
            repeat(3) {
                telemetry.log("context_tip", mapOf("tip" to "home_list_style", "action" to "shown"))
                telemetry.log("context_tip", mapOf("tip" to "photo_reorder", "action" to "shown"))
                telemetry.log("backup_nudge", mapOf("action" to "shown"))
                telemetry.log("feedback_card", mapOf("action" to "shown"))
                telemetry.log("update_card", mapOf("action" to "shown"))
                telemetry.log("update_card", mapOf("action" to "update"))
            }
        }
        assertEquals(10, sink.events.count { it.second["action"] == "shown" })
        assertEquals(6, sink.events.count { it.second["action"] == "update" })
    }

    @Test
    fun guide_events_accept_only_known_actions_and_ids() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = false)
        ContextTip.entries.forEach { telemetry.log("context_tip", mapOf("tip" to it.id, "action" to "shown")) }
        telemetry.log("backup_nudge", mapOf("action" to "accept"))
        telemetry.log("update_card", mapOf("action" to "restart"))
        telemetry.log("feedback_card", mapOf("action" to "open"))
        telemetry.log("context_tip", mapOf("tip" to "unknown", "action" to "shown"))
        telemetry.log("context_tip", mapOf("action" to "shown"))
        telemetry.log("context_tip", mapOf("tip" to "home_list_style", "action" to "restart"))
        telemetry.log("feedback_card", mapOf("action" to "open", "email" to "private"))
        telemetry.log("update_card", mapOf("action" to "accept"))
        telemetry.log("list_style_changed", mapOf("from_style" to "card", "to_style" to "card"))
        telemetry.log("list_style_changed", mapOf("to_style" to "card"))
        telemetry.log("list_style_changed", mapOf("from_style" to "feed", "to_style" to "private"))

        assertEquals(ContextTip.entries.size + 3, sink.events.size)
    }

    @Test
    fun events_in_the_table_are_sent() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = true)

        telemetry.log(AnalyticsEvents.SCREEN_VIEW, mapOf("screen" to "SettingsKey"))
        telemetry.log(AnalyticsEvents.SETTINGS_CHANGED, mapOf("name" to "font", "value" to "nanum_cheer"))
        telemetry.log(AnalyticsEvents.MIGRATION_FINISHED, mapOf("outcome" to "partial", "unreadable_bucket" to "1-9"))

        assertEquals(3, sink.events.size)
    }

    @Test
    fun unknown_event_key_or_value_throws_in_development_builds() {
        val telemetry = Telemetry(RecordingSink(), strict = true)

        assertFailsWith<IllegalArgumentException> { telemetry.log("entry_saved", mapOf("text" to "오늘 한강")) }
        assertFailsWith<IllegalArgumentException> { telemetry.log(AnalyticsEvents.SCREEN_VIEW, mapOf("place" to "서울")) }
        assertFailsWith<IllegalArgumentException> { telemetry.log(AnalyticsEvents.LOCK_RESULT, mapOf("result" to "1234")) }
        // 다른 설정의 값을 섞어 보내도 막음
        assertFailsWith<IllegalArgumentException> {
            telemetry.log(AnalyticsEvents.SETTINGS_CHANGED, mapOf("name" to "theme", "value" to "nanum_cheer"))
        }
    }

    @Test
    fun violation_message_never_contains_the_value() {
        val error =
            assertFailsWith<IllegalArgumentException> {
                Telemetry(RecordingSink(), strict = true).log(AnalyticsEvents.SCREEN_VIEW, mapOf("screen" to "오늘 한강에 갔다"))
            }
        assertTrue("오늘 한강" !in error.message.orEmpty())
    }

    @Test
    fun unknown_events_are_dropped_silently_in_release_builds() {
        val sink = RecordingSink()
        val telemetry = Telemetry(sink, strict = false)

        telemetry.log("entry_saved", mapOf("text" to "오늘 한강"))
        telemetry.log(AnalyticsEvents.LOCK_RESULT, mapOf("result" to "ok"))

        assertEquals(listOf(AnalyticsEvents.LOCK_RESULT), sink.events.map { it.first })
    }

    @Test
    fun migration_step_is_the_only_custom_key() {
        val sink = RecordingSink()
        Telemetry(sink, strict = true).setMigrationStep(MigrationStep.COPYING)
        assertEquals(mapOf("migration_step" to "Copying"), sink.keys)
    }

    @Test
    fun buckets_follow_the_contract() {
        assertEquals(
            listOf("0", "1-9", "10-99", "100-999", "1000-9999", "10000+"),
            listOf(0, 9, 10, 999, 1000, 10_000).map(AnalyticsEvents::countBucket)
        )
        assertEquals(
            listOf("<10s", "<30s", "<2m", "<10m", "10m+"),
            listOf(9.seconds, 29.seconds, 1.minutes, 9.minutes, 10.minutes).map(AnalyticsEvents::durationBucket)
        )
    }
}
