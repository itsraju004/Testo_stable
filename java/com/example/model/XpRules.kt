package com.example.model

/**
 * XP rules (one place, so every screen and the server writes agree):
 *  - +1 XP for a right answer, +0.25 XP for a wrong answer
 *  - +10 XP when a student's added question is approved
 *  - +2 extra XP for winning a battle
 *
 * XP is counted in quarters internally, because a wrong answer is worth a quarter. The profile keeps the whole
 * part in `xp` (an integer, exactly as before — leaderboards, seasons and old data are untouched) and the
 * leftover quarters (0..3) in `xpFrac`.
 */
object XpRules {
    const val CORRECT_QUARTERS = 4L
    const val WRONG_QUARTERS = 1L
    const val QUESTION_ADDED_XP = 10L
    const val BATTLE_WIN_EXTRA_XP = 2L

    fun quartersFor(isCorrect: Boolean): Long = if (isCorrect) CORRECT_QUARTERS else WRONG_QUARTERS

    fun quartersFor(correct: Int, wrong: Int): Long = correct * CORRECT_QUARTERS + wrong * WRONG_QUARTERS

    /** Whole XP a subject's counter grows by (a wrong answer adds nothing to the whole-number subject counter). */
    fun subjectXpFor(correct: Int): Long = correct.toLong()

    data class Total(val xp: Long, val frac: Int)

    /** [prevXp] whole XP + [prevFrac] quarters, plus [deltaQuarters] -> new whole XP and quarters. */
    fun add(prevXp: Long, prevFrac: Int, deltaQuarters: Long): Total {
        val total = prevXp * 4L + prevFrac.coerceIn(0, 3) + deltaQuarters
        return Total(total / 4L, (total % 4L).toInt())
    }

    /** "12", "12.25", "12.5", "12.75" */
    fun format(xp: Long, frac: Int): String = when (frac.coerceIn(0, 3)) {
        1 -> "$xp.25"
        2 -> "$xp.5"
        3 -> "$xp.75"
        else -> "$xp"
    }

    /** Formats an amount given in quarters (e.g. a session total). */
    fun formatQuarters(quarters: Long): String = format(quarters / 4L, (quarters % 4L).toInt())
}
