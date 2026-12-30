package org.sjhstudio.diary.app.backup

import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.backup.ManifestBadge
import org.sjhstudio.diary.core.backup.ManifestBadgeProgress
import org.sjhstudio.diary.core.backup.ManifestBadges
import org.sjhstudio.diary.core.backup.ManifestSettings
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.data.badge.BadgeRepository
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.ClayHair
import org.sjhstudio.diary.core.model.ClaySkin
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.ListStyle
import org.sjhstudio.diary.core.model.MoodLook
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.PreviewLength
import org.sjhstudio.diary.core.model.ThemeChoice
import org.sjhstudio.diary.core.model.ThemeColor
import org.sjhstudio.diary.core.model.ThemeHex
import org.sjhstudio.diary.core.model.ThemeMode
import org.sjhstudio.diary.core.model.badge.BadgeBackup
import org.sjhstudio.diary.core.model.badge.BadgeProgress
import org.sjhstudio.diary.core.model.orElseOnFailure

/**
 * 백업에 담는 설정과 복원할 때 적용하는 설정
 * 잠금과 백업 설정은 바꾸지 않음(contracts/merge-rules.md "설정")
 */
class BackupSettingsBridge(
    private val settings: SettingsRepository,
    private val lockEnabled: suspend () -> Boolean,
    private val reschedule: suspend () -> Unit,
    private val badges: BadgeRepository
) {
    suspend fun current(): ManifestSettings {
        val known = ManifestSettings(lockEnabled = lockEnabled(), badges = badges.backup()?.toManifest())
        // 설정을 읽지 못하면 비워 둠. 기본값을 적으면 복원할 때 고른 설정이 기본값으로 바뀜
        val now = orElseOnFailure(null) { settings.savedSettings.first() } ?: return known
        return known.copy(
            font = now.font.id,
            fontsByLanguage = now.fontsByLanguage.mapValues { it.value.id },
            bodyTextSize = now.bodyTextSize.id,
            themeMode = now.themeMode.id,
            reminderEnabled = now.reminderEnabled,
            reminderMinuteOfDay = now.reminderMinuteOfDay,
            listStyle = now.list.listStyle.id,
            favoritesOnly = now.list.favoritesOnly,
            previewLength = now.list.previewLength.id,
            showListFormatting = now.list.showFormatting,
            askLocationAgain = now.askLocationAgain,
            // 한 번도 고르지 않았어도 라벤더를 적음. 다른 기기에 복원하면 라벤더로 돌아오게
            themeColor = now.theme.colorId ?: ThemeColor.DEFAULT.id,
            customThemeColor = now.theme.customHex,
            // 기분 테마도 한 번도 고르지 않았으면 기본을 적음
            moodTheme = now.moodLook.themeId ?: MoodTheme.DEFAULT.id,
            clayHair = now.moodLook.clayHair,
            claySkin = now.moodLook.claySkin,
            clayGlasses = now.moodLook.clayGlasses,
            shapeSticker = now.moodLook.shapeSticker
        )
    }

    /** 모르는 값은 건너뜀. 알림은 적용 뒤 다시 예약 */
    suspend fun apply(backup: ManifestSettings) = applySettings(backup, rollback = false)

    /** 복원 뒤에만 생긴 선택도 지워야 함 */
    suspend fun rollback(backup: ManifestSettings) = applySettings(backup, rollback = true)

    private suspend fun applySettings(backup: ManifestSettings, rollback: Boolean) {
        // 배지는 일기로 다시 셀 수 없는 진행도 담음. 설정 쓰기가 실패해도 빠지지 않게 먼저. 배지 실패는 저장소가 받음
        backup.badges?.let { badges.mergeBackup(it.toBackup()) }
        // 설정 하나를 못 써도 알림은 다시 예약. 빠지면 복원 뒤 알림이 오지 않음
        try {
            restoreFonts(backup, rollback)
            BodyTextSize.fromId(backup.bodyTextSize)?.let { settings.setBodyTextSize(it) }
            ThemeMode.fromId(backup.themeMode)?.let { settings.setThemeMode(it) }
            applyTheme(backup, rollback)
            applyMoodLook(backup, rollback)
            ListStyle.idOrNull(backup.listStyle)?.let { settings.setListStyle(it) }
            PreviewLength.idOrNull(backup.previewLength)?.let { settings.setPreviewLength(it) }
            backup.showListFormatting?.let { settings.setShowListFormatting(it) }
            backup.askLocationAgain?.let { settings.setAskLocationAgain(it) }
            val minute = backup.reminderMinuteOfDay
            val enabled = backup.reminderEnabled
            if (enabled != null && minute != null) settings.setReminder(enabled, minute)
        } finally {
            reschedule()
        }
    }

    private suspend fun restoreFonts(backup: ManifestSettings, rollback: Boolean) {
        val legacy = DiaryFont.fromId(backup.font)
        val saved = backup.fontsByLanguage
        when {
            saved != null -> restoreFonts(saved, legacy, rollback)

            // 글꼴이 아예 없으면 설정을 읽지 못한 채 담은 것이라 그대로 둠
            rollback && backup.font != null -> settings.fontPreferences.restore(legacy, emptyMap(), replace = true)

            else -> legacy?.let { settings.setFont(it) }
        }
    }

    private suspend fun restoreFonts(saved: Map<String, String>, legacy: DiaryFont?, rollback: Boolean) {
        val choices = saved.mapNotNull { (language, id) ->
            if (language !in DiaryFont.languages) return@mapNotNull null
            DiaryFont.fromId(id)?.takeIf { it in DiaryFont.forLanguage(language) }?.let { language to it }
        }.toMap()
        if (!rollback && choices.isEmpty() && saved.isNotEmpty()) return
        settings.fontPreferences.restore(legacy, choices, replace = rollback)
    }

    /**
     * 테마를 한 번에 씀. 나눠 쓰면 앱이 잠깐 다른 색으로 칠해짐
     * 직접 고른 색은 값이 바를 때만 기억하고, 고른 색은 아는 이름일 때만 바꿈. 옛 백업처럼 칸이 없으면 이 기기 값 그대로
     * [rollback]은 복원 전에 없던 색도 지움
     */
    private suspend fun applyTheme(backup: ManifestSettings, rollback: Boolean) {
        val rgb = ThemeHex.parse(backup.customThemeColor)
        val color = ThemeColor.fromId(backup.themeColor)
        if (rgb == null && color == null) return
        settings.updateTheme { now ->
            val remembered = rgb?.let(ThemeHex::format) ?: now.customHex.takeUnless { rollback }
            val shown = when {
                color == null -> now.colorId

                // 직접 고른 색은 백업에 값이 함께 있을 때만
                color == ThemeColor.CUSTOM && rgb == null -> now.colorId

                else -> color.id
            }
            ThemeChoice(colorId = shown, customHex = remembered)
        }
    }

    /**
     * 기분 테마와 클레이 꼴을 한 번에 씀
     * 아는 값만 바꾸고 옛 백업처럼 칸이 없거나 모르는 값이면 그 칸은 이 기기 값 그대로
     * [rollback]은 복원 전에 고르지 않은 칸도 비움. 테마가 없으면 설정을 읽지 못한 채 담은 것이라 그대로 둠
     * Plus가 아닌 기기에 Plus 테마가 와도 그대로 두고, 보이는 테마는 Plus 꾸미기 되돌리기가 정함
     */
    private suspend fun applyMoodLook(backup: ManifestSettings, rollback: Boolean) {
        val theme = MoodTheme.fromId(backup.moodTheme)
        val hair = ClayHair.fromId(backup.clayHair)
        val skin = ClaySkin.fromId(backup.claySkin)
        settings.updateMoodLook { now ->
            val rest = if (rollback && theme != null) MoodLook() else now
            now.copy(
                themeId = theme?.id ?: now.themeId,
                clayHair = hair?.id ?: rest.clayHair,
                claySkin = skin?.id ?: rest.claySkin,
                clayGlasses = backup.clayGlasses ?: rest.clayGlasses,
                shapeSticker = backup.shapeSticker ?: rest.shapeSticker
            )
        }
    }
}

private fun BadgeBackup.toManifest() = ManifestBadges(
    earned = earned.map { (id, days) -> ManifestBadge(id, days.map { it.toString() }) },
    progress = ManifestBadgeProgress(
        searchOpenDays = progress.searchOpenDays.sorted().map { it.toString() },
        themeColorsUsed = progress.themeColorsUsed.sorted(),
        editSaves = progress.editSaves,
        abroad = progress.abroad,
        used = progress.used.sorted()
    )
)

/** 읽지 못하는 날짜는 건너뜀 */
private fun ManifestBadges.toBackup() = BadgeBackup(
    earned = earned.associate { badge -> badge.id to badge.earnedAt.mapNotNull(LocalDate.Formats.ISO::parseOrNull) }
        .filterValues { it.isNotEmpty() },
    progress = BadgeProgress(
        searchOpenDays = progress.searchOpenDays.mapNotNull(LocalDate.Formats.ISO::parseOrNull).toSet(),
        themeColorsUsed = progress.themeColorsUsed.toSet(),
        editSaves = progress.editSaves,
        abroad = progress.abroad,
        used = progress.used.toSet()
    )
)
