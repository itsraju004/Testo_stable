package com.example.model

import kotlin.random.Random

/**
 * "Knowledge Run" - a 3-lane endless study runner. Everything in this file is plain Kotlin (no Android, Compose or
 * Firebase imports) so the rules can be unit-tested on the JVM; the screen only draws what the engine reports.
 *
 * XP is counted in quarters, exactly like [XpRules]: 4 quarters = 1 XP.
 */
object KnowledgeRunConfig {
    const val LANES = 3
    const val START_LIVES = 3

    /** Fewest playable questions a run needs. */
    const val MIN_QUESTIONS = 5

    // ---- track / speed (metres and metres per second)
    const val FIRST_GATE_M = 55.0
    const val GATE_SPACING_M = 60.0
    const val BASE_SPEED = 9.0
    const val MAX_SPEED = 14.0
    const val SPEED_STEP = 0.35
    const val WRONG_SLOWDOWN = 0.8
    const val BOOST_SECONDS = 12.0

    // ---- score and coins
    const val POINTS_PER_CORRECT = 100
    const val POINTS_PER_COMBO_STEP = 10
    const val COMBO_POINTS_CAP = 20
    const val POINTS_PER_COIN = 10
    const val COINS_PER_CORRECT = 5

    // ---- XP (quarters). A core quiz / mock answer is worth 4 quarters (1 XP); a game answer is worth half.
    const val BASE_XP_QUARTERS = 2L
    const val COMBO_TIER_1 = 3
    const val COMBO_TIER_2 = 8
    const val COMBO_TIER_1_QUARTERS = 1L
    const val COMBO_TIER_2_QUARTERS = 2L

    /** A run that reached this many answers counts as "completed" and earns the small completion bonus. */
    const val COMPLETION_MIN_ANSWERS = 10
    const val COMPLETION_BONUS_QUARTERS = 8L

    /** At most this much XP (20 XP) can come from Knowledge Run per day; practice and mock tests are uncapped. */
    const val DAILY_XP_CAP_QUARTERS = 80L

    const val EXPLANATION_MAX_CHARS = 90
}

// ---------------------------------------------------------------------------------------------------- questions

/** A question reshaped for three lanes: exactly three options, one of them (at [correctLane]) right. */
data class RunQuestion(
    val id: String,
    val subjectId: String,
    val prompt: String,
    val options: List<String>,
    val correctLane: Int,
    /** One short line explaining the right answer (shown after a wrong lane). */
    val explanation: String,
) {
    val correctText: String get() = options[correctLane]
}

object RunQuestionBuilder {
    /**
     * Turns a 4-option question into a 3-lane one: the right answer plus two randomly chosen wrong ones, shuffled
     * over the lanes. Returns null for a question that cannot be shown (blank text, fewer than two distinct wrong
     * options, an out-of-range answer index).
     */
    fun build(
        id: String,
        subjectId: String,
        prompt: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        random: Random = Random.Default,
    ): RunQuestion? {
        val cleaned = options.map { it.trim() }
        if (prompt.isBlank() || correctIndex !in cleaned.indices) return null
        val correct = cleaned[correctIndex]
        if (correct.isBlank()) return null
        val wrong = cleaned
            .filterIndexed { index, text -> index != correctIndex && text.isNotBlank() && text != correct }
            .distinct()
        if (wrong.size < KnowledgeRunConfig.LANES - 1) return null
        val lanes = (wrong.shuffled(random).take(KnowledgeRunConfig.LANES - 1) + correct).shuffled(random)
        return RunQuestion(
            id = id,
            subjectId = subjectId,
            prompt = prompt.trim(),
            options = lanes,
            correctLane = lanes.indexOf(correct),
            explanation = oneLineExplanation(explanation, correct),
        )
    }

