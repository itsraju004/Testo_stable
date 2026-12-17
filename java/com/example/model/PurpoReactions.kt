package com.example.model

/**
 * Purpo, the purple study buddy. This file only decides WHICH pose Purpo shows and WHAT it says, so the rules
 * are plain Kotlin and unit-testable. Drawing / animation lives in ui/components/Purpo.kt.
 */
enum class PurpoState {
    /** Waving hello (animated). */
    WELCOME,
    /** Big hand-wave hero pose (still, highest resolution). */
    HELLO,
    /** Calm, friendly idle. */
    HAPPY,
    /** Happy hop (animated). */
    CHEER,
    /** Arms-up celebration (animated). */
    CELEBRATE,
    /** Wave dance (animated). */
    DANCE,
    /** Reading a book (animated): thinking / studying. */
    STUDY,
    /** Light-bulb pose. */
    IDEA,
    /** Holding a trophy. */
    WIN,
    /** Thumbs up. */
    THUMBS_UP,
    /** Holding a heart. */
    LOVE,
    /** Holding a medal / reward. */
    REWARD,
    /** Napping with a night-cap. */
    SLEEP,
    /** Gentle, supportive sad face (still). Used when someone makes a mistake. */
    WORRIED,
    /** Crying (animated). Rare: only for a really rough game over. */
    CRY,
}

data class PurpoReaction(val state: PurpoState, val message: String)

/** The home-screen coach reuses the existing [CatMood] rules; Purpo simply shows them with its own poses. */
fun CatMood.toPurpoState(): PurpoState = when (this) {
    CatMood.HAPPY -> PurpoState.HAPPY
    CatMood.EXCITED -> PurpoState.CHEER
    CatMood.THINKING -> PurpoState.STUDY
    CatMood.WORRIED -> PurpoState.WORRIED
    CatMood.SLEEPY -> PurpoState.SLEEP
    CatMood.PROUD -> PurpoState.THUMBS_UP
    CatMood.SAD -> PurpoState.WORRIED
    CatMood.LOVE -> PurpoState.LOVE
}

object PurpoReactions {
    private val rightAnswer = listOf(
        "একদম ঠিক! 🎉",
        "দারুণ! তুমি পেরেছ!",
        "বাহ, চমৎকার! 👏",
        "সাবাশ! এভাবেই চালিয়ে যাও!",
        "দুর্দান্ত উত্তর! ⭐",
    )

    private val wrongAnswer = listOf(
        "ভুল হলেও সমস্যা নেই — ব্যাখ্যাটা পড়ে নাও। 💜",
        "ভুল থেকেই তো শেখা হয়!",
        "চিন্তা কোরো না, পরেরবার পারবে! 💪",
        "একটু মনোযোগ দিয়ে ব্যাখ্যাটা দেখো।",
    )

    private fun <T> pick(list: List<T>, seed: Int): T = list[(seed and Int.MAX_VALUE) % list.size]

    /** Feedback right after one practice answer. [seed] (e.g. question id hash) keeps the line stable per question. */
    fun answer(correct: Boolean, seed: Int): PurpoReaction =
        if (correct) PurpoReaction(if (seed and 1 == 0) PurpoState.CHEER else PurpoState.CELEBRATE, pick(rightAnswer, seed))
        else PurpoReaction(PurpoState.WORRIED, pick(wrongAnswer, seed))

    /** A finished practice set or mock test, by accuracy percent (0..100). */
    fun result(accuracyPercent: Int): PurpoReaction {
        val a = accuracyPercent.coerceIn(0, 100)
        return when {
            a >= 90 -> PurpoReaction(PurpoState.WIN, "অসাধারণ! তুমি তো চ্যাম্পিয়ন! 🏆")
            a >= 75 -> PurpoReaction(PurpoState.CELEBRATE, "দারুণ ফল! এভাবেই চালিয়ে যাও! 🎉")
            a >= 50 -> PurpoReaction(PurpoState.THUMBS_UP, "ভালো হয়েছে! আরেকটু অনুশীলনে আরও ভালো হবে। 👍")
            else -> PurpoReaction(PurpoState.WORRIED, "মন খারাপ কোরো না! ভুলগুলো দেখে আবার চেষ্টা করো। 💪")
        }
    }

    /** Streak card. [studiedToday] = the student already practised today. */
    fun streak(streakDays: Long, studiedToday: Boolean): PurpoReaction {
        val days = streakDays.coerceAtLeast(0L)
        val n = MonthlyRanking.toBn(days)
        return when {
            days <= 0L -> PurpoReaction(PurpoState.IDEA, "আজই নতুন স্ট্রিক শুরু করো! আমি তোমার সাথে আছি। 💜")
            !studiedToday -> PurpoReaction(PurpoState.WORRIED, "আজ একটু পড়ো, তাহলেই $n দিনের স্ট্রিক বেঁচে যাবে! 🔥")
            days >= 30L -> PurpoReaction(PurpoState.WIN, "অবিশ্বাস্য! টানা $n দিন! তুমি একজন কিংবদন্তি! 🏆")
            days >= 7L -> PurpoReaction(PurpoState.DANCE, "বাহ! টানা $n দিনের স্ট্রিক! থেমো না! 🔥")
            days >= 3L -> PurpoReaction(PurpoState.CHEER, "$n দিন টানা! দারুণ চলছে! 🔥")
            else -> PurpoReaction(PurpoState.HAPPY, "দারুণ শুরু! কাল আবার এসো। ✨")
        }
    }

    /** Knowledge Run summary. */
    fun knowledgeRun(newBest: Boolean, poolCleared: Boolean, outOfLives: Boolean, accuracyPercent: Int): PurpoReaction = when {
        newBest -> PurpoReaction(PurpoState.WIN, "নতুন সেরা স্কোর! দুর্দান্ত দৌড়! 🏆")
        poolCleared -> PurpoReaction(PurpoState.CELEBRATE, "সব প্রশ্ন শেষ! তুমি অসাধারণ! 🎉")
        outOfLives && accuracyPercent >= 60 -> PurpoReaction(PurpoState.THUMBS_UP, "ভালো দৌড় ছিল! আরেকবার চেষ্টা করবে? 👍")
        outOfLives -> PurpoReaction(PurpoState.WORRIED, "পরের রানে আরও ভালো হবে! আমি আছি। 💜")
        else -> PurpoReaction(PurpoState.HAPPY, "ভালো খেলেছ! আবার দৌড়াবে?")
    }

    /** Spot the Impostor summary. */
    fun impostor(caught: Int, total: Int, shieldsOut: Boolean): PurpoReaction {
        val t = total.coerceAtLeast(1)
        return when {
            caught >= t -> PurpoReaction(PurpoState.WIN, "নিখুঁত মিশন! সব ইম্পোস্টর ধরে ফেলেছ! 🏆")
            caught * 2 >= t -> PurpoReaction(PurpoState.CELEBRATE, "দারুণ গোয়েন্দাগিরি! 🕵️")
            shieldsOut -> PurpoReaction(PurpoState.WORRIED, "এবার হলো না, কিন্তু পরেরবার ঠিক ধরবে! 💪")
            else -> PurpoReaction(PurpoState.THUMBS_UP, "ভালো চেষ্টা! আবার খেলবে?")
        }
    }

    fun welcome(name: String): PurpoReaction {
        val n = name.trim()
        return PurpoReaction(
            PurpoState.WELCOME,
            if (n.isBlank()) "হাই! আমি পার্পো, তোমার পড়ার সঙ্গী! 💜" else "হাই $n! আমি পার্পো, তোমার পড়ার সঙ্গী! 💜",
        )
    }
}
