package org.sjhstudio.diary.core.model

/** 앱 설정(`settings.preferences_pb`). 기본값은 data-model.md 설정 표 그대로 */
data class AppSettings(
    val font: DiaryFont = DiaryFont.DEFAULT,
    val bodyTextSize: BodyTextSize = BodyTextSize.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    /** 테마 색 */
    val theme: ThemeChoice = ThemeChoice(),
    /** 기분 얼굴 테마 */
    val moodLook: MoodLook = MoodLook(),
    /** 레거시 `ask_location`. 위치를 쓸 때 다시 물을지 */
    val askLocationAgain: Boolean = true,
    val reminderEnabled: Boolean = false,
    /** 0시부터 센 분. 기본 22:00 */
    val reminderMinuteOfDay: Int = DEFAULT_REMINDER_MINUTE_OF_DAY,
    /** 연속 알림. 기기에만 */
    val streakReminderEnabled: Boolean = true,
    /** 옛 글꼴이 대응표로 바뀌었을 때 옛 글꼴 이름. 처음 열 때 한 번 알리고 지움 */
    val fontReplacedFrom: String? = null,
    /** 옛 앱이 드라이브에 올린 백업(이전 백업 찾기에 씀) */
    val legacyBackup: LegacyBackupLink? = null,
    /** 홈 목록 보기와 즐겨찾기만 보기 */
    val list: ListPreferences = ListPreferences(),
    /** 날씨·장소 자동 입력. 기기에만 */
    val autoFill: AutoFillSettings = AutoFillSettings(),
    /** 언어별로 직접 고른 글꼴. font에는 언어를 나누기 전의 선택을 보존 */
    val fontsByLanguage: Map<String, DiaryFont> = emptyMap()
) {
    /** 쓰기 알림이나 연속 알림 중 하나라도 켜짐 */
    val anyReminderOn: Boolean get() = reminderEnabled || streakReminderEnabled

    fun fontFor(language: String): DiaryFont {
        val supported = DiaryFont.forLanguage(language)
        return fontsByLanguage[language]?.takeIf { it in supported }
            ?: font.takeIf { it in supported }
            ?: DiaryFont.defaultFor(language)
    }

    fun withFont(language: String, choice: DiaryFont): AppSettings =
        if (language in DiaryFont.languages && choice in DiaryFont.forLanguage(language)) {
            copy(fontsByLanguage = fontsByLanguage + (language to choice))
        } else {
            this
        }

    /** 새 백업을 합칠 때는 기존 단일 선택을 보존하고, 되돌릴 때만 이전 상태를 그대로 씀 */
    fun restoreFonts(legacy: DiaryFont?, choices: Map<String, DiaryFont>, replace: Boolean): AppSettings {
        val previous = legacy?.takeIf { replace || font == DiaryFont.DEFAULT } ?: font
        return copy(font = previous, fontsByLanguage = if (replace) choices else fontsByLanguage + choices)
    }

    companion object {
        const val DEFAULT_REMINDER_MINUTE_OF_DAY = 22 * 60
    }
}
