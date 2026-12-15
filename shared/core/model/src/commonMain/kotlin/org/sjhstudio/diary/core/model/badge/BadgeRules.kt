package org.sjhstudio.diary.core.model.badge

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import org.sjhstudio.diary.core.model.Weather

/**
 * 배지 하나의 판정 결과
 * [achieved]는 단계(반복 배지는 해)마다 조건을 채운 날. 비면 아직 못 받음
 * [progress]·[goal]은 다음 단계까지의 진행. 다 받았으면 같음
 * [flipped]는 남반구라 달을 뒤집어 센 계절 배지. 조건 문구의 달도 뒤집음
 */
data class BadgeStatus(val badge: Badge, val achieved: List<LocalDate>, val progress: Int, val goal: Int, val flipped: Boolean = false) {
    val earned: Boolean get() = achieved.isNotEmpty()
}

/**
 * 배지 판정. 저장·삭제·복원·자정마다 전체를 다시 셈
 * 연속·개근·주말·계절은 일기 날짜, 시간 배지와 쌓인 일기 등은 저장 시각으로 셈
 */
object BadgeRules {

    fun evaluate(entries: List<BadgeEntry>, progress: BadgeProgress, today: LocalDate, southern: Boolean = false): List<BadgeStatus> {
        val c = Context(entries, today, southern)
        return Badge.entries.map { badge -> c.status(badge, progress) }
    }

    // 배지마다 판정 하나
    @Suppress("TooManyFunctions")
    private class Context(entries: List<BadgeEntry>, val today: LocalDate, val southern: Boolean) {
        /** 저장한 차례. 옛 앱에서 앞날로 적은 일기는 저장한 날도 앞날이라 그날이 와야 셈 */
        val byWritten = entries.filter { it.written.date <= today }.sortedBy { it.written }

        /** 일기 날짜 차례. 앞날로 적은 일기는 그날이 와야 셈 */
        val byDate = entries.filter { it.date <= today }.sortedWith(compareBy({ it.date }, { it.written }))
        val days: List<LocalDate> = byDate.map { it.date }.distinct()
        val daySet = days.toSet()

