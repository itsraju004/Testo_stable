package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Battle = 10 MCQs of one subject played against a friend (live, through Firestore) or against a bot
 * (fully local, answers are random). Everything that does not need Firebase lives in plain Kotlin
 * below so it can be unit-tested on the JVM.
 */
object BattleConfig {
    const val QUESTION_COUNT = 10
    const val SECONDS_PER_QUESTION = 20
    const val ANSWER_REVEAL_MILLIS = 1100L

    /** A friend's battle invitation is ignored once it is older than this. */
    const val INVITE_VALID_MILLIS = 10 * 60 * 1000L

    const val WIN_BONUS_XP = XpRules.BATTLE_WIN_EXTRA_XP
    const val DRAW_BONUS_XP = 0L
}

object BattleStatus {
    const val PENDING = "pending"
    const val ACTIVE = "active"
    const val DECLINED = "declined"
    const val CANCELLED = "cancelled"
}

/** One question inside a battle document (a snapshot, so both players always see identical questions). */
@Keep
@IgnoreExtraProperties
data class BattleQuestionDoc(
    val id: String = "",
    val subjectId: String = "",
    val topic: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    /** Name of the student who contributed this MCQ; blank for built-in questions and old battles. */
    val authorName: String = "",
) {
    fun toMcq(): McqQuestion = McqQuestion(
        id = id,
        subjectId = subjectId,
        topic = topic.ifBlank { "General" },
        difficulty = Difficulty.MEDIUM,
        question = question,
        options = options,
        correctIndex = correctIndex.toInt().coerceIn(0, (options.size - 1).coerceAtLeast(0)),
        explanation = explanation,
        authorName = authorName.ifBlank { null },
    )

    companion object {
        fun from(q: McqQuestion): BattleQuestionDoc = BattleQuestionDoc(
            id = q.id,
            subjectId = q.subjectId,
            topic = q.topic.take(80),
            question = q.question.take(600),
            options = q.options.map { it.take(240) },
            correctIndex = q.correctIndex.toLong(),
            explanation = q.explanation.take(800),
            authorName = q.authorName?.trim().orEmpty().take(80),
        )
    }
}

/** battles/{battleId} — a friend battle. Each player only ever writes their own `host*` / `guest*` counters. */
@Keep
@IgnoreExtraProperties
data class BattleRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val guestId: String = "",
    val hostName: String = "",
    val hostAvatarId: String? = null,
    val guestName: String = "",
    val guestAvatarId: String? = null,
    val subjectId: String = "",
    val subjectName: String = "",
    val status: String = BattleStatus.PENDING,
    val questions: List<BattleQuestionDoc> = emptyList(),
    val hostAnswered: Long = 0L,
    val hostCorrect: Long = 0L,
    val hostDone: Boolean = false,
    val hostTotalMs: Long = 0L,
    val guestAnswered: Long = 0L,
    val guestCorrect: Long = 0L,
    val guestDone: Boolean = false,
    val guestTotalMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val startedAt: Timestamp? = null,
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()

    fun isExpiredInvite(now: Long = System.currentTimeMillis()): Boolean =
        status == BattleStatus.PENDING && now - createdAtMillis > BattleConfig.INVITE_VALID_MILLIS
}

data class BattlePlayer(
    val userId: String?,
    val name: String,
    val avatarId: String?,
    val isBot: Boolean = false,
)

enum class BattlePhase { WAITING_FOR_FRIEND, PLAYING, FINISHED }

/** Everything the battle screens render. Bot and friend battles share this shape. */
data class BattleSession(
    val battleId: String?,
    val isBot: Boolean,
    val iAmHost: Boolean,
    val subjectId: String,
    val subjectName: String,
    val questions: List<McqQuestion>,
    val me: BattlePlayer,
    val opponent: BattlePlayer,
    val phase: BattlePhase,
    val currentIndex: Int = 0,
    /** -1 = not answered / timed out. */
    val myAnswers: List<Int> = List(questions.size) { -1 },
    val myTimesMs: List<Long> = List(questions.size) { 0L },
    val revealedOption: Int? = null,
    val secondsLeft: Int = BattleConfig.SECONDS_PER_QUESTION,
    val oppAnswered: Int = 0,
    val oppCorrect: Int = 0,
    val oppDone: Boolean = false,
    val oppTotalMs: Long = 0L,
    /** How many of the questions came from other subjects because the chosen subject has fewer than 10. */
    val fillerCount: Int = 0,
    /** Bonus XP granted for this battle once its result was known. */
    val bonusXp: Long = 0L,
) {
    val total: Int get() = questions.size
    val myCorrect: Int
        get() = questions.indices.count { i -> myAnswers.getOrNull(i) == questions[i].correctIndex }
}

