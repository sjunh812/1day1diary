package org.sjhstudio.diary.core.platform

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.BackupFailure
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.ContextTip
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.model.FeatureIntro
import org.sjhstudio.diary.core.model.ListStyle
import org.sjhstudio.diary.core.model.MigrationFailureKind
import org.sjhstudio.diary.core.model.MigrationStep
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.model.RelockAfter
import org.sjhstudio.diary.core.model.RestoreFailure
import org.sjhstudio.diary.core.model.ThemeColor
import org.sjhstudio.diary.core.model.ThemeMode
import org.sjhstudio.diary.core.model.WidgetKind
import org.sjhstudio.diary.core.model.WidgetSize

/**
 * 사용 통계로 보낼 수 있는 이벤트와 값의 고정 표(contracts/app-shell.md, contracts/migration-flow.md)
 * 값은 열거형 ID와 개수 구간뿐
 * 일기 글, 장소, 기분, 경로, 예외 메시지는 표에 들어올 자리가 없음(헌법 II)
 */
object AnalyticsEvents {
    const val SCREEN_VIEW = "screen_view"
    const val SETTINGS_CHANGED = "settings_changed"
    const val LIST_STYLE_CHANGED = "list_style_changed"
    const val CONTEXT_TIP = "context_tip"
    const val UPDATE_CARD = "update_card"
    const val FEEDBACK_CARD = "feedback_card"
    const val LOCK_RESULT = "lock_result"
    const val MIGRATION_STARTED = "migration_started"
    const val MIGRATION_FINISHED = "migration_finished"
    const val MIGRATION_FAILED = "migration_failed"
    const val BACKUP_CONNECT = "backup_connect"
    const val BACKUP_RUN = "backup_run"
    const val RESTORE_RUN = "restore_run"
    const val BACKUP_ROLLBACK = "backup_rollback"
    const val BACKUP_NUDGE = "backup_nudge"
    const val BACKUP_EXPORT = "backup_export"
    const val FEATURE_INTRO = "feature_intro"
    const val WIDGET_PLACED = "widget_placed"
    const val WIDGET_OPENED = "widget_opened"

    /** contracts/app-shell.md 화면 키 이름 */
    val SCREENS =
        setOf(
            "HomeKey",
            "CalendarKey",
            "InsightKey",
            "WriteKey",
            "SettingsKey",
            "FontSettingsKey",
            "TextSizeSettingsKey",
            "ThemeSettingsKey",
            "MoodThemeSettingsKey",
            "ClayLookSettingsKey",
            "LockSettingsKey",
            "ReminderSettingsKey",
            "ConvenienceSettingsKey",
            "WidgetSettingsKey",
            "WriteConvenienceKey",
            "MigrationReportKey",
            "LicensesKey",
            "DeveloperKey",
            "FontLicenseKey",
            "LibraryLicenseKey",
            "EntryDetailKey",
            "PhotoViewerKey",
            "SearchKey",
            "TrashKey",
            "ListStyleSettingsKey",
            "BackupSettingsKey",
            "BackupOptionsKey",
            "RestoreListKey",
            "RestorePreviewKey",
            "RestoreProgressKey",
            "FileBackupKey",
            "ExportKey",
            "EntryExportKey",
            "PlusKey",
            "AdvancedStatsKey",
            "LetterKey",
            "StreakShareKey",
            "BadgesKey",
            "BadgeDetailKey",
            "BadgeShareKey"
        )

    private val countRanges = listOf(
        0 to "0",
        9 to "1-9",
        99 to "10-99",
        999 to "100-999",
        9_999 to "1000-9999",
        Int.MAX_VALUE to "10000+"
    )
    val COUNT_BUCKETS = countRanges.map { it.second }
    val DURATION_BUCKETS = listOf("<10s", "<30s", "<2m", "<10m", "10m+")

    fun countBucket(count: Int): String = countRanges.first { count <= it.first }.second

