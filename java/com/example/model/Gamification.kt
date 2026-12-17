package com.example.model

/**
 * Pure (Firebase-free) gamification logic: milestone catalogue and per-exam "mastery" tracking.
 * Kept free of Android / Firebase imports so it can be unit-tested on the JVM.
 */

enum class MilestoneType(val id: String) {
    STREAK("streak"),
    CORRECT("correct"),
    EXAMS("exams");

    companion object {
        fun fromId(raw: String?): MilestoneType? = entries.firstOrNull { it.id == raw }
    }
}

data class MilestoneDef(
    val type: MilestoneType,
    val threshold: Long,
) {
    /** Stable id, also used as the Firestore document id (e.g. "streak_7"). */
    val id: String get() = "${type.id}_$threshold"

    val titleBn: String
        get() = when (type) {
            MilestoneType.STREAK -> "$threshold দিনের স্ট্রিক"
            MilestoneType.CORRECT -> "$threshold টি সঠিক উত্তর"
            MilestoneType.EXAMS -> "$threshold টি পরীক্ষা সম্পন্ন"
        }

    val descriptionBn: String
        get() = when (type) {
            MilestoneType.STREAK -> "টানা $threshold দিন পড়াশোনা করেছেন"
            MilestoneType.CORRECT -> "মোট $threshold টি প্রশ্নের সঠিক উত্তর দিয়েছেন"
            MilestoneType.EXAMS -> "$threshold টি মক টেস্ট সম্পন্ন করেছেন"
        }
}

object Milestones {
    val streakSteps = listOf(7L, 14L, 30L, 60L, 100L, 365L)
    val correctSteps = listOf(100L, 500L, 1000L, 5000L)
    val examSteps = listOf(10L, 50L, 100L, 500L, 1000L)

    val all: List<MilestoneDef> =
        streakSteps.map { MilestoneDef(MilestoneType.STREAK, it) } +
            correctSteps.map { MilestoneDef(MilestoneType.CORRECT, it) } +
            examSteps.map { MilestoneDef(MilestoneType.EXAMS, it) }

    private val byId = all.associateBy { it.id }

    fun byId(id: String?): MilestoneDef? = if (id == null) null else byId[id]

    fun valueFor(type: MilestoneType, streakDays: Long, totalCorrect: Long, examsCompleted: Long): Long =
        when (type) {
            MilestoneType.STREAK -> streakDays
            MilestoneType.CORRECT -> totalCorrect
            MilestoneType.EXAMS -> examsCompleted
        }

    /** Every milestone the given stats qualify for (whether or not it was awarded already). */
    fun eligible(streakDays: Long, totalCorrect: Long, examsCompleted: Long): List<MilestoneDef> =
        all.filter { valueFor(it.type, streakDays, totalCorrect, examsCompleted) >= it.threshold }

    /** The next milestone of [type] that has not been reached yet, or null when all are done. */
    fun next(type: MilestoneType, current: Long): MilestoneDef? =
        all.firstOrNull { it.type == type && it.threshold > current }

    /**
     * From a set of newly-awarded milestones, keep only the highest one of each type.
     * Used so a first-time back-fill (e.g. 600 correct answers => 100 AND 500) posts a single feed
     * item per type instead of flooding friends' feeds.
     */
    fun highestPerType(newlyAwarded: Collection<MilestoneDef>): List<MilestoneDef> =
        newlyAwarded.groupBy { it.type }.values.map { group -> group.maxBy { it.threshold } }
}

/** Minimal view of a finished mock attempt, enough to work out which questions were answered right. */
data class MockHistoryItem(
    val examId: String,
    val createdAtMillis: Long,
    val questionIds: List<String>,
    val selectedOptions: List<Long>,
)

/**
 * "A question you answered correctly never comes back in later attempts of the same exam,
 * until you have answered every question correctly and choose to reset."
 */
object MockMastery {
    private val customExamRegex = Regex("^(custom_.+)_\\d+$")

    /**
     * Custom mock ids look like `custom_<subject>_<count>` and the count changes as the pool shrinks,
     * so the trailing count is dropped: all custom tests of one subject share one mastery pool.
     * Ready-made templates keep their own id.
     */
    fun examKey(examId: String): String =
        customExamRegex.find(examId)?.groupValues?.get(1) ?: examId

