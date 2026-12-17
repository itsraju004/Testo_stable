package com.example.model

import kotlin.random.Random

/**
 * "Spot the Impostor" - a deduction-style study game. Every round shows four statements about one topic: three are
 * true facts from the question bank and one is the Impostor (the same kind of statement with a wrong answer swapped
 * in). The player votes out the false one.
 *
 * Everything in this file is plain Kotlin (no Android, Compose or Firebase imports), so the rules can be unit-tested
 * on the JVM. The screens only draw what the engine reports.
 *
 * XP is counted in quarters, exactly like [XpRules] (4 quarters = 1 XP). The daily game-XP cap is SHARED with
 * Knowledge Run (same preference key, same limit), so all games together can never out-earn regular quizzes.
 */
object ImpostorConfig {
    const val STATEMENTS_PER_ROUND = 4
    const val MAX_ROUNDS = 5

    /** Fewest rounds a game can have; a round needs [STATEMENTS_PER_ROUND] distinct playable questions. */
    const val MIN_ROUNDS = 2
    const val MIN_QUESTIONS = MIN_ROUNDS * STATEMENTS_PER_ROUND

    const val ROUND_SECONDS = 30
    const val REVEAL_MILLIS = 2600L
    const val BRIEFING_MILLIS = 2000L

    const val START_LIVES = 3
    const val SKIPS_PER_GAME = 2

    // ---- score and coins
    const val POINTS_PER_CATCH = 100
    const val POINTS_PER_SECOND_LEFT = 2
    const val POINTS_PER_STREAK_STEP = 10
    const val STREAK_POINTS_CAP = 20
    const val COINS_PER_CATCH = 5

    /** Coins every game starts with, so the first Hint never needs a purchase. */
    const val FREE_COINS = 2
    const val HINT_COST = 1

    // ---- XP (quarters). A core quiz answer is 4 quarters; a caught impostor is worth half of that.
    const val BASE_XP_QUARTERS = 2L
    const val STREAK_TIER_1 = 3
    const val STREAK_TIER_2 = 5
    const val STREAK_TIER_1_QUARTERS = 1L
    const val STREAK_TIER_2_QUARTERS = 2L

    /** Small bonus for playing every round of a game (never given when the shields ran out in Solo). */
    const val ROUNDS_BONUS_QUARTERS = 4L

    /** Multiplayer: the winner (ties share it) gets this on top. */
    const val MATCH_WIN_BONUS_QUARTERS = 4L

    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 4
    const val ROOM_CODE_LENGTH = 5
    const val EXPLANATION_MAX_CHARS = 110
}

// ---------------------------------------------------------------------------------------------------- rounds

data class ImpostorStatement(
    val text: String,
    val questionId: String,
    val isImpostor: Boolean,
)

/** One round: four statements, exactly one of them ([impostorIndex]) false. */
data class ImpostorRound(
    val id: String,
    val subjectId: String,
    val topic: String,
    val statements: List<ImpostorStatement>,
    val impostorIndex: Int,
    /** One short line that explains why the impostor is false (shown after the vote). */
    val explanation: String,
    /** The source question behind the impostor, so a missed round can go into the student's mistakes list. */
    val impostorQuestionId: String,
) {
    val impostor: ImpostorStatement get() = statements[impostorIndex]
}