        fun status(badge: Badge, progress: BadgeProgress): BadgeStatus = when (badge) {
            Badge.DAILY_STREAK -> streakTiers(badge)

            Badge.ENTRY_COUNT -> countTiers(badge, byWritten.map { it.written.date })

            Badge.YEARS_TOGETHER -> yearsTogether()

            Badge.FULL_MONTH -> fullMonth()

            Badge.FULL_WEEK -> fullWeek()

            Badge.TWELVE_MONTHS -> distinct(badge, byDate) { it.date.month }

            Badge.BEST_STREAK -> bestStreak(badge, beyond = true)

            Badge.BEST_AGAIN -> bestStreak(badge, beyond = false)

            Badge.FIRST_ENTRY -> once(badge, byWritten.firstOrNull()?.written?.date)

            Badge.COMEBACK -> comeback()

            Badge.NEW_YEAR -> firstWritten(badge) { it.written.month == Month.JANUARY && it.written.day == 1 }

            Badge.CHRISTMAS -> firstWritten(badge) { it.written.month == Month.DECEMBER && it.written.day == CHRISTMAS_DAY }

            Badge.SAME_DAY_LAST_YEAR -> sameDayLastYear()

            Badge.LEAP_DAY -> firstWritten(badge) { it.written.month == Month.FEBRUARY && it.written.day == LEAP_DAY }

            Badge.SAME_NUMBER -> firstWritten(badge) { it.isSameNumber() }

            Badge.MORNING -> count(badge, byWritten) { it.written.hour in MORNING_HOURS }

            Badge.NIGHT -> count(badge, byWritten) { it.isNight() }

            Badge.RAINY -> count(badge, byWritten) { it.weather == Weather.RAIN }

            Badge.SNOWY -> count(badge, byWritten) { it.weather == Weather.SNOW }

            Badge.FIRST_SNOW -> firstSnow()

            Badge.WEATHER_ALL -> distinct(badge, byWritten) { it.weather }

            Badge.ALL_DAY -> distinct(badge, byWritten) { DayPart.of(it.written.hour) }

            Badge.WEEKEND -> weekends()

            Badge.SPRING -> season(badge, Season.SPRING)

            Badge.SUMMER -> season(badge, Season.SUMMER)

            Badge.AUTUMN -> season(badge, Season.AUTUMN)

            Badge.WINTER -> season(badge, Season.WINTER)

            Badge.FOUR_SEASONS -> fourSeasons()

            Badge.PHOTO_ENTRIES -> count(badge, byWritten) { it.photoCount > 0 }

            Badge.PHOTOS_100 -> sum(badge) { it.photoCount }

            Badge.PLACES -> distinct(badge, byWritten) { it.place() }

            Badge.LONG_STORY -> best(badge) { it.text.chars }

            Badge.BOOK -> sum(badge) { it.text.chars }

            Badge.MOOD_ALL -> distinct(badge, byWritten) { it.mood }

            Badge.FAVORITES -> count(badge, byWritten) { it.isFavorite }

            Badge.EDITS -> counter(badge, progress.editSaves)

            Badge.LEGACY -> once(badge, today.takeIf { byWritten.any { it.isLegacy } })

            Badge.HIGHLIGHTER -> count(badge, byWritten) { it.text.highlighted }

            Badge.THEME_COLORS -> counter(badge, progress.themeColorsUsed.size)

            Badge.DETECTIVE -> detective(progress.searchOpenDays)

            Badge.PASSPORT -> once(badge, today.takeIf { progress.abroad })

            Badge.DRIVE_LINKED, Badge.FIRST_BACKUP, Badge.AUTO_BACKUP, Badge.AUTO_FILL, Badge.EXPORTED,
            Badge.REMINDER_ON, Badge.APP_LOCK, Badge.STREAK_SHARED
            -> once(badge, today.takeIf { badge.id in progress.used })

            Badge.CHATTY_DAY -> chattyDay()

            Badge.SHORT_ENTRIES -> count(badge, byWritten, goal = HIDDEN_COUNT) { it.text.chars in 1..SHORT_CHARS }

            Badge.ON_THE_HOUR -> firstWritten(badge) { it.written.minute == 0 }

            Badge.REGULAR_PLACE -> regularPlace()

            Badge.RAINY_NIGHT -> firstWritten(badge) { it.weather == Weather.RAIN && it.isNight() }

            Badge.AFTER_RAIN -> afterRain()

            Badge.PHOTO_FULL -> firstWritten(badge) { it.photoCount >= HIDDEN_COUNT }

            Badge.SAME_TIME -> sameTime()

            Badge.SAME_PLACE_YEAR -> samePlaceYear()

            Badge.EXCLAMATIONS -> firstWritten(badge) { it.text.exclamations > HIDDEN_COUNT }

            Badge.EMOJI_RICH -> firstWritten(badge) { it.text.emojis > HIDDEN_COUNT }

            Badge.PHOTO_ONLY -> firstWritten(badge) { it.text.chars == 0 && it.photoCount > 0 }
        }

        // 꾸준함

        private fun streakTiers(badge: Badge): BadgeStatus {
            val achieved = mutableListOf<LocalDate>()
            var run = 0
            days.forEachIndexed { index, day ->
                run = if (index > 0 && days[index - 1].plus(ONE_DAY) == day) run + 1 else 1
                if (achieved.size < badge.tiers.size && run >= badge.tiers[achieved.size]) achieved += day
            }
            return tiered(badge, achieved, currentRun())
        }

        private fun countTiers(badge: Badge, dates: List<LocalDate>): BadgeStatus {
            val achieved = badge.tiers.mapNotNull { goal -> dates.getOrNull(goal - 1) }
            return tiered(badge, achieved, dates.size)
        }

        private fun tiered(badge: Badge, achieved: List<LocalDate>, now: Int): BadgeStatus {
            val goal = badge.tiers.getOrElse(achieved.size) { badge.tiers.last() }
            return BadgeStatus(badge, achieved, now.coerceAtMost(goal), goal)
        }