    fun durationBucket(duration: Duration): String = when {
        duration < 10.seconds -> "<10s"
        duration < 30.seconds -> "<30s"
        duration < 2.minutes -> "<2m"
        duration < 10.minutes -> "<10m"
        else -> "10m+"
    }

    /** 열거형과 켜짐 여부만 허용. 저장된 원문과 직접 고른 색상값은 제외 */
    internal fun preferences(settings: AppSettings, language: String) = mapOf(
        "pref_list_style" to settings.list.listStyle.id,
        "pref_preview_length" to settings.list.previewLength.id,
        "pref_list_formatting" to settings.list.showFormatting.toString(),
        "pref_font" to settings.fontFor(language).id,
        "pref_text_size" to settings.bodyTextSize.id,
        "pref_mood_theme" to settings.moodLook.theme.id,
        "pref_theme_mode" to settings.themeMode.id,
        "pref_theme_color" to settings.theme.color.id,
        "pref_auto_weather" to settings.autoFill.weather.toString(),
        "pref_auto_place" to settings.autoFill.place.toString(),
        "pref_reminder" to settings.reminderEnabled.toString(),
        "pref_streak_reminder" to settings.streakReminderEnabled.toString()
    )

    internal val GUIDES = setOf(CONTEXT_TIP, UPDATE_CARD, FEEDBACK_CARD, BACKUP_NUDGE)

    private val LIST_STYLES = ListStyle.entries.map { it.id }.toSet()

    // 종류와 크기만. 누른 기분, 연 일기, 연속 일수는 자리가 없음
    private val WIDGET = mapOf("widget" to WidgetKind.entries.map { it.id }.toSet(), "size" to WidgetSize.entries.map { it.id }.toSet())
    private val BOOLEAN = setOf("true", "false")
    private val ATTEMPTS = (1..99).map(Int::toString).toSet()

    /** `settings_changed`의 `name`마다 받을 수 있는 `value` */
    private val SETTING_VALUES: Map<String, Set<String>> =
        mapOf(
            "font" to DiaryFont.entries.map { it.id }.toSet(),
            "text_size" to BodyTextSize.entries.map { it.id }.toSet(),
            "theme" to ThemeMode.entries.map { it.id }.toSet(),
            // 직접 고른 색 값은 보내지 않고 "custom"만
            "theme_color" to ThemeColor.entries.map { it.id }.toSet(),
            // 테마 id만. 기분 기록은 보내지 않음(헌법 II)
            "mood_theme" to MoodTheme.entries.map { it.id }.toSet(),
            "reminder" to BOOLEAN,
            // 켜고 끈 것만. 날씨·장소·좌표는 보내지 않음(헌법 II)
            "auto_weather" to BOOLEAN,
            "auto_place" to BOOLEAN,
            "lock" to BOOLEAN,
            "biometric" to BOOLEAN,
            "relock_after" to RelockAfter.entries.map { it.id }.toSet()
        )

