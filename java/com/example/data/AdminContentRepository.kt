package com.example.data

import com.example.model.AdminContentRules
import com.example.model.CloudMockTemplate
import com.example.model.CustomAvatar
import com.example.model.UserPhotoRules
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
 * Content only the admin can add — new avatars (`avatars`) and new ready-made mock tests
 * (`mockTemplates`). Every signed-in student can read both; the Firestore rules allow writes for the admin only.
 * A failure here never touches studying: these collections are separate from answers, attempts and XP.
 */
class AdminContentRepository(
    private val db: FirebaseFirestore,
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun requireAdmin(): String {
        val user = auth.currentUser ?: throw IllegalStateException("User must be signed in.")
        check(user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            "শুধু অ্যাডমিন এটি করতে পারবেন।"
        }
        return user.uid
    }

    // ------------------------------------------------------------------ avatars

    fun observeAvatars(): Flow<List<CustomAvatar>> = flow {
        requireUserId()
        emitAll(
            db.collection("avatars")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(CustomAvatar::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        .filter { it.id.isNotBlank() && it.imageData.isNotBlank() }
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (error !is CancellationException) {
                        (error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, "avatars") }
                    }
                    throw error
                }
        )
    }

    /** [imageBase64] is a Base64 (no wrapping) JPEG, already shrunk by the caller. Returns the new avatar id. */
    suspend fun addAvatar(name: String, imageBase64: String): Result<String> {
        val path = "avatars"
        return try {
            val uid = requireAdmin()
            val cleanName = name.trim().take(AdminContentRules.MAX_AVATAR_NAME)
            require(cleanName.isNotEmpty()) { "Avatar-এর একটি নাম দিন।" }
            require(imageBase64.isNotEmpty() && imageBase64.length <= AdminContentRules.MAX_AVATAR_BASE64_CHARS) {
                "ছবিটি অনেক বড় — ছোট একটি ছবি বেছে নিন।"
            }
            val id = AdminContentRules.newAvatarId()
            db.collection("avatars").document(id).set(
                mapOf(
                    "name" to cleanName,
                    "imageData" to imageBase64,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAvatar(avatarId: String): Result<Unit> {
        val path = "avatars/$avatarId"
        return try {
            requireAdmin()
            db.collection("avatars").document(avatarId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------ own profile picture

    /**
     * Saves the signed-in student's own gallery picture ([imageBase64]: a Base64 JPEG already shrunk by the
     * caller) to `userPhotos/u_<uid>` and returns the avatar id to put on the profile. Open to every signed-in
     * student — but only for their own id (enforced by the Firestore rules).
     */
    suspend fun uploadMyPhoto(imageBase64: String): Result<String> {
        val path = "userPhotos"
        return try {
            val uid = requireUserId()
            val id = UserPhotoRules.avatarIdFor(uid) ?: throw IllegalStateException("এই অ্যাকাউন্টে ছবি আপলোড সম্ভব নয়।")
            require(imageBase64.isNotEmpty() && imageBase64.length <= AdminContentRules.MAX_AVATAR_BASE64_CHARS) {
                "ছবিটি অনেক বড় — ছোট একটি ছবি বেছে নিন।"
            }
            db.collection("userPhotos").document(id).set(
                mapOf(
                    "imageData" to imageBase64,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /** One student's picture (Base64 JPEG), or null if they have none. Throws on network / permission errors. */
    suspend fun fetchUserPhoto(avatarId: String): String? {
        requireUserId()
        val snap = db.collection("userPhotos").document(avatarId).get().await()
        return snap.getString("imageData")?.takeIf { it.isNotBlank() }
    }

    // ------------------------------------------------------------------ mock tests

    fun observeMockTemplates(): Flow<List<CloudMockTemplate>> = flow {
        requireUserId()
        emitAll(
            db.collection("mockTemplates")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(CloudMockTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        .filter { it.id.isNotBlank() && it.title.isNotBlank() }
                }
                .catch { error ->
                    if (error !is CancellationException) {
                        (error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, "mockTemplates") }
                    }
                    throw error
                }
        )
    }

    suspend fun addMockTemplate(
        title: String,
        subtitle: String,
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        tag: String,
        targetClasses: List<String>,
    ): Result<Unit> {
        val path = "mockTemplates"
        return try {
            val uid = requireAdmin()
            val cleanTitle = title.trim().take(AdminContentRules.MAX_TITLE)
            require(cleanTitle.length >= 3) { "পরীক্ষার নাম কমপক্ষে ৩ অক্ষরের হতে হবে।" }
            val id = AdminContentRules.newTemplateId()
            db.collection("mockTemplates").document(id).set(
                mapOf(
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim().take(AdminContentRules.MAX_SUBTITLE),
                    "subjectId" to subjectId.ifBlank { "all" },
                    "questionCount" to questionCount.coerceIn(1, CloudMockTemplate.MAX_QUESTIONS).toLong(),
                    "durationMinutes" to durationMinutes.coerceIn(1, CloudMockTemplate.MAX_MINUTES).toLong(),
                    "negativeMarking" to negativeMarking,
                    "tag" to tag.trim().ifBlank { "Admin" }.take(AdminContentRules.MAX_TAG),
                    "targetClasses" to targetClasses.distinct(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMockTemplate(templateId: String): Result<Unit> {
        val path = "mockTemplates/$templateId"
        return try {
            requireAdmin()
            db.collection("mockTemplates").document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        // Same admin as TestoRepository / firestore.rules.
        const val ADMIN_EMAIL = "ajijulislamraju8@gmail.com"
    }
}
