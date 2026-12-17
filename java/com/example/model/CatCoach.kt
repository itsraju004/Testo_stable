package com.example.model

/**
 * The home-screen coach (Purpo, "পার্পো") gives guidance. This file only decides WHAT it says — it is plain
 * Kotlin so the rules can be unit-tested. [CatMood] is mapped to a Purpo pose by [toPurpoState]; the drawing /
 * animation lives in ui/components/Purpo.kt.
 */
enum class CatMood { HAPPY, EXCITED, THINKING, WORRIED, SLEEPY, PROUD, SAD, LOVE }

sealed interface CatAction {
    data class PracticeSubject(val subjectId: String) : CatAction
    data object OpenMockHub : CatAction
    data object OpenBattle : CatAction
    data object OpenLeaderboard : CatAction
    data object PracticeMistakes : CatAction
    data object OpenSocial : CatAction
}

data class CatTip(
    val id: String,
    val message: String,
    val mood: CatMood = CatMood.HAPPY,
    val action: CatAction? = null,
    val actionLabel: String? = null,
)

data class CatSubjectStat(
    val subjectId: String,
    val name: String,
    val answered: Long,
    val correct: Long,
    val questionCount: Int,
) {
    val accuracyPercent: Int get() = if (answered <= 0L) 0 else (correct * 100L / answered).toInt()
}

data class CatInput(
    val displayName: String,
    val hourOfDay: Int,
    val todayIso: String,
    val lastStudyDate: String?,
    val streakDays: Long,
    val totalAnswered: Long,
    val totalCorrect: Long,
    val subjects: List<CatSubjectStat>,
    val mockAttemptCount: Int,
    val lastMockAccuracyPercent: Int?,
    val missedQuestionCount: Int,
    val daysLeftInSeason: Long,
    val pendingBattleInvites: Int,
)

object CatCoach {
    const val WEAK_BELOW_PERCENT = 60
    const val STRONG_FROM_PERCENT = 85
    const val MIN_ANSWERS_TO_JUDGE = 3L

    private val generalTips = listOf(
        "২৫ মিনিট পড়ো, ৫ মিনিট বিরতি নাও। 🍃",
        "ভুল প্রশ্নগুলো কাল আবার দেখো। 🔁",
        "পরীক্ষার আগের রাতে ভালো ঘুমাও। 😴",
        "রোজ অল্প অল্প পড়াই সেরা। 📚",
        "উত্তর না জানলে আগে অপশন বাদ দাও। 🎯",
        "একটু পানি খাও — মনোযোগ বাড়বে। 💧",
        "সময় ধরে প্র্যাকটিস করলে টেনশন কমে। ⏱️",
        "কঠিন বিষয় দিনের শুরুতে পড়ো। 🌅",
        "নেগেটিভ মার্কিং থাকলে নিশ্চিত হয়ে উত্তর দাও। ✅",
        "বন্ধুর সাথে ব্যাটল খেললে পড়া মজার হয়! ⚔️",
        "প্রশ্ন বানাও — শেখাতে গিয়ে নিজেও শেখা হয়। ✍️",
        "আজ ১০টা প্রশ্ন — ছোট লক্ষ্য, বড় অভ্যাস! 🌟",
    )