        private fun currentRun(): Int {
            val last = days.lastOrNull()
            if (last == null || last < today.minus(ONE_DAY)) return 0
            var run = 1
            while (run < days.size && days[days.size - run - 1].plus(ONE_DAY) == days[days.size - run]) run++
            return run
        }

        /** 지난 날짜로 적은 일기가 햇수를 늘리지 않게 저장한 날부터 셈. 옮겨 온 일기는 저장한 날이 일기 날짜 */
        private fun yearsTogether(): BadgeStatus {
            val first = byWritten.firstOrNull()?.written?.date
                ?: return BadgeStatus(Badge.YEARS_TOGETHER, emptyList(), 0, DAYS_IN_YEAR)
            val achieved = generateSequence(1) { it + 1 }
                .map { first.plus(DatePeriod(years = it)) }
                .takeWhile { it <= today }
                .toList()
            val next = first.plus(DatePeriod(years = achieved.size + 1))
            val goal = first.plus(DatePeriod(years = achieved.size)).daysUntil(next)
            return BadgeStatus(Badge.YEARS_TOGETHER, achieved, goal - today.daysUntil(next), goal)
        }

        private fun fullMonth(): BadgeStatus {
            val done = days.groupBy { it.year to it.month }.entries.firstOrNull { (key, list) ->
                list.size == monthLength(key.first, key.second)
            }?.value?.last()
            val thisMonth = days.count { it.year == today.year && it.month == today.month }
            return result(Badge.FULL_MONTH, done, thisMonth, monthLength(today.year, today.month))
        }

        private fun fullWeek(): BadgeStatus {
            val done = days.groupBy { it.mondayOfWeek() }.entries.firstOrNull { it.value.size == DAYS_IN_WEEK }?.value?.last()
            val thisWeek = days.count { it.mondayOfWeek() == today.mondayOfWeek() }
            return result(Badge.FULL_WEEK, done, thisWeek, DAYS_IN_WEEK)
        }

        /** 끊긴 적 있는 뒤, 지난 최고 기록(7일 넘게)에 닿거나 넘은 날 */
        private fun bestStreak(badge: Badge, beyond: Boolean): BadgeStatus {
            var best = 0
            var run = 0
            var done: LocalDate? = null
            days.forEachIndexed { index, day ->
                val continues = index > 0 && days[index - 1].plus(ONE_DAY) == day
                if (!continues) {
                    best = maxOf(best, run)
                    run = 0
                }
                run++
                val target = if (beyond) best + 1 else best
                if (done == null && best >= BEST_MIN && run == target) done = day
            }
            val past = maxOf(best, if (currentRun() == 0) run else 0)
            // 넘을 기록이 아직 없으면 진행을 보이지 않음. 쉬지 않고 쓴 사람에게 다 채운 것처럼 보임
            if (past < BEST_MIN) return result(badge, done, 0, 1)
            return result(badge, done, currentRun(), if (beyond) past + 1 else past)
        }

        // 특별한 순간

        private fun comeback(): BadgeStatus {
            val writtenDays = byWritten.map { it.written.date }.distinct()
            val done = writtenDays.zipWithNext().firstOrNull { (a, b) -> a.daysUntil(b) > COMEBACK_GAP }?.second
            return result(Badge.COMEBACK, done, 0, 1)
        }

        private fun sameDayLastYear(): BadgeStatus {
            val done = byWritten.firstOrNull { entry ->
                val day = entry.written.date
                entry.date == day && day.minus(DatePeriod(years = 1)) in daySet
            }?.written?.date
            return result(Badge.SAME_DAY_LAST_YEAR, done, 0, 1)
        }

        // 시간과 날씨

        private fun firstSnow(): BadgeStatus {
            val achieved = byWritten.filter { it.weather == Weather.SNOW }
                .groupBy { it.written.year }
                .values.map { it.first().written.date }
            return BadgeStatus(Badge.FIRST_SNOW, achieved, if (achieved.isEmpty()) 0 else 1, 1)
        }

