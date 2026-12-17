package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppUpdate
import com.example.model.CommunityConfig
import com.example.model.Difficulty
import com.example.model.FirestoreQuestion
import com.example.model.McqQuestion
import com.example.model.MonthlyRanking
import com.example.model.MockAttempt
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectProgress
import com.example.model.StreakData
import com.example.model.StreakLogic
import com.example.model.XpRules
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import android.util.Log
import java.util.Calendar
import java.util.Locale
import java.util.UUID

class TestoRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSubjectProgress(userId: String): Flow<List<SubjectProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/subjectProgress"
        emitAll(
            db.collection("users").document(uid).collection("subjectProgress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SubjectProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMockAttempts(userId: String): Flow<List<MockAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/mockAttempts"
        emitAll(
            db.collection("users").document(uid).collection("mockAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MockAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBookmarks(userId: String): Flow<List<QuestionBookmark>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(QuestionBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeName = displayName.trim().ifBlank { "Student" }.take(80)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "dailyGoal" to 20L,
                        "xp" to 0L,
                        "totalAnswered" to 0L,
                        "totalCorrect" to 0L,
                        "streakDays" to 1L,
                        "lastStudyDate" to todayIso(),
                        "approvedQuestionsCount" to 0L,
                        "questionsAddedCount" to 0L,
                        "badges" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(userRef, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateClassAndGroup(
        userId: String,
        studyClass: StudyClass,
        studyGroup: StudyGroup,
        fallbackDisplayName: String,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeName = fallbackDisplayName.trim().ifBlank { "Student" }.take(80)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) {
                    tx.set(
                        userRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "dailyGoal" to 20L,
                            "xp" to 0L,
                            "totalAnswered" to 0L,
                            "totalCorrect" to 0L,
                            "streakDays" to 1L,
                            "lastStudyDate" to todayIso(),
                            "selectedClass" to studyClass.id,
                            "selectedGroup" to studyGroup.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.update(
                        userRef,
                        mapOf(
                            "selectedClass" to studyClass.id,
                            "selectedGroup" to studyGroup.id,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        userId: String,
        displayName: String,
        avatarId: String?,
        studyClass: StudyClass,
        studyGroup: StudyGroup,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeName = displayName.trim().ifBlank { "Student" }.take(80)
            val safeAvatar = avatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) {
                    val payload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "displayName" to safeName,
                        "dailyGoal" to 20L,
                        "xp" to 0L,
                        "totalAnswered" to 0L,
                        "totalCorrect" to 0L,
                        "streakDays" to 1L,
                        "lastStudyDate" to todayIso(),
                        "selectedClass" to studyClass.id,
                        "selectedGroup" to studyGroup.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (safeAvatar != null) {
                        payload["avatarId"] = safeAvatar
                    }
                    tx.set(userRef, payload)
                } else {
                    val changes = mutableMapOf<String, Any>(
                        "displayName" to safeName,
                        "selectedClass" to studyClass.id,
                        "selectedGroup" to studyGroup.id,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (safeAvatar != null) {
                        changes["avatarId"] = safeAvatar
                    }
                    tx.update(userRef, changes)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        userId: String,
        displayName: String?,
        avatarId: String?,
        institution: String? = null,
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val changes = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (displayName != null) {
                val safeName = displayName.trim().take(80)
                require(safeName.length >= 2) { "নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
                changes["displayName"] = safeName
            }
            if (avatarId != null) {
                changes["avatarId"] = avatarId.trim().take(40)
            }
            if (institution != null) {
                // An empty value clears it.
                changes["institution"] = institution.trim().take(80)
            }
            db.collection("users").document(uid).update(changes).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchSubjectProgressOf(targetUserId: String): Result<List<SubjectProgress>> {
        val path = "users/$targetUserId/subjectProgress"
        return try {
            requireUserId()
            require(VALID_ID_REGEX.matches(targetUserId)) { "Invalid user id." }
            val snapshot = db.collection("users").document(targetUserId)
                .collection("subjectProgress")
                .get()
                .await()
            Result.success(
                snapshot.toObjects(SubjectProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeUpdates(limitCount: Long = 30L): Flow<List<AppUpdate>> = flow {
        val uid = requireUserId()
        val path = "updates"
        emitAll(
            db.collection("updates")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseUpdate(doc) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun postUpdate(title: String, body: String, authorName: String): Result<Unit> {
        val path = "updates"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can post updates." }
            val safeTitle = title.trim().take(120)
            val safeBody = body.trim().take(2000)
            require(safeTitle.isNotEmpty()) { "শিরোনাম লিখুন।" }
            require(safeBody.isNotEmpty()) { "আপডেটের বিবরণ লিখুন।" }
            db.collection("updates").document()
                .set(
                    mapOf(
                        "title" to safeTitle,
                        "body" to safeBody,
                        "authorName" to authorName.trim().take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Admin only: queues a custom phone notification for every user. The `broadcasts` document is picked up by the
     * `sendBroadcast` Cloud Function, which pushes it to all subscribed devices.
     */
    suspend fun sendPushBroadcast(title: String, body: String): Result<Unit> {
        val path = "broadcasts"
        return try {
            val uid = requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can send notifications." }
            val safeTitle = title.trim().take(80)
            val safeBody = body.trim().take(240)
            require(safeTitle.isNotEmpty()) { "শিরোনাম লিখুন।" }
            require(safeBody.isNotEmpty()) { "নোটিফিকেশনের বার্তা লিখুন।" }
            db.collection("broadcasts").document()
                .set(
                    mapOf(
                        "title" to safeTitle,
                        "body" to safeBody,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUpdate(updateId: String): Result<Unit> {
        val path = "updates/$updateId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can delete updates." }
            require(updateId.isNotBlank() && VALID_ID_REGEX.matches(updateId))
            db.collection("updates").document(updateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun parseUpdate(doc: DocumentSnapshot): AppUpdate? {
        if (!doc.exists()) return null
        val title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: return null
        val body = doc.getString("body").orEmpty()
        val millis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        return AppUpdate(
            id = doc.id,
            title = title,
            body = body,
            authorName = doc.getString("authorName").orEmpty(),
            createdAtMillis = millis,
        )
    }

    suspend fun updateDailyGoal(userId: String, dailyGoal: Int): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val boundedGoal = dailyGoal.coerceIn(5, 200).toLong()
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "dailyGoal" to boundedGoal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordPracticeAnswer(
        userId: String,
        question: McqQuestion,
        isCorrect: Boolean,
        fallbackDisplayName: String,
    ): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeName = fallbackDisplayName.trim().ifBlank { "Student" }.take(80)
            val xpQuarters = XpRules.quartersFor(isCorrect)
            val subjectXpGain = XpRules.subjectXpFor(if (isCorrect) 1 else 0)
            var xpFracBefore = 0
            var xpTotalAfter: XpRules.Total? = null
            val correctDelta = if (isCorrect) 1L else 0L
            val today = todayIso()
            val yesterday = yesterdayIso()

            val freezesBefore = readStreakFreezes(uid)
            var streakAdvance: StreakLogic.Advance? = null
            val userRef = db.collection("users").document(uid)
            val subjectRef = userRef.collection("subjectProgress").document(question.subjectId)
            val bookmarkRef = userRef.collection("bookmarks").document(question.id)

            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val subjectSnap = tx.get(subjectRef)
                val bookmarkSnap = tx.get(bookmarkRef)

                if (!userSnap.exists()) {
                    val newTotal = XpRules.add(0L, 0, xpQuarters)
                    xpTotalAfter = newTotal
                    tx.set(
                        userRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "dailyGoal" to 20L,
                            "xp" to newTotal.xp,
                            "totalAnswered" to 1L,
                            "totalCorrect" to correctDelta,
                            "streakDays" to 1L,
                            "lastStudyDate" to today,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    streakAdvance = StreakLogic.advance(null, today, 0L, freezesBefore)
                } else {
                    val prevAnswered = userSnap.getLong("totalAnswered") ?: 0L
                    val prevCorrect = userSnap.getLong("totalCorrect") ?: 0L
                    val prevXp = userSnap.getLong("xp") ?: 0L
                    xpFracBefore = (userSnap.getLong("xpFrac") ?: 0L).toInt()
                    val newTotal = XpRules.add(prevXp, xpFracBefore, xpQuarters)
                    xpTotalAfter = newTotal
                    val prevStreak = userSnap.getLong("streakDays") ?: 1L
                    val lastDate = userSnap.getString("lastStudyDate")
                    val adv = StreakLogic.advance(lastDate, today, prevStreak, freezesBefore)
                    streakAdvance = adv
                    val nextStreak = adv.newStreak
                    tx.update(
                        userRef,
                        mapOf(
                            "xp" to newTotal.xp,
                            "totalAnswered" to (prevAnswered + 1L),
                            "totalCorrect" to (prevCorrect + correctDelta),
                            "streakDays" to nextStreak,
                            "lastStudyDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                if (!subjectSnap.exists()) {
                    tx.set(
                        subjectRef,
                        mapOf(
                            "subjectId" to question.subjectId,
                            "answered" to 1L,
                            "correct" to correctDelta,
                            "xp" to subjectXpGain,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    val prevSubAns = subjectSnap.getLong("answered") ?: 0L
                    val prevSubCor = subjectSnap.getLong("correct") ?: 0L
                    val prevSubXp = subjectSnap.getLong("xp") ?: 0L
                    tx.update(
                        subjectRef,
                        mapOf(
                            "answered" to (prevSubAns + 1L),
                            "correct" to (prevSubCor + correctDelta),
                            "xp" to (prevSubXp + subjectXpGain),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                if (!isCorrect) {
                    if (!bookmarkSnap.exists()) {
                        tx.set(
                            bookmarkRef,
                            mapOf(
                                "questionId" to question.id,
                                "subjectId" to question.subjectId,
                                "bookmarked" to false,
                                "missed" to true,
                                "wrongCount" to 1L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    } else {
                        val prevWrong = bookmarkSnap.getLong("wrongCount") ?: 0L
                        tx.update(
                            bookmarkRef,
                            mapOf(
                                "missed" to true,
                                "wrongCount" to (prevWrong + 1L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                } else if (bookmarkSnap.exists() && bookmarkSnap.getBoolean("missed") == true) {
                    tx.update(
                        bookmarkRef,
                        mapOf(
                            "missed" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            persistXpFrac(uid, xpFracBefore, xpTotalAfter?.frac)
            persistStreakExtras(uid, today, streakAdvance)

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    /**
     * Saves a finished Knowledge Run (the lane runner) in ONE transaction, so a run never costs one write per gate:
     *  - [xpQuarters] is the run's XP *after* the daily cap (the caller applies it) and goes into the normal `xp`
     *    counter, so leaderboards, seasons and the profile all see it;
     *  - the run's answers count towards `totalAnswered` / `totalCorrect` (the Daily Study Goal bar and the
     *    "correct answers" milestones read those) and the per-subject answered / correct counters;
     *  - like practice, it counts as a study day for the streak.
     * Missed questions are then added to the student's "mistakes" list, best effort (see [markMissedFromGame]).
     * Nothing is ever deducted: every number only grows.
     */
    suspend fun recordGameRun(
        userId: String,
        xpQuarters: Long,
        answered: Int,
        correct: Int,
        perSubject: Map<String, Pair<Int, Int>>,
        missedQuestions: List<McqQuestion>,
        fallbackDisplayName: String,
    ): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(answered >= 0 && correct in 0..answered && xpQuarters >= 0L)
            if (answered == 0 && xpQuarters == 0L) return Result.success(Unit)

            val safeName = fallbackDisplayName.trim().ifBlank { "Student" }.take(80)
            val subjects = perSubject.filter { (id, counts) -> id.isNotBlank() && counts.first > 0 }.entries.take(30)
            var xpFracBefore = 0
            var xpTotalAfter: XpRules.Total? = null
            val today = todayIso()
            val freezesBefore = readStreakFreezes(uid)
            var streakAdvance: StreakLogic.Advance? = null
            val userRef = db.collection("users").document(uid)

            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val subjectSnaps = subjects.associate { (id, _) ->
                    id to tx.get(userRef.collection("subjectProgress").document(id))
                }

                if (!userSnap.exists()) {
                    val newTotal = XpRules.add(0L, 0, xpQuarters)
                    xpTotalAfter = newTotal
                    tx.set(
                        userRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "dailyGoal" to 20L,
                            "xp" to newTotal.xp,
                            "totalAnswered" to answered.toLong(),
                            "totalCorrect" to correct.toLong(),
                            "streakDays" to 1L,
                            "lastStudyDate" to today,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    streakAdvance = StreakLogic.advance(null, today, 0L, freezesBefore)
                } else {
                    val prevAns = userSnap.getLong("totalAnswered") ?: 0L
                    val prevCor = userSnap.getLong("totalCorrect") ?: 0L
                    val prevXp = userSnap.getLong("xp") ?: 0L
                    xpFracBefore = (userSnap.getLong("xpFrac") ?: 0L).toInt()
                    val newTotal = XpRules.add(prevXp, xpFracBefore, xpQuarters)
                    xpTotalAfter = newTotal
                    val adv = StreakLogic.advance(
                        userSnap.getString("lastStudyDate"), today, userSnap.getLong("streakDays") ?: 1L, freezesBefore,
                    )
                    streakAdvance = adv
                    tx.update(
                        userRef,
                        mapOf(
                            "xp" to newTotal.xp,
                            "totalAnswered" to (prevAns + answered),
                            "totalCorrect" to (prevCor + correct),
                            "streakDays" to adv.newStreak,
                            "lastStudyDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                subjects.forEach { (sid, counts) ->
                    val (subAns, subCor) = counts
                    val subRef = userRef.collection("subjectProgress").document(sid)
                    val snap = subjectSnaps[sid]
                    // The subject's own "xp" counter is left alone: game XP is half-rate and capped, and the
                    // counter is documented as "right answers", which a lane run does not change the meaning of.
                    if (snap == null || !snap.exists()) {
                        tx.set(
                            subRef,
                            mapOf(
                                "subjectId" to sid,
                                "answered" to subAns.toLong(),
                                "correct" to subCor.toLong(),
                                "xp" to 0L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    } else {
                        tx.update(
                            subRef,
                            mapOf(
                                "answered" to ((snap.getLong("answered") ?: 0L) + subAns),
                                "correct" to ((snap.getLong("correct") ?: 0L) + subCor),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            }.await()
            persistXpFrac(uid, xpFracBefore, xpTotalAfter?.frac)
            persistStreakExtras(uid, today, streakAdvance)
            markMissedFromGame(uid, missedQuestions)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    /** Adds the questions missed in a game run to the student's "mistakes" list. One failure never blocks the rest. */
    private suspend fun markMissedFromGame(uid: String, missed: List<McqQuestion>) {
        for (question in missed.distinctBy { it.id }.take(MAX_GAME_MISSED_SAVED)) {
            try {
                val bookmarkRef = db.collection("users").document(uid).collection("bookmarks").document(question.id)
                db.runTransaction { tx ->
                    val snap = tx.get(bookmarkRef)
                    if (!snap.exists()) {
                        tx.set(
                            bookmarkRef,
                            mapOf(
                                "questionId" to question.id,
                                "subjectId" to question.subjectId,
                                "bookmarked" to false,
                                "missed" to true,
                                "wrongCount" to 1L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    } else {
                        tx.update(
                            bookmarkRef,
                            mapOf(
                                "missed" to true,
                                "wrongCount" to ((snap.getLong("wrongCount") ?: 0L) + 1L).coerceAtMost(10_000L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("KnowledgeRun", "missed question not saved: ${e.message}")
            }
        }
    }

    suspend fun toggleBookmark(
        userId: String,
        questionId: String,
        subjectId: String,
    ): Result<Unit> {
        val docPath = "users/$userId/bookmarks/$questionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(questionId.isNotBlank() && subjectId.isNotBlank())
            val bookmarkRef = db.collection("users").document(uid)
                .collection("bookmarks").document(questionId)
            db.runTransaction { tx ->
                val snap = tx.get(bookmarkRef)
                if (!snap.exists()) {
                    tx.set(
                        bookmarkRef,
                        mapOf(
                            "questionId" to questionId,
                            "subjectId" to subjectId,
                            "bookmarked" to true,
                            "missed" to false,
                            "wrongCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    val current = snap.getBoolean("bookmarked") ?: false
                    tx.update(
                        bookmarkRef,
                        mapOf(
                            "bookmarked" to !current,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitMockAttempt(
        userId: String,
        examId: String,
        examTitle: String,
        subjectId: String,
        questions: List<McqQuestion>,
        selectedOptions: List<Int>,
        negativeMarking: Boolean,
        durationSeconds: Long,
        fallbackDisplayName: String,
    ): Result<MockAttempt> {
        val attemptsPath = "users/$userId/mockAttempts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(questions.isNotEmpty() && questions.size <= 50)
            require(questions.size == selectedOptions.size)

            var correct = 0
            var wrong = 0
            var skipped = 0
            val subjectBreakdown = mutableMapOf<String, Pair<Int, Int>>()

            questions.forEachIndexed { idx, q ->
                val picked = selectedOptions[idx]
                val prevPair = subjectBreakdown[q.subjectId] ?: (0 to 0)
                when {
                    picked < 0 -> skipped++
                    picked == q.correctIndex -> {
                        correct++
                        subjectBreakdown[q.subjectId] = (prevPair.first + 1) to (prevPair.second + 1)
                    }
                    else -> {
                        wrong++
                        subjectBreakdown[q.subjectId] = (prevPair.first + 1) to prevPair.second
                    }
                }
            }

            val totalQ = questions.size
            val penalty = if (negativeMarking) wrong * 0.25 else 0.0
            val netScore = (correct.toDouble() - penalty).coerceIn(-50.0, 100.0)
            val maxScore = totalQ.toDouble()
            val accuracy = ((correct * 100.0) / totalQ).toInt().coerceIn(0, 100)
            val xpQuarters = XpRules.quartersFor(correct, wrong)
            var xpFracBefore = 0
            var xpTotalAfter: XpRules.Total? = null
            val today = todayIso()
            val yesterday = yesterdayIso()
            val safeName = fallbackDisplayName.trim().ifBlank { "Student" }.take(80)
            val safeTitle = examTitle.trim().ifBlank { "Mock Test" }.take(120)

            val freezesBefore = readStreakFreezes(uid)
            var streakAdvance: StreakLogic.Advance? = null
            val userRef = db.collection("users").document(uid)
            val attemptRef = userRef.collection("mockAttempts").document()
            val questionIds = questions.map { it.id }
            val optionLongs = selectedOptions.map { it.toLong() }

            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val subjectSnaps = subjectBreakdown.keys.associateWith { sid ->
                    tx.get(userRef.collection("subjectProgress").document(sid))
                }

                tx.set(
                    attemptRef,
                    mapOf(
                        "examId" to examId.take(64),
                        "examTitle" to safeTitle,
                        "subjectId" to subjectId.take(64),
                        "totalQuestions" to totalQ.toLong(),
                        "correctCount" to correct.toLong(),
                        "wrongCount" to wrong.toLong(),
                        "skippedCount" to skipped.toLong(),
                        "score" to netScore,
                        "maxScore" to maxScore,
                        "negativeMarking" to negativeMarking,
                        "durationSeconds" to durationSeconds.coerceIn(0L, 14400L),
                        "accuracyPercent" to accuracy.toLong(),
                        "questionIds" to questionIds,
                        "selectedOptions" to optionLongs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val attemptedInExam = (correct + wrong).toLong()
                if (!userSnap.exists()) {
                    val newTotal = XpRules.add(0L, 0, xpQuarters)
                    xpTotalAfter = newTotal
                    tx.set(
                        userRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "dailyGoal" to 20L,
                            "xp" to newTotal.xp,
                            "totalAnswered" to attemptedInExam,
                            "totalCorrect" to correct.toLong(),
                            "streakDays" to 1L,
                            "lastStudyDate" to today,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    streakAdvance = StreakLogic.advance(null, today, 0L, freezesBefore)
                } else {
                    val prevAns = userSnap.getLong("totalAnswered") ?: 0L
                    val prevCor = userSnap.getLong("totalCorrect") ?: 0L
                    val prevXp = userSnap.getLong("xp") ?: 0L
                    xpFracBefore = (userSnap.getLong("xpFrac") ?: 0L).toInt()
                    val newTotal = XpRules.add(prevXp, xpFracBefore, xpQuarters)
                    xpTotalAfter = newTotal
                    val prevStreak = userSnap.getLong("streakDays") ?: 1L
                    val lastDate = userSnap.getString("lastStudyDate")
                    val adv = StreakLogic.advance(lastDate, today, prevStreak, freezesBefore)
                    streakAdvance = adv
                    val nextStreak = adv.newStreak
                    tx.update(
                        userRef,
                        mapOf(
                            "xp" to newTotal.xp,
                            "totalAnswered" to (prevAns + attemptedInExam),
                            "totalCorrect" to (prevCor + correct.toLong()),
                            "streakDays" to nextStreak,
                            "lastStudyDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                subjectBreakdown.forEach { (sid, counts) ->
                    val (subAns, subCor) = counts
                    if (subAns > 0) {
                        val subRef = userRef.collection("subjectProgress").document(sid)
                        val snap = subjectSnaps[sid]
                        val subXp = XpRules.subjectXpFor(subCor)
                        if (snap == null || !snap.exists()) {
                            tx.set(
                                subRef,
                                mapOf(
                                    "subjectId" to sid,
                                    "answered" to subAns.toLong(),
                                    "correct" to subCor.toLong(),
                                    "xp" to subXp,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            )
                        } else {
                            val prevA = snap.getLong("answered") ?: 0L
                            val prevC = snap.getLong("correct") ?: 0L
                            val prevX = snap.getLong("xp") ?: 0L
                            tx.update(
                                subRef,
                                mapOf(
                                    "answered" to (prevA + subAns.toLong()),
                                    "correct" to (prevC + subCor.toLong()),
                                    "xp" to (prevX + subXp),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            )
                        }
                    }
                }
            }.await()
            persistXpFrac(uid, xpFracBefore, xpTotalAfter?.frac)
            persistStreakExtras(uid, today, streakAdvance)

            Result.success(
                MockAttempt(
                    id = attemptRef.id,
                    examId = examId,
                    examTitle = safeTitle,
                    subjectId = subjectId,
                    totalQuestions = totalQ.toLong(),
                    correctCount = correct.toLong(),
                    wrongCount = wrong.toLong(),
                    skippedCount = skipped.toLong(),
                    score = netScore,
                    maxScore = maxScore,
                    negativeMarking = negativeMarking,
                    durationSeconds = durationSeconds,
                    accuracyPercent = accuracy.toLong(),
                    questionIds = questionIds,
                    selectedOptions = optionLongs,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, attemptsPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMockAttempt(userId: String, attemptId: String): Result<Unit> {
        val docPath = "users/$userId/mockAttempts/$attemptId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(attemptId.isNotBlank())
            db.collection("users").document(uid)
                .collection("mockAttempts").document(attemptId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Per-exam "reset" markers: attempts made at or before the stored instant no longer count towards
     * "questions already answered correctly" for that exam. Emits examKey -> reset time (millis).
     * Stored in its own collection so recording attempts stays untouched.
     */
    fun observeExamResets(userId: String): Flow<Map<String, Long>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/examResets"
        emitAll(
            db.collection("users").document(uid).collection("examResets")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val millis = doc.getTimestamp("resetAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toDate()?.time
                        if (millis == null) null else doc.id to millis
                    }.toMap()
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun resetExamProgress(userId: String, examKey: String): Result<Unit> {
        val path = "users/$userId/examResets/$examKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(examKey.isNotBlank() && examKey.length <= 128 && VALID_ID_REGEX.matches(examKey)) { "Invalid exam." }
            db.collection("users").document(uid).collection("examResets").document(examKey)
                .set(
                    mapOf(
                        "examKey" to examKey,
                        "resetAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** What [applyMonthlyXpReset] did: [reset] is true only when XP was actually reduced. */
    data class MonthlyResetOutcome(
        val reset: Boolean,
        val xpBefore: Long,
        val xpAfter: Long,
    )

    /**
     * Monthly ranking season: the first time the signed-in student's profile is seen in a new month, their XP
     * becomes 25 % of what it was and `xpMonth` records the new season. Profiles that never had a season
     * stamp (older accounts) are only stamped — nobody loses XP on the day this feature is introduced.
     *
     * Runs as its own small transaction, separate from answering questions, so even if it fails (for
     * example the new Firestore rules are not published yet) studying is not affected.
     */
    suspend fun applyMonthlyXpReset(userId: String, monthKey: String): Result<MonthlyResetOutcome> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val userRef = db.collection("users").document(uid)
            val outcome = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) {
                    return@runTransaction MonthlyResetOutcome(false, 0L, 0L)
                }
                val xp = snap.getLong("xp") ?: 0L
                val stored = snap.getString("xpMonth")
                val storedIndex = MonthlyRanking.monthIndex(stored)
                val currentIndex = MonthlyRanking.monthIndex(monthKey)
                // Already in this season, or the device clock is behind the stored season: do nothing.
                if (currentIndex == null || stored == monthKey || (storedIndex != null && storedIndex > currentIndex)) {
                    return@runTransaction MonthlyResetOutcome(false, xp, xp)
                }
                val months = MonthlyRanking.monthsElapsed(stored, monthKey)
                val newXp = MonthlyRanking.carriedXp(xp, months)
                tx.update(
                    userRef,
                    mapOf(
                        "xp" to newXp,
                        "xpMonth" to monthKey,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                MonthlyResetOutcome(months > 0 && newXp != xp, xp, newXp)
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /** Adds [xp] extra XP (battle bonus). Only the XP counter changes; answers are recorded separately. */
    suspend fun awardBonusXp(userId: String, xp: Long): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            if (xp <= 0L) return Result.success(Unit)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (snap.exists()) {
                    val prevXp = snap.getLong("xp") ?: 0L
                    tx.update(
                        userRef,
                        mapOf(
                            "xp" to (prevXp + xp),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    data class ApprovalOutcome(
        val awardedXp: Long,
        val unlockedQuizCreatorBadge: Boolean,
    )

    fun observePublishedQuestions(): Flow<List<McqQuestion>> = flow {
        val uid = requireUserId()
        val path = "questions"
        emitAll(
            db.collection("questions")
                .whereIn("status", listOf("published", "approved"))
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FirestoreQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toMcqQuestionOrNull()
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePersonalQuestions(userId: String): Flow<List<McqQuestion>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "questions"
        emitAll(
            db.collection("questions")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FirestoreQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toMcqQuestionOrNull()
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePendingQuestionsForAdmin(): Flow<List<McqQuestion>> = flow {
        val uid = requireUserId()
        check(isCurrentUserAdmin()) { "Admin privileges required." }
        val path = "questions"
        emitAll(
            db.collection("questions")
                .whereEqualTo("status", "pending")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FirestoreQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toMcqQuestionOrNull()
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    /**
     * `chapterId` is written only when one is set, so questions without a chapter (and a Firestore ruleset that
     * predates chapters) behave exactly as before.
     */
    private fun chapterEntries(chapterId: String): Map<String, Any> {
        val id = chapterId.trim().take(64)
        return if (id.isNotEmpty() && VALID_ID_REGEX.matches(id)) mapOf("chapterId" to id) else emptyMap()
    }

    /** Like [chapterEntries], but an edit that removes the chapter also clears an already stored one. */
    private fun chapterUpdateEntries(existing: DocumentSnapshot, chapterId: String): Map<String, Any> {
        val entries = chapterEntries(chapterId)
        if (entries.isNotEmpty()) return entries
        return if (existing.contains("chapterId")) mapOf("chapterId" to "") else emptyMap()
    }

    suspend fun submitCommunityQuestion(
        questionId: String?,
        authorName: String,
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
    ): Result<String> {
        val rawId = questionId?.trim()?.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }
            ?: "q_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val docPath = "questions/$rawId"
        return try {
            val uid = requireUserId()
            val safeAuthor = authorName.trim().ifBlank { "Student" }.take(80)
            val safeSubject = subjectId.trim().take(64)
            val safeTopic = topic.trim().ifBlank { "General" }.take(80)
            val safeQuestion = questionText.trim().take(600)
            val safeOptions = options.map { it.trim().take(240) }
            val safeExplanation = explanation.trim().take(800)
            val safeClasses = targetClasses.map { it.id }.ifEmpty { listOf("SSC", "HSC", "Admission") }.take(4)
            val safeGroups = targetGroups.map { it.id }.ifEmpty { listOf("Science", "Humanities") }.take(2)

            require(safeSubject.isNotEmpty()) { "Subject is required." }
            require(safeQuestion.length >= 3) { "Question must be at least 3 characters." }
            require(safeOptions.size == 4 && safeOptions.all { it.isNotEmpty() }) { "All 4 options are required." }
            val safeCorrect = correctIndex.coerceIn(0, 3).toLong()

            val qRef = db.collection("questions").document(rawId)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val qSnap = tx.get(qRef)
                val userSnap = tx.get(userRef)

                if (!qSnap.exists()) {
                    tx.set(
                        qRef,
                        mapOf(
                            "userId" to uid,
                            "authorName" to safeAuthor,
                            "status" to "pending",
                            "subjectId" to safeSubject,
                            "topic" to safeTopic,
                            "difficulty" to difficulty.name,
                            "question" to safeQuestion,
                            "options" to safeOptions,
                            "correctIndex" to safeCorrect,
                            "explanation" to safeExplanation,
                            "targetClasses" to safeClasses,
                            "targetGroups" to safeGroups,
                            "rejectionReason" to "",
                            "xpAwarded" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ) + chapterEntries(chapterId)
                    )
                    if (userSnap.exists()) {
                        val prevAdded = userSnap.getLong("questionsAddedCount") ?: 0L
                        tx.update(
                            userRef,
                            mapOf(
                                "questionsAddedCount" to (prevAdded + 1L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                } else {
                    tx.update(
                        qRef,
                        mapOf(
                            "authorName" to safeAuthor,
                            "subjectId" to safeSubject,
                            "topic" to safeTopic,
                            "difficulty" to difficulty.name,
                            "question" to safeQuestion,
                            "options" to safeOptions,
                            "correctIndex" to safeCorrect,
                            "explanation" to safeExplanation,
                            "targetClasses" to safeClasses,
                            "targetGroups" to safeGroups,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ) + chapterUpdateEntries(qSnap, chapterId)
                    )
                }
            }.await()
            Result.success(rawId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approvePendingQuestion(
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
    ): Result<ApprovalOutcome> {
        val docPath = "questions/$questionId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can approve community questions." }
            require(questionId.isNotBlank() && VALID_ID_REGEX.matches(questionId))

            val safeSubject = subjectId.trim().take(64)
            val safeTopic = topic.trim().ifBlank { "General" }.take(80)
            val safeQuestion = questionText.trim().take(600)
            val safeOptions = options.map { it.trim().take(240) }
            val safeExplanation = explanation.trim().take(800)
            val safeClasses = targetClasses.map { it.id }.ifEmpty { listOf("SSC", "HSC", "Admission") }.take(4)
            val safeGroups = targetGroups.map { it.id }.ifEmpty { listOf("Science", "Humanities") }.take(2)
            require(safeSubject.isNotEmpty() && safeQuestion.length >= 3 && safeOptions.size == 4 && safeOptions.all { it.isNotEmpty() })

            val qRef = db.collection("questions").document(questionId)
            val outcome = db.runTransaction { tx ->
                val qSnap = tx.get(qRef)
                check(qSnap.exists()) { "Question no longer exists." }
                val authorUid = qSnap.getString("userId").orEmpty()
                val alreadyAwarded = qSnap.getBoolean("xpAwarded") == true
                val authorRef = if (authorUid.isNotBlank()) db.collection("users").document(authorUid) else null
                val authorSnap = authorRef?.let { tx.get(it) }

                tx.update(
                    qRef,
                    mapOf(
                        "status" to "approved",
                        "subjectId" to safeSubject,
                        "topic" to safeTopic,
                        "difficulty" to difficulty.name,
                        "question" to safeQuestion,
                        "options" to safeOptions,
                        "correctIndex" to correctIndex.coerceIn(0, 3).toLong(),
                        "explanation" to safeExplanation,
                        "targetClasses" to safeClasses,
                        "targetGroups" to safeGroups,
                        "rejectionReason" to "",
                        "xpAwarded" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ) + chapterUpdateEntries(qSnap, chapterId)
                )

                var awardedXp = 0L
                var unlockedBadge = false
                if (!alreadyAwarded && authorRef != null && authorSnap != null && authorSnap.exists()) {
                    val prevXp = authorSnap.getLong("xp") ?: 0L
                    val prevApproved = authorSnap.getLong("approvedQuestionsCount") ?: 0L
                    val nextApproved = prevApproved + 1L
                    val prevAdded = authorSnap.getLong("questionsAddedCount") ?: 0L
                    val nextAdded = maxOf(prevAdded, nextApproved)
                    val existingBadges = (authorSnap.get("badges") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val reachedMilestone = nextApproved >= CommunityConfig.QUIZ_CREATOR_MILESTONE
                    val hasBadgeAlready = CommunityConfig.BADGE_QUIZ_CREATOR in existingBadges
                    val nextBadges = if (reachedMilestone && !hasBadgeAlready) {
                        unlockedBadge = true
                        existingBadges + CommunityConfig.BADGE_QUIZ_CREATOR
                    } else {
                        existingBadges
                    }
                    awardedXp = CommunityConfig.APPROVED_QUESTION_XP_REWARD
                    tx.update(
                        authorRef,
                        mapOf(
                            "xp" to (prevXp + awardedXp),
                            "approvedQuestionsCount" to nextApproved,
                            "questionsAddedCount" to nextAdded,
                            "badges" to nextBadges,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                ApprovalOutcome(awardedXp = awardedXp, unlockedQuizCreatorBadge = unlockedBadge)
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectPendingQuestion(questionId: String, reason: String): Result<Unit> {
        val docPath = "questions/$questionId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can reject community questions." }
            require(questionId.isNotBlank() && VALID_ID_REGEX.matches(questionId))
            db.collection("questions").document(questionId)
                .update(
                    mapOf(
                        "status" to "rejected",
                        "rejectionReason" to reason.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveQuestion(
        questionId: String?,
        authorName: String,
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
    ): Result<String> {
        val rawId = questionId?.trim()?.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }
            ?: "q_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val docPath = "questions/$rawId"
        return try {
            val uid = requireUserId()
            val safeAuthor = authorName.trim().ifBlank { "Admin" }.take(80)
            val safeSubject = subjectId.trim().take(64)
            val safeTopic = topic.trim().ifBlank { "General" }.take(80)
            val safeQuestion = questionText.trim().take(600)
            val safeOptions = options.map { it.trim().take(240) }
            val safeExplanation = explanation.trim().take(800)
            val safeClasses = targetClasses.map { it.id }.ifEmpty { listOf("SSC", "HSC", "Admission") }.take(4)
            val safeGroups = targetGroups.map { it.id }.ifEmpty { listOf("Science", "Humanities") }.take(2)
            val effectiveStatus = if (publishGlobally && isCurrentUserAdmin()) "published" else "private"

            require(safeSubject.isNotEmpty()) { "Subject is required." }
            require(safeQuestion.length >= 3) { "Question must be at least 3 characters." }
            require(safeOptions.size == 4 && safeOptions.all { it.isNotEmpty() }) { "All 4 options are required." }
            val safeCorrect = correctIndex.coerceIn(0, 3).toLong()

            val qRef = db.collection("questions").document(rawId)
            db.runTransaction { tx ->
                val snap = tx.get(qRef)
                if (!snap.exists()) {
                    tx.set(
                        qRef,
                        mapOf(
                            "userId" to uid,
                            "authorName" to safeAuthor,
                            "status" to effectiveStatus,
                            "subjectId" to safeSubject,
                            "topic" to safeTopic,
                            "difficulty" to difficulty.name,
                            "question" to safeQuestion,
                            "options" to safeOptions,
                            "correctIndex" to safeCorrect,
                            "explanation" to safeExplanation,
                            "targetClasses" to safeClasses,
                            "targetGroups" to safeGroups,
                            "rejectionReason" to "",
                            "xpAwarded" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ) + chapterEntries(chapterId)
                    )
                } else {
                    tx.update(
                        qRef,
                        mapOf(
                            "status" to effectiveStatus,
                            "subjectId" to safeSubject,
                            "topic" to safeTopic,
                            "difficulty" to difficulty.name,
                            "question" to safeQuestion,
                            "options" to safeOptions,
                            "correctIndex" to safeCorrect,
                            "explanation" to safeExplanation,
                            "targetClasses" to safeClasses,
                            "targetGroups" to safeGroups,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ) + chapterUpdateEntries(snap, chapterId)
                    )
                }
            }.await()
            Result.success(rawId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Unit> {
        val docPath = "questions/$questionId"
        return try {
            requireUserId()
            require(questionId.isNotBlank() && VALID_ID_REGEX.matches(questionId))
            db.collection("questions").document(questionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedBuiltInQuestionsToFirebase(questions: List<McqQuestion>): Result<Int> {
        val path = "questions"
        return try {
            val uid = requireUserId()
            check(isCurrentUserAdmin()) { "Only admin can upload global built-in questions to Firebase." }

            val existingSnap = db.collection("questions")
                .whereIn("status", listOf("published", "approved"))
                .get()
                .await()
            val existingIds = existingSnap.documents.map { it.id }.toSet()
            val missing = questions.filter { it.id !in existingIds && VALID_ID_REGEX.matches(it.id) }
            if (missing.isEmpty()) {
                return Result.success(0)
            }

            missing.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { q ->
                    val ref = db.collection("questions").document(q.id)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "authorName" to "Testo Official",
                            "status" to "published",
                            "subjectId" to q.subjectId.take(64),
                            "topic" to q.topic.ifBlank { "General" }.take(80),
                            "difficulty" to q.difficulty.name,
                            "question" to q.question.take(600),
                            "options" to q.options.take(4).map { it.take(240) },
                            "correctIndex" to q.correctIndex.coerceIn(0, 3).toLong(),
                            "explanation" to q.explanation.take(800),
                            "targetClasses" to q.targetClasses.map { it.id }.ifEmpty { listOf("SSC", "HSC", "Admission") },
                            "targetGroups" to q.targetGroups.map { it.id }.ifEmpty { listOf("Science", "Humanities") },
                            "rejectionReason" to "",
                            "xpAwarded" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ) + chapterEntries(q.chapterId.orEmpty())
                    )
                }
                batch.commit().await()
            }
            Result.success(missing.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(limitCount: Long = 100L): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .whereGreaterThanOrEqualTo("xp", 0L)
                .orderBy("xp", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseUserProfileSafe(doc) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun fetchLeaderboardOnce(limitCount: Long = 100L): Result<List<UserProfile>> {
        val path = "users"
        return try {
            requireUserId()
            val snapshot = db.collection("users")
                .whereGreaterThanOrEqualTo("xp", 0L)
                .orderBy("xp", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()
            val profiles = snapshot.documents.mapNotNull { doc -> parseUserProfileSafe(doc) }
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private fun parseUserProfileSafe(doc: DocumentSnapshot): UserProfile? {
        if (!doc.exists()) return null
        val direct = runCatching {
            doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()
        if (direct != null && direct.displayName.isNotBlank()) {
            return if (direct.userId.isBlank()) direct.copy(userId = doc.id) else direct
        }
        val data = doc.data ?: return null
        val uid = (data["userId"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
        val name = (data["displayName"] as? String)?.takeIf { it.isNotBlank() } ?: "Student"
        val badgesList = (data["badges"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return UserProfile(
            userId = uid,
            displayName = name,
            dailyGoal = (data["dailyGoal"] as? Number)?.toLong() ?: 20L,
            xp = (data["xp"] as? Number)?.toLong() ?: 0L,
            xpFrac = ((data["xpFrac"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 3L),
            totalAnswered = (data["totalAnswered"] as? Number)?.toLong() ?: 0L,
            totalCorrect = (data["totalCorrect"] as? Number)?.toLong() ?: 0L,
            streakDays = (data["streakDays"] as? Number)?.toLong() ?: 1L,
            lastStudyDate = data["lastStudyDate"] as? String,
            selectedClass = data["selectedClass"] as? String,
            selectedGroup = data["selectedGroup"] as? String,
            approvedQuestionsCount = (data["approvedQuestionsCount"] as? Number)?.toLong() ?: 0L,
            questionsAddedCount = (data["questionsAddedCount"] as? Number)?.toLong() ?: 0L,
            badges = badgesList,
            avatarId = data["avatarId"] as? String,
            institution = (data["institution"] as? String)?.takeIf { it.isNotBlank() },
            xpMonth = data["xpMonth"] as? String,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // ------------------------------------------------------------------ streak calendar + freezes
    // Kept in their own subcollection (users/{uid}/streakLog) and written AFTER the main transaction, best effort:
    // if they cannot be read / written (e.g. rules not deployed yet) answering questions works exactly as before.

    /**
     * Saves the leftover quarter-XP (0..3). Separate and best effort on purpose: the whole-number XP is already
     * saved by the main transaction, so a failure here (for example rules not deployed yet) loses at most a few
     * quarters and never blocks answering.
     */
    private suspend fun persistXpFrac(uid: String, before: Int, after: Int?) {
        if (after == null || after == before) return
        try {
            db.collection("users").document(uid).update("xpFrac", after.toLong()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XpFrac", "xpFrac not saved: ${e.message}")
        }
    }

    private suspend fun readStreakFreezes(uid: String): Int = try {
        val snap = db.collection("users").document(uid).collection("streakLog").document("state").get().await()
        if (snap.exists()) {
            // Reset to 5 at the start of every month.
            StreakLogic.freezesForMonth(
                stored = snap.getLong("freezes")?.toInt(),
                storedMonth = snap.getString("freezeMonth"),
                currentMonth = todayIso().take(7),
            )
        } else {
            StreakLogic.STARTING_FREEZES
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        0
    }

    private suspend fun persistStreakExtras(uid: String, today: String, adv: StreakLogic.Advance?) {
        if (adv == null || !adv.firstActivityToday) return
        try {
            val log = db.collection("users").document(uid).collection("streakLog")
            val batch = db.batch()
            val byMonth = LinkedHashMap<String, Pair<MutableList<String>, MutableList<String>>>()
            fun bucket(iso: String) = byMonth.getOrPut(iso.take(7)) { mutableListOf<String>() to mutableListOf<String>() }
            bucket(today).first.add(today)
            adv.frozenDates.forEach { bucket(it).second.add(it) }
            byMonth.forEach { (month, lists) ->
                val data = HashMap<String, Any>()
                data["month"] = month
                if (lists.first.isNotEmpty()) data["studied"] = FieldValue.arrayUnion(*lists.first.toTypedArray())
                if (lists.second.isNotEmpty()) data["frozen"] = FieldValue.arrayUnion(*lists.second.toTypedArray())
                data["updatedAt"] = FieldValue.serverTimestamp()
                batch.set(log.document(month), data, SetOptions.merge())
            }
            batch.set(
                log.document("state"),
                mapOf(
                    "freezes" to adv.newFreezes.toLong(),
                    "freezeMonth" to today.take(7),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TestoRepository", "Could not save streak calendar", e)
        }
    }

    /** Live freezes + calendar days. Emits an empty [StreakData] (no freezes) when it cannot be read. */
    fun observeStreakData(userId: String): Flow<StreakData> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        emitAll(
            db.collection("users").document(uid).collection("streakLog")
                .snapshots()
                .map { snapshot ->
                    var freezes = StreakLogic.STARTING_FREEZES
                    val studied = LinkedHashSet<String>()
                    val frozen = LinkedHashSet<String>()
                    snapshot.documents.forEach { doc ->
                        if (doc.id == "state") {
                            freezes = StreakLogic.freezesForMonth(
                                stored = doc.getLong("freezes")?.toInt(),
                                storedMonth = doc.getString("freezeMonth"),
                                currentMonth = todayIso().take(7),
                            )
                        } else {
                            (doc.get("studied") as? List<*>)?.mapNotNullTo(studied) { it as? String }
                            (doc.get("frozen") as? List<*>)?.mapNotNullTo(frozen) { it as? String }
                        }
                    }
                    StreakData(freezes, studied, frozen)
                }
        )
    }

    private fun todayIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Calendar.getInstance().time)
    }

    private fun yesterdayIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    private companion object {
        const val MAX_GAME_MISSED_SAVED = 10
        const val ADMIN_EMAIL = "ajijulislamraju8@gmail.com"
        val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