    /**
     * The first sentence of [explanation], cut to [KnowledgeRunConfig.EXPLANATION_MAX_CHARS]; when there is no
     * explanation the right answer itself ("সঠিক উত্তর: ...").
     */
    fun oneLineExplanation(explanation: String, correctText: String): String {
        val firstLine = explanation.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (firstLine.isEmpty()) return "সঠিক উত্তর: $correctText"
        // Cut at the first sentence end ("।" or "." followed by a space / the end) - not at a decimal point.
        var end = firstLine.length
        for (i in firstLine.indices) {
            val c = firstLine[i]
            val isStop = c == '।' || c == '!' || c == '?' || (c == '.' && (i + 1 >= firstLine.length || firstLine[i + 1] == ' '))
            if (isStop) {
                end = i + 1
                break
            }
        }
        val sentence = firstLine.substring(0, end).trim()
        val max = KnowledgeRunConfig.EXPLANATION_MAX_CHARS
        return if (sentence.length <= max) sentence else sentence.take(max - 1).trimEnd() + "…"
    }

    /** Shuffled, de-duplicated (same prompt twice would feel like a repeat) three-lane questions. */
    fun buildSet(
        source: List<Source>,
        random: Random = Random.Default,
    ): List<RunQuestion> =
        source.shuffled(random)
            .mapNotNull { build(it.id, it.subjectId, it.prompt, it.options, it.correctIndex, it.explanation, random) }
            .distinctBy { it.prompt }

    /** What [buildSet] needs from a question, so this file does not depend on the app's question class. */
    data class Source(
        val id: String,
        val subjectId: String,
        val prompt: String,
        val options: List<String>,
        val correctIndex: Int,
        val explanation: String,
    )
}

// ---------------------------------------------------------------------------------------------------- track

enum class RunItemType { COIN, OBSTACLE, SHIELD, BOOST }

class RunItem(val distance: Double, val lane: Int, val type: RunItemType)

class RunGate(val distance: Double, val question: RunQuestion, val index: Int)

enum class RunEndReason { OUT_OF_LIVES, QUIT, POOL_CLEARED }

/** A question the player got wrong, for the review list on the game-over screen. */
data class RunMiss(
    val question: RunQuestion,
    val chosenLane: Int,
) {
    val chosenText: String get() = question.options.getOrElse(chosenLane) { "" }
}

sealed interface RunEvent {
    data class GateAnswered(
        val question: RunQuestion,
        val chosenLane: Int,
        val correct: Boolean,
        val shieldAbsorbed: Boolean,
        val lifeLost: Boolean,
        val points: Int,
        val xpQuarters: Long,
        val combo: Int,
    ) : RunEvent

    data class ObstacleHit(val shieldAbsorbed: Boolean, val lifeLost: Boolean) : RunEvent
    data class PowerUpTaken(val type: RunItemType) : RunEvent
    data class Ended(val reason: RunEndReason) : RunEvent
}

// ---------------------------------------------------------------------------------------------------- XP

/** Where a run's XP came from, in quarters. [boostQuarters] is the *extra* that 2x Boost added on top. */
data class RunXpBreakdown(
    val baseQuarters: Long = 0L,
    val comboQuarters: Long = 0L,
    val boostQuarters: Long = 0L,
    val completionQuarters: Long = 0L,
) {
    val totalQuarters: Long get() = baseQuarters + comboQuarters + boostQuarters + completionQuarters
}

/** The breakdown after the daily cap: [awardedQuarters] is what is actually added to the profile. */
data class RunXpSettlement(
    val breakdown: RunXpBreakdown,
    val awardedQuarters: Long,
    /** Earned in the run but not added because the daily cap was reached. */
    val lostToCapQuarters: Long,
    val earnedTodayAfterQuarters: Long,
) {
    val capReached: Boolean get() = lostToCapQuarters > 0L ||
        earnedTodayAfterQuarters >= KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS
}

object KnowledgeRunXp {
    /** Extra XP for a combo of [combo] consecutive correct answers (0 below the first tier). */
    fun comboQuarters(combo: Int): Long = when {
        combo >= KnowledgeRunConfig.COMBO_TIER_2 -> KnowledgeRunConfig.COMBO_TIER_2_QUARTERS
        combo >= KnowledgeRunConfig.COMBO_TIER_1 -> KnowledgeRunConfig.COMBO_TIER_1_QUARTERS
        else -> 0L
    }