enum class BattleOutcome { WIN, LOSE, DRAW }

data class BattleTopicStat(val topic: String, val total: Int, val correct: Int) {
    val percent: Int get() = if (total == 0) 0 else correct * 100 / total
}

data class BattleAnalysis(
    val total: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val accuracyPercent: Int,
    val avgSecondsPerQuestion: Double,
    /** Weakest topic first. */
    val topicStats: List<BattleTopicStat>,
    val weakTopics: List<String>,
    val strongTopics: List<String>,
)

object BattleScoring {
    const val UNANSWERED = -1

    fun outcome(myCorrect: Int, oppCorrect: Int): BattleOutcome = when {
        myCorrect > oppCorrect -> BattleOutcome.WIN
        myCorrect < oppCorrect -> BattleOutcome.LOSE
        else -> BattleOutcome.DRAW
    }

    fun analyse(
        questions: List<McqQuestion>,
        answers: List<Int>,
        timesMs: List<Long>,
    ): BattleAnalysis {
        val total = questions.size
        var correct = 0
        var wrong = 0
        var skipped = 0
        questions.forEachIndexed { i, q ->
            val picked = answers.getOrNull(i) ?: UNANSWERED
            when {
                picked == UNANSWERED -> skipped++
                picked == q.correctIndex -> correct++
                else -> wrong++
            }
        }
        val accuracy = if (total == 0) 0 else correct * 100 / total
        val answeredTimes = timesMs.filter { it > 0L }
        val avgSeconds = if (answeredTimes.isEmpty()) 0.0 else answeredTimes.average() / 1000.0

        val byTopic = linkedMapOf<String, MutableList<Boolean>>()
        questions.forEachIndexed { i, q ->
            val picked = answers.getOrNull(i) ?: UNANSWERED
            byTopic.getOrPut(q.topic.ifBlank { "General" }) { mutableListOf() }.add(picked == q.correctIndex)
        }
        val stats = byTopic.map { (topic, results) ->
            BattleTopicStat(topic = topic, total = results.size, correct = results.count { it })
        }.sortedWith(compareBy<BattleTopicStat> { it.percent }.thenByDescending { it.total })

        return BattleAnalysis(
            total = total,
            correct = correct,
            wrong = wrong,
            skipped = skipped,
            accuracyPercent = accuracy,
            avgSecondsPerQuestion = avgSeconds,
            topicStats = stats,
            weakTopics = stats.filter { it.percent < 50 }.map { it.topic }.take(3),
            strongTopics = stats.filter { it.percent >= 80 }.map { it.topic }.take(3),
        )
    }

    fun bonusXp(outcome: BattleOutcome): Long = when (outcome) {
        BattleOutcome.WIN -> BattleConfig.WIN_BONUS_XP
        BattleOutcome.DRAW -> BattleConfig.DRAW_BONUS_XP
        BattleOutcome.LOSE -> 0L
    }

    /**
     * Picks [count] questions of [subjectId] (shuffled). When the subject has fewer than [count] questions,
     * the rest is filled with other questions from [pool]; the second value says how many were fillers.
     * Returns null when even the whole pool has fewer than [count] questions.
     */
    fun pickQuestions(
        subjectQuestions: List<McqQuestion>,
        pool: List<McqQuestion>,
        count: Int = BattleConfig.QUESTION_COUNT,
    ): Pair<List<McqQuestion>, Int>? {
        val primary = subjectQuestions.distinctBy { it.id }.shuffled()
        if (primary.size >= count) return primary.take(count) to 0
        val usedIds = primary.map { it.id }.toSet()
        val fillers = pool.distinctBy { it.id }.filter { it.id !in usedIds }.shuffled()
        val missing = count - primary.size
        if (fillers.size < missing) return null
        return (primary + fillers.take(missing)).shuffled() to missing
    }
}

