package com.example.data

import com.example.model.BattleQuestionDoc
import com.example.model.BattleRoom
import com.example.model.BattleStatus
import com.example.model.NotificationTypes
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Friend battles. A battle is one document (`battles/{id}`) that holds the 10 question snapshots and the live
 * counters of both players. Every write is a small self-contained batch that is independent of the
 * transactions recording answers, so a problem here can never lose practice progress.
 *
 * Battles against a bot never touch Firestore.
 */
class BattleRepository(
    private val db: FirebaseFirestore,
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before battling.")

    private fun battles() = db.collection("battles")

    private fun notificationRef(userId: String, battleId: String) =
        db.collection("users").document(userId).collection("notifications").document("bt_$battleId")

    private fun logStreamError(error: Throwable, path: String) {
        if (error is CancellationException) return
        (error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, path) }
    }

    /** Pending invitations other players sent to [userId]. */
    fun observeIncomingInvites(userId: String): Flow<List<BattleRoom>> = flow {
        requireUserId()
        emitAll(
            battles()
                .whereEqualTo("guestId", userId)
                .whereEqualTo("status", BattleStatus.PENDING)
                .snapshots()
                .map { it.toObjects(BattleRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { logStreamError(it, "battles"); throw it }
        )
    }

    fun observeBattle(battleId: String): Flow<BattleRoom?> = flow {
        requireUserId()
        emitAll(
            battles().document(battleId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BattleRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { logStreamError(it, "battles/$battleId"); throw it }
        )
    }

    /** Sends a battle request to a friend. Returns the new battle id. */
    suspend fun createBattle(
        guestId: String,
        guestName: String,
        guestAvatarId: String?,
        hostName: String,
        hostAvatarId: String?,
        subjectId: String,
        subjectName: String,
        questions: List<BattleQuestionDoc>,
    ): Result<String> {
        val path = "battles"
        return try {
            val uid = requireUserId()
            require(guestId.isNotBlank() && guestId != uid) { "Invalid opponent." }
            val safeHost = hostName.trim().ifBlank { "Student" }.take(80)
            val safeGuest = guestName.trim().ifBlank { "Student" }.take(80)
            val ref = battles().document()
            val battleId = ref.id

            val battle = mutableMapOf<String, Any>(
                "hostId" to uid,
                "guestId" to guestId,
                "hostName" to safeHost,
                "guestName" to safeGuest,
                "subjectId" to subjectId.take(64),
                "subjectName" to subjectName.take(80),
                "status" to BattleStatus.PENDING,
                "questions" to questions.map { q ->
                    val item = mutableMapOf<String, Any>(
                        "id" to q.id,
                        "subjectId" to q.subjectId,
                        "topic" to q.topic,
                        "question" to q.question,
                        "options" to q.options,
                        "correctIndex" to q.correctIndex,
                        "explanation" to q.explanation,
                    )
                    // Only community-contributed questions carry a contributor name.
                    q.authorName.trim().takeIf { it.isNotEmpty() }?.let { item["authorName"] = it.take(80) }
                    item
                },
                "hostAnswered" to 0L,
                "hostCorrect" to 0L,
                "hostDone" to false,
                "hostTotalMs" to 0L,
                "guestAnswered" to 0L,
                "guestCorrect" to 0L,
                "guestDone" to false,
                "guestTotalMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val notification = mutableMapOf<String, Any>(
                "type" to NotificationTypes.BATTLE_REQUEST,
                "fromUserId" to uid,
                "fromName" to safeHost,
                "battleId" to battleId,
                "message" to "$safeHost আপনাকে $subjectName বিষয়ে ব্যাটলে ডেকেছেন ⚔️",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            hostAvatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)?.let { avatar ->
                battle["hostAvatarId"] = avatar
                notification["fromAvatarId"] = avatar
            }
            guestAvatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)?.let { battle["guestAvatarId"] = it }

            val batch = db.batch()
            batch.set(ref, battle)
            batch.set(notificationRef(guestId, battleId), notification)
            batch.commit().await()
            Result.success(battleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** The invited friend accepts (the battle starts) or declines. */
    suspend fun respond(battleId: String, accept: Boolean): Result<Unit> {
        val path = "battles/$battleId"
        return try {
            val uid = requireUserId()
            val update: Map<String, Any> = if (accept) {
                mapOf("status" to BattleStatus.ACTIVE, "startedAt" to FieldValue.serverTimestamp())
            } else {
                mapOf("status" to BattleStatus.DECLINED)
            }
            val batch = db.batch()
            batch.update(battles().document(battleId), update)
            batch.delete(notificationRef(uid, battleId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** The host withdraws a request that has not been answered yet. */
    suspend fun cancel(battleId: String, guestId: String): Result<Unit> {
        val path = "battles/$battleId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(battles().document(battleId), mapOf("status" to BattleStatus.CANCELLED))
            batch.delete(notificationRef(guestId, battleId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Writes this player's own counters (never the opponent's). */
    suspend fun pushProgress(
        battleId: String,
        iAmHost: Boolean,
        answered: Int,
        correct: Int,
        done: Boolean,
        totalMs: Long,
    ): Result<Unit> {
        val path = "battles/$battleId"
        return try {
            requireUserId()
            val prefix = if (iAmHost) "host" else "guest"
            battles().document(battleId).update(
                mapOf(
                    "${prefix}Answered" to answered.toLong(),
                    "${prefix}Correct" to correct.toLong(),
                    "${prefix}Done" to done,
                    "${prefix}TotalMs" to totalMs.coerceAtLeast(0L),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