        private fun weekends(): BadgeStatus {
            val weeks = days.filter { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY }
                .groupBy { it.mondayOfWeek() }
                .filterValues { it.size == 2 }
                .values.map { it.last() }
                .sorted()
            return countTiers(Badge.WEEKEND, weeks)
        }

        // 계절

        private fun season(badge: Badge, season: Season): BadgeStatus =
            countTiers(badge, byDate.filter { Season.of(it.date.month, southern) == season }.map { it.date }).copy(flipped = southern)

        private fun fourSeasons(): BadgeStatus {
            val seasons = listOf(Badge.SPRING, Badge.SUMMER, Badge.AUTUMN, Badge.WINTER).map { status(it, BadgeProgress()) }
            val done = if (seasons.all { it.earned }) seasons.maxOf { it.achieved.first() } else null
            return result(Badge.FOUR_SEASONS, done, seasons.count { it.earned }, Season.entries.size)
        }

        // 기록

        private fun detective(openDays: Set<LocalDate>): BadgeStatus = countTiers(Badge.DETECTIVE, openDays.sorted())

        private fun counter(badge: Badge, now: Int): BadgeStatus {
            val goal = badge.tiers.single()
            return result(badge, today.takeIf { now >= goal }, now, goal)
        }

        // 숨은 배지

        private fun chattyDay(): BadgeStatus {
            val done = byWritten.groupBy { it.written.date }.entries.firstOrNull { it.value.size >= CHATTY }?.key
            return result(Badge.CHATTY_DAY, done, 0, 1)
        }

        private fun regularPlace(): BadgeStatus {
            val seen = mutableMapOf<String, Int>()
            val done = byWritten.firstOrNull { entry ->
                val place = entry.place() ?: return@firstOrNull false
                val times = (seen[place] ?: 0) + 1
                seen[place] = times
                times >= HIDDEN_COUNT
            }?.written?.date
            return result(Badge.REGULAR_PLACE, done, 0, 1)
        }

        private fun afterRain(): BadgeStatus {
            val rainyDays = byDate.filter { it.weather == Weather.RAIN }.map { it.date }.toSet()
            val done = byDate.firstOrNull { it.weather == Weather.SUNNY && it.date.minus(ONE_DAY) in rainyDays }?.date
            return result(Badge.AFTER_RAIN, done, 0, 1)
        }

        /** 사흘 이어서 같은 시각(분까지)에 저장 */
        private fun sameTime(): BadgeStatus {
            val byDay = byWritten.groupBy { it.written.date }.mapValues { (_, list) ->
                list.map {
                    it.written.hour * MINUTES +
                        it.written.minute
                }.toSet()
            }
            val done = byDay.keys.sorted().firstOrNull { day ->
                val first = byDay[day.minus(DatePeriod(days = 2))] ?: return@firstOrNull false
                val second = byDay[day.minus(ONE_DAY)] ?: return@firstOrNull false
                byDay.getValue(day).any { it in first && it in second }
            }
            return result(Badge.SAME_TIME, done, 0, 1)
        }

        /** 1년 넘게 지나 같은 장소에서 또 씀 */
        private fun samePlaceYear(): BadgeStatus {
            val firstVisit = mutableMapOf<String, LocalDate>()
            val done = byDate.firstOrNull { entry ->
                val place = entry.place() ?: return@firstOrNull false
                val first = firstVisit.getOrPut(place) { entry.date }
                first.daysUntil(entry.date) >= DAYS_IN_YEAR
            }?.date
            return result(Badge.SAME_PLACE_YEAR, done, 0, 1)
        }

        // 도우미

        private fun once(badge: Badge, day: LocalDate?): BadgeStatus = result(badge, day, if (day == null) 0 else 1, 1)

        private fun result(badge: Badge, done: LocalDate?, now: Int, goal: Int): BadgeStatus =
            BadgeStatus(badge, listOfNotNull(done), if (done != null) goal else now.coerceAtMost(goal), goal)

        private fun firstWritten(badge: Badge, test: (BadgeEntry) -> Boolean): BadgeStatus =
            once(badge, byWritten.firstOrNull(test)?.written?.date)