// ------------------------------------------------------------------------------------------------
// Bots
// ------------------------------------------------------------------------------------------------

data class BotProfile(
    val name: String,
    val avatarId: String,
    /** Chance (0..1) that a random bot answer happens to be the right one. */
    val accuracy: Double,
    val minSecondsPerQuestion: Int,
    val maxSecondsPerQuestion: Int,
)

data class BotPlan(
    val profile: BotProfile,
    /** One answer per question (a random option index). */
    val answers: List<Int>,
    /** How long the bot "thinks" before each answer. */
    val thinkMillis: List<Long>,
) {
    val totalMs: Long get() = thinkMillis.sum()
}

object BotRoster {
    val bots: List<BotProfile> = listOf(
        BotProfile("রাফি", "toon_01", 0.55, 4, 12),
        BotProfile("নুসরাত", "toon_02", 0.62, 5, 13),
        BotProfile("তানভীর", "toon_03", 0.70, 6, 14),
        BotProfile("মিম", "toon_04", 0.48, 3, 10),
        BotProfile("সাকিব", "toon_05", 0.58, 4, 11),
        BotProfile("ফারিয়া", "toon_06", 0.74, 7, 15),
        BotProfile("রাকিব", "toon_07", 0.42, 3, 9),
        BotProfile("ইশা", "toon_08", 0.66, 5, 12),
        BotProfile("অর্ণব", "anime_01", 0.60, 4, 12),
        BotProfile("সুমাইয়া", "anime_02", 0.52, 4, 11),
        BotProfile("জুবায়ের", "anime_03", 0.78, 7, 16),
        BotProfile("তাসনিম", "anime_04", 0.45, 3, 10),
        BotProfile("আদিব", "anime_05", 0.68, 6, 13),
        BotProfile("নওরিন", "anime_06", 0.56, 4, 12),
        BotProfile("ফাহিম", "anime_07", 0.50, 4, 10),
        BotProfile("প্রীতি", "anime_08", 0.64, 5, 13),
    )

    fun random(random: kotlin.random.Random = kotlin.random.Random.Default): BotProfile =
        bots[random.nextInt(bots.size)]

    /**
     * Random answers for [questions]: with the bot's accuracy chance the right option is "randomly" hit,
     * otherwise a random wrong option is chosen.
     */
    fun plan(
        profile: BotProfile,
        questions: List<McqQuestion>,
        random: kotlin.random.Random = kotlin.random.Random.Default,
    ): BotPlan {
        val answers = questions.map { q ->
            val optionCount = q.options.size.coerceAtLeast(2)
            if (random.nextDouble() < profile.accuracy) {
                q.correctIndex
            } else {
                val wrong = (0 until optionCount).filter { it != q.correctIndex }
                wrong[random.nextInt(wrong.size)]
            }
        }
        val think = questions.map {
            val lo = profile.minSecondsPerQuestion
            val hi = profile.maxSecondsPerQuestion.coerceAtLeast(lo + 1)
            (random.nextInt(lo * 1000, hi * 1000)).toLong()
        }
        return BotPlan(profile, answers, think)
    }
}

// ------------------------------------------------------------------------------------------------
// Bangla feedback shown after a battle
// ------------------------------------------------------------------------------------------------

data class BattleFeedbackMessage(
    val emoji: String,
    val title: String,
    val message: String,
    val tips: List<String>,
)

