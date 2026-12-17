package com.example.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BattleRepository
import com.example.data.TestoRepository
import com.example.model.BattleConfig
import com.example.model.BattleOutcome
import com.example.model.BattlePhase
import com.example.model.BattlePlayer
import com.example.model.BattleQuestionDoc
import com.example.model.BattleRoom
import com.example.model.BattleScoring
import com.example.model.BattleSession
import com.example.model.BattleStatus
import com.example.model.BotPlan
import com.example.model.BotRoster
import com.example.model.McqQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Runs one battle at a time.
 *
 *  - Bot battle: fully local. The bot's answers are random (see [BotRoster.plan]) and it "answers" on a timer.
 *  - Friend battle: a `battles/{id}` document; each player writes only their own counters and watches the other's.
 *
 * Rewards reuse the normal practice path (answers count towards subject progress / XP / mistakes) plus a small
 * win bonus. All of it happens after the battle in separate writes, so a Firestore problem can never break the
 * battle itself or existing progress.
 *
 * [battleRepository] / [testoRepository] are null for guests: guests can only play against bots, offline.
 */
class BattleViewModel(
    private val battleRepository: BattleRepository?,
    private val testoRepository: TestoRepository?,
    private val currentUserId: String,
) : ViewModel() {

    private val _session = MutableStateFlow<BattleSession?>(null)
    val session: StateFlow<BattleSession?> = _session.asStateFlow()

    private val _banner = MutableStateFlow<String?>(null)
    val banner: StateFlow<String?> = _banner.asStateFlow()

    val friendBattlesAvailable: Boolean = battleRepository != null

    /** Pending, still valid invitations from friends. */
    val incomingInvites: StateFlow<List<BattleRoom>> = if (battleRepository == null) {
        MutableStateFlow<List<BattleRoom>>(emptyList()).asStateFlow()
    } else {
        val ticker = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(INVITE_RECHECK_MILLIS)
            }
        }
        combine(
            battleRepository.observeIncomingInvites(currentUserId).catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing battle invites", error)
                emit(emptyList())
            },
            ticker,
        ) { invites, now ->
            invites
                .filter { !it.isExpiredInvite(now) && it.questions.size == BattleConfig.QUESTION_COUNT }
                .sortedByDescending { it.createdAtMillis }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    private var timerJob: Job? = null
    private var advanceJob: Job? = null
    private var botJob: Job? = null
    private var observeJob: Job? = null
    private var botPlan: BotPlan? = null
    private var questionStartedAt: Long = 0L
    private var answersRecorded = false
    private var rewardGiven = false

    fun clearBanner() {
        _banner.value = null
    }

    // ------------------------------------------------------------------ starting

    fun startBotBattle(
        subjectId: String,
        subjectName: String,
        subjectQuestions: List<McqQuestion>,
        pool: List<McqQuestion>,
        myName: String,
        myAvatarId: String?,
    ) {
        if (_session.value != null) return
        val (questions, fillers) = BattleScoring.pickQuestions(subjectQuestions, pool) ?: run {
            _banner.value = "ব্যাটলের জন্য কমপক্ষে ${BattleConfig.QUESTION_COUNT} টি প্রশ্ন দরকার, কিন্তু যথেষ্ট প্রশ্ন নেই।"
            return
        }
        val bot = BotRoster.random()
        botPlan = BotRoster.plan(bot, questions)
        resetRunState()
        _session.value = BattleSession(
            battleId = null,
            isBot = true,
            iAmHost = true,
            subjectId = subjectId,
            subjectName = subjectName,
            questions = questions,
            me = BattlePlayer(currentUserId, myName.ifBlank { "Student" }, myAvatarId),
            opponent = BattlePlayer(null, bot.name, bot.avatarId, isBot = true),
            phase = BattlePhase.PLAYING,
            fillerCount = fillers,
        )
        startQuestionClock()
        startBotRunner()
    }

    fun sendFriendBattle(
        friendId: String,
        friendName: String,
        friendAvatarId: String?,
        subjectId: String,
        subjectName: String,
        subjectQuestions: List<McqQuestion>,
        pool: List<McqQuestion>,
        myName: String,
        myAvatarId: String?,
    ) {
        val repo = battleRepository
        if (repo == null) {
            _banner.value = "বন্ধুর সাথে ব্যাটল করতে Google দিয়ে সাইন-ইন করুন।"
            return
        }
        if (_session.value != null) return
        val (questions, fillers) = BattleScoring.pickQuestions(subjectQuestions, pool) ?: run {
            _banner.value = "ব্যাটলের জন্য কমপক্ষে ${BattleConfig.QUESTION_COUNT} টি প্রশ্ন দরকার, কিন্তু যথেষ্ট প্রশ্ন নেই।"
            return
        }
        resetRunState()
        _session.value = BattleSession(
            battleId = null,
            isBot = false,
            iAmHost = true,
            subjectId = subjectId,
            subjectName = subjectName,
            questions = questions,
            me = BattlePlayer(currentUserId, myName.ifBlank { "Student" }, myAvatarId),
            opponent = BattlePlayer(friendId, friendName, friendAvatarId),
            phase = BattlePhase.WAITING_FOR_FRIEND,
            fillerCount = fillers,
        )
        viewModelScope.launch {
            val result = repo.createBattle(
                guestId = friendId,
                guestName = friendName,
                guestAvatarId = friendAvatarId,
                hostName = myName,
                hostAvatarId = myAvatarId,
                subjectId = subjectId,
                subjectName = subjectName,
                questions = questions.map { BattleQuestionDoc.from(it) },
            )
            result.onSuccess { battleId ->
                if (_session.value == null) {
                    // The host left while the request was being sent: withdraw it right away.
                    repo.cancel(battleId, friendId)
                    return@onSuccess
                }
                _session.update { it?.copy(battleId = battleId) }
                observeRoom(battleId)
            }.onFailure {
                _session.value = null
                _banner.value = "অনুরোধ পাঠানো যায়নি। ইন্টারনেট ও Firestore rules যাচাই করুন।"
            }
        }
    }

    /** The invited friend accepts: the battle starts for both players. */
    fun acceptInvite(room: BattleRoom) {
        val repo = battleRepository ?: return
        if (_session.value != null) return
        viewModelScope.launch {
            repo.respond(room.id, accept = true)
                .onSuccess { startAsGuest(room) }
                .onFailure { _banner.value = "ব্যাটলে যোগ দেওয়া যায়নি — অনুরোধটির মেয়াদ শেষ হয়ে থাকতে পারে।" }
        }
    }

    fun declineInvite(room: BattleRoom) {
        val repo = battleRepository ?: return
        viewModelScope.launch { repo.respond(room.id, accept = false) }
    }

    private fun startAsGuest(room: BattleRoom) {
        resetRunState()
        _session.value = BattleSession(
            battleId = room.id,
            isBot = false,
            iAmHost = false,
            subjectId = room.subjectId,
            subjectName = room.subjectName,
            questions = room.questions.map { it.toMcq() },
            me = BattlePlayer(currentUserId, room.guestName, room.guestAvatarId),
            opponent = BattlePlayer(room.hostId, room.hostName, room.hostAvatarId),
            phase = BattlePhase.PLAYING,
            oppAnswered = room.hostAnswered.toInt(),
            oppCorrect = room.hostCorrect.toInt(),
            oppDone = room.hostDone,
            oppTotalMs = room.hostTotalMs,
        )
        startQuestionClock()
        observeRoom(room.id)
    }

    // ------------------------------------------------------------------ friend battle sync

    private fun observeRoom(battleId: String) {
        val repo = battleRepository ?: return
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repo.observeBattle(battleId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing battle", error)
                }
                .collect { room -> if (room != null) onRoomUpdate(room) }
        }
    }

    private fun onRoomUpdate(room: BattleRoom) {
        val s = _session.value ?: return
        if (s.battleId != null && s.battleId != room.id) return

        if (s.phase == BattlePhase.WAITING_FOR_FRIEND) {
            when (room.status) {
                BattleStatus.DECLINED -> {
                    _banner.value = "${s.opponent.name} এবার ব্যাটলে যোগ দিতে পারছেন না।"
                    leave()
                    return
                }
                BattleStatus.CANCELLED -> {
                    leave()
                    return
                }
                BattleStatus.ACTIVE -> {
                    _session.update { it?.copy(phase = BattlePhase.PLAYING) }
                    startQuestionClock()
                }
            }
        }

        val oppAnswered = (if (s.iAmHost) room.guestAnswered else room.hostAnswered).toInt()
        val oppCorrect = (if (s.iAmHost) room.guestCorrect else room.hostCorrect).toInt()
        val oppDone = if (s.iAmHost) room.guestDone else room.hostDone
        val oppTotal = if (s.iAmHost) room.guestTotalMs else room.hostTotalMs
        _session.update {
            it?.copy(oppAnswered = oppAnswered, oppCorrect = oppCorrect, oppDone = oppDone, oppTotalMs = oppTotal)
        }
        grantOutcomeRewardIfReady()
    }

    private fun pushMyProgress(done: Boolean) {
        val s = _session.value ?: return
        val repo = battleRepository ?: return
        val battleId = s.battleId ?: return
        if (s.isBot) return
        val answered = if (done) s.total else (s.currentIndex + 1)
        viewModelScope.launch {
            repo.pushProgress(
                battleId = battleId,
                iAmHost = s.iAmHost,
                answered = answered,
                correct = s.myCorrect,
                done = done,
                totalMs = s.myTimesMs.sum(),
            )
        }
    }

    // ------------------------------------------------------------------ playing

    private fun resetRunState() {
        timerJob?.cancel()
        advanceJob?.cancel()
        botJob?.cancel()
        observeJob?.cancel()
        answersRecorded = false
        rewardGiven = false
    }

    private fun startQuestionClock() {
        timerJob?.cancel()
        questionStartedAt = SystemClock.elapsedRealtime()
        timerJob = viewModelScope.launch {
            var left = BattleConfig.SECONDS_PER_QUESTION
            _session.update { it?.copy(secondsLeft = left) }
            while (left > 0) {
                delay(1000L)
                left--
                _session.update { it?.copy(secondsLeft = left) }
            }
            recordAnswer(optionIndex = BattleScoring.UNANSWERED, timedOut = true)
        }
    }

    fun answer(optionIndex: Int) {
        recordAnswer(optionIndex, timedOut = false)
    }

    private fun recordAnswer(optionIndex: Int, timedOut: Boolean) {
        val s = _session.value ?: return
        if (s.phase != BattlePhase.PLAYING || s.revealedOption != null) return
        val index = s.currentIndex
        if (index !in s.questions.indices) return
        timerJob?.cancel()

        val elapsed = if (timedOut) {
            BattleConfig.SECONDS_PER_QUESTION * 1000L
        } else {
            (SystemClock.elapsedRealtime() - questionStartedAt)
                .coerceIn(300L, BattleConfig.SECONDS_PER_QUESTION * 1000L)
        }
        val answers = s.myAnswers.toMutableList().also { it[index] = optionIndex }
        val times = s.myTimesMs.toMutableList().also { it[index] = elapsed }
        val isLast = index == s.total - 1
        _session.update {
            it?.copy(myAnswers = answers, myTimesMs = times, revealedOption = optionIndex)
        }
        pushMyProgress(done = isLast)

        advanceJob?.cancel()
        advanceJob = viewModelScope.launch {
            delay(BattleConfig.ANSWER_REVEAL_MILLIS)
            if (isLast) {
                finishBattle()
            } else {
                _session.update { it?.copy(currentIndex = index + 1, revealedOption = null) }
                startQuestionClock()
            }
        }
    }

    private fun finishBattle() {
        timerJob?.cancel()
        _session.update { it?.copy(phase = BattlePhase.FINISHED, revealedOption = null) }
        val s = _session.value ?: return
        if (s.isBot) completeBotNow()
        recordAnswersToProgress()
        grantOutcomeRewardIfReady()
    }

    // ------------------------------------------------------------------ bot

    private fun startBotRunner() {
        val plan = botPlan ?: return
        val session = _session.value ?: return
        botJob?.cancel()
        botJob = viewModelScope.launch {
            var answered = 0
            var correct = 0
            var total = 0L
            for (i in plan.answers.indices) {
                delay(plan.thinkMillis[i])
                answered++
                if (plan.answers[i] == session.questions[i].correctIndex) correct++
                total += plan.thinkMillis[i]
                _session.update {
                    it?.copy(oppAnswered = answered, oppCorrect = correct, oppTotalMs = total, oppDone = answered == plan.answers.size)
                }
            }
        }
    }

    /** The player finished first: the bot's remaining random answers are revealed at once. */
    private fun completeBotNow() {
        val plan = botPlan ?: return
        val s = _session.value ?: return
        botJob?.cancel()
        val correct = plan.answers.indices.count { plan.answers[it] == s.questions[it].correctIndex }
        _session.update {
            it?.copy(oppAnswered = plan.answers.size, oppCorrect = correct, oppDone = true, oppTotalMs = plan.totalMs)
        }
    }

    // ------------------------------------------------------------------ rewards

    /** Every answered question counts like a practice answer: subject progress, XP, mistakes list. */
    private fun recordAnswersToProgress() {
        val repo = testoRepository ?: return
        if (answersRecorded) return
        val s = _session.value ?: return
        answersRecorded = true
        viewModelScope.launch {
            s.questions.forEachIndexed { i, q ->
                val picked = s.myAnswers.getOrNull(i) ?: BattleScoring.UNANSWERED
                if (picked != BattleScoring.UNANSWERED) {
                    repo.recordPracticeAnswer(
                        userId = currentUserId,
                        question = q,
                        isCorrect = picked == q.correctIndex,
                        fallbackDisplayName = s.me.name,
                    )
                }
            }
        }
    }

    private fun grantOutcomeRewardIfReady() {
        val s = _session.value ?: return
        if (s.phase != BattlePhase.FINISHED || !s.oppDone || rewardGiven) return
        rewardGiven = true
        val outcome: BattleOutcome = BattleScoring.outcome(s.myCorrect, s.oppCorrect)
        val bonus = BattleScoring.bonusXp(outcome)
        _session.update { it?.copy(bonusXp = bonus) }
        val repo = testoRepository ?: return
        if (bonus > 0L) {
            viewModelScope.launch { repo.awardBonusXp(currentUserId, bonus) }
        }
    }

    // ------------------------------------------------------------------ leaving

    /** Host withdraws a request that is still waiting for the friend. */
    fun cancelWaiting() {
        val s = _session.value
        val repo = battleRepository
        val battleId = s?.battleId
        val guestId = s?.opponent?.userId
        if (s != null && repo != null && battleId != null && guestId != null && s.phase == BattlePhase.WAITING_FOR_FRIEND) {
            viewModelScope.launch { repo.cancel(battleId, guestId) }
        }
        leave()
    }

    /** Closes the battle screens. Quitting mid-battle marks this player as done so the friend is not left waiting. */
    fun leave() {
        val s = _session.value
        if (s != null && !s.isBot && s.phase == BattlePhase.PLAYING) {
            val repo = battleRepository
            val battleId = s.battleId
            if (repo != null && battleId != null) {
                val answered = s.myAnswers.count { it != BattleScoring.UNANSWERED }
                viewModelScope.launch {
                    repo.pushProgress(
                        battleId = battleId,
                        iAmHost = s.iAmHost,
                        answered = answered,
                        correct = s.myCorrect,
                        done = true,
                        totalMs = s.myTimesMs.sum(),
                    )
                }
            }
        }
        resetRunState()
        botPlan = null
        _session.value = null
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        advanceJob?.cancel()
        botJob?.cancel()
        observeJob?.cancel()
    }

    private companion object {
        const val TAG = "BattleViewModel"
        const val INVITE_RECHECK_MILLIS = 20_000L
    }
}