        private fun count(
            badge: Badge,
            list: List<BadgeEntry>,
            goal: Int = badge.tiers.single(),
            test: (BadgeEntry) -> Boolean
        ): BadgeStatus {
            val matched = list.filter(test)
            return result(badge, matched.getOrNull(goal - 1)?.written?.date, matched.size, goal)
        }

        private fun <T> distinct(badge: Badge, list: List<BadgeEntry>, key: (BadgeEntry) -> T?): BadgeStatus {
            val goal = badge.tiers.single()
            val seen = mutableSetOf<T>()
            var done: LocalDate? = null
            for (entry in list) {
                key(entry)?.let { seen += it }
                if (seen.size >= goal) {
                    done = if (list === byDate) entry.date else entry.written.date
                    break
                }
            }
            return result(badge, done, seen.size, goal)
        }

        private fun sum(badge: Badge, value: (BadgeEntry) -> Int): BadgeStatus {
            val goal = badge.tiers.single()
            var total = 0
            val done = byWritten.firstOrNull { entry ->
                total += value(entry)
                total >= goal
            }?.written?.date
            return result(badge, done, if (done == null) total else goal, goal)
        }

        private fun best(badge: Badge, value: (BadgeEntry) -> Int): BadgeStatus {
            val goal = badge.tiers.single()
            return result(badge, byWritten.firstOrNull { value(it) >= goal }?.written?.date, byWritten.maxOfOrNull(value) ?: 0, goal)
        }
    }

    private const val CHRISTMAS_DAY = 25
    private const val LEAP_DAY = 29
    private const val DAYS_IN_WEEK = 7
    private const val DAYS_IN_YEAR = 365
    private const val COMEBACK_GAP = 30
    private const val BEST_MIN = 7
    private const val HIDDEN_COUNT = 10
    private const val SHORT_CHARS = 10
    private const val CHATTY = 3
    private const val MINUTES = 60
    private val MORNING_HOURS = 4..6
    private val ONE_DAY = DatePeriod(days = 1)

    /** 밤 11시부터 새벽 4시 전 */
    private fun BadgeEntry.isNight(): Boolean = written.hour >= NIGHT_FROM || written.hour < NIGHT_UNTIL

    private const val NIGHT_FROM = 23
    private const val NIGHT_UNTIL = 4

    /** 월·일·시(12시간제)가 같음 */
    private fun BadgeEntry.isSameNumber(): Boolean {
        val hour = (written.hour % HALF_DAY).let { if (it == 0) HALF_DAY else it }
        return written.month.number == written.day && written.day == hour
    }

    private const val HALF_DAY = 12

    private fun BadgeEntry.place(): String? = placeName?.trim()?.takeIf { it.isNotEmpty() }

    private fun LocalDate.mondayOfWeek(): LocalDate = minus(DatePeriod(days = dayOfWeek.ordinal))

    private fun monthLength(year: Int, month: Month): Int {
        val first = LocalDate(year, month, 1)
        return first.daysUntil(first.plus(DatePeriod(months = 1)))
    }
}

/** 하루 다섯 때 */
enum class DayPart {
    DAWN,
    MORNING,
    DAYTIME,
    EVENING,
    NIGHT;

    companion object {
        fun of(hour: Int): DayPart = when (hour) {
            in 0 until MORNING_FROM -> DAWN
            in MORNING_FROM until DAYTIME_FROM -> MORNING
            in DAYTIME_FROM until EVENING_FROM -> DAYTIME
            in EVENING_FROM until NIGHT_FROM -> EVENING
            else -> NIGHT
        }

        private const val MORNING_FROM = 5
        private const val DAYTIME_FROM = 11
        private const val EVENING_FROM = 17
        private const val NIGHT_FROM = 21
    }
}

/** 계절. 남반구는 여섯 달 뒤집음 */
enum class Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    companion object {
        fun of(month: Month, southern: Boolean): Season {
            val north = when (month.number) {
                in 3..5 -> SPRING
                in 6..8 -> SUMMER
                in 9..11 -> AUTUMN
                else -> WINTER
            }
            return if (southern) entries[(north.ordinal + 2) % entries.size] else north
        }
    }
}
