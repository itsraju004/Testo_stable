package com.example.viewmodel

import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.curriculum.Curriculum
import com.example.data.QuestionBank
import com.example.data.SocialRepository
import com.example.data.TestoRepository
import com.example.model.AppUpdate
import com.example.model.CommunityConfig
import com.example.model.Difficulty
import com.example.model.LeaderboardData
import com.example.model.LeaderboardEntry
import com.example.model.ImpostorLifetimeStats
import com.example.model.ImpostorResult
import com.example.model.ImpostorXp
import com.example.model.ImpostorXpSettlement
import com.example.model.KnowledgeRunXp
import com.example.model.LeaderboardSorter
import com.example.model.MasteryContext
import com.example.model.SeenQuestions
import com.example.model.StreakData
import com.example.model.StreakLogic
import com.example.model.McqQuestion
import com.example.model.Milestones
import com.example.model.MockHistoryItem
import com.example.model.MonthlyRanking
import com.example.model.MockMastery
import com.example.model.MockAttempt
import com.example.model.MockExamTemplate
import com.example.model.PracticeLimits
import com.example.model.RunCategory
import com.example.model.RunLifetimeStats
import com.example.model.RunResult
import com.example.model.RunXpSettlement
import com.example.model.XpRules
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.SubjectProgress
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PracticeMode(val label: String) {
    ALL("All MCQs"),
    BOOKMARKS("Bookmarked"),
    MISTAKES("Mistakes"),
}

data class PracticeSessionState(
    val subjectFilter: String = "all",
    val difficultyFilter: Difficulty? = null,
    val mode: PracticeMode = PracticeMode.ALL,
    val questions: List<McqQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOption: Int? = null,
    val sessionAnswered: Int = 0,
    val sessionCorrect: Int = 0,
    val sessionXpEarned: Int = 0,
    val sessionFinished: Boolean = false,
    /** false = the student is still on the subject-picker; true = a practice session is open. */
    val started: Boolean = false,
    /** How many questions the student asked for in this session; null = every matching question. */
    val questionLimit: Int? = null,
    /** Chapters the student marked (curriculum chapter ids); empty = the whole subject. */
    val chapterFilter: Set<String> = emptySet(),
)

data class MockSessionState(
    val examId: String,
    val examTitle: String,
    val subjectId: String,
    val questions: List<McqQuestion>,
    val selectedOptions: List<Int>,
    val markedForReview: Set<Int>,
    val currentIndex: Int,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val negativeMarking: Boolean,
    val isSubmitting: Boolean = false,
)

data class MockResultReview(
    val attempt: MockAttempt,
    val questions: List<McqQuestion>,
)

/** Shown when every question of an exam has already been answered correctly. */
data class MasteryPrompt(
    val examKey: String,
    val examTitle: String,
    val totalQuestions: Int,
)

