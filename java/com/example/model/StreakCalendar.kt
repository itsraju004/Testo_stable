package com.example.model

/**
 * Streak calendar + streak freezes. Plain Kotlin (no Android / Firebase), so it is unit-testable on the JVM.
 *
 * Dates are "yyyy-MM-dd" strings, exactly like `UserProfile.lastStudyDate`.
 *
 * Streak freezes
 *  - You can hold at most [StreakLogic.MAX_FREEZES] (5). The stock is reset to 5 at the start of every month
 *    (unused freezes do not carry over; see [StreakLogic.freezesForMonth]).
 *  - A missed day is covered automatically by one freeze: the streak survives (the covered day does not count
 *    as a study day, it is shown as "frozen" in the calendar). Missing more days than you have freezes
 *    resets the streak to 1, like before.
 *  - A used freeze is also earned back every [StreakLogic.EARN_EVERY_DAYS] (7) streak days. Everyone starts with
 *    [StreakLogic.STARTING_FREEZES] (5).
 */
object CivilDate {
    private val isoRegex = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        else -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
    }

    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val y = (if (month <= 2) year - 1 else year).toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = ((month + 9) % 12).toLong()
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun fromEpochDay(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        return Triple((if (m <= 2) y + 1 else y).toInt(), m, d)
    }

    fun format(year: Int, month: Int, day: Int): String =
        "%04d-%02d-%02d".format(java.util.Locale.US, year, month, day)

    fun format(epochDay: Long): String = fromEpochDay(epochDay).let { (y, m, d) -> format(y, m, d) }

    /** Epoch day of a "yyyy-MM-dd" string, or null when it is not a real date. */
    fun parse(iso: String?): Long? {
        val m = iso?.let { isoRegex.matchEntire(it) } ?: return null
        val (ys, ms, ds) = m.destructured
        val y = ys.toInt()
        val mo = ms.toInt()
        val d = ds.toInt()
        if (mo !in 1..12 || d !in 1..daysInMonth(y, mo)) return null
        return toEpochDay(y, mo, d)
    }

    /** 0 = Sunday ... 6 = Saturday. */
    fun dayOfWeekSunday0(epochDay: Long): Int = (((epochDay + 4) % 7) + 7).toInt() % 7

    fun monthKey(year: Int, month: Int): String = "%04d-%02d".format(java.util.Locale.US, year, month)
}

/** Everything the calendar needs besides the profile: freezes held + the logged study / frozen days. */
data class StreakData(
    val freezes: Int = 0,
    val studiedDates: Set<String> = emptySet(),
    val frozenDates: Set<String> = emptySet(),
)

object StreakLogic {
    const val MAX_FREEZES = 5
    const val EARN_EVERY_DAYS = 7L
    const val STARTING_FREEZES = MAX_FREEZES

    /**
     * Freezes available in [currentMonth] ("yyyy-MM"). The stock is granted fresh (5) at the start of every month:
     * the stored count only counts while it was saved in the same month; a missing / older month means "new month".
     */
    fun freezesForMonth(stored: Int?, storedMonth: String?, currentMonth: String): Int =
        if (stored != null && storedMonth == currentMonth) stored.coerceIn(0, MAX_FREEZES) else MAX_FREEZES

    /** Result of recording study activity on [today]. */
    data class Advance(
        val newStreak: Long,
        val newFreezes: Int,
        /** Missed days covered by a freeze this time (oldest first). */
        val frozenDates: List<String>,
        /** True when this is the first activity of [today]; false = already counted earlier today. */
        val firstActivityToday: Boolean,
        val freezeEarned: Boolean,
        val streakWasReset: Boolean,
    )