    fun completionQuarters(answered: Int): Long =
        if (answered >= KnowledgeRunConfig.COMPLETION_MIN_ANSWERS) KnowledgeRunConfig.COMPLETION_BONUS_QUARTERS else 0L

    fun remainingToday(earnedTodayQuarters: Long): Long =
        (KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS - earnedTodayQuarters.coerceAtLeast(0L)).coerceAtLeast(0L)

    /** Applies the daily cap to a finished run. XP already earned earlier is never taken back. */
    fun settle(breakdown: RunXpBreakdown, earnedTodayQuarters: Long): RunXpSettlement {
        val earned = earnedTodayQuarters.coerceAtLeast(0L)
        val room = remainingToday(earned)
        val awarded = minOf(breakdown.totalQuarters, room)
        return RunXpSettlement(
            breakdown = breakdown,
            awardedQuarters = awarded,
            lostToCapQuarters = breakdown.totalQuarters - awarded,
            earnedTodayAfterQuarters = earned + awarded,
        )
    }

    /** Preference key under which one user's Knowledge Run XP for one day is stored. */
    fun dayKey(userId: String, dayIso: String): String = "kr_xp_${userId}_$dayIso"

    /** A simple level for the HUD: one level per 100 XP. */
    fun levelForXp(xp: Long): Int = (xp.coerceAtLeast(0L) / 100L).toInt() + 1