object BattleFeedback {
    fun build(
        outcome: BattleOutcome,
        analysis: BattleAnalysis,
        opponentName: String,
        opponentFinished: Boolean,
    ): BattleFeedbackMessage {
        val accuracy = analysis.accuracyPercent
        val correctBn = MonthlyRanking.toBn(analysis.correct)
        val totalBn = MonthlyRanking.toBn(analysis.total)

        val (emoji, title, base) = when {
            accuracy >= 90 -> Triple(
                "🏆", "অসাধারণ! তুমি তো একদম ওস্তাদ!",
                "$totalBn টির মধ্যে $correctBn টি সঠিক — এই দুর্দান্ত ফর্ম ধরে রাখো, ভর্তি পরীক্ষায় তুমি এগিয়ে থাকবে!",
            )
            accuracy >= 70 -> Triple(
                "🎉", "দারুণ খেলেছ!",
                "$totalBn টির মধ্যে $correctBn টি সঠিক — খুব ভালো ফল! আর একটু অনুশীলনেই তুমি সেরাদের কাতারে।",
            )
            accuracy >= 50 -> Triple(
                "💪", "ভালো চেষ্টা!",
                "$totalBn টির মধ্যে $correctBn টি সঠিক। তুমি ঠিক পথেই আছ — ভুলগুলো একবার দেখে নিলেই পরেরবার আরও ভালো হবে।",
            )
            accuracy >= 30 -> Triple(
                "🌱", "হাল ছেড়ো না, তুমি পারবে!",
                "$totalBn টির মধ্যে $correctBn টি সঠিক। প্রতিটি ভুলই নতুন কিছু শেখার সুযোগ — আজকের ভুলগুলোই কালকের শক্তি!",
            )
            else -> Triple(
                "🤗", "চিন্তা নেই, এটা তো শুরু মাত্র!",
                "আজ ফলটা মনমতো হয়নি, তাতে কী? সবাই এখান থেকেই শুরু করে। একটু একটু করে অনুশীলন করো — তুমি অবশ্যই উন্নতি করবে, আমি তোমার পাশে আছি!",
            )
        }

        val outcomeLine = when {
            !opponentFinished -> "$opponentName এখনো খেলছে — ফলাফল একটু পরে জানা যাবে। "
            outcome == BattleOutcome.WIN -> "$opponentName কে হারিয়ে তুমি জিতেছ! 🥇 "
            outcome == BattleOutcome.DRAW -> "$opponentName এর সাথে ড্র হয়েছে — সমানে সমান! 🤝 "
            else -> "এবার $opponentName জিতেছে, তবে পরের ব্যাটলে সুযোগ তোমারই! "
        }

        val tips = mutableListOf<String>()
        if (analysis.weakTopics.isNotEmpty()) {
            tips += "দুর্বল টপিক: ${analysis.weakTopics.joinToString(", ")} — এগুলোতে আরেকটু অনুশীলন করো।"
        }
        if (analysis.strongTopics.isNotEmpty()) {
            tips += "শক্তিশালী টপিক: ${analysis.strongTopics.joinToString(", ")} — চালিয়ে যাও!"
        }
        if (analysis.skipped > 0) {
            tips += "${MonthlyRanking.toBn(analysis.skipped)} টি প্রশ্নের সময় শেষ হয়ে গেছে — সময়ের দিকে একটু খেয়াল রেখো।"
        }
        if (analysis.avgSecondsPerQuestion > 15.0) {
            tips += "প্রতি প্রশ্নে গড়ে অনেক সময় লেগেছে — জানা প্রশ্নগুলো আগে সেরে ফেলার চেষ্টা করো।"
        } else if (analysis.avgSecondsPerQuestion in 0.1..5.0 && accuracy < 60) {
            tips += "খুব তাড়াতাড়ি উত্তর দিয়েছ — একটু ধীরে পড়ে উত্তর দিলে সঠিক হার বাড়বে।"
        }
        if (analysis.wrong > 0) {
            tips += "নিচের রিভিউ থেকে ভুল প্রশ্নগুলোর ব্যাখ্যা পড়ে নাও — মনে রাখতে সুবিধা হবে।"
        }
        if (tips.isEmpty()) tips += "চমৎকার! এবার আরও কঠিন বিষয়ে ব্যাটল দিয়ে নিজেকে পরীক্ষা করো।"

        return BattleFeedbackMessage(
            emoji = emoji,
            title = title,
            message = outcomeLine + base,
            tips = tips,
        )
    }
}
