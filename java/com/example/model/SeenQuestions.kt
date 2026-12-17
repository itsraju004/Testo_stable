package com.example.model

import kotlin.random.Random

/**
 * "A question you have already attempted (in Practice or in an Exam) is not served again while there are
 * still fresh ones" — the pure, unit-testable part of that rule.
 *
 * Nothing here removes data: it only decides the *order of preference* when a session is built.
 *  1. Questions the student has never attempted are always taken first (in random order).
 *  2. Only when there are not enough fresh questions are earlier-attempted ones used to top the session up,
 *     so a session is never empty and never shorter than it could be.
 */
object SeenQuestions {

    /** The result of [pick]. [recycledCount] = how many of [questions] were attempted before. */
    data class Pick(val questions: List<McqQuestion>, val recycledCount: Int) {
        val freshCount: Int get() = questions.size - recycledCount
    }

    /** Ids of every question the student actually answered (picked an option) in any finished mock attempt. */
    fun attemptedInMocks(history: List<MockHistoryItem>): Set<String> {
        val result = HashSet<String>()
        for (item in history) {
            val size = minOf(item.questionIds.size, item.selectedOptions.size)
            for (i in 0 until size) {
                if (item.selectedOptions[i] >= 0L) result.add(item.questionIds[i])
            }
        }
        return result
    }

    /**
     * How many questions a session could hold: the fresh ones, or - when every candidate has been attempted -
     * all of them (they are served again, randomly, rather than leaving the student with nothing).
     */
    fun availableCount(candidates: List<McqQuestion>, seen: Set<String>): Int {
        val fresh = candidates.count { it.id !in seen }
        return if (fresh > 0) fresh else candidates.size
    }

    /**
     * Builds the questions of a session from [candidates].
     *
     * @param limit wanted size; null / < 1 = "everything that is still fresh" (or everything, if nothing is).
     */
    fun pick(
        candidates: List<McqQuestion>,
        seen: Set<String>,
        limit: Int?,
        random: Random = Random.Default,
    ): Pick {
        if (candidates.isEmpty()) return Pick(emptyList(), 0)
        val fresh = candidates.filter { it.id !in seen }.shuffled(random)
        val used = candidates.filter { it.id in seen }.shuffled(random)
        val wanted = limit?.takeIf { it >= 1 }
        return if (wanted == null) {
            if (fresh.isNotEmpty()) Pick(fresh, 0) else Pick(used, used.size)
        } else {
            val take = wanted.coerceAtMost(candidates.size)
            val fromFresh = fresh.take(take)
            val topUp = used.take(take - fromFresh.size)
            Pick(fromFresh + topUp, topUp.size)
        }
    }
}