    /** Same formula the Home screen uses for its Daily Study Goal bar. */
    fun goalFraction(answered: Long, dailyGoal: Long): Float {
        val goal = dailyGoal.coerceAtLeast(5L)
        return (answered.coerceIn(0L, goal).toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }
}

/** Everything the game-over screen and the profile update need. */
data class RunResult(
    val score: Int,
    val distanceMeters: Int,
    val coins: Int,
    val answered: Int,
    val correct: Int,
    val bestCombo: Int,
    val livesLeft: Int,
    val endReason: RunEndReason,
    val xp: RunXpBreakdown,
    val misses: List<RunMiss>,
    /** subjectId -> (answered, correct) */
    val perSubject: Map<String, Pair<Int, Int>>,
    val durationSeconds: Int,
)

/** What the setup screen shows about a player's history with the game (best score, coins, today's game XP). */
data class RunLifetimeStats(
    val bestScore: Int = 0,
    val totalCoins: Long = 0L,
    /** Knowledge Run XP already earned today, in quarters (the daily cap counts against this). */
    val xpTodayQuarters: Long = 0L,
)

// ---------------------------------------------------------------------------------------------------- engine

/**
 * The rules of one run. The screen calls [tick] every frame and [setLane] / [moveBy] from swipes and taps; the
 * engine decides what the player ran into and reports it as [RunEvent]s.
 *
 * Collisions are checked in order of distance, using the lane the player is in at the moment the item is passed.
 */
class KnowledgeRunEngine(
    private val questions: List<RunQuestion>,
    private val random: Random = Random.Default,
) {
    var lane: Int = 1
        private set
    var distance: Double = 0.0
        private set
    var speed: Double = KnowledgeRunConfig.BASE_SPEED
        private set
    var lives: Int = KnowledgeRunConfig.START_LIVES
        private set
    var shield: Boolean = false
        private set
    var boostSecondsLeft: Double = 0.0
        private set
    var combo: Int = 0
        private set
    var bestCombo: Int = 0
        private set
    var coins: Int = 0
        private set
    var answered: Int = 0
        private set
    var correct: Int = 0
        private set
    var endReason: RunEndReason? = null
        private set
    var elapsedSeconds: Double = 0.0
        private set

    /** Bumped on every event, so the HUD only refreshes when something actually changed. */
    var revision: Int = 0
        private set

    private var answerPoints = 0
    private var coinPoints = 0
    private var xpBase = 0L
    private var xpCombo = 0L
    private var xpBoost = 0L
    private val missList = mutableListOf<RunMiss>()
    private val subjectStats = linkedMapOf<String, Pair<Int, Int>>()

    private val itemList = ArrayList<RunItem>()
    var gate: RunGate? = null
        private set
    private var nextQuestion = 0
    private var lastGateDistance = 0.0

    val isOver: Boolean get() = endReason != null
    val boostActive: Boolean get() = boostSecondsLeft > 0.0
    val score: Int get() = answerPoints + coinPoints + distance.toInt()
    val misses: List<RunMiss> get() = missList

    /** Items ahead of the player that are still on the track (nearest first). */
    val items: List<RunItem> get() = itemList

    /** How many questions are left to be asked (including the current gate). */
    val questionsLeft: Int get() = questions.size - (gate?.index ?: nextQuestion).coerceAtMost(questions.size)

    init {
        require(questions.isNotEmpty()) { "A run needs at least one question" }
        spawnGate()
    }

    fun setLane(target: Int) {
        lane = target.coerceIn(0, KnowledgeRunConfig.LANES - 1)
    }

    fun moveBy(delta: Int) = setLane(lane + delta)

    /** Ends the run early (the player left). */
    fun quit(): List<RunEvent> = if (isOver) emptyList() else listOf(end(RunEndReason.QUIT))

    fun tick(dt: Double): List<RunEvent> {
        if (isOver || dt <= 0.0) return emptyList()
        val events = ArrayList<RunEvent>(2)
        elapsedSeconds += dt
        distance += speed * dt
        if (boostSecondsLeft > 0.0) boostSecondsLeft = (boostSecondsLeft - dt).coerceAtLeast(0.0)

        while (itemList.isNotEmpty() && itemList[0].distance <= distance && !isOver) {
            val item = itemList.removeAt(0)
            if (item.lane == lane) resolveItem(item, events)
        }
        val g = gate
        if (g != null && !isOver && g.distance <= distance) {
            resolveGate(g, events)
        }
        return events
    }

    // ------------------------------------------------------------------ resolving

    private fun resolveItem(item: RunItem, events: MutableList<RunEvent>) {
        when (item.type) {
            RunItemType.COIN -> {
                coins += 1
                coinPoints += KnowledgeRunConfig.POINTS_PER_COIN
            }
            RunItemType.OBSTACLE -> {
                val absorbed = shield
                if (absorbed) {
                    shield = false
                } else {
                    lives -= 1
                    combo = 0
                }
                revision++
                events += RunEvent.ObstacleHit(shieldAbsorbed = absorbed, lifeLost = !absorbed)
                if (lives <= 0) events += end(RunEndReason.OUT_OF_LIVES)
            }
            RunItemType.SHIELD -> {
                shield = true
                revision++
                events += RunEvent.PowerUpTaken(RunItemType.SHIELD)
            }
            RunItemType.BOOST -> {
                boostSecondsLeft = KnowledgeRunConfig.BOOST_SECONDS
                revision++
                events += RunEvent.PowerUpTaken(RunItemType.BOOST)
            }
        }
    }

    private fun resolveGate(g: RunGate, events: MutableList<RunEvent>) {
        val q = g.question
        val chosen = lane
        val isCorrect = chosen == q.correctLane
        answered += 1
        val prev = subjectStats[q.subjectId] ?: (0 to 0)
        subjectStats[q.subjectId] = (prev.first + 1) to (prev.second + if (isCorrect) 1 else 0)

        var points = 0
        var xp = 0L
        var absorbed = false
        var lifeLost = false
        if (isCorrect) {
            correct += 1
            combo += 1
            bestCombo = maxOf(bestCombo, combo)
            val boosted = boostActive
            val base = KnowledgeRunConfig.BASE_XP_QUARTERS
            val comboXp = KnowledgeRunXp.comboQuarters(combo)
            xpBase += base
            xpCombo += comboXp
            if (boosted) xpBoost += base + comboXp
            xp = (base + comboXp) * if (boosted) 2L else 1L
            val raw = KnowledgeRunConfig.POINTS_PER_CORRECT +
                KnowledgeRunConfig.POINTS_PER_COMBO_STEP * minOf(combo, KnowledgeRunConfig.COMBO_POINTS_CAP)
            points = raw * if (boosted) 2 else 1
            answerPoints += points
            coins += KnowledgeRunConfig.COINS_PER_CORRECT
            speed = minOf(KnowledgeRunConfig.MAX_SPEED, speed + KnowledgeRunConfig.SPEED_STEP)
        } else {
            missList += RunMiss(q, chosen)
            if (shield) {
                // The shield soaks up the whole mistake: no life lost and the combo survives.
                shield = false
                absorbed = true
            } else {
                lives -= 1
                lifeLost = true
                combo = 0
            }
            speed = maxOf(KnowledgeRunConfig.BASE_SPEED, speed - KnowledgeRunConfig.WRONG_SLOWDOWN)
        }
        revision++
        events += RunEvent.GateAnswered(
            question = q,
            chosenLane = chosen,
            correct = isCorrect,
            shieldAbsorbed = absorbed,
            lifeLost = lifeLost,
            points = points,
            xpQuarters = xp,
            combo = combo,
        )

        when {
            lives <= 0 -> events += end(RunEndReason.OUT_OF_LIVES)
            nextQuestion >= questions.size -> {
                gate = null
                events += end(RunEndReason.POOL_CLEARED)
            }
            else -> spawnGate()
        }
    }

    private fun end(reason: RunEndReason): RunEvent {
        endReason = reason
        revision++
        return RunEvent.Ended(reason)
    }

    // ------------------------------------------------------------------ track generation

    private fun spawnGate() {
        val index = nextQuestion
        val q = questions[index]
        nextQuestion += 1
        val gateAt = if (index == 0) KnowledgeRunConfig.FIRST_GATE_M else lastGateDistance + KnowledgeRunConfig.GATE_SPACING_M
        val segmentStart = if (index == 0) 12.0 else lastGateDistance + 8.0
        val segmentEnd = gateAt - 14.0
        lastGateDistance = gateAt
        gate = RunGate(gateAt, q, index)
        spawnItems(index, segmentStart, segmentEnd)
    }

    private fun spawnItems(gateIndex: Int, from: Double, to: Double) {
        if (to <= from) return
        val fresh = ArrayList<RunItem>()

        // A short trail of coins in one lane.
        val coinLane = random.nextInt(KnowledgeRunConfig.LANES)
        val coinCount = 4 + random.nextInt(3)
        val trailStart = from + random.nextDouble() * (to - from - coinCount * 3.0).coerceAtLeast(0.0)
        for (i in 0 until coinCount) {
            val at = trailStart + i * 3.0
            if (at <= to) fresh += RunItem(at, coinLane, RunItemType.COIN)
        }

        // One obstacle now and then (never in the first two segments, and never blocking every lane).
        if (gateIndex >= 2 && random.nextDouble() < 0.45) {
            fresh += RunItem(from + random.nextDouble() * (to - from), random.nextInt(KnowledgeRunConfig.LANES), RunItemType.OBSTACLE)
        }

        // A power-up now and then; a second shield is pointless while one is held.
        if (random.nextDouble() < 0.22) {
            val type = if (!shield && random.nextBoolean()) RunItemType.SHIELD else RunItemType.BOOST
            fresh += RunItem(from + random.nextDouble() * (to - from), random.nextInt(KnowledgeRunConfig.LANES), type)
        }

        fresh.sortBy { it.distance }
        itemList.addAll(fresh)
        itemList.sortBy { it.distance }
    }

    // ------------------------------------------------------------------ result

    fun result(): RunResult {
        val completion = KnowledgeRunXp.completionQuarters(answered)
        return RunResult(
            score = score,
            distanceMeters = distance.toInt(),
            coins = coins,
            answered = answered,
            correct = correct,
            bestCombo = bestCombo,
            livesLeft = lives.coerceAtLeast(0),
            endReason = endReason ?: RunEndReason.QUIT,
            xp = RunXpBreakdown(
                baseQuarters = xpBase,
                comboQuarters = xpCombo,
                boostQuarters = xpBoost,
                completionQuarters = completion,
            ),
            misses = missList.toList(),
            perSubject = subjectStats.toMap(),
            durationSeconds = elapsedSeconds.toInt(),
        )
    }
}
