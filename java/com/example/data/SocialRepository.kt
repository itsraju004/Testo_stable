package com.example.data

import com.example.model.Achievement
import com.example.model.AchievementComment
import com.example.model.AppNotification
import com.example.model.Friend
import com.example.model.FriendRequest
import com.example.model.MilestoneDef
import com.example.model.NotificationTypes
import com.example.model.UserMilestone
import com.example.model.UserProfile
import com.example.model.UserSearchResult
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Milestones / badges, the achievement feed (likes + comments), friends and notifications.
 *
 * Every write here is a small, self-contained batch. None of them is part of the transactions that
 * record answers or mock attempts, so an unpublished rule or a network hiccup in this layer can never
 * break studying itself.
 */
class SocialRepository(
    private val db: FirebaseFirestore,
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing social features.")

    private fun users() = db.collection("users")
    private fun achievements() = db.collection("achievements")
    private fun friendRequests() = db.collection("friendRequests")

    private fun logStreamError(error: Throwable, op: OperationType, path: String) {
        if (error is CancellationException) return
        (error as? Exception)?.let { handleFirestoreError(it, op, path) }
    }

    // ------------------------------------------------------------------ milestones

    fun observeMilestones(userId: String): Flow<List<UserMilestone>> = flow {
        requireUserId()
        val path = "users/$userId/milestones"
        emitAll(
            users().document(userId).collection("milestones")
                .snapshots()
                .map { it.toObjects(UserMilestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, path); throw it }
        )
    }

    /**
     * Awards [toAward] to the signed-in user and, for the ids in [postToFeed], also shares them to the
     * achievement feed. Badge + feed post are written in one batch so they appear together or not at all.
     */
    suspend fun awardMilestones(
        userId: String,
        authorName: String,
        avatarId: String?,
        toAward: List<MilestoneDef>,
        postToFeed: Set<String>,
    ): Result<Unit> {
        val path = "users/$userId/milestones"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            if (toAward.isEmpty()) return Result.success(Unit)
            val safeName = authorName.trim().ifBlank { "Student" }.take(80)
            val safeAvatar = avatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val userRef = users().document(uid)
            val batch = db.batch()
            toAward.forEach { def ->
                batch.set(
                    userRef.collection("milestones").document(def.id),
                    mapOf(
                        "milestoneId" to def.id,
                        "type" to def.type.id,
                        "threshold" to def.threshold,
                        "achievedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (def.id in postToFeed) {
                    val post = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "authorName" to safeName,
                        "milestoneId" to def.id,
                        "type" to def.type.id,
                        "threshold" to def.threshold,
                        "title" to def.titleBn,
                        "likedBy" to emptyList<String>(),
                        "commentCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                    if (safeAvatar != null) post["avatarId"] = safeAvatar
                    batch.set(achievements().document("${uid}_${def.id}"), post)
                }
            }
            batch.commit().await()
            val posts = toAward.filter { it.id in postToFeed }
            if (posts.isNotEmpty()) notifyFriendsOfAchievements(uid, safeName, safeAvatar, posts)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ achievements

    /** Achievements of one user (their profile page). Sorted newest first on the client. */
    fun observeAchievementsOf(userId: String): Flow<List<Achievement>> = flow {
        requireUserId()
        emitAll(
            achievements().whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Achievement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { logStreamError(it, OperationType.LIST, "achievements"); throw it }
        )
    }

    /**
     * The feed: achievements of the given users (me + my friends), newest first.
     * Firestore allows at most 30 values per `in` filter, so larger friend lists are queried in chunks.
     * Sorting is done on the client on purpose: `in` + `orderBy` would need a composite index to be created.
     */
    fun observeFeed(userIds: Collection<String>): Flow<List<Achievement>> {
        val ids = userIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return flowOf(emptyList())
        return flow {
            requireUserId()
            val perChunk = ids.chunked(IN_QUERY_LIMIT).map { chunk ->
                achievements().whereIn("userId", chunk)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Achievement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            }
            emitAll(
                combine(perChunk) { arrays -> arrays.toList().flatten().sortedByDescending { it.createdAtMillis } }
                    .catch { logStreamError(it, OperationType.LIST, "achievements"); throw it }
            )
        }
    }

    suspend fun fetchAchievement(achievementId: String): Result<Achievement?> {
        val path = "achievements/$achievementId"
        return try {
            requireUserId()
            val snap = achievements().document(achievementId).get().await()
            Result.success(
                if (snap.exists()) {
                    snap.toObject(Achievement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun setLike(achievementId: String, like: Boolean): Result<Unit> {
        val path = "achievements/$achievementId"
        return try {
            val uid = requireUserId()
            achievements().document(achievementId)
                .update("likedBy", if (like) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid))
                .await()
            if (like) notifyHeart(uid, achievementId, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ comments

    fun observeComments(achievementId: String): Flow<List<AchievementComment>> = flow {
        requireUserId()
        val path = "achievements/$achievementId/comments"
        emitAll(
            achievements().document(achievementId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(AchievementComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, path); throw it }
        )
    }

    /**
     * Adds a comment (or, with [replyTo], a reply), bumps the comment counter and notifies the right people
     * — all in one atomic batch:
     *  - a reply notifies the author of the comment that was answered (type `comment_reply`);
     *  - the achievement's owner is notified of every comment by somebody else (type `comment`), unless they
     *    are already being notified as the author of the answered comment.
     * Replies are one level deep: answering a reply attaches to the same top-level comment.
     */
    suspend fun addComment(
        achievement: Achievement,
        text: String,
        authorName: String,
        avatarId: String?,
        replyTo: AchievementComment? = null,
    ): Result<Unit> {
        val path = "achievements/${achievement.id}/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(MAX_COMMENT_LENGTH)
            require(clean.isNotEmpty()) { "মন্তব্য লিখুন।" }
            val safeName = authorName.trim().ifBlank { "Student" }.take(80)
            val safeAvatar = avatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)

            val achRef = achievements().document(achievement.id)
            val commentRef = achRef.collection("comments").document()
            val batch = db.batch()

            val commentData = mutableMapOf<String, Any>(
                "userId" to uid,
                "authorName" to safeName,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (safeAvatar != null) commentData["avatarId"] = safeAvatar
            if (replyTo != null) {
                commentData["parentId"] = replyTo.parentId?.takeIf { it.isNotBlank() } ?: replyTo.id
                commentData["replyToUserId"] = replyTo.userId
                commentData["replyToName"] = replyTo.authorName.trim().ifBlank { "Student" }.take(80)
            }
            batch.set(commentRef, commentData)
            batch.update(achRef, "commentCount", FieldValue.increment(1))

            val preview = if (clean.length > 60) clean.take(60) + "…" else clean
            val answeredUserId = replyTo?.userId?.takeIf { it.isNotBlank() && it != uid }
            if (answeredUserId != null) {
                val notif = mutableMapOf<String, Any>(
                    "type" to NotificationTypes.COMMENT_REPLY,
                    "fromUserId" to uid,
                    "fromName" to safeName,
                    "achievementId" to achievement.id,
                    "commentId" to commentRef.id,
                    "message" to "$safeName আপনার মন্তব্যের উত্তর দিয়েছেন: $preview",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (safeAvatar != null) notif["fromAvatarId"] = safeAvatar
                batch.set(
                    users().document(answeredUserId).collection("notifications").document("cr_${commentRef.id}"),
                    notif,
                )
            }
            if (achievement.userId.isNotBlank() && achievement.userId != uid && achievement.userId != answeredUserId) {
                val notif = mutableMapOf<String, Any>(
                    "type" to NotificationTypes.COMMENT,
                    "fromUserId" to uid,
                    "fromName" to safeName,
                    "achievementId" to achievement.id,
                    "commentId" to commentRef.id,
                    "message" to "$safeName আপনার অর্জনে মন্তব্য করেছেন: $preview",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (safeAvatar != null) notif["fromAvatarId"] = safeAvatar
                batch.set(
                    users().document(achievement.userId).collection("notifications").document("c_${commentRef.id}"),
                    notif,
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Hearts / un-hearts a comment. Only my own uid is ever added to or removed from `likedBy`. */
    suspend fun setCommentLike(achievementId: String, commentId: String, like: Boolean): Result<Unit> {
        val path = "achievements/$achievementId/comments/$commentId"
        return try {
            val uid = requireUserId()
            achievements().document(achievementId).collection("comments").document(commentId)
                .update("likedBy", if (like) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid))
                .await()
            if (like) notifyHeart(uid, achievementId, commentId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(achievementId: String, commentId: String): Result<Unit> {
        val path = "achievements/$achievementId/comments/$commentId"
        return try {
            requireUserId()
            val achRef = achievements().document(achievementId)
            val batch = db.batch()
            batch.delete(achRef.collection("comments").document(commentId))
            batch.update(achRef, "commentCount", FieldValue.increment(-1))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ heart & achievement notifications

    /**
     * Tells the author of an achievement (or of a comment) about my heart. Best effort: it never fails the
     * heart itself. The id is fixed per liker, so hearting again does not notify twice.
     */
    private suspend fun notifyHeart(uid: String, achievementId: String, commentId: String?) {
        try {
            val achRef = achievements().document(achievementId)
            val target = if (commentId == null) achRef else achRef.collection("comments").document(commentId)
            val ownerId = target.get().await().getString("userId") ?: return
            if (ownerId == uid) return
            val me = users().document(uid).get().await()
            val name = me.getString("displayName")?.trim().orEmpty().ifBlank { "Student" }.take(80)
            val notif = notification(
                type = if (commentId == null) NotificationTypes.ACHIEVEMENT_LIKE else NotificationTypes.COMMENT_LIKE,
                uid = uid,
                name = name,
                avatarId = me.getString("avatarId")?.take(40),
                achievementId = achievementId,
                message = if (commentId == null) "$name আপনার অর্জনে ❤️ দিয়েছেন" else "$name আপনার মন্তব্যে ❤️ দিয়েছেন",
            )
            if (commentId != null) notif["commentId"] = commentId
            val id = if (commentId == null) "al_${achievementId}_$uid" else "cl_${commentId}_$uid"
            // Not awaited: a repeat heart is rejected by the rules, which is what we want.
            users().document(ownerId).collection("notifications").document(id).set(notif)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logStreamError(e, OperationType.WRITE, "notifications")
        }
    }

    /** Tells my friends about newly unlocked achievements (the ones shared to the feed). Best effort. */
    private suspend fun notifyFriendsOfAchievements(
        uid: String,
        name: String,
        avatarId: String?,
        posts: List<MilestoneDef>,
    ) {
        try {
            val friends = users().document(uid).collection("friends").limit(400L).get().await()
            for (friend in friends.documents) {
                if (friend.id == uid) continue
                posts.forEach { def ->
                    val achievementId = "${uid}_${def.id}"
                    val notif = notification(
                        type = NotificationTypes.ACHIEVEMENT_SHARED,
                        uid = uid,
                        name = name,
                        avatarId = avatarId,
                        achievementId = achievementId,
                        message = "$name একটি নতুন অর্জন আনলক করেছেন 🎉 — ${def.titleBn}".take(240),
                    )
                    users().document(friend.id).collection("notifications").document("as_$achievementId").set(notif)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logStreamError(e, OperationType.WRITE, "notifications")
        }
    }

    private fun notification(
        type: String,
        uid: String,
        name: String,
        avatarId: String?,
        achievementId: String,
        message: String,
    ): MutableMap<String, Any> {
        val notif = mutableMapOf<String, Any>(
            "type" to type,
            "fromUserId" to uid,
            "fromName" to name,
            "achievementId" to achievementId,
            "message" to message,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (avatarId != null) notif["fromAvatarId"] = avatarId
        return notif
    }

    // ------------------------------------------------------------------ friends

    fun observeFriends(userId: String): Flow<List<Friend>> = flow {
        requireUserId()
        val path = "users/$userId/friends"
        emitAll(
            users().document(userId).collection("friends")
                .snapshots()
                .map { it.toObjects(Friend::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, path); throw it }
        )
    }

    /**
     * How many friends [userId] has, shown on every profile. Uses a server-side count, so the friend
     * documents themselves are not downloaded. (The Firestore rules let any signed-in student run this.)
     */
    suspend fun fetchFriendCount(userId: String): Result<Long> {
        val path = "users/$userId/friends"
        return try {
            requireUserId()
            val snap = users().document(userId).collection("friends")
                .count()
                .get(AggregateSource.SERVER)
                .await()
            Result.success(snap.count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeIncomingRequests(userId: String): Flow<List<FriendRequest>> = flow {
        requireUserId()
        emitAll(
            friendRequests().whereEqualTo("toUserId", userId)
                .snapshots()
                .map { it.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, "friendRequests"); throw it }
        )
    }

    fun observeOutgoingRequests(userId: String): Flow<List<FriendRequest>> = flow {
        requireUserId()
        emitAll(
            friendRequests().whereEqualTo("fromUserId", userId)
                .snapshots()
                .map { it.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, "friendRequests"); throw it }
        )
    }

    suspend fun sendFriendRequest(toUserId: String, myName: String, myAvatarId: String?): Result<Unit> {
        val path = "friendRequests"
        return try {
            val uid = requireUserId()
            require(toUserId.isNotBlank() && toUserId != uid) { "Invalid user." }
            val safeName = myName.trim().ifBlank { "Student" }.take(80)
            val safeAvatar = myAvatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)

            val request = mutableMapOf<String, Any>(
                "fromUserId" to uid,
                "toUserId" to toUserId,
                "fromName" to safeName,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val notif = mutableMapOf<String, Any>(
                "type" to NotificationTypes.FRIEND_REQUEST,
                "fromUserId" to uid,
                "fromName" to safeName,
                "message" to "$safeName আপনাকে বন্ধুত্বের অনুরোধ পাঠিয়েছেন",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (safeAvatar != null) {
                request["fromAvatarId"] = safeAvatar
                notif["fromAvatarId"] = safeAvatar
            }
            val batch = db.batch()
            batch.set(friendRequests().document("${uid}_$toUserId"), request)
            batch.set(users().document(toUserId).collection("notifications").document("fr_$uid"), notif)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Receiver accepts: both friend entries are created and the request + its notification are removed. */
    suspend fun acceptFriendRequest(fromUserId: String): Result<Unit> {
        val path = "friendRequests/${fromUserId}"
        return try {
            val uid = requireUserId()
            require(fromUserId.isNotBlank() && fromUserId != uid)
            val batch = db.batch()
            batch.set(
                users().document(uid).collection("friends").document(fromUserId),
                mapOf("friendId" to fromUserId, "since" to FieldValue.serverTimestamp()),
            )
            batch.set(
                users().document(fromUserId).collection("friends").document(uid),
                mapOf("friendId" to uid, "since" to FieldValue.serverTimestamp()),
            )
            batch.delete(friendRequests().document("${fromUserId}_$uid"))
            batch.delete(users().document(uid).collection("notifications").document("fr_$fromUserId"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** Receiver declines a pending request. */
    suspend fun declineFriendRequest(fromUserId: String): Result<Unit> {
        val path = "friendRequests/${fromUserId}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(friendRequests().document("${fromUserId}_$uid"))
            batch.delete(users().document(uid).collection("notifications").document("fr_$fromUserId"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** Sender withdraws their own pending request. */
    suspend fun cancelFriendRequest(toUserId: String): Result<Unit> {
        val path = "friendRequests/${toUserId}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(friendRequests().document("${uid}_$toUserId"))
            batch.delete(users().document(toUserId).collection("notifications").document("fr_$uid"))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUserId: String): Result<Unit> {
        val path = "users/*/friends/$friendUserId"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(users().document(uid).collection("friends").document(friendUserId))
            batch.delete(users().document(friendUserId).collection("friends").document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /** Loads the current profile (name, avatar, XP…) of several users in parallel. */
    suspend fun fetchProfiles(userIds: Collection<String>): Map<String, UserProfile> = coroutineScope {
        userIds.filter { it.isNotBlank() }.distinct().map { id ->
            async {
                runCatching {
                    val snap = users().document(id).get().await()
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { profile ->
                                id to (if (profile.userId.isBlank()) profile.copy(userId = id) else profile)
                            }
                    } else null
                }.getOrNull()
            }
        }.awaitAll().filterNotNull().toMap()
    }

    /**
     * Prefix search on the display name. Firestore string ordering is case-sensitive, so the typed text,
     * a Capitalised version and a Title Case version are all tried and the results merged.
     */
    suspend fun searchUsers(query: String): Result<List<UserSearchResult>> {
        val path = "users"
        return try {
            val uid = requireUserId()
            val q = query.trim()
            require(q.length >= 2) { "কমপক্ষে ২ অক্ষর লিখুন।" }
            val variants = linkedSetOf(
                q,
                q.replaceFirstChar { it.uppercase() },
                q.split(" ").joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } },
                q.lowercase(),
            )
            val results = coroutineScope {
                variants.map { prefix ->
                    async {
                        users().orderBy("displayName")
                            .startAt(prefix)
                            .endAt(prefix + "")
                            .limit(SEARCH_LIMIT)
                            .get()
                            .await()
                            .documents
                    }
                }.awaitAll().flatten()
            }
            val merged = results
                .asSequence()
                .filter { it.id != uid }
                .distinctBy { it.id }
                .map { doc ->
                    UserSearchResult(
                        userId = doc.id,
                        displayName = doc.getString("displayName").orEmpty().ifBlank { "Student" },
                        avatarId = doc.getString("avatarId"),
                        xp = doc.getLong("xp") ?: 0L,
                    )
                }
                .toList()
            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ notifications

    fun observeNotifications(userId: String, limitCount: Long = 60L): Flow<List<AppNotification>> = flow {
        requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            users().document(userId).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, OperationType.LIST, path); throw it }
        )
    }

    suspend fun markNotificationsRead(userId: String, notificationIds: Collection<String>): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            if (notificationIds.isEmpty()) return Result.success(Unit)
            notificationIds.chunked(BATCH_LIMIT).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(users().document(uid).collection("notifications").document(id), "read", true)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private companion object {
        const val IN_QUERY_LIMIT = 30
        const val SEARCH_LIMIT = 15L
        const val BATCH_LIMIT = 400
        const val MAX_COMMENT_LENGTH = 300
    }
}
