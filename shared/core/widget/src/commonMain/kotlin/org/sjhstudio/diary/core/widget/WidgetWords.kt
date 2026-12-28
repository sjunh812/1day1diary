package org.sjhstudio.diary.core.widget

import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.DiaryDateFormat
import org.sjhstudio.diary.core.ui.groupedText
import org.sjhstudio.diary.core.ui.label
import org.sjhstudio.diary.core.ui.offScreenDateFormat
import org.sjhstudio.diary.core.widget.resources.Res
import org.sjhstudio.diary.core.widget.resources.widget_entries
import org.sjhstudio.diary.core.widget.resources.widget_memory_hidden
import org.sjhstudio.diary.core.widget.resources.widget_memory_none
import org.sjhstudio.diary.core.widget.resources.widget_memory_title
import org.sjhstudio.diary.core.widget.resources.widget_memory_years
import org.sjhstudio.diary.core.widget.resources.widget_month_empty
import org.sjhstudio.diary.core.widget.resources.widget_more
import org.sjhstudio.diary.core.widget.resources.widget_sample_text
import org.sjhstudio.diary.core.widget.resources.widget_streak_days
import org.sjhstudio.diary.core.widget.resources.widget_streak_guide
import org.sjhstudio.diary.core.widget.resources.widget_streak_month
import org.sjhstudio.diary.core.widget.resources.widget_streak_next
import org.sjhstudio.diary.core.widget.resources.widget_streak_title
import org.sjhstudio.diary.core.widget.resources.widget_today_angry
import org.sjhstudio.diary.core.widget.resources.widget_today_annoyed
import org.sjhstudio.diary.core.widget.resources.widget_today_anxious
import org.sjhstudio.diary.core.widget.resources.widget_today_bad
import org.sjhstudio.diary.core.widget.resources.widget_today_bored
import org.sjhstudio.diary.core.widget.resources.widget_today_calm
import org.sjhstudio.diary.core.widget.resources.widget_today_cool
import org.sjhstudio.diary.core.widget.resources.widget_today_excited
import org.sjhstudio.diary.core.widget.resources.widget_today_good
import org.sjhstudio.diary.core.widget.resources.widget_today_label
import org.sjhstudio.diary.core.widget.resources.widget_today_laugh
import org.sjhstudio.diary.core.widget.resources.widget_today_meh
import org.sjhstudio.diary.core.widget.resources.widget_today_proud
import org.sjhstudio.diary.core.widget.resources.widget_today_question
import org.sjhstudio.diary.core.widget.resources.widget_today_sad
import org.sjhstudio.diary.core.widget.resources.widget_today_sick
import org.sjhstudio.diary.core.widget.resources.widget_today_tired
import org.sjhstudio.diary.core.widget.resources.widget_today_title
import org.sjhstudio.diary.core.widget.resources.widget_today_unwritten
import org.sjhstudio.diary.core.widget.resources.widget_today_written

/** 위젯 글. 앱 언어로 한 번 읽어 31일에 함께 씀 */
internal data class WidgetWords(
    val dates: DiaryDateFormat,
    val moods: Map<Mood, String>,
    val more: String,
    val today: String,
    val todayTitle: String,
    val todayQuestion: String,
    val todayWritten: String,
    /** 오늘은 뿌듯했어요 */
    val todayMoods: Map<Mood, String>,
    val todayUnwritten: String,
    val streakTitle: String,
    val streakGuide: String,
    val streakMonth: String,
    val monthEmpty: String,
    val memoryTitle: String,
    val memoryHidden: String,
    val memoryNone: String,
    /** 견본 일기 */
    val sampleText: String,
    /** 21편 */
    val entries: suspend (Int) -> String,
    /** 5일째 */
    val streakDays: suspend (Int) -> String,
    /** 오늘 쓰면 5일째 */
    val streakNext: suspend (Int) -> String,
    /** 2년 전 오늘 */
    val memoryYears: suspend (Int) -> String
) {
    fun mood(mood: Mood): String = moods.getValue(mood)

    /** 오늘(중)에서 고르는 순서대로 */
    fun moodNames(): List<WidgetMoodName> = WIDGET_MOODS.map { WidgetMoodName(it, mood(it)) }

    companion object {
        suspend fun read(): WidgetWords = WidgetWords(
            dates = offScreenDateFormat(),
            moods = Mood.entries.associateWith { getString(it.label()) },
            more = getString(Res.string.widget_more),
            today = getString(Res.string.widget_today_label),
            todayTitle = getString(Res.string.widget_today_title),
            todayQuestion = getString(Res.string.widget_today_question),
            todayWritten = getString(Res.string.widget_today_written),
            todayMoods = Mood.entries.associateWith { getString(it.sentence()) },
            todayUnwritten = getString(Res.string.widget_today_unwritten),
            streakTitle = getString(Res.string.widget_streak_title),
            streakGuide = getString(Res.string.widget_streak_guide),
            streakMonth = getString(Res.string.widget_streak_month),
            monthEmpty = getString(Res.string.widget_month_empty),
            memoryTitle = getString(Res.string.widget_memory_title),
            memoryHidden = getString(Res.string.widget_memory_hidden),
            memoryNone = getString(Res.string.widget_memory_none),
            sampleText = getString(Res.string.widget_sample_text),
            entries = { counted(Res.plurals.widget_entries, it) },
            streakDays = { counted(Res.plurals.widget_streak_days, it) },
            streakNext = { counted(Res.plurals.widget_streak_next, it) },
            memoryYears = { counted(Res.plurals.widget_memory_years, it) }
        )

        private suspend fun counted(words: PluralStringResource, count: Int): String = getPluralString(words, count, count.groupedText())
    }
}

/** 이름을 문장에 끼우면 "뿌듯이에요"처럼 어색해 기분마다 따로 둠 */
private fun Mood.sentence(): StringResource = when (this) {
    Mood.GOOD -> Res.string.widget_today_good
    Mood.LAUGH -> Res.string.widget_today_laugh
    Mood.CALM -> Res.string.widget_today_calm
    Mood.TIRED -> Res.string.widget_today_tired
    Mood.SAD -> Res.string.widget_today_sad
    Mood.EXCITED -> Res.string.widget_today_excited
    Mood.PROUD -> Res.string.widget_today_proud
    Mood.ANGRY -> Res.string.widget_today_angry
    Mood.ANNOYED -> Res.string.widget_today_annoyed
    Mood.ANXIOUS -> Res.string.widget_today_anxious
    Mood.BAD -> Res.string.widget_today_bad
    Mood.SICK -> Res.string.widget_today_sick
    Mood.COOL -> Res.string.widget_today_cool
    Mood.MEH -> Res.string.widget_today_meh
    Mood.BORED -> Res.string.widget_today_bored
}
