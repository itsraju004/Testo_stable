package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** users/{uid}/milestones/{milestoneId} — a badge the user has earned. */
@Keep
@IgnoreExtraProperties
data class UserMilestone(
    val milestoneId: String = "",
    val type: String = "",
    val threshold: Long = 0L,
    @ServerTimestamp val achievedAt: Timestamp? = null,
) {
    val definition: MilestoneDef?
        get() = Milestones.byId(milestoneId)
}

/** achievements/{uid}_{milestoneId} — a milestone shared to the achievement feed. */
@Keep
@IgnoreExtraProperties
data class Achievement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val avatarId: String? = null,
    val milestoneId: String = "",
    val type: String = "",
    val threshold: Long = 0L,
    val title: String = "",
    val likedBy: List<String> = emptyList(),
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val definition: MilestoneDef?
        get() = Milestones.byId(milestoneId)

    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

/** achievements/{id}/comments/{commentId} */
@Keep
@IgnoreExtraProperties
data class AchievementComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val avatarId: String? = null,
    val text: String = "",
    /** Users who hearted this comment. Missing on comments written before hearts existed (= nobody). */
    val likedBy: List<String> = emptyList(),
    /** Id of the top-level comment this one replies to; null for a top-level comment. Replies are one level deep. */
    val parentId: String? = null,
    /** Who is being answered (shown as "↪ name"); only set on replies. */
    val replyToUserId: String? = null,
    val replyToName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()

    val isReply: Boolean
        get() = !parentId.isNullOrBlank()
}

/** A top-level comment together with its replies (oldest first), ready to render. */
data class CommentThread(
    val comment: AchievementComment,
    val replies: List<AchievementComment>,
)

/**
 * Groups a flat, time-ordered comment list into threads. A reply whose parent no longer exists
 * (the parent was deleted) is still shown, as a top-level comment, so nothing silently disappears.
 */
fun buildCommentThreads(all: List<AchievementComment>): List<CommentThread> {
    val topLevelIds = all.filter { !it.isReply }.map { it.id }.toSet()
    val repliesByParent = all
        .filter { it.isReply && it.parentId in topLevelIds }
        .groupBy { it.parentId }
    return all
        .filter { !it.isReply || it.parentId !in topLevelIds }
        .map { top -> CommentThread(top, repliesByParent[top.id].orEmpty()) }
}

/** friendRequests/{fromUid}_{toUid} — exists only while the request is pending. */
@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val fromName: String = "",
    val fromAvatarId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

/** users/{uid}/friends/{friendUid} — one entry per side of a friendship. */
@Keep
@IgnoreExtraProperties
data class Friend(
    @DocumentId val id: String = "",
    val friendId: String = "",
    @ServerTimestamp val since: Timestamp? = null,
)

/** users/{uid}/notifications/{id} */
@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = "",
    val fromUserId: String = "",
    val fromName: String = "",
    val fromAvatarId: String? = null,
    val achievementId: String? = null,
    val commentId: String? = null,
    val battleId: String? = null,
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

object NotificationTypes {
    const val COMMENT = "comment"
    const val COMMENT_REPLY = "comment_reply"
    const val FRIEND_REQUEST = "friend_request"
    const val BATTLE_REQUEST = "battle_request"
    const val IMPOSTOR_INVITE = "impostor_invite"

    // Written by the app (and by the Cloud Functions, if deployed, under the same ids).
    const val ACHIEVEMENT_LIKE = "achievement_like"
    const val COMMENT_LIKE = "comment_like"
    const val ACHIEVEMENT_SHARED = "achievement_shared"
}

/** A friend with the profile details needed to render a list row. */
data class FriendWithProfile(
    val userId: String,
    val displayName: String,
    val avatarId: String?,
    val xp: Long,
    val streakDays: Long,
    val hasQuizCreator: Boolean = false,
)

/** Result row of the "find friends" search. */
data class UserSearchResult(
    val userId: String,
    val displayName: String,
    val avatarId: String?,
    val xp: Long,
)

enum class FriendStatus { SELF, FRIENDS, REQUEST_SENT, REQUEST_RECEIVED, NONE }

/** Everything the profile page needs to know about someone else, loaded on demand. */
data class ProfileSocialData(
    val milestones: UiState<List<UserMilestone>> = UiState.Loading,
    val achievements: UiState<List<Achievement>> = UiState.Loading,
    /** Total friends of the visited user; null until it has been read (or if it could not be read). */
    val friendCount: Long? = null,
)
