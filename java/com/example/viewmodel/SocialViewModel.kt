package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SocialRepository
import com.example.model.Achievement
import com.example.model.AchievementComment
import com.example.model.AppNotification
import com.example.model.Friend
import com.example.model.hasQuizCreatorBadge
import com.example.model.FriendRequest
import com.example.model.FriendStatus
import com.example.model.FriendWithProfile
import com.example.model.ProfileSocialData
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserSearchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val isLoading: Boolean = false,
    /** null = nothing searched yet. */
    val results: List<UserSearchResult>? = null,
    val error: String? = null,
)

/**
 * Friends, the achievement feed (likes / comments), notifications, and the social half of a visited profile.
 * [repository] is null for guests: every state is then simply empty.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel(
    private val repository: SocialRepository?,
    val currentUserId: String,
) : ViewModel() {

    private var myName: String = "Student"
    private var myAvatarId: String? = null

    /** Called by the UI whenever the signed-in user's own name / avatar change. */
    fun setSelf(name: String, avatarId: String?) {
        myName = name.ifBlank { "Student" }
        myAvatarId = avatarId
    }

    val isAvailable: Boolean = repository != null

    private val _banner = MutableStateFlow<String?>(null)
    val banner: StateFlow<String?> = _banner.asStateFlow()
    fun clearBanner() {
        _banner.value = null
    }

    // ------------------------------------------------------------------ friends

    val friendsState: StateFlow<UiState<List<Friend>>> = if (repository == null) {
        MutableStateFlow<UiState<List<Friend>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observeFriends(currentUserId)
            .map<List<Friend>, UiState<List<Friend>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(errorMessage(it, "বন্ধুদের তালিকা লোড করা যায়নি।"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    val incomingRequests: StateFlow<List<FriendRequest>> = if (repository == null) {
        MutableStateFlow<List<FriendRequest>>(emptyList()).asStateFlow()
    } else {
        repository.observeIncomingRequests(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .catch { logQuietly("incoming requests", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
    }

    val outgoingRequests: StateFlow<List<FriendRequest>> = if (repository == null) {
        MutableStateFlow<List<FriendRequest>>(emptyList()).asStateFlow()
    } else {
        repository.observeOutgoingRequests(currentUserId)
            .catch { logQuietly("outgoing requests", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())
    }

    val friendIds: StateFlow<Set<String>> = friendsState
        .map { state -> (state as? UiState.Success)?.data.orEmpty().map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    private val _profileCache = MutableStateFlow<Map<String, UserProfile>>(emptyMap())

    /** Current profile (name / avatar / XP…) of friends, keyed by user id. */
    val profileCache: StateFlow<Map<String, UserProfile>> = _profileCache.asStateFlow()

    val friendList: StateFlow<List<FriendWithProfile>> = combine(friendsState, _profileCache) { state, cache ->
        (state as? UiState.Success)?.data.orEmpty().map { friend ->
            val profile = cache[friend.id]
            FriendWithProfile(
                userId = friend.id,
                displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Student",
                avatarId = profile?.avatarId,
                xp = profile?.xp ?: 0L,
                streakDays = profile?.streakDays ?: 0L,
                hasQuizCreator = profile?.hasQuizCreatorBadge() == true,
            )
        }.sortedBy { it.displayName.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    fun statusOf(
        userId: String,
        friends: Set<String>,
        incoming: List<FriendRequest>,
        outgoing: List<FriendRequest>,
    ): FriendStatus = when {
        userId == currentUserId -> FriendStatus.SELF
        userId in friends -> FriendStatus.FRIENDS
        incoming.any { it.fromUserId == userId } -> FriendStatus.REQUEST_RECEIVED
        outgoing.any { it.toUserId == userId } -> FriendStatus.REQUEST_SENT
        else -> FriendStatus.NONE
    }

    fun canInteractWith(ownerId: String, friends: Set<String>): Boolean =
        ownerId == currentUserId || ownerId in friends

    init {
        if (repository != null) {
            // Keep names / avatars of friends fresh: re-read the profiles whenever the friend list changes.
            viewModelScope.launch {
                friendIds.collectLatest { ids -> loadProfiles(ids) }
            }
            // A friendship change (e.g. accepting the visited user's request) also changes their friend count.
            viewModelScope.launch {
                friendIds.collect { refreshProfileFriendCount() }
            }
        }
    }

    private suspend fun loadProfiles(ids: Collection<String>) {
        val repo = repository ?: return
        if (ids.isEmpty()) return
        val fetched = repo.fetchProfiles(ids)
        if (fetched.isNotEmpty()) _profileCache.update { it + fetched }
    }

    /** Reads one user's profile (cached after the first read) so the UI can open their profile page. */
    fun resolveProfile(userId: String, onResolved: (UserProfile?) -> Unit) {
        _profileCache.value[userId]?.let { onResolved(it); return }
        val repo = repository
        if (repo == null) {
            onResolved(null)
            return
        }
        viewModelScope.launch {
            val fetched = repo.fetchProfiles(listOf(userId))
            if (fetched.isNotEmpty()) _profileCache.update { it + fetched }
            onResolved(fetched[userId])
        }
    }

    /** Reads the profiles (name / avatar) of people the student sent a friend request to, so the list can show them. */
    fun loadRequestProfiles(userIds: Collection<String>) {
        if (repository == null) return
        val missing = userIds.filter { it.isNotBlank() && it !in _profileCache.value }
        if (missing.isEmpty()) return
        viewModelScope.launch { loadProfiles(missing) }
    }

    fun refreshFriendProfiles() {
        val ids = friendIds.value
        if (repository == null || ids.isEmpty()) return
        viewModelScope.launch { loadProfiles(ids) }
    }

    fun sendFriendRequest(userId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.sendFriendRequest(userId, myName, myAvatarId)
                .onSuccess { _banner.value = "বন্ধুত্বের অনুরোধ পাঠানো হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "অনুরোধ পাঠানো যায়নি।" }
        }
    }

    fun acceptFriendRequest(fromUserId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.acceptFriendRequest(fromUserId)
                .onSuccess { _banner.value = "আপনারা এখন বন্ধু!" }
                .onFailure { _banner.value = it.localizedMessage ?: "অনুরোধ গ্রহণ করা যায়নি।" }
        }
    }

    fun declineFriendRequest(fromUserId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.declineFriendRequest(fromUserId)
                .onFailure { _banner.value = it.localizedMessage ?: "অনুরোধ বাতিল করা যায়নি।" }
        }
    }

    fun cancelFriendRequest(toUserId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.cancelFriendRequest(toUserId)
                .onSuccess { _banner.value = "অনুরোধ প্রত্যাহার করা হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "অনুরোধ প্রত্যাহার করা যায়নি।" }
        }
    }

    fun removeFriend(userId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.removeFriend(userId)
                .onSuccess { _banner.value = "বন্ধুত্ব মুছে ফেলা হয়েছে।" }
                .onFailure { _banner.value = it.localizedMessage ?: "বন্ধু মুছে ফেলা যায়নি।" }
        }
    }

    // ------------------------------------------------------------------ search

    private val _search = MutableStateFlow(SearchState())
    val searchState: StateFlow<SearchState> = _search.asStateFlow()
    private var searchJob: Job? = null

    fun search(query: String) {
        val repo = repository ?: return
        val q = query.trim()
        searchJob?.cancel()
        if (q.length < 2) {
            _search.value = SearchState(query = query, error = "কমপক্ষে ২ অক্ষর লিখুন।")
            return
        }
        _search.value = SearchState(query = query, isLoading = true)
        searchJob = viewModelScope.launch {
            repo.searchUsers(q)
                .onSuccess { _search.value = SearchState(query = query, results = it) }
                .onFailure { _search.value = SearchState(query = query, error = it.localizedMessage ?: "খোঁজা যায়নি।") }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _search.value = SearchState()
    }

    // ------------------------------------------------------------------ feed + likes

    /** Achievements of me + my friends, newest first. */
    val feedState: StateFlow<UiState<List<Achievement>>> = if (repository == null) {
        MutableStateFlow<UiState<List<Achievement>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        friendsState.flatMapLatest { friends ->
            when (friends) {
                is UiState.Loading -> flowOf<UiState<List<Achievement>>>(UiState.Loading)
                is UiState.Error -> flowOf<UiState<List<Achievement>>>(UiState.Error(friends.message))
                is UiState.Success -> repository.observeFeed(friends.data.map { it.id } + currentUserId)
                    .map<List<Achievement>, UiState<List<Achievement>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(errorMessage(it, "ফিড লোড করা যায়নি।"))) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    fun toggleLike(achievement: Achievement) {
        val repo = repository ?: return
        val liked = currentUserId in achievement.likedBy
        viewModelScope.launch {
            repo.setLike(achievement.id, like = !liked)
                .onFailure { _banner.value = it.localizedMessage ?: "লাইক দেওয়া যায়নি।" }
        }
    }

    // ------------------------------------------------------------------ comments

    private val _commentsTarget = MutableStateFlow<Achievement?>(null)
    val commentsTarget: StateFlow<Achievement?> = _commentsTarget.asStateFlow()

    val commentsState: StateFlow<UiState<List<AchievementComment>>> = _commentsTarget.flatMapLatest { target ->
        if (target == null || repository == null) {
            flowOf<UiState<List<AchievementComment>>>(UiState.Success(emptyList()))
        } else {
            repository.observeComments(target.id)
                .map<List<AchievementComment>, UiState<List<AchievementComment>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(errorMessage(it, "মন্তব্য লোড করা যায়নি।"))) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))

    private val _isPostingComment = MutableStateFlow(false)
    val isPostingComment: StateFlow<Boolean> = _isPostingComment.asStateFlow()

    fun openComments(achievement: Achievement) {
        _commentsTarget.value = achievement
    }

    /** Used by notifications: look the achievement up first, then open its comments. */
    fun openCommentsById(achievementId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.fetchAchievement(achievementId)
                .onSuccess { found ->
                    if (found != null) {
                        _commentsTarget.value = found
                    } else {
                        _banner.value = "এই অর্জনটি আর পাওয়া যাচ্ছে না।"
                    }
                }
                .onFailure { _banner.value = it.localizedMessage ?: "অর্জনটি খোলা যায়নি।" }
        }
    }

    fun closeComments() {
        _commentsTarget.value = null
    }

    /** Posts a comment on the open achievement; with [replyTo] it is posted as a reply to that comment. */
    fun addComment(text: String, replyTo: AchievementComment? = null, onPosted: () -> Unit = {}) {
        val repo = repository ?: return
        val target = _commentsTarget.value ?: return
        if (text.isBlank() || _isPostingComment.value) return
        viewModelScope.launch {
            _isPostingComment.value = true
            val result = repo.addComment(target, text, myName, myAvatarId, replyTo)
            _isPostingComment.value = false
            result.onSuccess { onPosted() }
                .onFailure { _banner.value = it.localizedMessage ?: "মন্তব্য পাঠানো যায়নি।" }
        }
    }

    /** Hearts the comment, or takes the heart back if it is already mine. */
    fun toggleCommentLike(comment: AchievementComment) {
        val repo = repository ?: return
        val target = _commentsTarget.value ?: return
        val liked = currentUserId in comment.likedBy
        viewModelScope.launch {
            repo.setCommentLike(target.id, comment.id, like = !liked)
                .onFailure { _banner.value = it.localizedMessage ?: "লাইক দেওয়া যায়নি।" }
        }
    }

    fun deleteComment(commentId: String) {
        val repo = repository ?: return
        val target = _commentsTarget.value ?: return
        viewModelScope.launch {
            repo.deleteComment(target.id, commentId)
                .onFailure { _banner.value = it.localizedMessage ?: "মন্তব্য মুছে ফেলা যায়নি।" }
        }
    }

    // ------------------------------------------------------------------ notifications

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = if (repository == null) {
        MutableStateFlow<UiState<List<AppNotification>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        repository.observeNotifications(currentUserId)
            .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(errorMessage(it, "নোটিফিকেশন লোড করা যায়নি।"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    }

    val unreadNotificationCount: StateFlow<Int> = notificationsState
        .map { state -> (state as? UiState.Success)?.data.orEmpty().count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    fun markNotificationRead(notification: AppNotification) {
        val repo = repository ?: return
        if (notification.read) return
        viewModelScope.launch { repo.markNotificationsRead(currentUserId, listOf(notification.id)) }
    }

    fun markAllNotificationsRead() {
        val repo = repository ?: return
        val unread = (notificationsState.value as? UiState.Success)?.data.orEmpty()
            .filter { !it.read }.map { it.id }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            repo.markNotificationsRead(currentUserId, unread)
                .onFailure { _banner.value = it.localizedMessage ?: "সব পড়া হয়েছে হিসেবে চিহ্নিত করা যায়নি।" }
        }
    }

    // ------------------------------------------------------------------ visited profile

    private val _profileSocial = MutableStateFlow(ProfileSocialData())
    val profileSocial: StateFlow<ProfileSocialData> = _profileSocial.asStateFlow()
    private var profileJob: Job? = null
    private var profileUserId: String? = null

    /** Starts loading badges + shared achievements of [userId] (live), replacing any previous profile. */
    fun loadProfile(userId: String) {
        profileJob?.cancel()
        val repo = repository
        if (repo == null) {
            profileUserId = null
            _profileSocial.value = ProfileSocialData(UiState.Success(emptyList()), UiState.Success(emptyList()))
            return
        }
        profileUserId = userId
        _profileSocial.value = ProfileSocialData()
        profileJob = viewModelScope.launch {
            launch { loadFriendCount(userId) }
            launch {
                repo.observeMilestones(userId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        _profileSocial.update { it.copy(milestones = UiState.Error(errorMessage(e, "ব্যাজ লোড করা যায়নি।"))) }
                    }
                    .collect { list -> _profileSocial.update { it.copy(milestones = UiState.Success(list)) } }
            }
            launch {
                repo.observeAchievementsOf(userId)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        _profileSocial.update { it.copy(achievements = UiState.Error(errorMessage(e, "অর্জন লোড করা যায়নি।"))) }
                    }
                    .collect { list -> _profileSocial.update { it.copy(achievements = UiState.Success(list)) } }
            }
        }
    }

    fun clearProfile() {
        profileJob?.cancel()
        profileUserId = null
        _profileSocial.value = ProfileSocialData()
    }

    /** Re-reads the friend count of the profile that is currently open (no-op when none is). */
    fun refreshProfileFriendCount() {
        val id = profileUserId ?: return
        if (repository == null) return
        viewModelScope.launch { loadFriendCount(id) }
    }

    private suspend fun loadFriendCount(userId: String) {
        val repo = repository ?: return
        repo.fetchFriendCount(userId).onSuccess { count ->
            // Ignore a late answer for a profile that has been closed or replaced meanwhile.
            if (profileUserId == userId) _profileSocial.update { it.copy(friendCount = count) }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun errorMessage(error: Throwable, fallback: String): String {
        if (error is CancellationException) throw error
        logQuietly(fallback, error)
        return fallback
    }

    private fun logQuietly(what: String, error: Throwable) {
        if (error is CancellationException) throw error
        Log.w(TAG, "Social: $what", error)
    }

    private companion object {
        const val TAG = "SocialViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
