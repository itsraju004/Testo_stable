package com.example.viewmodel

import android.content.SharedPreferences
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.QuestionBank
import com.example.data.TestoRepository
import com.example.model.AppUpdate
import com.example.model.CommunityConfig
import com.example.model.Difficulty
import com.example.model.LeaderboardData
import com.example.model.LeaderboardEntry
import com.example.model.LeaderboardSorter
import com.example.model.McqQuestion
import com.example.model.MockAttempt
import com.example.model.MockExamTemplate
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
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

class TestoViewModel(
    private val repository: TestoRepository?,
    val currentUserId: String,
    private val initialDisplayName: String,
    val isGuest: Boolean = repository == null,
    private val prefs: SharedPreferences? = null,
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

    private val _pendingSelection = MutableStateFlow<Pair<StudyClass, StudyGroup>?>(null)

    private val _isSwitchingClassGroup = MutableStateFlow(false)
    val isSwitchingClassGroup: StateFlow<Boolean> = _isSwitchingClassGroup.asStateFlow()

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
            if (cls != null && grp != null) cls to grp else null
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        run {
            val cls = StudyClass.fromId(initialGuestClass)
            val grp = StudyGroup.fromId(initialGuestGroup)
            if (cls != null && grp != null) cls to grp else null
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

    val leaderboardState: StateFlow<UiState<LeaderboardData>> = combine(
        leaderboardProfilesState,
        profileState,
    ) { lbState, myProfileState ->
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
                )
                val foundMe = ranked.firstOrNull { it.isCurrentUser }
                val fallbackMe = if (foundMe == null && myProfile != null) {
                    LeaderboardEntry(
                        rank = ranked.size + 1,
                        userId = currentUserId,
                        displayName = myProfile.displayName.ifBlank { initialDisplayName },
                        xp = myProfile.xp.coerceAtLeast(0L),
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

    private var timerJob: Job? = null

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
                if (current.sessionAnswered == 0 && !current.sessionFinished) {
                    startPractice(current.subjectFilter, current.difficultyFilter, current.mode, pool, started = current.started)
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

    fun startPractice(
        subjectId: String = _practiceState.value.subjectFilter,
        difficulty: Difficulty? = _practiceState.value.difficultyFilter,
        mode: PracticeMode = _practiceState.value.mode,
        pool: List<McqQuestion> = mergedQuestions.value,
        started: Boolean = true,
    ) {
        val currentBookmarks = (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        val bookmarkedIds = currentBookmarks.filter { it.bookmarked }.map { it.questionId }.toSet()
        val missedIds = currentBookmarks.filter { it.missed }.map { it.questionId }.toSet()

        val filtered = QuestionBank.questionsForSubject(
            subjectId = subjectId,
            studyClass = activeClass.value,
            studyGroup = activeGroup.value,
            pool = pool,
        ).filter { q ->
            val diffOk = difficulty == null || q.difficulty == difficulty
            val modeOk = when (mode) {
                PracticeMode.ALL -> true
                PracticeMode.BOOKMARKS -> q.id in bookmarkedIds
                PracticeMode.MISTAKES -> q.id in missedIds
            }
            diffOk && modeOk
        }

        _practiceState.value = PracticeSessionState(
            subjectFilter = subjectId,
            difficultyFilter = difficulty,
            mode = mode,
            questions = filtered,
            currentIndex = 0,
            selectedOption = null,
            sessionAnswered = 0,
            sessionCorrect = 0,
            sessionXpEarned = 0,
            sessionFinished = false,
            started = started,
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
        val xpGain = if (isCorrect) 15 else 4
        _practiceState.update {
            it.copy(
                selectedOption = optionIndex,
                sessionAnswered = it.sessionAnswered + 1,
                sessionCorrect = it.sessionCorrect + if (isCorrect) 1 else 0,
                sessionXpEarned = it.sessionXpEarned + xpGain,
            )
        }

        if (repository == null) {
            recordLocalPracticeAnswer(question, isCorrect, xpGain.toLong())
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
        val questions = QuestionBank.buildMockQuestions(
            subjectId = template.subjectId,
            count = template.questionCount,
            studyClass = activeClass.value,
            studyGroup = activeGroup.value,
            pool = mergedQuestions.value,
        )
        launchMockSession(
            examId = template.id,
            title = template.title,
            subjectId = template.subjectId,
            questions = questions,
            durationMinutes = template.durationMinutes,
            negativeMarking = template.negativeMarking,
        )
    }

    fun startCustomMock(
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
    ) {
        val cls = activeClass.value
        val grp = activeGroup.value
        val questions = QuestionBank.buildMockQuestions(
            subjectId = subjectId,
            count = questionCount,
            studyClass = cls,
            studyGroup = grp,
            pool = mergedQuestions.value,
        )
        val subjectLabel = QuestionBank.subjectById(subjectId, cls, grp).name
        launchMockSession(
            examId = "custom_${subjectId}_${questions.size}",
            title = "$subjectLabel মক টেস্ট",
            subjectId = subjectId,
            questions = questions,
            durationMinutes = durationMinutes,
            negativeMarking = negativeMarking,
        )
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

    private fun recordLocalPracticeAnswer(question: McqQuestion, isCorrect: Boolean, xpGain: Long) {
        val correctDelta = if (isCorrect) 1L else 0L
        localProfile.update { profile ->
            profile.copy(
                xp = profile.xp + xpGain,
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
        val xpEarned = (correct * 20L + wrong * 5L).coerceAtLeast(10L)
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
        localProfile.update { profile ->
            profile.copy(
                xp = profile.xp + xpEarned,
                totalAnswered = profile.totalAnswered + attempted,
                totalCorrect = profile.totalCorrect + correct.toLong(),
            )
        }
        localSubjectProgress.update { currentList ->
            val map = currentList.associateBy { it.subjectId }.toMutableMap()
            subjectBreakdown.forEach { (sid, counts) ->
                val (subAns, subCor) = counts
                val subXp = (subCor * 20L + (subAns - subCor) * 5L)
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
        const val KEY_GUEST_CLASS = "guest_selected_class"
        const val KEY_GUEST_GROUP = "guest_selected_group"
        const val KEY_GUEST_NAME = "guest_display_name"
        const val KEY_GUEST_AVATAR = "guest_avatar_id"
        const val KEY_BADGE_CELEBRATED_PREFIX = "quiz_creator_celebrated_"
    }
}
