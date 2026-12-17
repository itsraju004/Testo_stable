package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

const val COMIC_XP = 20L

data class Comic(val id: String, val title: String, val pdfUrl: String, val version: Long)

/** [scope] is one class + topic; [shared] is the same topic in every class. */
data class ComicTarget(val scope: String, val shared: String, val title: String)

fun comicTarget(classId: String, subjectId: String, chapterId: String?, name: String): ComicTarget {
    fun slug(s: String) = s.trim().lowercase().replace(Regex("[/\\s]+"), "-").take(80)
    return ComicTarget("${classId}__${chapterId ?: (subjectId + "__" + slug(name))}", "${subjectId}__${slug(name)}", name)
}

class ComicRepository(context: Context) {
    private val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    fun comics() = callbackFlow {
        val reg = db.collection("comics").addSnapshotListener { snap, _ ->
            snap?.let { q ->
                trySend(q.documents.associate { d ->
                    d.id to Comic(d.id, d.getString("title").orEmpty(), d.getString("pdfUrl").orEmpty(),
                        d.getTimestamp("updatedAt")?.toDate()?.time ?: 0L)
                })
            }
        }
        awaitClose { reg.remove() }
    }

    fun links() = callbackFlow {
        val reg = db.collection("comicLinks").addSnapshotListener { snap, _ ->
            snap?.let { q -> trySend(q.documents.associate { it.id to it.getString("comicId").orEmpty() }) }
        }
        awaitClose { reg.remove() }
    }

    /** Admin only (enforced by the rules). A link is stored only when it differs from the automatic shared id. */
    suspend fun save(target: ComicTarget, comicId: String, title: String, url: String) {
        val batch = db.batch()
        batch.set(db.collection("comics").document(comicId), mapOf(
            "title" to title.take(120), "pdfUrl" to url,
            "updatedBy" to Firebase.auth.currentUser!!.uid, "updatedAt" to FieldValue.serverTimestamp()))
        val link = db.collection("comicLinks").document(target.scope)
        if (comicId == target.shared) batch.delete(link)
        else batch.set(link, mapOf("comicId" to comicId, "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    suspend fun delete(comicId: String) { db.collection("comics").document(comicId).delete().await() }

    /** Records the first completed read and adds the XP in one transaction. Returns true if XP was given. */
    suspend fun claimXp(uid: String, comicId: String): Boolean {
        val user = db.collection("users").document(uid)
        val read = user.collection("comicReads").document(comicId)
        return db.runTransaction { tx ->
            val already = tx.get(read).exists()
            val profile = tx.get(user)
            if (already || !profile.exists()) false else {
                tx.set(read, mapOf("readAt" to FieldValue.serverTimestamp()))
                tx.update(user, mapOf("xp" to (profile.getLong("xp") ?: 0L) + COMIC_XP, "updatedAt" to FieldValue.serverTimestamp()))
                true
            }
        }.await()
    }
}
