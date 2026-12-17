package com.example.data

import com.example.model.ImpostorConfig
import com.example.model.ImpostorPlayerState
import com.example.model.ImpostorRanking
import com.example.model.ImpostorRoomStatus
import com.example.model.ImpostorRound
import com.example.model.ImpostorStatement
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

/** A room as the screens see it (parsed by hand, so the document can evolve without model annotations). */
data class ImpostorRoomState(
    val id: String,
    val code: String,
    val hostId: String,
    val status: String,
    val maxPlayers: Int,
    val subjectName: String,
    val rounds: List<ImpostorRound>,
    /** In join order. */
    val players: List<ImpostorPlayerState>,
) {
    val isLobby: Boolean get() = status == ImpostorRoomStatus.LOBBY
    val isActive: Boolean get() = status == ImpostorRoomStatus.ACTIVE
    val isClosed: Boolean get() = status == ImpostorRoomStatus.CANCELLED
    val isFull: Boolean get() = players.size >= maxPlayers
}

/**
 * Spot the Impostor matches for 2 to 4 players: `impostorRooms/{roomId}`. Like Battles, one document holds a
 * snapshot of the rounds (so everyone sees identical statements) and every player only ever writes their OWN
 * `progress.{uid}` entry; only the host changes `status`. Solo games never touch Firestore.
 */
class ImpostorRoomRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in to play a match.")

    private fun rooms() = db.collection("impostorRooms")

    private fun notificationRef(userId: String, roomId: String) =
        db.collection("users").document(userId).collection("notifications").document("si_$roomId")

    fun observeRoom(roomId: String): Flow<ImpostorRoomState?> = flow {
        requireUserId()
        emitAll(
            rooms().document(roomId).snapshots()
                .map { snap -> if (snap.exists()) parse(snap) else null }
                .catch { logError(it, "impostorRooms/$roomId"); throw it },
        )
    }

    /** Creates a lobby with the host already seated. Returns the room id. */
    suspend fun createRoom(
        hostName: String,
        hostAvatarId: String?,
        hostCharacterId: String,
        subjectName: String,
        maxPlayers: Int,
        rounds: List<ImpostorRound>,
    ): Result<ImpostorRoomState> {
        val path = "impostorRooms"
        return try {
            val uid = requireUserId()
            require(rounds.size >= ImpostorConfig.MIN_ROUNDS) { "Not enough rounds." }
            val limit = maxPlayers.coerceIn(ImpostorConfig.MIN_PLAYERS, ImpostorConfig.MAX_PLAYERS)
            val name = hostName.trim().ifBlank { "Student" }.take(80)
            val ref = rooms().document()
            val code = ImpostorRanking.newRoomCode()
            val data = mapOf(
                "hostId" to uid,
                "code" to code,
                "status" to ImpostorRoomStatus.LOBBY,
                "maxPlayers" to limit.toLong(),
                "subjectName" to subjectName.take(80),
                "rounds" to rounds.map(::roundToMap),
                "playerIds" to listOf(uid),
                "players" to mapOf(uid to playerMap(name, hostAvatarId, hostCharacterId)),
                "progress" to mapOf(uid to progressMap(0, 0, 0, 0L, false)),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(data).await()
            Result.success(
                ImpostorRoomState(
                    id = ref.id, code = code, hostId = uid, status = ImpostorRoomStatus.LOBBY, maxPlayers = limit,
                    subjectName = subjectName, rounds = rounds,
                    players = listOf(ImpostorPlayerState(uid, name, hostAvatarId, characterId = hostCharacterId)),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Looks a lobby up by its 5-character code and joins it. */
    suspend fun joinByCode(code: String, name: String, avatarId: String?, characterId: String): Result<String> {
        val path = "impostorRooms"
        return try {
            requireUserId()
            val clean = ImpostorRanking.normaliseCode(code)
            require(ImpostorRanking.isValidCode(clean)) { "Invalid room code." }
            val hits = rooms()
                .whereEqualTo("code", clean)
                .whereEqualTo("status", ImpostorRoomStatus.LOBBY)
                .limit(1)
                .get().await()
            val doc = hits.documents.firstOrNull() ?: throw NoSuchElementException("Room not found.")
            joinRoom(doc.id, name, avatarId, characterId).getOrThrow()
            Result.success(doc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /** Joins a lobby by id (friend invitations). Joining a room you are already in is fine. */
    suspend fun joinRoom(roomId: String, name: String, avatarId: String?, characterId: String): Result<Unit> {
        val path = "impostorRooms/$roomId"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().ifBlank { "Student" }.take(80)
            val ref = rooms().document(roomId)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                check(snap.exists()) { "Room not found." }
                val state = parse(snap)
                if (state.players.any { it.userId == uid }) return@runTransaction
                check(state.isLobby) { "This match has already started." }
                check(!state.isFull) { "Room is full." }
                tx.update(
                    ref,
                    mapOf(
                        "playerIds" to FieldValue.arrayUnion(uid),
                        "players.$uid" to playerMap(safeName, avatarId, characterId),
                        "progress.$uid" to progressMap(0, 0, 0, 0L, false),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Sends a friend an invitation notification for a lobby the host owns. */
    suspend fun inviteFriend(roomId: String, friendId: String, hostName: String, hostAvatarId: String?, code: String): Result<Unit> {
        val path = "users/$friendId/notifications"
        return try {
            val uid = requireUserId()
            require(friendId.isNotBlank() && friendId != uid) { "Invalid friend." }
            val who = hostName.trim().ifBlank { "Student" }.take(80)
            val note = mutableMapOf<String, Any>(
                "type" to NotificationTypes.IMPOSTOR_INVITE,
                "fromUserId" to uid,
                "fromName" to who,
                "battleId" to roomId, // the notification schema has one id slot for matches; it carries the room id here
                "message" to "$who আপনাকে 'স্পট দ্য ইম্পোস্টর' ম্যাচে ডেকেছেন 🕵️ (কোড: $code)",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            hostAvatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)?.let { note["fromAvatarId"] = it }
            notificationRef(friendId, roomId).set(note).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Host only: starts the match (needs at least [ImpostorConfig.MIN_PLAYERS] players). */
    suspend fun start(roomId: String): Result<Unit> {
        val path = "impostorRooms/$roomId"
        return try {
            val uid = requireUserId()
            val ref = rooms().document(roomId)
            db.runTransaction { tx ->
                val state = parse(tx.get(ref))
                check(state.hostId == uid) { "Only the host can start the match." }
                check(state.isLobby) { "Match already started." }
                check(state.players.size >= ImpostorConfig.MIN_PLAYERS) { "Need at least 2 players." }
                tx.update(ref, mapOf("status" to ImpostorRoomStatus.ACTIVE, "startedAt" to FieldValue.serverTimestamp()))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Writes this player's own live line (never anyone else's). */
    suspend fun pushProgress(roomId: String, score: Int, caught: Int, roundsDone: Int, totalMs: Long, finished: Boolean): Result<Unit> {
        val path = "impostorRooms/$roomId"
        return try {
            val uid = requireUserId()
            rooms().document(roomId)
                .update("progress.$uid", progressMap(score, caught, roundsDone, totalMs, finished))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Host closes a lobby that never started (the invitations become stale and are ignored). */
    suspend fun cancel(roomId: String): Result<Unit> {
        val path = "impostorRooms/$roomId"
        return try {
            requireUserId()
            rooms().document(roomId).update("status", ImpostorRoomStatus.CANCELLED).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------------------------------------- mapping

    private fun logError(error: Throwable, path: String) {
        if (error is CancellationException) return
        (error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, path) }
    }

    private fun playerMap(name: String, avatarId: String?, characterId: String): Map<String, Any> {
        val m = mutableMapOf<String, Any>("name" to name, "character" to characterId.take(24))
        avatarId?.trim()?.takeIf { it.isNotEmpty() }?.take(40)?.let { m["avatarId"] = it }
        return m
    }

    private fun progressMap(score: Int, caught: Int, roundsDone: Int, totalMs: Long, finished: Boolean): Map<String, Any> =
        mapOf(
            "score" to score.toLong(),
            "caught" to caught.toLong(),
            "roundsDone" to roundsDone.toLong(),
            "totalMs" to totalMs.coerceAtLeast(0L),
            "finished" to finished,
        )

    private fun roundToMap(r: ImpostorRound): Map<String, Any> = mapOf(
        "id" to r.id.take(120),
        "subjectId" to r.subjectId.take(64),
        "topic" to r.topic.take(80),
        "statements" to r.statements.map {
            mapOf("text" to it.text.take(500), "questionId" to it.questionId.take(64), "isImpostor" to it.isImpostor)
        },
        "impostorIndex" to r.impostorIndex.toLong(),
        "explanation" to r.explanation.take(300),
        "impostorQuestionId" to r.impostorQuestionId.take(64),
    )

    @Suppress("UNCHECKED_CAST")
    private fun parse(snap: DocumentSnapshot): ImpostorRoomState {
        val data = snap.data ?: emptyMap()
        val playerIds = (data["playerIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val players = data["players"] as? Map<String, Any?> ?: emptyMap()
        val progress = data["progress"] as? Map<String, Any?> ?: emptyMap()
        val roster = playerIds.map { id ->
            val p = players[id] as? Map<String, Any?> ?: emptyMap()
            val g = progress[id] as? Map<String, Any?> ?: emptyMap()
            ImpostorPlayerState(
                userId = id,
                name = (p["name"] as? String).orEmpty().ifBlank { "Student" },
                avatarId = p["avatarId"] as? String,
                characterId = p["character"] as? String ?: "",
                score = (g["score"] as? Number)?.toInt() ?: 0,
                caught = (g["caught"] as? Number)?.toInt() ?: 0,
                roundsDone = (g["roundsDone"] as? Number)?.toInt() ?: 0,
                totalMs = (g["totalMs"] as? Number)?.toLong() ?: 0L,
                finished = g["finished"] as? Boolean ?: false,
            )
        }
        val rounds = (data["rounds"] as? List<*>)?.mapNotNull { raw ->
            val m = raw as? Map<String, Any?> ?: return@mapNotNull null
            val statements = (m["statements"] as? List<*>)?.mapNotNull { s ->
                val sm = s as? Map<String, Any?> ?: return@mapNotNull null
                ImpostorStatement(
                    text = sm["text"] as? String ?: return@mapNotNull null,
                    questionId = sm["questionId"] as? String ?: "",
                    isImpostor = sm["isImpostor"] as? Boolean ?: false,
                )
            } ?: return@mapNotNull null
            val idx = (m["impostorIndex"] as? Number)?.toInt() ?: return@mapNotNull null
            if (statements.size != ImpostorConfig.STATEMENTS_PER_ROUND || idx !in statements.indices) return@mapNotNull null
            ImpostorRound(
                id = m["id"] as? String ?: "",
                subjectId = m["subjectId"] as? String ?: "",
                topic = m["topic"] as? String ?: "",
                statements = statements,
                impostorIndex = idx,
                explanation = m["explanation"] as? String ?: "",
                impostorQuestionId = m["impostorQuestionId"] as? String ?: "",
            )
        } ?: emptyList()
        return ImpostorRoomState(
            id = snap.id,
            code = data["code"] as? String ?: "",
            hostId = data["hostId"] as? String ?: "",
            status = data["status"] as? String ?: ImpostorRoomStatus.LOBBY,
            maxPlayers = ((data["maxPlayers"] as? Number)?.toInt() ?: 2)
                .coerceIn(ImpostorConfig.MIN_PLAYERS, ImpostorConfig.MAX_PLAYERS),
            subjectName = data["subjectName"] as? String ?: "",
            rounds = rounds,
            players = roster,
        )
    }
}