/** What the builder needs from a question, so this file does not depend on the app's question class. */
data class ImpostorSource(
    val id: String,
    val subjectId: String,
    val topic: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

object ImpostorRoundBuilder {
    private val NEGATION = Regex(
        "নয়|নহে|নয়\\?|ভুল|অশুদ্ধ|ব্যতীত|ছাড়া|\\bnot\\b|\\bexcept\\b|incorrect|\\bfalse\\b|\\bwrong\\b|\\bleast\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Options like \"All of the above\" or \"i and ii\" only make sense next to the other options. */
    private val RELATIVE_OPTION = Regex(
        "উপরের|নিচের সবগুলো|সবগুলো|সবই|সবকটি|কোনোটিই|কোনটিই নয়|সবগুলোই|\\ball of\\b|\\bnone of\\b|\\bboth\\b|" +
            "^\\s*(i|ii|iii|iv)\\b|^\\s*[a-dA-D][).]\\s",
        RegexOption.IGNORE_CASE,
    )

    private val BLANK = Regex("_{2,}|\\.{3,}|…+|\\(\\s*\\)|\\[\\s*]")

    /** True when a question can be turned into a standalone true / false statement. */
    fun isUsable(q: ImpostorSource): Boolean {
        if (q.prompt.isBlank() || q.correctIndex !in q.options.indices) return false
        if (NEGATION.containsMatchIn(q.prompt)) return false
        val correct = q.options[q.correctIndex].trim()
        if (correct.isBlank() || RELATIVE_OPTION.containsMatchIn(correct)) return false
        return wrongOptions(q).isNotEmpty()
    }

    /** Wrong options that can stand in as a believable lie (non-blank, different from the answer, not relative). */
    fun wrongOptions(q: ImpostorSource): List<String> {
        if (q.correctIndex !in q.options.indices) return emptyList()
        val correct = q.options[q.correctIndex].trim()
        return q.options
            .mapIndexedNotNull { i, t -> if (i == q.correctIndex) null else t.trim() }
            .filter { it.isNotBlank() && it != correct && !RELATIVE_OPTION.containsMatchIn(it) }
            .distinct()
    }

    /** "Prompt ➜ answer", or the answer dropped into the blank of a fill-in-the-blank prompt. */
    fun statementText(prompt: String, answer: String): String {
        val p = prompt.trim()
        val a = answer.trim()
        val blank = BLANK.find(p)
        if (blank != null) return p.replaceRange(blank.range, a)
        val stem = p.trimEnd('?', '？', '।', ':', ' ')
        return "$stem ➜ $a"
    }

    fun oneLineExplanation(explanation: String, correctText: String): String {
        val first = explanation.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (first.isEmpty()) return "সঠিক তথ্য: $correctText"
        var end = first.length
        for (i in first.indices) {
            val c = first[i]
            val stop = c == '।' || c == '!' || c == '?' || (c == '.' && (i + 1 >= first.length || first[i + 1] == ' '))
            if (stop) {
                end = i + 1
                break
            }
        }
        val sentence = first.substring(0, end).trim()
        val max = ImpostorConfig.EXPLANATION_MAX_CHARS
        return if (sentence.length <= max) sentence else sentence.take(max - 1).trimEnd() + "…"
    }

    /** How many rounds a pool of [usableQuestions] can fill (0 when it cannot even fill the minimum). */
    fun roundsFor(usableQuestions: Int, wanted: Int = ImpostorConfig.MAX_ROUNDS): Int {
        val possible = usableQuestions / ImpostorConfig.STATEMENTS_PER_ROUND
        return if (possible < ImpostorConfig.MIN_ROUNDS) 0 else minOf(possible, wanted)
    }

    /**
     * Builds one round from exactly [ImpostorConfig.STATEMENTS_PER_ROUND] questions: three keep their right answer,
     * one (the impostor, at a random position) gets a wrong option from its own answer list. Returns null when the
     * four questions cannot make four different statements.
     */
    fun buildRound(four: List<ImpostorSource>, random: Random = Random.Default): ImpostorRound? {
        if (four.size != ImpostorConfig.STATEMENTS_PER_ROUND || four.any { !isUsable(it) }) return null
        val order = four.shuffled(random)
        val impostorIndex = random.nextInt(order.size)
        val statements = order.mapIndexed { i, q ->
            if (i == impostorIndex) {
                val lie = wrongOptions(q).random(random)
                ImpostorStatement(statementText(q.prompt, lie), q.id, isImpostor = true)
            } else {
                ImpostorStatement(statementText(q.prompt, q.options[q.correctIndex]), q.id, isImpostor = false)
            }
        }
        if (statements.map { it.text }.distinct().size != statements.size) return null
        val liar = order[impostorIndex]
        val truth = liar.options[liar.correctIndex].trim()
        val topic = order.groupingBy { it.topic.ifBlank { "General" } }.eachCount().maxByOrNull { it.value }?.key ?: "General"
        return ImpostorRound(
            id = order.joinToString("-") { it.id },
            subjectId = liar.subjectId,
            topic = topic,
            statements = statements,
            impostorIndex = impostorIndex,
            explanation = oneLineExplanation(liar.explanation, truth),
            impostorQuestionId = liar.id,
        )
    }

    /**
     * Shuffles the usable questions, groups them (same topic first, then same subject, then anything) so the four
     * statements of a round are about the same thing, and builds up to [wanted] rounds. Each question is used once.
     */
    fun buildRounds(
        source: List<ImpostorSource>,
        wanted: Int = ImpostorConfig.MAX_ROUNDS,
        random: Random = Random.Default,
    ): List<ImpostorRound> {
        val pool = source.filter(::isUsable).distinctBy { it.prompt.trim() }.shuffled(random).toMutableList()
        val rounds = mutableListOf<ImpostorRound>()
        val size = ImpostorConfig.STATEMENTS_PER_ROUND
        var guard = 0
        while (rounds.size < wanted && pool.size >= size && guard++ < 200) {
            val four = pickFour(pool, random) ?: break
            val round = buildRound(four, random)
            // Whatever happened, the four are consumed, so a bad group cannot loop forever.
            pool.removeAll(four.toSet())
            if (round != null) rounds += round
        }
        return rounds
    }

    private fun pickFour(pool: List<ImpostorSource>, random: Random): List<ImpostorSource>? {
        val size = ImpostorConfig.STATEMENTS_PER_ROUND
        val byTopic = pool.groupBy { it.subjectId to it.topic }.values.filter { it.size >= size }
        if (byTopic.isNotEmpty()) return byTopic.random(random).take(size)
        val bySubject = pool.groupBy { it.subjectId }.values.filter { it.size >= size }
        if (bySubject.isNotEmpty()) return bySubject.random(random).take(size)
        return if (pool.size >= size) pool.take(size) else null
    }
}

// ---------------------------------------------------------------------------------------------------- crewmates

/** The AI crewmates of Solo mode. Their suspicion is deliberately fallible - they are not an answer key. */
data class CrewmateVote(val name: String, val avatarId: String, val suspectIndex: Int, val accuracyPercent: Int)

object Crewmates {
    const val COUNT = 3

    fun pick(random: Random = Random.Default): List<BotProfile> = BotRoster.bots.shuffled(random).take(COUNT)

    /** Each crewmate points at the real impostor with probability of their accuracy, otherwise at a random true one. */
    fun discuss(round: ImpostorRound, crew: List<BotProfile>, random: Random = Random.Default): List<CrewmateVote> =
        crew.map { bot ->
            val hit = random.nextDouble() < bot.accuracy
            val suspect = if (hit) {
                round.impostorIndex
            } else {
                round.statements.indices.filter { it != round.impostorIndex }.random(random)
            }
            CrewmateVote(bot.name, bot.avatarId, suspect, (bot.accuracy * 100).toInt())
        }
}

// ---------------------------------------------------------------------------------------------------- XP

enum class ImpostorEnd { ALL_ROUNDS, OUT_OF_SHIELDS, QUIT }

enum class RoundResult { CAUGHT, WRONG_VOTE, TIMEOUT, SKIPPED }

/** A round the player did not clear, for the review list on the summary screen. */
data class ImpostorMiss(
    val round: ImpostorRound,
    val result: RoundResult,
    /** The statement the player voted for (null on timeout or skip). */
    val votedIndex: Int?,
)

data class ImpostorXpBreakdown(
    val baseQuarters: Long = 0L,
    val streakQuarters: Long = 0L,
    val roundsQuarters: Long = 0L,
    val matchQuarters: Long = 0L,
) {
    val totalQuarters: Long get() = baseQuarters + streakQuarters + roundsQuarters + matchQuarters
}

data class ImpostorXpSettlement(
    val breakdown: ImpostorXpBreakdown,
    val awardedQuarters: Long,
    val lostToCapQuarters: Long,
    val earnedTodayAfterQuarters: Long,
) {
    val capReached: Boolean get() = lostToCapQuarters > 0L ||
        earnedTodayAfterQuarters >= KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS
}

object ImpostorXp {
    fun streakQuarters(streak: Int): Long = when {
        streak >= ImpostorConfig.STREAK_TIER_2 -> ImpostorConfig.STREAK_TIER_2_QUARTERS
        streak >= ImpostorConfig.STREAK_TIER_1 -> ImpostorConfig.STREAK_TIER_1_QUARTERS
        else -> 0L
    }

    /** Streak points for the [streak]-th consecutive catch (the first catch of a streak earns none). */
    fun streakPoints(streak: Int): Int =
        ((streak - 1).coerceAtLeast(0) * ImpostorConfig.POINTS_PER_STREAK_STEP).coerceAtMost(ImpostorConfig.STREAK_POINTS_CAP)

    fun timePoints(secondsLeft: Int): Int =
        secondsLeft.coerceIn(0, ImpostorConfig.ROUND_SECONDS) * ImpostorConfig.POINTS_PER_SECOND_LEFT

    /**
     * Applies the SHARED daily game-XP cap to a finished game. XP already earned is never taken back - a wrong vote
     * only stops further XP, it never subtracts.
     */
    fun settle(breakdown: ImpostorXpBreakdown, earnedTodayQuarters: Long): ImpostorXpSettlement {
        val earned = earnedTodayQuarters.coerceAtLeast(0L)
        val room = KnowledgeRunXp.remainingToday(earned)
        val awarded = minOf(breakdown.totalQuarters, room)
        return ImpostorXpSettlement(
            breakdown = breakdown,
            awardedQuarters = awarded,
            lostToCapQuarters = breakdown.totalQuarters - awarded,
            earnedTodayAfterQuarters = earned + awarded,
        )
    }

    /** Same preference key as Knowledge Run on purpose: one daily budget for every game. */
    fun dayKey(userId: String, dayIso: String): String = KnowledgeRunXp.dayKey(userId, dayIso)
}

/** Everything the summary screen and the profile update need. */
data class ImpostorResult(
    val score: Int,
    val roundsPlayed: Int,
    val roundsTotal: Int,
    val caught: Int,
    val bestStreak: Int,
    val coinsEarned: Int,
    val coinsSpent: Int,
    val shieldsLeft: Int,
    val end: ImpostorEnd,
    val xp: ImpostorXpBreakdown,
    val misses: List<ImpostorMiss>,
    /** subjectId -> (answered, correct). A round the player voted in counts as one answer. */
    val perSubject: Map<String, Pair<Int, Int>>,
    val answered: Int,
    val totalVoteMillis: Long,
) {
    val accuracyPercent: Int get() = if (answered == 0) 0 else caught * 100 / answered
    val netCoins: Int get() = (coinsEarned - coinsSpent).coerceAtLeast(0)
}

data class ImpostorLifetimeStats(
    /** The character the student picked (id); resolved against their XP before use. */
    val characterId: String = "",
    /** Highest profile XP ever seen. XP resets each month, but a character once unlocked stays unlocked. */
    val peakXp: Long = 0L,
    val bestScore: Int = 0,
    val totalCoins: Long = 0L,
    /** Game XP already earned today by ALL games (Knowledge Run + Impostor), in quarters. */
    val xpTodayQuarters: Long = 0L,
)

// ---------------------------------------------------------------------------------------------------- engine

sealed interface RoundOutcome {
    val round: ImpostorRound
    val points: Int
    val xpQuarters: Long

    data class Caught(
        override val round: ImpostorRound,
        override val points: Int,
        override val xpQuarters: Long,
        val coins: Int,
        val streak: Int,
    ) : RoundOutcome

    data class Wrong(
        override val round: ImpostorRound,
        val votedIndex: Int?,
        val lifeLost: Boolean,
        val timedOut: Boolean,
    ) : RoundOutcome {
        override val points: Int get() = 0
        override val xpQuarters: Long get() = 0L
    }

    data class Skipped(override val round: ImpostorRound) : RoundOutcome {
        override val points: Int get() = 0
        override val xpQuarters: Long get() = 0L
    }
}

/**
 * The rules of one game. The screen asks it to [vote] / [timeout] / [skip] / [useHint] and then calls [advance] after
 * the reveal. [soloShields] = true ends the game when the shields run out; in Multiplayer every player must see
 * the same rounds, so shields only show the damage and the game always plays to the end.
 */
class SpotImpostorEngine(
    val rounds: List<ImpostorRound>,
    private val soloShields: Boolean = true,
) {
    var index: Int = 0
        private set
    var shields: Int = ImpostorConfig.START_LIVES
        private set
    var streak: Int = 0
        private set
    var bestStreak: Int = 0
        private set
    var caught: Int = 0
        private set
    var coinsEarned: Int = 0
        private set
    var coinsSpent: Int = 0
        private set
    var skipsLeft: Int = ImpostorConfig.SKIPS_PER_GAME
        private set
    var answered: Int = 0
        private set
    var end: ImpostorEnd? = null
        private set

    /** Bumped on every change so the HUD only refreshes when something happened. */
    var revision: Int = 0
        private set

    /** Statement indices greyed out by the hint in the CURRENT round. */
    var eliminated: Set<Int> = emptySet()
        private set
    var hintUsedThisRound: Boolean = false
        private set
    var discussedThisRound: Boolean = false
        private set

    private var scorePoints = 0
    private var xpBase = 0L
    private var xpStreak = 0L
    private var totalVoteMs = 0L
    private val missList = mutableListOf<ImpostorMiss>()
    private val subjectStats = linkedMapOf<String, Pair<Int, Int>>()
    private var resolved = false

    val total: Int get() = rounds.size
    val current: ImpostorRound? get() = if (end == null) rounds.getOrNull(index) else null
    val isOver: Boolean get() = end != null
    val score: Int get() = scorePoints
    val coins: Int get() = ImpostorConfig.FREE_COINS + coinsEarned - coinsSpent
    val roundResolved: Boolean get() = resolved
    val misses: List<ImpostorMiss> get() = missList
    val canHint: Boolean get() = !resolved && !isOver && !hintUsedThisRound && coins >= ImpostorConfig.HINT_COST
    val canSkip: Boolean get() = !resolved && !isOver && skipsLeft > 0

    /** The player voted for statement [choice]. Ignored (null) when the round is already resolved or the game over. */
    fun vote(choice: Int, secondsLeft: Int, elapsedMs: Long = 0L): RoundOutcome? {
        val round = current ?: return null
        if (resolved || choice !in round.statements.indices || choice in eliminated) return null
        resolved = true
        answered++
        totalVoteMs += elapsedMs.coerceAtLeast(0L)
        val isHit = choice == round.impostorIndex
        bump(round.subjectId, isHit)
        return if (isHit) {
            caught++
            streak++
            bestStreak = maxOf(bestStreak, streak)
            val points = ImpostorConfig.POINTS_PER_CATCH + ImpostorXp.timePoints(secondsLeft) + ImpostorXp.streakPoints(streak)
            val xpStreakQ = ImpostorXp.streakQuarters(streak)
            scorePoints += points
            coinsEarned += ImpostorConfig.COINS_PER_CATCH
            xpBase += ImpostorConfig.BASE_XP_QUARTERS
            xpStreak += xpStreakQ
            revision++
            RoundOutcome.Caught(round, points, ImpostorConfig.BASE_XP_QUARTERS + xpStreakQ, ImpostorConfig.COINS_PER_CATCH, streak)
        } else {
            streak = 0
            val lost = loseShield()
            missList += ImpostorMiss(round, RoundResult.WRONG_VOTE, choice)
            revision++
            RoundOutcome.Wrong(round, choice, lost, timedOut = false)
        }
    }

    /** The timer ran out without a vote: costs a shield and the streak, exactly like a wrong vote. */
    fun timeout(): RoundOutcome? {
        val round = current ?: return null
        if (resolved) return null
        resolved = true
        answered++
        totalVoteMs += ImpostorConfig.ROUND_SECONDS * 1000L
        bump(round.subjectId, false)
        streak = 0
        val lost = loseShield()
        missList += ImpostorMiss(round, RoundResult.TIMEOUT, null)
        revision++
        return RoundOutcome.Wrong(round, null, lost, timedOut = true)
    }

    /** An emergency pass: no points, no penalty, no XP, the streak is kept - but only [ImpostorConfig.SKIPS_PER_GAME] per game. */
    fun skip(): RoundOutcome? {
        val round = current ?: return null
        if (!canSkip) return null
        resolved = true
        skipsLeft--
        missList += ImpostorMiss(round, RoundResult.SKIPPED, null)
        revision++
        return RoundOutcome.Skipped(round)
    }

    /** Greys out one TRUE statement (never the impostor) for [ImpostorConfig.HINT_COST] coin. Returns its index. */
    fun useHint(random: kotlin.random.Random = kotlin.random.Random.Default): Int? {
        val round = current ?: return null
        if (!canHint) return null
        val candidates = round.statements.indices.filter { it != round.impostorIndex && it !in eliminated }
        if (candidates.isEmpty()) return null
        val pick = candidates.random(random)
        coinsSpent += ImpostorConfig.HINT_COST
        hintUsedThisRound = true
        eliminated = eliminated + pick
        revision++
        return pick
    }

    fun markDiscussed() {
        if (resolved || isOver || discussedThisRound) return
        discussedThisRound = true
        revision++
    }

    /** Moves to the next round after the reveal, or ends the game. */
    fun advance() {
        if (isOver) return
        if (!resolved) return
        if (soloShields && shields <= 0) {
            end = ImpostorEnd.OUT_OF_SHIELDS
        } else if (index + 1 >= rounds.size) {
            end = ImpostorEnd.ALL_ROUNDS
        } else {
            index++
        }
        resolved = false
        eliminated = emptySet()
        hintUsedThisRound = false
        discussedThisRound = false
        revision++
    }

    fun quit() {
        if (end == null) {
            end = ImpostorEnd.QUIT
            revision++
        }
    }

    /**
     * The result of the game. [matchWinner] adds the Multiplayer win bonus. The rounds bonus is only paid when every
     * round was played (so quitting or running out of shields cannot farm it).
     */
    fun result(matchWinner: Boolean = false): ImpostorResult {
        val finishedAll = end == ImpostorEnd.ALL_ROUNDS
        val playedRounds = if (finishedAll) rounds.size else (index + if (resolved) 1 else 0).coerceAtMost(rounds.size)
        return ImpostorResult(
            score = scorePoints,
            roundsPlayed = playedRounds,
            roundsTotal = rounds.size,
            caught = caught,
            bestStreak = bestStreak,
            coinsEarned = coinsEarned,
            coinsSpent = coinsSpent,
            shieldsLeft = shields,
            end = end ?: ImpostorEnd.QUIT,
            xp = ImpostorXpBreakdown(
                baseQuarters = xpBase,
                streakQuarters = xpStreak,
                roundsQuarters = if (finishedAll && rounds.isNotEmpty()) ImpostorConfig.ROUNDS_BONUS_QUARTERS else 0L,
                matchQuarters = if (matchWinner) ImpostorConfig.MATCH_WIN_BONUS_QUARTERS else 0L,
            ),
            misses = missList.toList(),
            perSubject = subjectStats.toMap(),
            answered = answered,
            totalVoteMillis = totalVoteMs,
        )
    }

    private fun loseShield(): Boolean {
        if (shields <= 0) return false
        shields--
        return true
    }

    private fun bump(subjectId: String, hit: Boolean) {
        val old = subjectStats[subjectId] ?: (0 to 0)
        subjectStats[subjectId] = (old.first + 1) to (old.second + if (hit) 1 else 0)
    }
}

// ---------------------------------------------------------------------------------------------------- multiplayer

object ImpostorRoomStatus {
    const val LOBBY = "lobby"
    const val ACTIVE = "active"
    const val FINISHED = "finished"
    const val CANCELLED = "cancelled"
}

/** One player's live line inside a room. Each player only ever writes their own. */
data class ImpostorPlayerState(
    val userId: String,
    val name: String,
    val avatarId: String?,
    val score: Int = 0,
    val caught: Int = 0,
    /** Rounds this player has finished (voted, timed out or skipped). */
    val roundsDone: Int = 0,
    val totalMs: Long = 0L,
    val finished: Boolean = false,
    /** Which [ImpostorCharacter] this player chose (an id; blank = not chosen). */
    val characterId: String = "",
)

data class ImpostorRankRow(val rank: Int, val player: ImpostorPlayerState)

object ImpostorRanking {
    /** Score first, then more caught impostors, then the faster total time; equal on all three shares a rank. */
    fun rank(players: List<ImpostorPlayerState>): List<ImpostorRankRow> {
        val sorted = players.sortedWith(
            compareByDescending<ImpostorPlayerState> { it.score }
                .thenByDescending { it.caught }
                .thenBy { it.totalMs },
        )
        val rows = mutableListOf<ImpostorRankRow>()
        sorted.forEachIndexed { i, p ->
            val prev = sorted.getOrNull(i - 1)
            val tied = prev != null && prev.score == p.score && prev.caught == p.caught && prev.totalMs == p.totalMs
            rows += ImpostorRankRow(if (tied) rows.last().rank else i + 1, p)
        }
        return rows
    }

    fun winners(players: List<ImpostorPlayerState>): Set<String> =
        rank(players).filter { it.rank == 1 }.map { it.player.userId }.toSet()

    /** A match is final once every player has finished all rounds. */
    fun isFinal(players: List<ImpostorPlayerState>, expectedPlayers: Int): Boolean =
        players.size >= expectedPlayers && players.all { it.finished }

    /** 5 readable characters, no 0/O/1/I to avoid mix-ups when a friend reads the code out loud. */
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun newRoomCode(random: Random = Random.Default): String =
        buildString { repeat(ImpostorConfig.ROOM_CODE_LENGTH) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) } }

    fun normaliseCode(input: String): String =
        input.trim().uppercase().filter { it in CODE_ALPHABET }.take(ImpostorConfig.ROOM_CODE_LENGTH)

    fun isValidCode(code: String): Boolean =
        code.length == ImpostorConfig.ROOM_CODE_LENGTH && code.all { it in CODE_ALPHABET }
}