class TestoViewModel(
    private val repository: TestoRepository?,
    val currentUserId: String,
    private val initialDisplayName: String,
    val isGuest: Boolean = repository == null,
    private val prefs: SharedPreferences? = null,
    private val socialRepository: SocialRepository? = null,
) : ViewModel() {

    private val initialGuestClass = if (isGuest) {
        StudyClass.fromId(prefs?.getString(KEY_GUEST_CLASS, null))?.id
    } else null

    private val initialGuestGroup = if (isGuest) {
        StudyGroup.fromId(prefs?.getString(KEY_GUEST_GROUP, null))?.id
    } else null

    private val initialGuestName = if (isGuest) {
        prefs?.getString(KEY_GUEST_NAME, null)?.takeIf { it.isNotBlank() }
    } else null

    private val initialGuestAvatar = if (isGuest) {
        prefs?.getString(KEY_GUEST_AVATAR, null)?.takeIf { it.isNotBlank() }
    } else null

    private val initialGuestInstitution = if (isGuest) {
        prefs?.getString(KEY_GUEST_INSTITUTION, null)?.takeIf { it.isNotBlank() }
    } else null

    private val localProfile = MutableStateFlow(
        UserProfile(
            userId = currentUserId,
            displayName = initialGuestName ?: initialDisplayName,
            dailyGoal = 20L,
            xp = 0L,
            totalAnswered = 0L,
            totalCorrect = 0L,
            streakDays = 1L,
            selectedClass = initialGuestClass,
            selectedGroup = initialGuestGroup,
            avatarId = initialGuestAvatar,
            institution = initialGuestInstitution,
        )
    )
    private val localSubjectProgress = MutableStateFlow<List<SubjectProgress>>(emptyList())
    private val localMockAttempts = MutableStateFlow<List<MockAttempt>>(emptyList())
    private val localBookmarks = MutableStateFlow<List<QuestionBookmark>>(emptyList())

    val profileState: StateFlow<UiState<UserProfile?>> = if (repository == null) {
        localProfile
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(localProfile.value))
    } else {
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing profile", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    // ------------------------------------------------------------------ streak calendar + freezes
    // Guests: kept in memory next to the guest profile. Signed-in students: users/{uid}/streakLog (cloud).
    // If the cloud copy cannot be read the calendar simply falls back to the days implied by the streak.

    private val localStreakData = MutableStateFlow(StreakData(freezes = StreakLogic.STARTING_FREEZES))
    private var localFreezeMonth: String? = null

    val streakData: StateFlow<StreakData> = if (repository == null) {
        localStreakData.asStateFlow()
    } else {
        repository.observeStreakData(currentUserId)
            .catch { error ->
                Log.w(TAG, "Error observing streak calendar", unwrapFirestoreErrorOrThrow(error))
                emit(StreakData())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StreakData())
    }

    /** Guest only: counts today as a study day (streak, freezes, calendar) - the signed-in path does this in the repository. */
    private fun recordLocalStudyDay() {
        val today = todayIsoLocal()
        val profile = localProfile.value
        val heldFreezes = StreakLogic.freezesForMonth(
            stored = localStreakData.value.freezes,
            storedMonth = localFreezeMonth ?: today.take(7),
            currentMonth = today.take(7),
        )
        val adv = StreakLogic.advance(profile.lastStudyDate, today, profile.streakDays, heldFreezes)
        if (!adv.firstActivityToday) return
        localFreezeMonth = today.take(7)
        localProfile.update { it.copy(streakDays = adv.newStreak, lastStudyDate = today) }
        localStreakData.update {
            it.copy(
                freezes = adv.newFreezes,
                studiedDates = it.studiedDates + today,
                frozenDates = it.frozenDates + adv.frozenDates,
            )
        }
    }

    private fun todayIsoLocal(): String {
        val c = java.util.Calendar.getInstance()
        return com.example.model.CivilDate.format(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            c.get(java.util.Calendar.DAY_OF_MONTH),
        )
    }

    private val _pendingSelection = MutableStateFlow<Pair<StudyClass, StudyGroup>?>(null)

    private val _isSwitchingClassGroup = MutableStateFlow(false)
    val isSwitchingClassGroup: StateFlow<Boolean> = _isSwitchingClassGroup.asStateFlow()

    // A signed-in student who has finished the name / avatar / class setup once must never see that setup again.
    // The finished setup is remembered on this device (per account), so a slow or failed profile load - offline start,
    // temporary Firestore error - cannot be mistaken for "new account" and send a returning user back to onboarding.
    private fun cachedSelection(): Pair<StudyClass, StudyGroup>? {
        if (repository == null) return null
        val cls = StudyClass.fromId(prefs?.getString(KEY_ONBOARDED_CLASS_PREFIX + currentUserId, null))
        val grp = StudyGroup.fromId(prefs?.getString(KEY_ONBOARDED_GROUP_PREFIX + currentUserId, null))
        return if (cls != null && grp != null) cls to grp else null
    }

    private fun cacheOnboarded(cls: StudyClass, grp: StudyGroup) {
        if (repository == null || prefs == null) return
        if (cachedSelection() == (cls to grp)) return
        prefs.edit()
            .putString(KEY_ONBOARDED_CLASS_PREFIX + currentUserId, cls.id)
            .putString(KEY_ONBOARDED_GROUP_PREFIX + currentUserId, grp.id)
            .apply()
    }

    private val savedSelection: StateFlow<Pair<StudyClass, StudyGroup>?> = combine(
        profileState,
        _pendingSelection,
    ) { state, pending ->
        if (pending != null) {
            pending
        } else {
            val profile = (state as? UiState.Success)?.data
            val cls = StudyClass.fromId(profile?.selectedClass)
            val grp = StudyGroup.fromId(profile?.selectedGroup)
            if (cls != null && grp != null) {
                cacheOnboarded(cls, grp)
                cls to grp
            } else {
                // Profile not readable (yet) or without a class: trust the finished setup remembered on this device.
                cachedSelection()
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        run {
            val cls = StudyClass.fromId(initialGuestClass)
            val grp = StudyGroup.fromId(initialGuestGroup)
            if (cls != null && grp != null) cls to grp else cachedSelection()
        }
    )

    val activeClass: StateFlow<StudyClass> = savedSelection
        .map { it?.first ?: StudyClass.HSC }
        .stateIn(viewModelScope, SharingStarted.Eagerly, savedSelection.value?.first ?: StudyClass.HSC)

    val activeGroup: StateFlow<StudyGroup> = savedSelection
        .map { it?.second ?: StudyGroup.SCIENCE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, savedSelection.value?.second ?: StudyGroup.SCIENCE)

    val isInitialProfileLoading: StateFlow<Boolean> = combine(
        profileState,
        _pendingSelection,
    ) { state, pending ->
        !isGuest && state is UiState.Loading && pending == null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, !isGuest)

    val needsOnboarding: StateFlow<Boolean> = combine(
        profileState,
        savedSelection,
    ) { state, selection ->
        state !is UiState.Loading && selection == null
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        isGuest && (initialGuestClass == null || initialGuestGroup == null)
    )

    val subjectProgressState: StateFlow<UiState<List<SubjectProgress>>> = if (repository == null) {
        localSubjectProgress
            .map<List<SubjectProgress>, UiState<List<SubjectProgress>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))
    } else {
        repository.observeSubjectProgress(currentUserId)
            .map<List<SubjectProgress>, UiState<List<SubjectProgress>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing subject progress", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Failed to load subject progress"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    val mockAttemptsState: StateFlow<UiState<List<MockAttempt>>> = if (repository == null) {
        localMockAttempts
            .map<List<MockAttempt>, UiState<List<MockAttempt>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))
    } else {
        repository.observeMockAttempts(currentUserId)
            .map<List<MockAttempt>, UiState<List<MockAttempt>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing mock attempts", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Failed to load mock test history"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    val bookmarksState: StateFlow<UiState<List<QuestionBookmark>>> = if (repository == null) {
        localBookmarks
            .map<List<QuestionBookmark>, UiState<List<QuestionBookmark>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))
    } else {
        repository.observeBookmarks(currentUserId)
            .map<List<QuestionBookmark>, UiState<List<QuestionBookmark>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing bookmarks", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "Failed to load bookmarks"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    // ------------------------------------------------------------------ exam mastery
    // "Answer a question correctly once and it won't come back in later attempts of the same exam,
    //  until every question has been answered correctly and the student chooses to reset."

    private val remoteExamResets: StateFlow<Map<String, Long>> = if (repository == null) {
        MutableStateFlow<Map<String, Long>>(emptyMap()).asStateFlow()
    } else {
        repository.observeExamResets(currentUserId)
            .catch { error ->
                // Reset markers are an add-on: if they cannot be read the exam simply behaves as "no resets".
                Log.w(TAG, "Error observing exam resets", unwrapFirestoreErrorOrThrow(error))
                emit(emptyMap())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    }

    /** Resets applied on this device right now (guests, and instant effect before the cloud copy arrives). */
    private val localExamResets = MutableStateFlow<Map<String, Long>>(emptyMap())

    private fun buildMasteryContext(
        attemptsState: UiState<List<MockAttempt>>,
        remote: Map<String, Long>,
        local: Map<String, Long>,
    ): MasteryContext {
        val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
        val history = attempts.map {
            MockHistoryItem(
                examId = it.examId,
                createdAtMillis = it.createdAt?.toDate()?.time ?: Long.MAX_VALUE,
                questionIds = it.questionIds,
                selectedOptions = it.selectedOptions,
            )
        }
        val floors = (remote.keys + local.keys).associateWith { key ->
            maxOf(remote[key] ?: 0L, local[key] ?: 0L)
        }
        return MasteryContext(history = history, resetFloors = floors)
    }

    val masteryContext: StateFlow<MasteryContext> = combine(
        mockAttemptsState,
        remoteExamResets,
        localExamResets,
    ) { attemptsState, remote, local ->
        buildMasteryContext(attemptsState, remote, local)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MasteryContext())

    private fun currentMasteryContext(): MasteryContext =
        buildMasteryContext(mockAttemptsState.value, remoteExamResets.value, localExamResets.value)

    private val _masteryPrompt = MutableStateFlow<MasteryPrompt?>(null)
    val masteryPrompt: StateFlow<MasteryPrompt?> = _masteryPrompt.asStateFlow()
    private var pendingMasteryRestart: (() -> Unit)? = null

    // ------------------------------------------------------------------ "attempted questions don't repeat"
    // Every question answered in Practice is remembered on this device; questions answered in finished mock
    // exams are read from the (cloud-synced) attempt history. New sessions prefer questions in neither set.

    private val seenPrefsKey = KEY_SEEN_QUESTIONS_PREFIX + currentUserId
    private val practiceSeenIds = MutableStateFlow<Set<String>>(
        prefs?.getStringSet(seenPrefsKey, emptySet())?.toSet().orEmpty(),
    )

    /** Ids of all questions this student has attempted in Practice or in an Exam. */
    private fun attemptedQuestionIds(): Set<String> =
        practiceSeenIds.value + SeenQuestions.attemptedInMocks(currentMasteryContext().history)

    private fun markPracticeSeen(questionId: String) {
        if (questionId in practiceSeenIds.value) return
        val updated = practiceSeenIds.value + questionId
        practiceSeenIds.value = updated
        // A fresh copy is stored: the set handed to SharedPreferences must never be modified afterwards.
        prefs?.edit()?.putStringSet(seenPrefsKey, HashSet(updated))?.apply()
    }

    val isAdminUser: Boolean = repository?.isCurrentUserAdmin() == true

    private fun currentName(): String {
        val fromProfile = (profileState.value as? UiState.Success)?.data?.displayName
        return fromProfile?.takeIf { it.isNotBlank() } ?: initialDisplayName
    }

    val updatesState: StateFlow<UiState<List<AppUpdate>>> = if (repository == null) {
        MutableStateFlow<UiState<List<AppUpdate>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observeUpdates()
            .map<List<AppUpdate>, UiState<List<AppUpdate>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing updates", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "আপডেট লোড করা যায়নি।"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    private val _viewedUser = MutableStateFlow<LeaderboardEntry?>(null)
    val viewedUser: StateFlow<LeaderboardEntry?> = _viewedUser.asStateFlow()

    private val _viewedUserProgress = MutableStateFlow<UiState<List<SubjectProgress>>>(UiState.Loading)
    val viewedUserProgress: StateFlow<UiState<List<SubjectProgress>>> = _viewedUserProgress.asStateFlow()

    private var viewedUserJob: Job? = null

    private val _isQuestionActionBusy = MutableStateFlow(false)
    val isQuestionActionBusy: StateFlow<Boolean> = _isQuestionActionBusy.asStateFlow()

    private val personalQuestionsState: StateFlow<UiState<List<McqQuestion>>> = if (repository == null) {
        MutableStateFlow<UiState<List<McqQuestion>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observePersonalQuestions(currentUserId)
            .map<List<McqQuestion>, UiState<List<McqQuestion>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing personal questions", firestoreError)
                emit(UiState.Error(firestoreError.message ?: "জমা দেওয়া প্রশ্ন লোড করা যায়নি।"))
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)
    }

    val mySubmissionsState: StateFlow<UiState<List<McqQuestion>>> = personalQuestionsState
        .map { state ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val statusOrder = mapOf("pending" to 0, "rejected" to 1, "approved" to 2)
                    val filtered = state.data
                        .filter { it.cloudStatus in statusOrder }
                        .sortedBy { statusOrder[it.cloudStatus] ?: 3 }
                    UiState.Success(filtered)
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            if (repository == null) UiState.Success(emptyList()) else UiState.Loading,
        )

    val pendingModerationState: StateFlow<UiState<List<McqQuestion>>> =
        if (repository == null || !isAdminUser) {
            MutableStateFlow<UiState<List<McqQuestion>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observePendingQuestionsForAdmin()
                .map<List<McqQuestion>, UiState<List<McqQuestion>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreErrorOrThrow(error)
                    Log.w(TAG, "Error observing pending moderation queue", firestoreError)
                    emit(UiState.Error(firestoreError.message ?: "অ্যাডমিন রিভিউ তালিকা লোড হয়নি।"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    private val _dismissedBadgeCelebration = MutableStateFlow(
        prefs?.getBoolean(KEY_BADGE_CELEBRATED_PREFIX + currentUserId, false) == true
    )

    val newlyUnlockedBadge: StateFlow<Boolean> = combine(
        profileState,
        _dismissedBadgeCelebration,
    ) { state, dismissed ->
        if (isGuest || dismissed) {
            false
        } else {
            val profile = (state as? UiState.Success)?.data
            profile != null && (
                CommunityConfig.BADGE_QUIZ_CREATOR in profile.badges ||
                    profile.approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
                )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    private val _leaderboardRetryTick = MutableStateFlow(0)
    private val _isLeaderboardRefreshing = MutableStateFlow(false)
    val isLeaderboardRefreshing: StateFlow<Boolean> = _isLeaderboardRefreshing.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val leaderboardProfilesState: StateFlow<UiState<List<UserProfile>>> = if (repository == null) {
        localProfile
            .map<UserProfile, UiState<List<UserProfile>>> { UiState.Success(listOf(it)) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                UiState.Success(listOf(localProfile.value)),
            )
    } else {
        _leaderboardRetryTick
            .flatMapLatest {
                repository.observeLeaderboard(LEADERBOARD_LIMIT)
                    .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreErrorOrThrow(error)
                        Log.w(TAG, "Error observing leaderboard", firestoreError)
                        emit(UiState.Error(firestoreError.message ?: "লিডারবোর্ড লোড করা যায়নি।"))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    /** Ranking season ("yyyy-MM", Bangladesh time). Re-evaluated every few seconds so a long-open app rolls over at midnight. */
    private val _currentMonthKey = MutableStateFlow(MonthlyRanking.monthKey())
    val currentMonthKey: StateFlow<String> = _currentMonthKey.asStateFlow()

    val leaderboardState: StateFlow<UiState<LeaderboardData>> = combine(
        leaderboardProfilesState,
        profileState,
        _currentMonthKey,
    ) { lbState, myProfileState, monthKey ->
        when (lbState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> lbState
            is UiState.Success -> {
                val myProfile = (myProfileState as? UiState.Success)?.data
                val rawProfiles = lbState.data
                val shouldIncludeLocal = myProfile != null &&
                    rawProfiles.none { it.userId == currentUserId } &&
                    rawProfiles.size < LEADERBOARD_LIMIT.toInt()
                val effectiveProfiles = if (shouldIncludeLocal && myProfile != null) {
                    rawProfiles + myProfile
                } else {
                    rawProfiles
                }
                val ranked = LeaderboardSorter.rankProfiles(
                    profiles = effectiveProfiles,
                    currentUserId = currentUserId,
                    currentMonthKey = monthKey,
                )
                val foundMe = ranked.firstOrNull { it.isCurrentUser }
                val fallbackMe = if (foundMe == null && myProfile != null) {
                    LeaderboardEntry(
                        rank = ranked.size + 1,
                        userId = currentUserId,
                        displayName = myProfile.displayName.ifBlank { initialDisplayName },
                        xp = MonthlyRanking.effectiveXp(myProfile.xp, myProfile.xpMonth, monthKey),
                        approvedQuestionsCount = myProfile.approvedQuestionsCount.coerceAtLeast(0L),
                        totalAnswered = myProfile.totalAnswered.coerceAtLeast(0L),
                        streakDays = myProfile.streakDays.coerceAtLeast(0L),
                        badges = myProfile.badges,
                        selectedClass = myProfile.selectedClass,
                        selectedGroup = myProfile.selectedGroup,
                        createdAtMillis = myProfile.createdAt?.toDate()?.time ?: Long.MAX_VALUE,
                        isCurrentUser = true,
                        avatarId = myProfile.avatarId,
                        totalCorrect = myProfile.totalCorrect.coerceAtLeast(0L),
                        institution = myProfile.institution?.takeIf { it.isNotBlank() },
                    )
                } else {
                    foundMe
                }
                val beyondLimit = foundMe == null &&
                    myProfile != null &&
                    ranked.size >= LEADERBOARD_LIMIT.toInt()
                UiState.Success(
                    LeaderboardData(
                        entries = ranked,
                        currentUserEntry = fallbackMe,
                        isRankBeyondLimit = beyondLimit,
                    )
                )
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        if (repository == null) {
            UiState.Success(
                LeaderboardData(
                    entries = emptyList(),
                    currentUserEntry = LeaderboardSorter.rankProfiles(listOf(localProfile.value), currentUserId).firstOrNull(),
                    isRankBeyondLimit = false,
                )
            )
        } else {
            UiState.Loading
        },
    )

    private val cloudQuestionsState: StateFlow<List<McqQuestion>> = if (repository == null) {
        MutableStateFlow<List<McqQuestion>>(emptyList()).asStateFlow()
    } else {
        combine(
            repository.observePublishedQuestions().catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrow(error)
                Log.w(TAG, "Error observing published questions", firestoreError)
                emit(emptyList())
            },
            personalQuestionsState,
        ) { published, personalState ->
            val personalPrivate = (personalState as? UiState.Success)?.data.orEmpty()
                .filter { it.cloudStatus == "private" }
            val byId = linkedMapOf<String, McqQuestion>()
            personalPrivate.forEach { byId[it.id] = it }
            published.forEach { byId[it.id] = it }
            byId.values.toList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val mergedQuestions: StateFlow<List<McqQuestion>> = cloudQuestionsState
        .map { cloud -> QuestionBank.mergeWithCloudQuestions(cloud) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, QuestionBank.allQuestions)

    private val _practiceState = MutableStateFlow(
        PracticeSessionState(
            questions = QuestionBank.questionsForSubject(
                subjectId = "all",
                studyClass = activeClass.value,
                studyGroup = activeGroup.value,
                pool = QuestionBank.allQuestions,
            )
        )
    )
    val practiceState: StateFlow<PracticeSessionState> = _practiceState.asStateFlow()

    private val _activeMock = MutableStateFlow<MockSessionState?>(null)
    val activeMock: StateFlow<MockSessionState?> = _activeMock.asStateFlow()

    private val _latestMockResult = MutableStateFlow<MockResultReview?>(null)
    val latestMockResult: StateFlow<MockResultReview?> = _latestMockResult.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    /** Badges unlocked just now, shown once as a Purpo celebration (UI only; awarding itself is unchanged). */
    private val _unlockedMilestones = MutableStateFlow<List<com.example.model.MilestoneDef>>(emptyList())
    val unlockedMilestones: StateFlow<List<com.example.model.MilestoneDef>> = _unlockedMilestones.asStateFlow()

    fun clearUnlockedMilestones() {
        _unlockedMilestones.value = emptyList()
    }

    private var timerJob: Job? = null

    // ------------------------------------------------------------------ milestones & badges

    /** null = not known yet (still loading, or unreadable) — nothing is awarded until it is known. */
    private val ownMilestoneIds: StateFlow<Set<String>?> = if (repository == null || socialRepository == null) {
        MutableStateFlow<Set<String>?>(null).asStateFlow()
    } else {
        socialRepository.observeMilestones(currentUserId)
            .map<List<com.example.model.UserMilestone>, Set<String>?> { list -> list.map { it.milestoneId }.toSet() }
            .catch { error ->
                Log.w(TAG, "Error observing milestones", unwrapFirestoreErrorOrThrow(error))
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    /** Month for which a reset write was already tried in this session (avoids a write loop on failure). */
    private var seasonStampAttempted: String? = null

    /** Milestone ids already handed to Firestore this session (guards against double-awarding while the listener catches up). */
    private val milestonesHandled = mutableSetOf<String>()

    init {
        if (repository != null) {
            viewModelScope.launch {
                repository.ensureUserProfile(currentUserId, initialDisplayName)
            }
        }
        viewModelScope.launch {
            savedSelection.collect { pair ->
                if (pair != null) {
                    startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
                }
            }
        }
        viewModelScope.launch {
            mergedQuestions.collect { pool ->
                val current = _practiceState.value
                // A session with a chosen question count keeps its questions (re-sampling would swap them).
                val keepChosenSample = current.started && current.questionLimit != null
                if (current.sessionAnswered == 0 && !current.sessionFinished && !keepChosenSample) {
                    startPractice(current.subjectFilter, current.difficultyFilter, current.mode, pool, started = current.started)
                }
            }
        }
        startMilestoneWatcher()
        startMonthlySeasonWatcher()
    }

    /**
     * Monthly ranking seasons. A ticker notices when a new month begins (even while the app stays open) and,
     * for a signed-in student, the first time their profile is seen in a new month the XP is reduced to 25 %
     * (see [TestoRepository.applyMonthlyXpReset]). This is a separate best-effort write: if it fails nothing
     * else is affected and it is retried the next time the app starts.
     */
    private fun startMonthlySeasonWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(SEASON_CHECK_MILLIS)
                val now = MonthlyRanking.monthKey()
                if (now != _currentMonthKey.value) _currentMonthKey.value = now
            }
        }
        val repo = repository ?: return
        viewModelScope.launch {
            combine(profileState, _currentMonthKey) { profileSnapshot, monthKey -> profileSnapshot to monthKey }
                .collect { (profileSnapshot, monthKey) ->
                    val profile = (profileSnapshot as? UiState.Success)?.data ?: return@collect
                    if (profile.userId.isBlank()) return@collect
                    if (!MonthlyRanking.needsStamp(profile.xpMonth, monthKey)) return@collect
                    if (seasonStampAttempted == monthKey) return@collect
                    seasonStampAttempted = monthKey
                    repo.applyMonthlyXpReset(currentUserId, monthKey)
                        .onSuccess { outcome ->
                            if (outcome.reset) {
                                _bannerMessage.value = "নতুন মাস শুরু! 🎉 র‍্যাংকিং রিসেট হয়েছে — তুমি ${MonthlyRanking.toBn(outcome.xpAfter)} XP নিয়ে নতুন মাস শুরু করছ।"
                            }
                        }
                        .onFailure {
                            // Try again next time the profile changes / the app restarts.
                            seasonStampAttempted = null
                        }
                }
        }
    }

    /**
     * Watches streak, correct-answer count and finished exams; whenever a milestone is reached for the first
     * time the badge is awarded and shared to the achievement feed. Runs after (never inside) the existing
     * answer / attempt transactions, so a failure here can never lose a student's answers or scores.
     */
    private fun startMilestoneWatcher() {
        val social = socialRepository ?: return
        if (repository == null) return
        viewModelScope.launch {
            combine(profileState, mockAttemptsState, ownMilestoneIds) { profile, attempts, owned ->
                Triple(profile, attempts, owned)
            }.collect { (profileSnapshot, attemptsSnapshot, owned) ->
                val profile = (profileSnapshot as? UiState.Success)?.data ?: return@collect
                val attempts = (attemptsSnapshot as? UiState.Success)?.data ?: return@collect
                val have = owned ?: return@collect

                val eligible = Milestones.eligible(
                    streakDays = profile.streakDays,
                    totalCorrect = profile.totalCorrect,
                    examsCompleted = attempts.size.toLong(),
                )
                val missing = eligible.filter { it.id !in have && it.id !in milestonesHandled }
                if (missing.isEmpty()) return@collect

                milestonesHandled += missing.map { it.id }
                val feedPosts = Milestones.highestPerType(missing).map { it.id }.toSet()
                val result = social.awardMilestones(
                    userId = currentUserId,
                    authorName = profile.displayName.ifBlank { initialDisplayName },
                    avatarId = profile.avatarId,
                    toAward = missing,
                    postToFeed = feedPosts,
                )
                result.onSuccess {
                    _bannerMessage.value = "অভিনন্দন! নতুন ব্যাজ অর্জন: " + missing.joinToString(", ") { it.titleBn }
                    _unlockedMilestones.value = Milestones.highestPerType(missing)
                }.onFailure {
                    // Allow a retry on the next profile / attempt change.
                    milestonesHandled -= missing.map { it.id }.toSet()
                }
            }
        }
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    fun refreshLeaderboard() {
        if (repository == null) return
        viewModelScope.launch {
            _isLeaderboardRefreshing.value = true
            _leaderboardRetryTick.update { it + 1 }
            val result = repository.fetchLeaderboardOnce(LEADERBOARD_LIMIT)
            _isLeaderboardRefreshing.value = false
            result.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "লিডারবোর্ড রিফ্রেশ করা যায়নি।"
            }
        }
    }

    fun openClassGroupSwitcher() {
        _isSwitchingClassGroup.value = true
    }

    fun dismissClassGroupSwitcher() {
        _isSwitchingClassGroup.value = false
    }

    fun saveClassAndGroup(studyClass: StudyClass, studyGroup: StudyGroup) {
        _pendingSelection.value = studyClass to studyGroup
        _isSwitchingClassGroup.value = false

        if (repository == null) {
            prefs?.edit()
                ?.putString(KEY_GUEST_CLASS, studyClass.id)
                ?.putString(KEY_GUEST_GROUP, studyGroup.id)
                ?.apply()
            localProfile.update {
                it.copy(selectedClass = studyClass.id, selectedGroup = studyGroup.id)
            }
            startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
        } else {
            viewModelScope.launch {
                val result = repository.updateClassAndGroup(
                    userId = currentUserId,
                    studyClass = studyClass,
                    studyGroup = studyGroup,
                    fallbackDisplayName = currentName(),
                )
                result.onSuccess {
                    cacheOnboarded(studyClass, studyGroup)
                    startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
                }.onFailure { err ->
                    _pendingSelection.value = null
                    _bannerMessage.value = err.localizedMessage ?: "Could not save class & group selection"
                }
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        avatarId: String?,
        studyClass: StudyClass,
        studyGroup: StudyGroup,
    ) {
        val cleanName = displayName.trim().take(40)
        val cleanAvatar = avatarId?.takeIf { it.isNotBlank() }
        _pendingSelection.value = studyClass to studyGroup
        _isSwitchingClassGroup.value = false

        if (repository == null) {
            val editor = prefs?.edit()
            editor?.putString(KEY_GUEST_CLASS, studyClass.id)
            editor?.putString(KEY_GUEST_GROUP, studyGroup.id)
            if (cleanName.isNotEmpty()) {
                editor?.putString(KEY_GUEST_NAME, cleanName)
            }
            if (cleanAvatar != null) {
                editor?.putString(KEY_GUEST_AVATAR, cleanAvatar)
            }
            editor?.apply()
            localProfile.update { profile ->
                profile.copy(
                    displayName = if (cleanName.isNotEmpty()) cleanName else profile.displayName,
                    avatarId = cleanAvatar ?: profile.avatarId,
                    selectedClass = studyClass.id,
                    selectedGroup = studyGroup.id,
                )
            }
            startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
        } else {
            viewModelScope.launch {
                val result = repository.completeOnboarding(
                    userId = currentUserId,
                    displayName = if (cleanName.isNotEmpty()) cleanName else currentName(),
                    avatarId = cleanAvatar,
                    studyClass = studyClass,
                    studyGroup = studyGroup,
                )
                result.onSuccess {
                    startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
                }.onFailure { err ->
                    _pendingSelection.value = null
                    _bannerMessage.value = err.localizedMessage ?: "প্রোফাইল সেভ করা যায়নি।"
                }
            }
        }
    }

    fun updateDisplayName(newName: String) {
        val clean = newName.trim().take(40)
        if (clean.length < 2) {
            _bannerMessage.value = "নাম কমপক্ষে ২ অক্ষরের হতে হবে।"
            return
        }
        if (repository == null) {
            prefs?.edit()?.putString(KEY_GUEST_NAME, clean)?.apply()
            localProfile.update { it.copy(displayName = clean) }
            _bannerMessage.value = "নাম পরিবর্তন করা হয়েছে।"
        } else {
            viewModelScope.launch {
                val result = repository.updateProfileDetails(currentUserId, clean, null)
                result.onSuccess {
                    _bannerMessage.value = "নাম পরিবর্তন করা হয়েছে।"
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "নাম পরিবর্তন করা যায়নি।"
                }
            }
        }
    }

    fun updateInstitution(newValue: String) {
        val clean = newValue.trim().take(80)
        if (repository == null) {
            prefs?.edit()?.putString(KEY_GUEST_INSTITUTION, clean)?.apply()
            localProfile.update { it.copy(institution = clean.ifBlank { null }) }
            _bannerMessage.value = "প্রতিষ্ঠানের নাম সেভ হয়েছে।"
        } else {
            viewModelScope.launch {
                val result = repository.updateProfileDetails(currentUserId, null, null, clean)
                result.onSuccess {
                    _bannerMessage.value = "প্রতিষ্ঠানের নাম সেভ হয়েছে।"
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "প্রতিষ্ঠানের নাম সেভ করা যায়নি।"
                }
            }
        }
    }

    fun updateAvatar(avatarId: String) {
        val clean = avatarId.trim()
        if (clean.isEmpty()) return
        if (repository == null) {
            prefs?.edit()?.putString(KEY_GUEST_AVATAR, clean)?.apply()
            localProfile.update { it.copy(avatarId = clean) }
            _bannerMessage.value = "অ্যাভাটার পরিবর্তন করা হয়েছে।"
        } else {
            viewModelScope.launch {
                val result = repository.updateProfileDetails(currentUserId, null, clean)
                result.onSuccess {
                    _bannerMessage.value = "অ্যাভাটার পরিবর্তন করা হয়েছে।"
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "অ্যাভাটার পরিবর্তন করা যায়নি।"
                }
            }
        }
    }

    fun openUserProfile(entry: LeaderboardEntry) {
        viewedUserJob?.cancel()
        _viewedUser.value = entry
        if (entry.isCurrentUser) {
            _viewedUserProgress.value = subjectProgressState.value
            return
        }
        if (repository == null) {
            _viewedUserProgress.value = UiState.Success(emptyList())
            return
        }
        _viewedUserProgress.value = UiState.Loading
        viewedUserJob = viewModelScope.launch {
            val result = repository.fetchSubjectProgressOf(entry.userId)
            result.onSuccess { list ->
                _viewedUserProgress.value = UiState.Success(list)
            }.onFailure { err ->
                _viewedUserProgress.value = UiState.Error(err.localizedMessage ?: "প্রোগ্রেস লোড করা যায়নি।")
            }
        }
    }

    fun closeUserProfile() {
        viewedUserJob?.cancel()
        _viewedUser.value = null
    }

    fun postUpdate(
        title: String,
        body: String,
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null || !isAdminUser) {
            _bannerMessage.value = "শুধুমাত্র অ্যাডমিন আপডেট দিতে পারবেন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.postUpdate(title, body, currentName())
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = "আপডেট প্রকাশ করা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "আপডেট প্রকাশ করা যায়নি।"
            }
        }
    }

    fun sendPushToAll(
        title: String,
        body: String,
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null || !isAdminUser) {
            _bannerMessage.value = "শুধুমাত্র অ্যাডমিন নোটিফিকেশন পাঠাতে পারবেন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.sendPushBroadcast(title, body)
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = "নোটিফিকেশন সবার কাছে পাঠানো হচ্ছে।"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "নোটিফিকেশন পাঠানো যায়নি।"
            }
        }
    }

    fun deleteUpdate(updateId: String) {
        if (repository == null || !isAdminUser) return
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.deleteUpdate(updateId)
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = "আপডেট মুছে ফেলা হয়েছে।"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "আপডেট মুছে ফেলা যায়নি।"
            }
        }
    }

    private fun filterPracticeQuestions(
        subjectId: String,
        difficulty: Difficulty?,
        mode: PracticeMode,
        pool: List<McqQuestion>,
        chapterIds: Set<String> = emptySet(),
    ): List<McqQuestion> {
        val currentBookmarks = (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        val bookmarkedIds = currentBookmarks.filter { it.bookmarked }.map { it.questionId }.toSet()
        val missedIds = currentBookmarks.filter { it.missed }.map { it.questionId }.toSet()

        return QuestionBank.questionsForSubject(
            subjectId = subjectId,
            studyClass = activeClass.value,
            studyGroup = activeGroup.value,
            pool = pool,
            chapterIds = chapterIds,
        ).filter { q ->
            val diffOk = difficulty == null || q.difficulty == difficulty
            val modeOk = when (mode) {
                PracticeMode.ALL -> true
                PracticeMode.BOOKMARKS -> q.id in bookmarkedIds
                PracticeMode.MISTAKES -> q.id in missedIds
            }
            diffOk && modeOk
        }
    }

    /** How many questions a practice session with these filters could contain (used by the question-count picker). */
    fun availablePracticeCount(
        subjectId: String,
        difficulty: Difficulty?,
        mode: PracticeMode,
        chapterIds: Set<String> = emptySet(),
    ): Int {
        val matching = filterPracticeQuestions(subjectId, difficulty, mode, mergedQuestions.value, chapterIds)
        // Bookmarks / mistakes are deliberate re-practice, so only the normal mode prefers unattempted questions.
        return if (mode == PracticeMode.ALL) SeenQuestions.availableCount(matching, attemptedQuestionIds()) else matching.size
    }

    /** The question count chosen last time: null = never chosen, [PracticeLimits.REMEMBERED_ALL] = all. */
    fun rememberedPracticeCount(): Int? =
        prefs?.takeIf { it.contains(KEY_PRACTICE_COUNT) }?.getInt(KEY_PRACTICE_COUNT, PracticeLimits.REMEMBERED_ALL)

    fun rememberPracticeCount(count: Int?) {
        prefs?.edit()?.putInt(KEY_PRACTICE_COUNT, count ?: PracticeLimits.REMEMBERED_ALL)?.apply()
    }

    /**
     * Opens a practice session. [questionLimit] = how many questions to practise (a random sample of the
     * matching ones); null = all of them. When not given, a session that is already open keeps its own limit,
     * so changing the difficulty / mode filter or tapping "again" does not forget the chosen count.
     */
    fun startPractice(
        subjectId: String = _practiceState.value.subjectFilter,
        difficulty: Difficulty? = _practiceState.value.difficultyFilter,
        mode: PracticeMode = _practiceState.value.mode,
        pool: List<McqQuestion> = mergedQuestions.value,
        started: Boolean = true,
        questionLimit: Int? = _practiceState.value.takeIf { it.started }?.questionLimit,
        // Chapters survive a difficulty / mode change inside an open session of the same subject only;
        // a brand-new session starts from whatever the caller passes (normally the student's marked chapters).
        chapterIds: Set<String> = _practiceState.value
            .takeIf { it.started && it.subjectFilter == subjectId }?.chapterFilter.orEmpty(),
    ) {
        val effectiveChapters = Curriculum.normalize(subjectId, chapterIds).takeIf { started }.orEmpty()
        val filtered = filterPracticeQuestions(subjectId, difficulty, mode, pool, effectiveChapters)
        // Practice is always a fixed-size session (custom counts exist only in mock tests); [questionLimit] is kept
        // in the signature for existing callers but no longer changes the size.
        val effectiveLimit = PracticeLimits.SESSION_SIZE.takeIf { started }
        val sessionQuestions = if (started && mode == PracticeMode.ALL) {
            val pick = SeenQuestions.pick(filtered, attemptedQuestionIds(), effectiveLimit)
            if (pick.recycledCount > 0) {
                _bannerMessage.value = if (pick.freshCount == 0) {
                    "এই অংশের সব প্রশ্ন আগে করা হয়েছে — তাই এলোমেলোভাবে আবার দেওয়া হচ্ছে।"
                } else {
                    "নতুন প্রশ্ন কম ছিল — বাকিগুলো আগে করা প্রশ্ন থেকে নেওয়া হয়েছে।"
                }
            }
            pick.questions
        } else {
            PracticeLimits.sample(filtered, effectiveLimit)
        }

        _practiceState.value = PracticeSessionState(
            subjectFilter = subjectId,
            difficultyFilter = difficulty,
            mode = mode,
            questions = sessionQuestions,
            currentIndex = 0,
            selectedOption = null,
            sessionAnswered = 0,
            sessionCorrect = 0,
            sessionXpEarned = 0,
            sessionFinished = false,
            started = started,
            questionLimit = effectiveLimit,
            chapterFilter = effectiveChapters,
        )
    }

    /** Leaves the current practice session and returns to the subject picker. */
    fun exitPractice() {
        startPractice(subjectId = "all", difficulty = null, mode = PracticeMode.ALL, started = false)
    }

    fun dismissBadgeCelebration() {
        prefs?.edit()?.putBoolean(KEY_BADGE_CELEBRATED_PREFIX + currentUserId, true)?.apply()
        _dismissedBadgeCelebration.value = true
    }

    fun submitCommunityQuestion(
        questionId: String?,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        chapterId: String = "",
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null) {
            _bannerMessage.value = "প্রশ্ন জমা দিতে এবং XP অর্জন করতে Google দিয়ে সাইন-ইন করুন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.submitCommunityQuestion(
                questionId = questionId,
                authorName = currentName(),
                subjectId = subjectId,
                topic = topic,
                difficulty = difficulty,
                questionText = questionText,
                options = options,
                correctIndex = correctIndex,
                explanation = explanation,
                targetClasses = targetClasses,
                targetGroups = targetGroups,
                chapterId = chapterId,
            )
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = if (questionId == null) {
                    "আপনার প্রশ্নটি জমা হয়েছে এবং অ্যাডমিন অনুমোদনের অপেক্ষায় রয়েছে।"
                } else {
                    "জমা দেওয়া প্রশ্নটি আপডেট করা হয়েছে।"
                }
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন জমা দেওয়া যায়নি।"
            }
        }
    }

    fun approvePendingQuestion(
        questionId: String,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        chapterId: String = "",
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null || !isAdminUser) {
            _bannerMessage.value = "শুধুমাত্র অ্যাডমিন প্রশ্ন অনুমোদন করতে পারবেন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.approvePendingQuestion(
                questionId = questionId,
                subjectId = subjectId,
                topic = topic,
                difficulty = difficulty,
                questionText = questionText,
                options = options,
                correctIndex = correctIndex,
                explanation = explanation,
                targetClasses = targetClasses,
                targetGroups = targetGroups,
                chapterId = chapterId,
            )
            _isQuestionActionBusy.value = false
            result.onSuccess { outcome ->
                _bannerMessage.value = buildString {
                    append("প্রশ্নটি অনুমোদিত হয়ে লাইভ হয়েছে!")
                    if (outcome.awardedXp > 0L) {
                        append(" লেখক +${outcome.awardedXp} XP পেয়েছেন।")
                    }
                    if (outcome.unlockedQuizCreatorBadge) {
                        append(" 'Quiz Creator' ব্যাজ আনলক হয়েছে!")
                    }
                }
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন অনুমোদন ব্যর্থ হয়েছে।"
            }
        }
    }

    fun rejectPendingQuestion(
        questionId: String,
        reason: String,
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null || !isAdminUser) {
            _bannerMessage.value = "শুধুমাত্র অ্যাডমিন প্রশ্ন প্রত্যাখ্যান করতে পারবেন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.rejectPendingQuestion(questionId, reason)
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = "প্রশ্নটি প্রত্যাখ্যান করা হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন প্রত্যাখ্যান করা যায়নি।"
            }
        }
    }

    fun saveCloudQuestion(
        questionId: String?,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        publishGlobally: Boolean,
        chapterId: String = "",
        onSuccess: () -> Unit = {},
    ) {
        if (repository == null) {
            _bannerMessage.value = "Firebase-এ প্রশ্ন সেভ করতে Google দিয়ে সাইন-ইন করুন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.saveQuestion(
                questionId = questionId,
                authorName = currentName(),
                subjectId = subjectId,
                topic = topic,
                difficulty = difficulty,
                questionText = questionText,
                options = options,
                correctIndex = correctIndex,
                explanation = explanation,
                targetClasses = targetClasses,
                targetGroups = targetGroups,
                publishGlobally = publishGlobally,
                chapterId = chapterId,
            )
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = if (questionId == null) "নতুন প্রশ্ন Firebase-এ যোগ হয়েছে!" else "প্রশ্নটি Firebase-এ আপডেট হয়েছে!"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন সেভ করা যায়নি।"
            }
        }
    }

    fun deleteCloudQuestion(questionId: String) {
        if (repository == null) return
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.deleteQuestion(questionId)
            _isQuestionActionBusy.value = false
            result.onSuccess {
                _bannerMessage.value = "Firebase থেকে প্রশ্নটি মুছে ফেলা হয়েছে।"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন মুছে ফেলা যায়নি।"
            }
        }
    }

    fun seedBuiltInQuestionsToFirebase() {
        if (repository == null) {
            _bannerMessage.value = "Firebase-এ আপলোড করতে Google দিয়ে সাইন-ইন করুন।"
            return
        }
        viewModelScope.launch {
            _isQuestionActionBusy.value = true
            val result = repository.seedBuiltInQuestionsToFirebase(QuestionBank.allQuestions)
            _isQuestionActionBusy.value = false
            result.onSuccess { uploadedCount ->
                _bannerMessage.value = if (uploadedCount > 0) {
                    "$uploadedCount টি ডিফল্ট প্রশ্ন Firebase-এ আপলোড হয়েছে! এখন Console থেকেও এডিট করতে পারবেন।"
                } else {
                    "সব ডিফল্ট প্রশ্ন আগেই Firebase-এ সিঙ্ক করা আছে।"
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "প্রশ্ন আপলোড ব্যর্থ হয়েছে।"
            }
        }
    }

    fun selectPracticeOption(optionIndex: Int) {
        val state = _practiceState.value
        val question = state.questions.getOrNull(state.currentIndex) ?: return
        if (state.selectedOption != null) return

        val isCorrect = optionIndex == question.correctIndex
        // Counted in quarter-XP (right = 4 = 1 XP, wrong = 1 = 0.25 XP); shown via XpRules.formatQuarters.
        val xpQuarters = XpRules.quartersFor(isCorrect).toInt()
        markPracticeSeen(question.id)
        _practiceState.update {
            it.copy(
                selectedOption = optionIndex,
                sessionAnswered = it.sessionAnswered + 1,
                sessionCorrect = it.sessionCorrect + if (isCorrect) 1 else 0,
                sessionXpEarned = it.sessionXpEarned + xpQuarters,
            )
        }

        if (repository == null) {
            recordLocalPracticeAnswer(question, isCorrect, xpQuarters.toLong())
        } else {
            viewModelScope.launch {
                val result = repository.recordPracticeAnswer(
                    userId = currentUserId,
                    question = question,
                    isCorrect = isCorrect,
                    fallbackDisplayName = currentName(),
                )
                result.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not sync practice answer"
                }
            }
        }
    }

    fun nextPracticeQuestion() {
        _practiceState.update { state ->
            if (state.currentIndex + 1 >= state.questions.size) {
                state.copy(sessionFinished = true)
            } else {
                state.copy(
                    currentIndex = state.currentIndex + 1,
                    selectedOption = null,
                )
            }
        }
    }

    fun toggleBookmark(question: McqQuestion) {
        if (repository == null) {
            localBookmarks.update { list ->
                val existing = list.firstOrNull { it.questionId == question.id }
                if (existing == null) {
                    list + QuestionBookmark(
                        questionId = question.id,
                        subjectId = question.subjectId,
                        bookmarked = true,
                        missed = false,
                        wrongCount = 0L,
                    )
                } else {
                    list.map {
                        if (it.questionId == question.id) it.copy(bookmarked = !it.bookmarked) else it
                    }
                }
            }
        } else {
            viewModelScope.launch {
                val result = repository.toggleBookmark(
                    userId = currentUserId,
                    questionId = question.id,
                    subjectId = question.subjectId,
                )
                result.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to update bookmark"
                }
            }
        }
    }

    fun updateDailyGoal(goal: Int) {
        val bounded = goal.coerceIn(5, 200)
        if (repository == null) {
            localProfile.update { it.copy(dailyGoal = bounded.toLong()) }
            _bannerMessage.value = "Daily goal updated to $bounded MCQs"
        } else {
            viewModelScope.launch {
                val result = repository.updateDailyGoal(currentUserId, bounded)
                result.onSuccess {
                    _bannerMessage.value = "Daily goal updated to $bounded MCQs"
                }.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to update daily goal"
                }
            }
        }
    }

    fun startMockTemplate(template: MockExamTemplate) {
        startMockWithMastery(
            examIdFor = { template.id },
            title = template.title,
            subjectId = template.subjectId,
            requestedCount = template.questionCount,
            durationMinutes = template.durationMinutes,
            negativeMarking = template.negativeMarking,
        )
    }

    fun startCustomMock(
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        chapterIds: Set<String> = emptySet(),
    ) {
        val subjectLabel = QuestionBank.subjectById(subjectId, activeClass.value, activeGroup.value).name
        val chapters = Curriculum.normalize(subjectId, chapterIds)
        val chapterKey = Curriculum.selectionKey(chapters)
        // Without chapters the id and title are exactly what they have always been, so the student's
        // earlier attempts and "answered correctly" history for this exam keep working.
        startMockWithMastery(
            examIdFor = { builtCount ->
                if (chapterKey.isEmpty()) "custom_${subjectId}_$builtCount" else "custom_${subjectId}_ch${chapterKey}_$builtCount"
            },
            title = if (chapters.isEmpty()) "$subjectLabel মক টেস্ট" else "$subjectLabel · ${Curriculum.describe(chapters)} মক টেস্ট",
            subjectId = subjectId,
            requestedCount = questionCount,
            durationMinutes = durationMinutes,
            negativeMarking = negativeMarking,
            chapterIds = chapters,
        )
    }

    /**
     * Builds an exam from the questions the student has NOT yet answered correctly in earlier attempts
     * of the same exam. When nothing is left, asks whether to reset and practise everything again.
     */
    private fun startMockWithMastery(
        examIdFor: (builtCount: Int) -> String,
        title: String,
        subjectId: String,
        requestedCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        chapterIds: Set<String> = emptySet(),
    ) {
        val cls = activeClass.value
        val grp = activeGroup.value
        val fullPool = mergedQuestions.value
        val examKey = MockMastery.examKey(examIdFor(requestedCount))

        val allForSubject = QuestionBank.questionsForSubject(subjectId, cls, grp, fullPool, chapterIds)
        val correctById = fullPool.associate { it.id to it.correctIndex }
        val mastered = currentMasteryContext().masteredIds(examKey) { correctById[it] }
        val available = allForSubject.filter { it.id !in mastered }

        if (allForSubject.isNotEmpty() && available.isEmpty()) {
            pendingMasteryRestart = {
                startMockWithMastery(examIdFor, title, subjectId, requestedCount, durationMinutes, negativeMarking, chapterIds)
            }
            _masteryPrompt.value = MasteryPrompt(
                examKey = examKey,
                examTitle = title,
                totalQuestions = allForSubject.size,
            )
            return
        }

        // Questions attempted in earlier exams or in Practice are served last; fresh ones come first.
        val questions = SeenQuestions.pick(
            candidates = available,
            seen = attemptedQuestionIds(),
            limit = requestedCount.coerceIn(1, available.size.coerceAtLeast(1)),
        ).questions
        if (questions.isNotEmpty() && questions.size < requestedCount && mastered.isNotEmpty()) {
            _bannerMessage.value =
                "আগে সঠিক উত্তর দেওয়া প্রশ্ন বাদ দেওয়া হয়েছে — এবার ${questions.size} টি প্রশ্ন বাকি আছে।"
        }
        launchMockSession(
            examId = examIdFor(questions.size),
            title = title,
            subjectId = subjectId,
            questions = questions,
            durationMinutes = durationMinutes,
            negativeMarking = negativeMarking,
        )
    }

    /** "Reset" pressed in the "all answered correctly" dialog: clear the exam's progress and start it again. */
    fun confirmMasteryReset() {
        val prompt = _masteryPrompt.value ?: return
        val restart = pendingMasteryRestart
        _masteryPrompt.value = null
        pendingMasteryRestart = null
        resetExamProgress(prompt.examKey, thenStart = restart)
    }

    fun dismissMasteryPrompt() {
        _masteryPrompt.value = null
        pendingMasteryRestart = null
    }

    /**
     * Forgets which questions of [examKey] were answered correctly so they can all be practised again.
     * Earlier attempts and their scores are kept untouched.
     */
    fun resetExamProgress(examKey: String, thenStart: (() -> Unit)? = null) {
        // The newest attempt's own (server) timestamp is used as the cut-off: it is immune to a wrong
        // device clock, and any attempt made afterwards is newer by definition.
        val floor = MockMastery.latestAttemptMillis(examKey, currentMasteryContext().history)
        localExamResets.update { it + (examKey to maxOf(floor, it[examKey] ?: 0L)) }
        if (repository != null) {
            viewModelScope.launch {
                repository.resetExamProgress(currentUserId, examKey).onFailure {
                    _bannerMessage.value = "রিসেট ক্লাউডে সংরক্ষণ করা যায়নি — শুধু এই সেশনে কার্যকর থাকবে।"
                }
            }
        }
        thenStart?.invoke()
    }

    private fun launchMockSession(
        examId: String,
        title: String,
        subjectId: String,
        questions: List<McqQuestion>,
        durationMinutes: Int,
        negativeMarking: Boolean,
    ) {
        if (questions.isEmpty()) {
            _bannerMessage.value = "No questions available for this mock configuration."
            return
        }
        val totalSeconds = (durationMinutes * 60).coerceAtLeast(60)
        _activeMock.value = MockSessionState(
            examId = examId,
            examTitle = title,
            subjectId = subjectId,
            questions = questions,
            selectedOptions = List(questions.size) { -1 },
            markedForReview = emptySet(),
            currentIndex = 0,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds,
            negativeMarking = negativeMarking,
        )
        startCountdownTimer()
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _activeMock.value ?: break
                if (current.isSubmitting) break
                val nextRemaining = current.remainingSeconds - 1
                if (nextRemaining <= 0) {
                    _activeMock.update { it?.copy(remainingSeconds = 0) }
                    submitActiveMock()
                    break
                } else {
                    _activeMock.update { it?.copy(remainingSeconds = nextRemaining) }
                }
            }
        }
    }

    fun selectMockOption(optionIndex: Int) {
        _activeMock.update { session ->
            if (session == null || session.isSubmitting) return@update session
            val updated = session.selectedOptions.toMutableList()
            updated[session.currentIndex] =
                if (updated[session.currentIndex] == optionIndex) -1 else optionIndex
            session.copy(selectedOptions = updated)
        }
    }

    fun jumpToMockQuestion(index: Int) {
        _activeMock.update { session ->
            if (session == null) return@update null
            val bounded = index.coerceIn(0, session.questions.lastIndex)
            session.copy(currentIndex = bounded)
        }
    }

    fun toggleMarkForReview() {
        _activeMock.update { session ->
            if (session == null) return@update null
            val idx = session.currentIndex
            val nextSet = if (idx in session.markedForReview) {
                session.markedForReview - idx
            } else {
                session.markedForReview + idx
            }
            session.copy(markedForReview = nextSet)
        }
    }

    fun abandonActiveMock() {
        timerJob?.cancel()
        _activeMock.value = null
    }

    fun submitActiveMock(onSubmitted: () -> Unit = {}) {
        val session = _activeMock.value ?: return
        if (session.isSubmitting) return

        timerJob?.cancel()
        _activeMock.update { it?.copy(isSubmitting = true) }

        val elapsed = (session.totalSeconds - session.remainingSeconds).coerceAtLeast(1).toLong()
        if (repository == null) {
            val savedAttempt = submitLocalMockAttempt(session, elapsed)
            _latestMockResult.value = MockResultReview(
                attempt = savedAttempt,
                questions = session.questions,
            )
            _activeMock.value = null
            onSubmitted()
        } else {
            viewModelScope.launch {
                val result = repository.submitMockAttempt(
                    userId = currentUserId,
                    examId = session.examId,
                    examTitle = session.examTitle,
                    subjectId = session.subjectId,
                    questions = session.questions,
                    selectedOptions = session.selectedOptions,
                    negativeMarking = session.negativeMarking,
                    durationSeconds = elapsed,
                    fallbackDisplayName = currentName(),
                )
                result.onSuccess { savedAttempt ->
                    _latestMockResult.value = MockResultReview(
                        attempt = savedAttempt,
                        questions = session.questions,
                    )
                    _activeMock.value = null
                    onSubmitted()
                }.onFailure { err ->
                    _activeMock.update { it?.copy(isSubmitting = false) }
                    _bannerMessage.value = err.localizedMessage ?: "Failed to submit mock test"
                }
            }
        }
    }

    fun openAttemptReview(attempt: MockAttempt) {
        val pool = mergedQuestions.value
        val resolvedQuestions = attempt.questionIds.mapNotNull { QuestionBank.questionById(it, pool) }
        _latestMockResult.value = MockResultReview(
            attempt = attempt,
            questions = resolvedQuestions,
        )
    }

    fun deleteMockAttempt(attemptId: String) {
        if (repository == null) {
            localMockAttempts.update { list -> list.filterNot { it.id == attemptId } }
        } else {
            viewModelScope.launch {
                val result = repository.deleteMockAttempt(currentUserId, attemptId)
                result.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not delete mock attempt"
                }
            }
        }
    }

    // ------------------------------------------------------------------ Knowledge Run (3-lane study runner)
    // The run itself is played on one screen; the ViewModel only supplies questions, applies the daily XP cap and
    // writes the finished run to the profile (one write per run, not per gate).

    private val _knowledgeRunStats = MutableStateFlow(loadKnowledgeRunStats())
    val knowledgeRunStats: StateFlow<RunLifetimeStats> = _knowledgeRunStats.asStateFlow()

    private fun runDayKey(): String = KnowledgeRunXp.dayKey(currentUserId, todayIsoLocal())

    private fun loadKnowledgeRunStats(): RunLifetimeStats = RunLifetimeStats(
        bestScore = prefs?.getInt("$KEY_RUN_BEST_PREFIX$currentUserId", 0) ?: 0,
        totalCoins = prefs?.getLong("$KEY_RUN_COINS_PREFIX$currentUserId", 0L) ?: 0L,
        xpTodayQuarters = prefs?.getLong(runDayKey(), 0L) ?: 0L,
    )

    /** Re-reads the stats (the day may have changed since the app was opened - the daily cap starts over). */
    fun refreshKnowledgeRunStats() {
        _knowledgeRunStats.value = loadKnowledgeRunStats()
    }

    /** Subjects offered for a category on the setup screen (General Knowledge has no sub-list: it is one pool). */
    fun knowledgeRunSubjects(category: RunCategory): List<SubjectInfo> =
        if (category.isGeneralKnowledge) emptyList()
        else QuestionBank.subjectsForHome(category.studyClass, category.studyGroup)

    /** The questions a run could use for a category and subject ("all" = a mix of the whole category). */
    fun knowledgeRunQuestions(category: RunCategory, subjectId: String): List<McqQuestion> {
        val pool = mergedQuestions.value
        if (category.isGeneralKnowledge) {
            val gk = listOf(StudyClass.HSC, StudyClass.ADMISSION).flatMap { cls ->
                QuestionBank.questionsForSubject("gk", cls, StudyGroup.HUMANITIES, pool)
            }
            val bcs = RunCategory.bcsGkSubjectIds.flatMap { id ->
                QuestionBank.questionsForSubject(id, StudyClass.BCS, StudyGroup.SCIENCE, pool)
            }
            return (gk + bcs).distinctBy { it.id }
        }
        return QuestionBank.questionsForSubject(subjectId, category.studyClass, category.studyGroup, pool)
    }

    /**
     * Applies the daily cap to a finished run and adds the result to the profile: XP (capped), answers (they feed
     * the Daily Study Goal and the "correct answers" milestones), per-subject progress, the study-day streak and
     * the missed questions. Call exactly once per run. Returns what was actually awarded, for the summary screen.
     */
    fun finishKnowledgeRun(result: RunResult): RunXpSettlement {
        val earnedBefore = prefs?.getLong(runDayKey(), 0L) ?: 0L
        val settlement = KnowledgeRunXp.settle(result.xp, earnedBefore)

        // Remembered right away, so a second run started immediately already sees the new daily total.
        prefs?.edit()
            ?.putLong(runDayKey(), settlement.earnedTodayAfterQuarters)
            ?.putInt("$KEY_RUN_BEST_PREFIX$currentUserId", maxOf(_knowledgeRunStats.value.bestScore, result.score))
            ?.putLong("$KEY_RUN_COINS_PREFIX$currentUserId", _knowledgeRunStats.value.totalCoins + result.coins)
            ?.apply()
        _knowledgeRunStats.value = loadKnowledgeRunStats()

        if (result.answered > 0 || settlement.awardedQuarters > 0L) {
            val byId = mergedQuestions.value.associateBy { it.id }
            val missed = result.misses.mapNotNull { byId[it.question.id] }
            if (repository == null) {
                recordLocalGameRun(settlement.awardedQuarters, result.answered, result.correct, result.perSubject, missed)
            } else {
                viewModelScope.launch {
                    repository.recordGameRun(
                        userId = currentUserId,
                        xpQuarters = settlement.awardedQuarters,
                        answered = result.answered,
                        correct = result.correct,
                        perSubject = result.perSubject,
                        missedQuestions = missed,
                        fallbackDisplayName = currentName(),
                    ).onFailure {
                        _bannerMessage.value = it.localizedMessage ?: "Could not save your Knowledge Run"
                    }
                }
            }
        }
        return settlement
    }

    // ------------------------------------------------------------------ Spot the Impostor (deduction game)
    // Rounds are built from the same question bank as everything else. The game XP counts against the SAME daily
    // cap as Knowledge Run (one shared preference key), and the finished game is written to the profile once.

    private val _impostorStats = MutableStateFlow(loadImpostorStats())
    val impostorStats: StateFlow<ImpostorLifetimeStats> = _impostorStats.asStateFlow()

    private fun loadImpostorStats(): ImpostorLifetimeStats = ImpostorLifetimeStats(
        characterId = prefs?.getString("$KEY_IMP_CHAR_PREFIX$currentUserId", null).orEmpty(),
        peakXp = prefs?.getLong("$KEY_IMP_PEAK_XP_PREFIX$currentUserId", 0L) ?: 0L,
        bestScore = prefs?.getInt("$KEY_IMP_BEST_PREFIX$currentUserId", 0) ?: 0,
        totalCoins = prefs?.getLong("$KEY_IMP_COINS_PREFIX$currentUserId", 0L) ?: 0L,
        xpTodayQuarters = prefs?.getLong(ImpostorXp.dayKey(currentUserId, todayIsoLocal()), 0L) ?: 0L,
    )

    /** Records the highest XP seen so characters unlocked in a past month stay unlocked after the monthly XP reset. */
    fun noteImpostorXp(xp: Long) {
        if (xp <= _impostorStats.value.peakXp) return
        prefs?.edit()?.putLong("$KEY_IMP_PEAK_XP_PREFIX$currentUserId", xp)?.apply()
        _impostorStats.value = loadImpostorStats()
    }

    /** Remembers which unlocked character the student wants to play as. */
    fun setImpostorCharacter(id: String) {
        prefs?.edit()?.putString("$KEY_IMP_CHAR_PREFIX$currentUserId", id)?.apply()
        _impostorStats.value = loadImpostorStats()
    }

    /** Re-reads the stats (the day may have changed since the app was opened - the daily cap starts over). */
    fun refreshImpostorStats() {
        _impostorStats.value = loadImpostorStats()
    }

    /**
     * Applies the shared daily game-XP cap to a finished game and adds the result to the profile: XP (capped),
     * answers (they feed the Daily Study Goal and the answer milestones), per-subject progress, the study-day streak
     * and the missed statements' source questions. Call exactly once per game.
     */
    fun finishSpotImpostor(result: ImpostorResult): ImpostorXpSettlement {
        val dayKey = ImpostorXp.dayKey(currentUserId, todayIsoLocal())
        val earnedBefore = prefs?.getLong(dayKey, 0L) ?: 0L
        val settlement = ImpostorXp.settle(result.xp, earnedBefore)

        prefs?.edit()
            ?.putLong(dayKey, settlement.earnedTodayAfterQuarters)
            ?.putInt("$KEY_IMP_BEST_PREFIX$currentUserId", maxOf(_impostorStats.value.bestScore, result.score))
            ?.putLong("$KEY_IMP_COINS_PREFIX$currentUserId", _impostorStats.value.totalCoins + result.netCoins)
            ?.apply()
        _impostorStats.value = loadImpostorStats()
        // Knowledge Run shows the same daily total, so keep its copy fresh too.
        refreshKnowledgeRunStats()

        if (result.answered > 0 || settlement.awardedQuarters > 0L) {
            val byId = mergedQuestions.value.associateBy { it.id }
            val missed = result.misses
                .filter { it.result != com.example.model.RoundResult.SKIPPED }
                .mapNotNull { byId[it.round.impostorQuestionId] }
            if (repository == null) {
                recordLocalGameRun(settlement.awardedQuarters, result.answered, result.caught, result.perSubject, missed)
            } else {
                viewModelScope.launch {
                    repository.recordGameRun(
                        userId = currentUserId,
                        xpQuarters = settlement.awardedQuarters,
                        answered = result.answered,
                        correct = result.caught,
                        perSubject = result.perSubject,
                        missedQuestions = missed,
                        fallbackDisplayName = currentName(),
                    ).onFailure {
                        _bannerMessage.value = it.localizedMessage ?: "Could not save your Spot the Impostor game"
                    }
                }
            }
        }
        return settlement
    }

    /** Guest path of [finishKnowledgeRun]: the same updates as a practice answer, applied to the local profile. */
    private fun recordLocalGameRun(
        xpQuarters: Long,
        answered: Int,
        correct: Int,
        perSubject: Map<String, Pair<Int, Int>>,
        missed: List<McqQuestion>,
    ) {
        recordLocalStudyDay()
        localProfile.update { profile ->
            val total = XpRules.add(profile.xp, profile.xpFrac.toInt(), xpQuarters)
            profile.copy(
                xp = total.xp,
                xpFrac = total.frac.toLong(),
                totalAnswered = profile.totalAnswered + answered,
                totalCorrect = profile.totalCorrect + correct,
            )
        }
        localSubjectProgress.update { list ->
            val bySubject = list.associateBy { it.subjectId }.toMutableMap()
            perSubject.forEach { (subjectId, counts) ->
                val old = bySubject[subjectId] ?: SubjectProgress(subjectId = subjectId)
                bySubject[subjectId] = old.copy(
                    answered = old.answered + counts.first,
                    correct = old.correct + counts.second,
                )
            }
            bySubject.values.toList()
        }
        localBookmarks.update { list ->
            var out = list
            missed.distinctBy { it.id }.forEach { q ->
                out = if (out.any { it.questionId == q.id }) {
                    out.map { if (it.questionId == q.id) it.copy(missed = true, wrongCount = it.wrongCount + 1L) else it }
                } else {
                    out + QuestionBookmark(
                        questionId = q.id,
                        subjectId = q.subjectId,
                        bookmarked = false,
                        missed = true,
                        wrongCount = 1L,
                    )
                }
            }
            out
        }
    }

    private fun recordLocalPracticeAnswer(question: McqQuestion, isCorrect: Boolean, xpQuarters: Long) {
        val correctDelta = if (isCorrect) 1L else 0L
        val xpGain = XpRules.subjectXpFor(if (isCorrect) 1 else 0)
        recordLocalStudyDay()
        localProfile.update { profile ->
            val total = XpRules.add(profile.xp, profile.xpFrac.toInt(), xpQuarters)
            profile.copy(
                xp = total.xp,
                xpFrac = total.frac.toLong(),
                totalAnswered = profile.totalAnswered + 1L,
                totalCorrect = profile.totalCorrect + correctDelta,
            )
        }
        localSubjectProgress.update { list ->
            val existing = list.firstOrNull { it.subjectId == question.subjectId }
            if (existing == null) {
                list + SubjectProgress(
                    subjectId = question.subjectId,
                    answered = 1L,
                    correct = correctDelta,
                    xp = xpGain,
                )
            } else {
                list.map {
                    if (it.subjectId == question.subjectId) {
                        it.copy(
                            answered = it.answered + 1L,
                            correct = it.correct + correctDelta,
                            xp = it.xp + xpGain,
                        )
                    } else it
                }
            }
        }
        localBookmarks.update { list ->
            val existing = list.firstOrNull { it.questionId == question.id }
            if (!isCorrect) {
                if (existing == null) {
                    list + QuestionBookmark(
                        questionId = question.id,
                        subjectId = question.subjectId,
                        bookmarked = false,
                        missed = true,
                        wrongCount = 1L,
                    )
                } else {
                    list.map {
                        if (it.questionId == question.id) {
                            it.copy(missed = true, wrongCount = it.wrongCount + 1L)
                        } else it
                    }
                }
            } else if (existing != null && existing.missed) {
                list.map { if (it.questionId == question.id) it.copy(missed = false) else it }
            } else {
                list
            }
        }
    }

    private fun submitLocalMockAttempt(session: MockSessionState, elapsed: Long): MockAttempt {
        var correct = 0
        var wrong = 0
        var skipped = 0
        val subjectBreakdown = mutableMapOf<String, Pair<Int, Int>>()

        session.questions.forEachIndexed { idx, q ->
            val picked = session.selectedOptions[idx]
            val prev = subjectBreakdown[q.subjectId] ?: (0 to 0)
            when {
                picked < 0 -> skipped++
                picked == q.correctIndex -> {
                    correct++
                    subjectBreakdown[q.subjectId] = (prev.first + 1) to (prev.second + 1)
                }
                else -> {
                    wrong++
                    subjectBreakdown[q.subjectId] = (prev.first + 1) to prev.second
                }
            }
        }

        val totalQ = session.questions.size
        val penalty = if (session.negativeMarking) wrong * 0.25 else 0.0
        val netScore = (correct.toDouble() - penalty).coerceIn(-50.0, 100.0)
        val accuracy = ((correct * 100.0) / totalQ).toInt().coerceIn(0, 100)
        val xpQuarters = XpRules.quartersFor(correct, wrong)
        val attempt = MockAttempt(
            id = "guest_${UUID.randomUUID()}",
            examId = session.examId,
            examTitle = session.examTitle,
            subjectId = session.subjectId,
            totalQuestions = totalQ.toLong(),
            correctCount = correct.toLong(),
            wrongCount = wrong.toLong(),
            skippedCount = skipped.toLong(),
            score = netScore,
            maxScore = totalQ.toDouble(),
            negativeMarking = session.negativeMarking,
            durationSeconds = elapsed,
            accuracyPercent = accuracy.toLong(),
            questionIds = session.questions.map { it.id },
            selectedOptions = session.selectedOptions.map { it.toLong() },
            createdAt = Timestamp.now(),
        )

        localMockAttempts.update { listOf(attempt) + it }
        val attempted = (correct + wrong).toLong()
        recordLocalStudyDay()
        localProfile.update { profile ->
            val total = XpRules.add(profile.xp, profile.xpFrac.toInt(), xpQuarters)
            profile.copy(
                xp = total.xp,
                xpFrac = total.frac.toLong(),
                totalAnswered = profile.totalAnswered + attempted,
                totalCorrect = profile.totalCorrect + correct.toLong(),
            )
        }
        localSubjectProgress.update { currentList ->
            val map = currentList.associateBy { it.subjectId }.toMutableMap()
            subjectBreakdown.forEach { (sid, counts) ->
                val (subAns, subCor) = counts
                val subXp = XpRules.subjectXpFor(subCor)
                val prev = map[sid]
                map[sid] = if (prev == null) {
                    SubjectProgress(subjectId = sid, answered = subAns.toLong(), correct = subCor.toLong(), xp = subXp)
                } else {
                    prev.copy(
                        answered = prev.answered + subAns.toLong(),
                        correct = prev.correct + subCor.toLong(),
                        xp = prev.xp + subXp,
                    )
                }
            }
            map.values.toList()
        }
        return attempt
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private fun unwrapFirestoreErrorOrThrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "TestoViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val LEADERBOARD_LIMIT = 100L
        const val SEASON_CHECK_MILLIS = 15_000L
        const val KEY_GUEST_CLASS = "guest_selected_class"
        const val KEY_ONBOARDED_CLASS_PREFIX = "onboarded_class_"
        const val KEY_ONBOARDED_GROUP_PREFIX = "onboarded_group_"
        const val KEY_GUEST_GROUP = "guest_selected_group"
        const val KEY_GUEST_NAME = "guest_display_name"
        const val KEY_GUEST_AVATAR = "guest_avatar_id"
        const val KEY_GUEST_INSTITUTION = "guest_institution"
        const val KEY_BADGE_CELEBRATED_PREFIX = "quiz_creator_celebrated_"
        const val KEY_PRACTICE_COUNT = "practice_question_count"
        const val KEY_RUN_BEST_PREFIX = "kr_best_"
        const val KEY_RUN_COINS_PREFIX = "kr_coins_"
        const val KEY_IMP_BEST_PREFIX = "si_best_"
        const val KEY_IMP_CHAR_PREFIX = "si_char_"
        const val KEY_IMP_PEAK_XP_PREFIX = "si_peakxp_"
        const val KEY_IMP_COINS_PREFIX = "si_coins_"
        const val KEY_SEEN_QUESTIONS_PREFIX = "seen_question_ids_"
    }
}