    /**
     * The new streak after studying on [today].
     *
     * Same rules as before freezes existed (same day keeps it, yesterday +1, longer gap resets to 1) with one
     * addition: a gap of N missed days is bridged when at least N freezes are available.
     */
    fun advance(lastStudyDate: String?, today: String, prevStreak: Long, freezes: Int): Advance {
        val held = freezes.coerceIn(0, MAX_FREEZES)
        val todayDay = CivilDate.parse(today)
        val lastDay = CivilDate.parse(lastStudyDate)
        val prev = prevStreak.coerceAtLeast(0L)

        if (lastStudyDate == today) {
            return Advance(prev.coerceAtLeast(1L), held, emptyList(), false, false, false)
        }
        if (todayDay == null || lastDay == null || lastDay > todayDay) {
            return Advance(1L, held, emptyList(), true, false, lastStudyDate != null)
        }
        val missed = (todayDay - lastDay - 1).toInt()
        if (missed == 0) return advanced(prev + 1L, held, emptyList())
        if (missed <= held) {
            val frozen = (1..missed).map { CivilDate.format(lastDay + it) }
            return advanced(prev + 1L, held - missed, frozen)
        }
        return Advance(1L, held, emptyList(), true, false, true)
    }

    private fun advanced(streak: Long, freezesLeft: Int, frozen: List<String>): Advance {
        val earned = streak % EARN_EVERY_DAYS == 0L && freezesLeft < MAX_FREEZES
        val total = if (earned) freezesLeft + 1 else freezesLeft
        return Advance(streak, total.coerceAtMost(MAX_FREEZES), frozen, true, earned, false)
    }

    /** Days until the next freeze is earned (1..7); null when the freeze stock is already full. */
    fun daysToNextFreeze(streakDays: Long, freezes: Int): Int? {
        if (freezes >= MAX_FREEZES) return null
        val into = (streakDays.coerceAtLeast(0L) % EARN_EVERY_DAYS).toInt()
        return (EARN_EVERY_DAYS.toInt() - into)
    }
}

enum class DayStatus { STUDIED, FROZEN, MISSED, FUTURE }

data class DayCell(val day: Int, val iso: String, val status: DayStatus, val isToday: Boolean)

data class MonthView(
    val year: Int,
    val month: Int,
    /** Empty cells before day 1 (the week starts on Saturday). */
    val leadingBlanks: Int,
    val cells: List<DayCell>,
) {
    val studiedCount: Int get() = cells.count { it.status == DayStatus.STUDIED }
    val frozenCount: Int get() = cells.count { it.status == DayStatus.FROZEN }
}

object StreakCalendar {

    /**
     * Every day the student studied, including the days implied by the stored streak (so accounts from before
     * the calendar existed are not shown empty): from [lastStudyDate] backwards, [streakDays] studied days,
     * skipping days covered by a freeze.
     */
    fun studiedDays(
        lastStudyDate: String?,
        streakDays: Long,
        data: StreakData,
    ): Set<String> {
        val result = LinkedHashSet(data.studiedDates)
        val last = CivilDate.parse(lastStudyDate)
        if (last != null && streakDays in 1L..3660L) {
            var cursor = last
            var counted = 0L
            var guard = 0
            while (counted < streakDays && guard < 4000) {
                val iso = CivilDate.format(cursor)
                if (iso !in data.frozenDates) {
                    result.add(iso)
                    counted++
                }
                cursor--
                guard++
            }
        }
        return result
    }

    fun buildMonth(year: Int, month: Int, studied: Set<String>, frozen: Set<String>, today: String): MonthView {
        val first = CivilDate.toEpochDay(year, month, 1)
        // Saturday-first week: Saturday = 0 ... Friday = 6.
        val blanks = (CivilDate.dayOfWeekSunday0(first) + 1) % 7
        val cells = (1..CivilDate.daysInMonth(year, month)).map { d ->
            val iso = CivilDate.format(year, month, d)
            val status = when {
                iso > today -> DayStatus.FUTURE
                iso in frozen -> DayStatus.FROZEN
                iso in studied -> DayStatus.STUDIED
                else -> DayStatus.MISSED
            }
            DayCell(d, iso, status, isToday = iso == today)
        }
        return MonthView(year, month, blanks, cells)
    }

    /** (year, month) moved by [delta] months. */
    fun shift(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val index = year * 12 + (month - 1) + delta
        return Math.floorDiv(index, 12) to (Math.floorMod(index, 12) + 1)
    }

    val monthNamesBn = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )

    /** Saturday-first single-letter weekday headers. */
    val weekdayLabelsBn = listOf("শ", "র", "সো", "ম", "বু", "বৃ", "শু")
}