    /**
     * Ids of the questions answered correctly in earlier attempts of [examKey].
     *
     * @param floorMillis attempts created at or before this instant are ignored (last "reset").
     * @param correctIndexOf correct option index of a question, or null if the question no longer exists.
     */
    fun masteredIds(
        examKey: String,
        history: List<MockHistoryItem>,
        floorMillis: Long,
        correctIndexOf: (String) -> Int?,
    ): Set<String> {
        val result = HashSet<String>()
        for (item in history) {
            if (examKey(item.examId) != examKey) continue
            if (item.createdAtMillis <= floorMillis) continue
            val size = minOf(item.questionIds.size, item.selectedOptions.size)
            for (i in 0 until size) {
                val qid = item.questionIds[i]
                val picked = item.selectedOptions[i]
                if (picked >= 0L && correctIndexOf(qid) == picked.toInt()) {
                    result.add(qid)
                }
            }
        }
        return result
    }

    /** The newest attempt time of [examKey]; used as an immediate, clock-skew-free "reset" floor. */
    fun latestAttemptMillis(examKey: String, history: List<MockHistoryItem>): Long =
        history.filter { examKey(it.examId) == examKey }.maxOfOrNull { it.createdAtMillis } ?: 0L
}

/** Snapshot of everything needed to answer "which questions of this exam are already mastered?". */
data class MasteryContext(
    val history: List<MockHistoryItem> = emptyList(),
    /** examKey -> instant (millis) of the user's last reset; attempts up to then are ignored. */
    val resetFloors: Map<String, Long> = emptyMap(),
) {
    fun masteredIds(examKey: String, correctIndexOf: (String) -> Int?): Set<String> =
        MockMastery.masteredIds(examKey, history, resetFloors[examKey] ?: 0L, correctIndexOf)
}

/** Time-of-day greeting for the Home header. */
object Greeting {
    fun forHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Hello"
    }
}

/** The milestone the Home card shows as "next goal": how far along it is and what it is called. */
data class GoalMilestone(
    val id: String,
    val title: String,
    val unit: String,
    val current: Long,
    val target: Long,
    val isQuizCreator: Boolean = false,
) {
    val fraction: Float
        get() = if (target <= 0L) 1f else (current.coerceIn(0L, target).toFloat() / target.toFloat())
    val remaining: Long get() = (target - current).coerceAtLeast(0L)
}

object MilestoneGoals {
    private fun unitFor(type: MilestoneType): String = when (type) {
        MilestoneType.STREAK -> "দিন"
        MilestoneType.CORRECT -> "সঠিক উত্তর"
        MilestoneType.EXAMS -> "পরীক্ষা"
    }

    /** Every goal that is still open, with the Quiz Creator badge counted as one of them. */
    fun open(
        streakDays: Long,
        totalCorrect: Long,
        examsCompleted: Long,
        approvedQuestions: Long,
    ): List<GoalMilestone> {
        val goals = MilestoneType.entries.mapNotNull { type ->
            val value = Milestones.valueFor(type, streakDays, totalCorrect, examsCompleted)
            Milestones.next(type, value)?.let { def ->
                GoalMilestone(def.id, def.titleBn, unitFor(type), value, def.threshold)
            }
        }.toMutableList()
        if (approvedQuestions < CommunityConfig.QUIZ_CREATOR_MILESTONE) {
            goals += GoalMilestone(
                id = "quiz_creator",
                title = CommunityConfig.BADGE_QUIZ_CREATOR + " ব্যাজ",
                unit = "অনুমোদিত প্রশ্ন",
                current = approvedQuestions,
                target = CommunityConfig.QUIZ_CREATOR_MILESTONE,
                isQuizCreator = true,
            )
        }
        return goals
    }

    /**
     * The goal closest to completion (highest fraction; on a tie, the fewest left to go). As goals are reached
     * they drop out of [open] and the next closest one takes over; null once every milestone is done.
     */
    fun closest(
        streakDays: Long,
        totalCorrect: Long,
        examsCompleted: Long,
        approvedQuestions: Long,
    ): GoalMilestone? =
        open(streakDays, totalCorrect, examsCompleted, approvedQuestions)
            .maxWithOrNull(compareBy<GoalMilestone>({ it.fraction }, { -it.remaining }))
}
