package org.sjhstudio.diary.app.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.backup.ManifestBadge
import org.sjhstudio.diary.core.backup.ManifestBadges
import org.sjhstudio.diary.core.backup.ManifestSettings
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.ClayHair
import org.sjhstudio.diary.core.model.ClaySkin
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.ListPreferences
import org.sjhstudio.diary.core.model.ListStyle
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.PreviewLength
import org.sjhstudio.diary.core.model.ThemeChoice
import org.sjhstudio.diary.core.model.ThemeColor
import org.sjhstudio.diary.core.model.ThemeMode
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.testing.FakeBadgeRepository
import org.sjhstudio.diary.core.testing.FakeSettingsRepository

// 백업에 담는 설정과 복원할 때 적용하는 설정(contracts/merge-rules.md "설정")
class BackupSettingsBridgeTest {
    private val badges = FakeBadgeRepository()

    @Test
    fun restored_language_choices_merge_and_rollback_removes_new_keys() = runTest {
        val from = FakeSettingsRepository()
        from.fontPreferences.select("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI)
        from.fontPreferences.select("ja", DiaryFont.KLEE_ONE)
        val saved = BackupSettingsBridge(from, { false }, {}, badges).current()
        val to = FakeSettingsRepository()
        to.fontPreferences.select("fr", DiaryFont.SYSTEM)
        to.fontPreferences.select("ko", DiaryFont.DEFAULT)
        val bridge = BackupSettingsBridge(to, { false }, {}, badges)
        val before = bridge.current()

        bridge.apply(saved)
        assertEquals(DiaryFont.HAKGYOANSIM_GEURIMILGI, to.settings.value.fontFor("ko"))
        assertEquals(DiaryFont.KLEE_ONE, to.settings.value.fontFor("ja"))
        assertEquals(DiaryFont.SYSTEM, to.settings.value.fontFor("fr"))

        bridge.rollback(before)
        assertEquals(before.fontsByLanguage, bridge.current().fontsByLanguage)
    }

    // 복원 전에 고르지 않은 칸까지 비워야 복원 전 모양으로 돌아감
    @Test
    fun rollback_clears_looks_that_were_never_chosen() = runTest {
        val before = AppSettings()
        val settings = FakeSettingsRepository(before)
        val bridge = BackupSettingsBridge(settings, { false }, {}, badges)
        val saved = bridge.current()

        bridge.apply(
            ManifestSettings(
                themeColor = ThemeColor.CUSTOM.id,
                customThemeColor = "#336699",
                moodTheme = MoodTheme.CLAY.id,
                clayHair = ClayHair.entries.last().id,
                claySkin = ClaySkin.entries.last().id,
                clayGlasses = true,
                shapeSticker = true
            )
        )
        assertEquals(true, settings.settings.value.moodLook.clayGlasses)

        bridge.rollback(saved)
        val now = settings.settings.value
        assertEquals(MoodLook(themeId = MoodTheme.DEFAULT.id), now.moodLook)
        assertEquals(ThemeChoice(colorId = ThemeColor.DEFAULT.id), now.theme)
    }

    @Test
    fun unsupported_choices_never_overwrite_existing_selections() = runTest {
        val to = FakeSettingsRepository()
        val bridge = BackupSettingsBridge(to, { false }, {}, badges)
        bridge.apply(ManifestSettings(font = "kyobo_2019"))
        assertEquals(DiaryFont.KYOBO_2019, to.settings.value.fontFor("ko"))
        assertEquals(DiaryFont.SYSTEM, to.settings.value.fontFor("ja"))
        to.fontPreferences.select("fr", DiaryFont.SYSTEM)
        val before = bridge.current()
        val invalid = mapOf("fr" to "missing", "ko" to "klee_one", "xx" to "system")
        bridge.apply(ManifestSettings(font = "klee_one", fontsByLanguage = invalid))
        assertEquals(before, bridge.current())
    }

    @Test
    fun badges_round_trip_and_bad_days_are_skipped() = runTest {
        badges.backup = BadgeBackup(
            earned = mapOf("daily_streak" to listOf(LocalDate(2026, 1, 7), LocalDate(2026, 1, 30))),
            progress = BadgeProgress(editSaves = 3, abroad = true)
        )
        val bridge = BackupSettingsBridge(FakeSettingsRepository(), lockEnabled = { false }, reschedule = {}, badges = badges)
        val written = bridge.current()
        assertEquals(listOf("2026-01-07", "2026-01-30"), written.badges?.earned?.single()?.earnedAt)

        bridge.apply(
            written.copy(
                badges = written.badges?.copy(
                    earned =
                        written.badges!!.earned + ManifestBadge("first_entry", listOf("깨짐"))
                )
            )
        )
        val merged = badges.merged.single()
        assertEquals(setOf("daily_streak"), merged.earned.keys)
        assertEquals(3, merged.progress.editSaves)
    }

    /** 공간이 모자라 설정을 못 써도 배지는 들어오고 알림은 다시 예약 */
    @Test
    fun badges_and_reminders_survive_a_setting_that_cannot_be_written() = runTest {
        val full = object : SettingsRepository by FakeSettingsRepository() {
            override suspend fun setFont(font: DiaryFont) = error("공간 부족")
        }
        var rescheduled = 0
        val bridge = BackupSettingsBridge(full, lockEnabled = { false }, reschedule = { rescheduled++ }, badges = badges)
        val backup = ManifestSettings(
            font = DiaryFont.entries.first().id,
            badges = ManifestBadges(earned = listOf(ManifestBadge("first_entry", listOf("2026-01-07"))))
        )

        assertFails { bridge.apply(backup) }
        assertEquals(setOf("first_entry"), badges.merged.single().earned.keys)
        assertEquals(1, rescheduled)
    }

    /** 읽지 못한 설정을 기본값으로 적으면 복원하거나 되돌릴 때 고른 설정이 사라짐 */
    @Test
    fun unreadable_settings_are_left_out_and_change_nothing_later() = runTest {
        val chosen = FakeSettingsRepository(AppSettings(themeMode = ThemeMode.DARK, reminderEnabled = true))
        chosen.fontPreferences.select("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI)
        val unreadable = object : SettingsRepository by chosen {
            override val savedSettings = flow<AppSettings> { error("읽기 실패") }
        }
        val before = chosen.settings.value

        val saved = BackupSettingsBridge(unreadable, lockEnabled = { true }, reschedule = {}, badges = badges).current()
        assertEquals(ManifestSettings(lockEnabled = true), saved.copy(badges = null))

        val bridge = BackupSettingsBridge(chosen, lockEnabled = { true }, reschedule = {}, badges = badges)
        bridge.apply(saved)
        bridge.rollback(saved)
        assertEquals(before, chosen.settings.value)
    }

    @Test
    fun old_backup_without_badges_leaves_them_alone() = runTest {
        BackupSettingsBridge(FakeSettingsRepository(), lockEnabled = { false }, reschedule = {}, badges = badges).apply(ManifestSettings())
        assertEquals(emptyList(), badges.merged)
    }

    @Test
    fun current_settings_are_all_written() = runTest {
        val settings = FakeSettingsRepository(AppSettings(themeMode = ThemeMode.DARK, reminderEnabled = true, reminderMinuteOfDay = 1_290))
        val bridge = BackupSettingsBridge(settings, lockEnabled = { true }, reschedule = {}, badges = badges)

        val written = bridge.current()

        assertEquals(ThemeMode.DARK.id, written.themeMode)
        assertEquals(true, written.reminderEnabled)
        assertEquals(1_290, written.reminderMinuteOfDay)
        assertEquals(true, written.lockEnabled)
    }

    @Test
    fun known_values_are_applied_and_unknown_ones_skipped_then_reminders_rescheduled() = runTest {
        val settings = FakeSettingsRepository()
        var rescheduled = 0
        val bridge = BackupSettingsBridge(settings, lockEnabled = { false }, reschedule = { rescheduled++ }, badges = badges)

        bridge.apply(
            ManifestSettings(
                font = "없는 글꼴",
                bodyTextSize = BodyTextSize.entries.last().id,
                themeMode = ThemeMode.LIGHT.id,
                reminderEnabled = true,
                reminderMinuteOfDay = 540,
                lockEnabled = true
            )
        )

        val now = settings.settings.value
        assertEquals(DiaryFont.DEFAULT, now.font)
        assertEquals(BodyTextSize.entries.last(), now.bodyTextSize)
        assertEquals(ThemeMode.LIGHT, now.themeMode)
        assertEquals(true, now.reminderEnabled)
        assertEquals(540, now.reminderMinuteOfDay)
        assertEquals(1, rescheduled)
    }

    /** 테마 색이 다른 기기로 따라옴 */
    @Test
    fun theme_color_round_trips_with_the_remembered_custom_color() = runTest {
        val from = FakeSettingsRepository(AppSettings(theme = ThemeChoice(colorId = "sea", customHex = "#C2185B")))
        val written = BackupSettingsBridge(from, lockEnabled = { false }, reschedule = {}, badges = badges).current()
        val to = FakeSettingsRepository()

        BackupSettingsBridge(to, lockEnabled = { false }, reschedule = {}, badges = badges).apply(written)

        assertEquals(ThemeChoice(colorId = "sea", customHex = "#C2185B"), to.settings.value.theme)
    }

    @Test
    fun custom_theme_color_is_restored_as_current() = runTest {
        val to = FakeSettingsRepository()

        BackupSettingsBridge(to, lockEnabled = { false }, reschedule = {}, badges = badges)
            .apply(ManifestSettings(themeColor = "custom", customThemeColor = "#2A9D8F"))

        assertEquals(ThemeColor.CUSTOM, to.settings.value.theme.color)
        assertEquals(0x2A9D8F, to.settings.value.theme.customRgb)
    }

    /** 기분 테마와 클레이 꼴이 새 기기로 그대로 옴 */
    @Test
    fun mood_look_round_trips() = runTest {
        val look = MoodLook(themeId = "clay", clayHair = "curly", claySkin = "skin4", clayGlasses = true, shapeSticker = true)
        val written = BackupSettingsBridge(FakeSettingsRepository(AppSettings(moodLook = look)), { false }, {}, badges).current()
        val to = FakeSettingsRepository()

        BackupSettingsBridge(to, { false }, {}, badges = badges).apply(written)

        assertEquals(look, to.settings.value.moodLook)
    }

    /** 고른 적이 없어도 기본 테마를 적음. 다른 기기에 복원하면 기본으로 돌아오게 */
    @Test
    fun the_default_mood_theme_is_written() = runTest {
        val written = BackupSettingsBridge(FakeSettingsRepository(), { false }, {}, badges).current()
        assertEquals("basic", written.moodTheme)
    }

    /** 옛 백업(칸 없음)과 모르는 테마·머리·피부톤은 그 칸만 기기 값 그대로 */
    @Test
    fun missing_or_unknown_mood_look_keeps_the_device_values() = runTest {
        val device = MoodLook(themeId = "dot", clayHair = "bob", claySkin = "skin2", clayGlasses = false)
        val to = FakeSettingsRepository(AppSettings(moodLook = device))
        val bridge = BackupSettingsBridge(to, { false }, {}, badges = badges)

        bridge.apply(ManifestSettings())
        assertEquals(device, to.settings.value.moodLook)

        bridge.apply(ManifestSettings(moodTheme = "galaxy", clayHair = "mohawk", claySkin = "skin9", clayGlasses = true))
        assertEquals(device.copy(clayGlasses = true), to.settings.value.moodLook)
    }

    /** 옛 백업(칸 없음)과 모르는 값은 기기 테마를 덮지 않음 */
    @Test
    fun missing_or_unknown_theme_keeps_the_device_theme() = runTest {
        val device = ThemeChoice(colorId = "forest", customHex = "#123456")
        val to = FakeSettingsRepository(AppSettings(theme = device))
        val bridge = BackupSettingsBridge(to, lockEnabled = { false }, reschedule = {}, badges = badges)

        bridge.apply(ManifestSettings())
        bridge.apply(ManifestSettings(themeColor = "mauve", customThemeColor = "broken"))
        bridge.apply(ManifestSettings(themeColor = "custom"))

        assertEquals(device, to.settings.value.theme)
    }

    /** 다음 판의 새 정한 색 이름을 모르면 직접 고른 색이 함께 와도 기기 색 그대로 */
    @Test
    fun unknown_color_with_a_custom_color_keeps_the_device_color() = runTest {
        val to = FakeSettingsRepository(AppSettings(theme = ThemeChoice(colorId = "forest")))

        BackupSettingsBridge(to, lockEnabled = { false }, reschedule = {}, badges = badges)
            .apply(ManifestSettings(themeColor = "mauve", customThemeColor = "#2A9D8F"))

        assertEquals(ThemeColor.FOREST, to.settings.value.theme.color)
    }

    /** 색을 한 번도 고르지 않았어도 백업에는 라벤더를 적음. 다른 기기에 복원하면 라벤더로 돌아옴 */
    @Test
    fun the_default_color_is_written_to_the_backup() = runTest {
        val written = BackupSettingsBridge(FakeSettingsRepository(), lockEnabled = { false }, reschedule = {}, badges = badges).current()

        assertEquals(ThemeColor.LAVENDER.id, written.themeColor)
    }

    /** 모르는 목록 값은 기기 값을 덮지 않음 */
    @Test
    fun unknown_list_values_keep_the_device_settings() = runTest {
        val settings =
            FakeSettingsRepository(AppSettings(list = ListPreferences(listStyle = ListStyle.CARD, previewLength = PreviewLength.FULL)))
        val bridge = BackupSettingsBridge(settings, lockEnabled = { false }, reschedule = {}, badges = badges)

        bridge.apply(ManifestSettings(listStyle = "carousel", previewLength = "expanded", showListFormatting = true))

        val list = settings.settings.value.list
        assertEquals(ListStyle.CARD, list.listStyle)
        assertEquals(PreviewLength.FULL, list.previewLength)
        assertEquals(false, list.previewChosen)
        assertEquals(true, list.showFormatting)
    }

    @Test
    fun list_values_round_trip() = runTest {
        val from = FakeSettingsRepository(AppSettings(list = ListPreferences(previewLength = PreviewLength.FULL, showFormatting = true)))
        val to = FakeSettingsRepository()

        BackupSettingsBridge(to, lockEnabled = {
            false
        }, reschedule = {
        }, badges = badges).apply(BackupSettingsBridge(from, lockEnabled = { false }, reschedule = {}, badges = badges).current())

        assertEquals(PreviewLength.FULL, to.settings.value.list.previewLength)
        assertEquals(true, to.settings.value.list.showFormatting)
    }

    @Test
    fun five_lines_round_trip() = runTest {
        val from = FakeSettingsRepository(AppSettings(list = ListPreferences(previewLength = PreviewLength.FIVE_LINES)))
        val to = FakeSettingsRepository()

        BackupSettingsBridge(to, lockEnabled = {
            false
        }, reschedule = {
        }, badges = badges).apply(BackupSettingsBridge(from, lockEnabled = { false }, reschedule = {}, badges = badges).current())

        assertEquals(PreviewLength.FIVE_LINES, to.settings.value.list.previewLength)
    }
}