    /**
     * Ordered tips: urgent / personal guidance first, general study tips after them. The cat shows the
     * first one and the next each time the student taps it.
     */
    fun tips(input: CatInput): List<CatTip> {
        val name = input.displayName.trim().ifBlank { "বন্ধু" }
        val result = mutableListOf<CatTip>()

        // 0. Waiting battle invitations
        if (input.pendingBattleInvites > 0) {
            result += CatTip(
                id = "battle_invite",
                message = "$name, কেউ তোমাকে ব্যাটলে ডেকেছে! ⚔️",
                mood = CatMood.EXCITED,
                action = CatAction.OpenBattle,
                actionLabel = "ব্যাটলে যাও",
            )
        }

        // 1. Never practised at all
        if (input.totalAnswered <= 0L) {
            result += CatTip(
                id = "welcome",
                message = "হাই! আমি পার্পো, তোমার পড়ার সঙ্গী! 💜 চলো শুরু করি!",
                mood = CatMood.EXCITED,
                action = CatAction.PracticeSubject("all"),
                actionLabel = "শুরু করি",
            )
        }

        // 2. Has not studied today
        val studiedToday = input.lastStudyDate == input.todayIso
        if (!studiedToday && input.totalAnswered > 0L) {
            val streakLine = if (input.streakDays >= 2L) {
                " ${MonthlyRanking.toBn(input.streakDays)} দিনের স্ট্রিক ভেঙো না! 🔥"
            } else {
                ""
            }
            result += CatTip(
                id = "study_today",
                message = "আজ এখনো পড়োনি।$streakLine",
                mood = CatMood.WORRIED,
                action = CatAction.PracticeSubject("all"),
                actionLabel = "অনুশীলন করি",
            )
        } else if (studiedToday && input.streakDays >= 3L) {
            result += CatTip(
                id = "streak_praise",
                message = "বাহ! টানা ${MonthlyRanking.toBn(input.streakDays)} দিন! 🔥",
                mood = CatMood.PROUD,
            )
        }

        // 3. Weak subjects (lowest accuracy first)
        val weak = input.subjects
            .filter { it.answered >= MIN_ANSWERS_TO_JUDGE && it.accuracyPercent < WEAK_BELOW_PERCENT }
            .sortedBy { it.accuracyPercent }
        weak.take(2).forEach { s ->
            result += CatTip(
                id = "weak_${s.subjectId}",
                message = "${s.name} মাত্র ${MonthlyRanking.toBn(s.accuracyPercent)}% — তুমি পারবে! 💪",
                mood = CatMood.THINKING,
                action = CatAction.PracticeSubject(s.subjectId),
                actionLabel = "${s.name} অনুশীলন",
            )
        }

        // 4. Mistakes waiting to be revised
        if (input.missedQuestionCount > 0) {
            result += CatTip(
                id = "mistakes",
                message = "${MonthlyRanking.toBn(input.missedQuestionCount)}টি ভুল প্রশ্ন জমে আছে। 🔁",
                mood = CatMood.THINKING,
                action = CatAction.PracticeMistakes,
                actionLabel = "ভুলগুলো দেখি",
            )
        }

        // 5. Subjects never tried
        val untouched = input.subjects.filter { it.answered == 0L && it.questionCount > 0 }
        if (input.totalAnswered > 0L && untouched.isNotEmpty()) {
            val pick = untouched.first()
            result += CatTip(
                id = "untouched_${pick.subjectId}",
                message = "${pick.name} এখনো ধরোনি। ট্রাই করবে? 🌱",
                mood = CatMood.HAPPY,
                action = CatAction.PracticeSubject(pick.subjectId),
                actionLabel = "${pick.name} শুরু করি",
            )
        }

        // 6. Strong subjects -> challenge
        val strong = input.subjects
            .filter { it.answered >= 5L && it.accuracyPercent >= STRONG_FROM_PERCENT }
            .maxByOrNull { it.accuracyPercent }
        if (strong != null) {
            result += CatTip(
                id = "strong_${strong.subjectId}",
                message = "${strong.name}-এ ${MonthlyRanking.toBn(strong.accuracyPercent)}%! ব্যাটলে যাবে? 🏆",
                mood = CatMood.PROUD,
                action = CatAction.OpenBattle,
                actionLabel = "ব্যাটল দিই",
            )
        }

        // 7. Mock tests
        if (input.mockAttemptCount == 0 && input.totalAnswered >= 10L) {
            result += CatTip(
                id = "first_mock",
                message = "এখনো মক টেস্ট দাওনি। একবার দিয়ে দেখো! ⏱️",
                mood = CatMood.HAPPY,
                action = CatAction.OpenMockHub,
                actionLabel = "মক টেস্ট",
            )
        } else if (input.lastMockAccuracyPercent != null && input.lastMockAccuracyPercent < 50) {
            result += CatTip(
                id = "mock_low",
                message = "শেষ মকে ${MonthlyRanking.toBn(input.lastMockAccuracyPercent)}%। মন খারাপ কোরো না! 🌈",
                mood = CatMood.SAD,
                action = CatAction.OpenMockHub,
                actionLabel = "আবার চেষ্টা",
            )
        } else if (input.lastMockAccuracyPercent != null && input.lastMockAccuracyPercent >= 80) {
            result += CatTip(
                id = "mock_high",
                message = "শেষ মকে ${MonthlyRanking.toBn(input.lastMockAccuracyPercent)}% — অসাধারণ! 🎉",
                mood = CatMood.PROUD,
            )
        }

        // 8. Monthly ranking reset is near
        if (input.daysLeftInSeason <= 3L) {
            result += CatTip(
                id = "season_end",
                message = "র‍্যাংকিং রিসেটে ${MonthlyRanking.toBn(input.daysLeftInSeason + 1)} দিন বাকি! ⭐",
                mood = CatMood.EXCITED,
                action = CatAction.OpenLeaderboard,
                actionLabel = "র‍্যাংকিং দেখি",
            )
        }

        // 9. Time of day
        when (input.hourOfDay) {
            in 22..23, in 0..4 -> result += CatTip(
                id = "late_night",
                message = "অনেক রাত হলো। 😴 এবার ঘুমাও।",
                mood = CatMood.SLEEPY,
            )
            in 5..8 -> result += CatTip(
                id = "morning",
                message = "সুপ্রভাত, $name! ☀️",
                mood = CatMood.LOVE,
            )
        }

        // 10. Social
        result += CatTip(
            id = "friends",
            message = "বন্ধুকে ব্যাটলে চ্যালেঞ্জ করো! ⚔️",
            mood = CatMood.EXCITED,
            action = CatAction.OpenBattle,
            actionLabel = "ব্যাটল",
        )

        // General study tips, rotated by the day so the cat does not repeat itself every morning.
        val offset = (input.todayIso.hashCode() and 0x7fffffff) % generalTips.size
        for (i in generalTips.indices) {
            val index = (offset + i) % generalTips.size
            result += CatTip(id = "tip_$index", message = generalTips[index], mood = CatMood.HAPPY)
        }

        return result.distinctBy { it.id }
    }
}
