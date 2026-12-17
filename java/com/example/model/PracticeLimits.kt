package com.example.model

import kotlin.random.Random

/**
 * "How many questions do you want to practise?" — the choices offered before a practice session starts and the
 * rules for turning a choice into the questions of the session. Plain Kotlin so it can be unit-tested.
 *
 * A limit of `null` always means "every matching question" (exactly what practice did before this option existed).
 */
object PracticeLimits {
    val presets: List<Int> = listOf(5, 10, 15, 20, 25, 30, 40, 50)

    /** With this many questions (or fewer) there is nothing to choose, so the picker is skipped. */
    const val MIN_FOR_PROMPT = 5

    const val DEFAULT_COUNT = 10

    /** Every practice session serves this many questions (fewer only if fewer exist). Custom counts are mock-only. */
    const val SESSION_SIZE = 10

    /** Value stored in preferences for "all questions". */
    const val REMEMBERED_ALL = 0

    /** The preset counts that make sense for [available] questions (a preset equal to "all" is left out). */
    fun presetsFor(available: Int): List<Int> = presets.filter { it < available }

    fun shouldPrompt(available: Int): Boolean = available > MIN_FOR_PROMPT

    /**
     * What is pre-selected in the picker. [remembered] is the last stored choice (null = never chosen,
     * [REMEMBERED_ALL] = all). Returns null for "all".
     */
    fun initialChoice(available: Int, remembered: Int?): Int? = when {
        remembered == null -> DEFAULT_COUNT.takeIf { it < available }
        remembered == REMEMBERED_ALL -> null
        remembered >= available -> null
        remembered < 1 -> DEFAULT_COUNT.takeIf { it < available }
        else -> remembered
    }

    /** A number typed by hand: digits only, at least 1, at most [available]. Null when nothing usable was typed. */
    fun parseCustom(text: String, available: Int): Int? {
        val digits = text.trim()
        if (digits.isEmpty() || available < 1 || !digits.all { it in '0'..'9' }) return null
        val value = digits.take(6).toIntOrNull() ?: return null
        return value.coerceIn(1, available)
    }

    /**
     * The questions of a session: all of [questions] when [limit] is null or not smaller than the list,
     * otherwise a random sample of [limit] (so repeating a short practice does not show the same questions).
     */
    fun <T> sample(questions: List<T>, limit: Int?, random: Random = Random.Default): List<T> {
        if (limit == null || limit < 1 || limit >= questions.size) return questions
        return questions.shuffled(random).take(limit)
    }
}
