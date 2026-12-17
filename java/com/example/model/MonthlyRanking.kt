package com.example.model

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Monthly ranking season logic. Pure Kotlin (no Firebase / Compose), so it can be unit-tested on the JVM.
 *
 * Every calendar month (Bangladesh time) is one ranking season. When a new month begins everybody
 * starts again with [CARRY_PERCENT] % of the XP they had; the profile remembers the season its XP
 * belongs to in `xpMonth` (e.g. "2026-12").
 */
object MonthlyRanking {
    /** Share of the XP that is carried into the new month. */
    const val CARRY_PERCENT: Long = 25L

    /** The whole country follows one clock, so everybody's season ends at the same instant. */
    const val ZONE_ID: String = "Asia/Dhaka"

    private const val MAX_MONTHS_TO_APPLY = 24

    private fun calendarAt(millis: Long): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone(ZONE_ID), Locale.US).apply { timeInMillis = millis }

    /** "yyyy-MM" of the season that [millis] falls into. */
    fun monthKey(millis: Long = System.currentTimeMillis()): String {
        val c = calendarAt(millis)
        val year = c.get(Calendar.YEAR)
        val month = c.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    /** year * 12 + (month - 1), or null when [key] is not a valid "yyyy-MM". */
    fun monthIndex(key: String?): Int? {
        if (key == null || key.length != 7 || key[4] != '-') return null
        val year = key.substring(0, 4).toIntOrNull() ?: return null
        val month = key.substring(5, 7).toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return year * 12 + (month - 1)
    }

    /**
     * How many month boundaries have passed between the season the XP belongs to and the current one.
     * A profile that never recorded its season (older accounts) counts as "current": nobody loses XP
     * on the day this feature is rolled out.
     */
    fun monthsElapsed(storedKey: String?, currentKey: String): Int {
        val stored = monthIndex(storedKey) ?: return 0
        val current = monthIndex(currentKey) ?: return 0
        return (current - stored).coerceIn(0, MAX_MONTHS_TO_APPLY)
    }

    /** [xp] after [months] resets (each keeps [CARRY_PERCENT] %, rounded down). */
    fun carriedXp(xp: Long, months: Int): Long {
        var value = xp.coerceAtLeast(0L)
        repeat(months.coerceIn(0, MAX_MONTHS_TO_APPLY)) {
            value = value * CARRY_PERCENT / 100L
        }
        return value
    }

    /** The XP a profile effectively has in the current season, whether or not the reset was saved yet. */
    fun effectiveXp(xp: Long, storedKey: String?, currentKey: String): Long =
        carriedXp(xp, monthsElapsed(storedKey, currentKey))

    /** True when the stored profile still needs its reset (or its first season stamp) written. */
    fun needsStamp(storedKey: String?, currentKey: String): Boolean = storedKey != currentKey

    /** First instant of the next month in Bangladesh time. */
    fun nextMonthStartMillis(now: Long = System.currentTimeMillis()): Long {
        val c = calendarAt(now)
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.MONTH, 1)
        return c.timeInMillis
    }

    data class Countdown(val days: Long, val hours: Long, val minutes: Long, val seconds: Long) {
        val totalSeconds: Long get() = days * 86_400L + hours * 3_600L + minutes * 60L + seconds
    }

    fun countdown(now: Long = System.currentTimeMillis()): Countdown {
        val remaining = ((nextMonthStartMillis(now) - now) / 1000L).coerceAtLeast(0L)
        return Countdown(
            days = remaining / 86_400L,
            hours = (remaining % 86_400L) / 3_600L,
            minutes = (remaining % 3_600L) / 60L,
            seconds = remaining % 60L,
        )
    }

    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    /** 12 -> "১২". */
    fun toBn(value: Long): String = value.toString().map { ch ->
        if (ch in '0'..'9') bnDigits[ch - '0'] else ch
    }.joinToString("")

    fun toBn(value: Int): String = toBn(value.toLong())

    private val bnMonths = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )

    /** "২০২৬ সালের ডিসেম্বর". */
    fun monthTitleBn(key: String): String {
        val index = monthIndex(key) ?: return key
        val year = index / 12
        val month = index % 12
        return "${toBn(year)} সালের ${bnMonths[month]}"
    }
}