    /** 이벤트마다 받을 수 있는 키와 값 */
    private val TABLE: Map<String, Map<String, Set<String>>> =
        mapOf(
            SCREEN_VIEW to mapOf("screen" to SCREENS),
            SETTINGS_CHANGED to mapOf("name" to SETTING_VALUES.keys, "value" to SETTING_VALUES.values.flatten().toSet()),
            LIST_STYLE_CHANGED to mapOf("from_style" to LIST_STYLES, "to_style" to LIST_STYLES),
            CONTEXT_TIP to mapOf("tip" to ContextTip.entries.map { it.id }.toSet(), "action" to setOf("shown", "click", "dismiss")),
            UPDATE_CARD to mapOf("action" to setOf("shown", "update", "restart", "dismiss")),
            FEEDBACK_CARD to mapOf("action" to setOf("shown", "open", "dismiss")),
            LOCK_RESULT to mapOf("result" to setOf("ok", "wrong", "waiting", "biometric_ok", "biometric_cancel")),
            MIGRATION_STARTED to
                mapOf("entries_bucket" to COUNT_BUCKETS.toSet(), "photos_bucket" to COUNT_BUCKETS.toSet(), "attempt" to ATTEMPTS),
            MIGRATION_FINISHED to
                mapOf(
                    "outcome" to setOf("done", "partial"),
                    "duration_bucket" to DURATION_BUCKETS.toSet(),
                    "missing_photos_bucket" to COUNT_BUCKETS.toSet(),
                    "unreadable_bucket" to COUNT_BUCKETS.toSet()
                ),
            MIGRATION_FAILED to
                mapOf(
                    "step" to MigrationStep.entries.map { it.id }.toSet(),
                    "kind" to MigrationFailureKind.entries.map { it.name }.toSet(),
                    "attempt" to ATTEMPTS
                ),
            BACKUP_CONNECT to
                mapOf("result" to setOf("ok", "cancel", "error"), "from" to setOf("settings", "nudge")),
            BACKUP_RUN to
                mapOf(
                    "trigger" to setOf("manual", "auto", "app_open"),
                    "result" to setOf("ok", "partial_photos", "failed"),
                    "failure" to BackupFailure.entries.map { it.name }.toSet(),
                    "photos_uploaded" to COUNT_BUCKETS.toSet(),
                    "duration_bucket" to DURATION_BUCKETS.toSet()
                ),
            RESTORE_RUN to
                mapOf(
                    // GA4가 유입 경로를 source로 적어 이름을 나눔
                    "restore_source" to setOf("drive", "file", "legacy_drive"),
                    "mode" to setOf("merge", "replace"),
                    "result" to setOf("ok", "cancel", "failed"),
                    "failure" to RestoreFailure.entries.map { it.name }.toSet(),
                    "entries" to COUNT_BUCKETS.toSet(),
                    "kept_both" to COUNT_BUCKETS.toSet(),
                    "photos_missing" to COUNT_BUCKETS.toSet()
                ),
            BACKUP_ROLLBACK to mapOf("result" to setOf("ok", "failed", "expired")),
            BACKUP_NUDGE to mapOf("action" to setOf("shown", "accept", "dismiss")),
            BACKUP_EXPORT to
                mapOf("result" to setOf("ok", "cancel", "failed"), "photos" to COUNT_BUCKETS.toSet()),
            FEATURE_INTRO to mapOf("intro" to FeatureIntro.entries.map { it.id }.toSet(), "action" to setOf("shown", "open", "dismiss")),
            WIDGET_PLACED to WIDGET,
            WIDGET_OPENED to WIDGET
        )

    /** 표에 맞으면 null, 아니면 어긋난 곳. 설명에는 이벤트와 키 이름만 넣고 값은 넣지 않음 */
    fun violation(event: String, params: Map<String, String>): String? {
        val allowed = TABLE[event] ?: return "표에 없는 이벤트: $event"
        return params.firstNotNullOfOrNull { (key, value) ->
            val values = allowed[key]
            when {
                values == null -> "$event 에 없는 키: $key"
                value !in values -> "$event.$key 에 맞지 않는 값"
                else -> null
            }
        } ?: when {
            event == SETTINGS_CHANGED -> settingViolation(params)
            (event == LIST_STYLE_CHANGED || event in GUIDES) && params.keys != allowed.keys -> "$event 에 필요한 키가 맞지 않는다"
            event == LIST_STYLE_CHANGED && params["from_style"] == params["to_style"] -> "목록 보기가 바뀌지 않았다"
            else -> null
        }
    }

    private fun settingViolation(params: Map<String, String>): String? {
        val name = params["name"]
        val value = params["value"]
        return when {
            name == null -> "$SETTINGS_CHANGED 에 name이 없다"
            value == null -> "$SETTINGS_CHANGED 에 value가 없다"
            value !in SETTING_VALUES.getValue(name) -> "$SETTINGS_CHANGED.value 가 $name 에 맞지 않는다"
            else -> null
        }
    }
}
