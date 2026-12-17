package com.example.push

import android.content.Context
import android.util.Log
import com.example.model.AppNotification
import com.example.model.NotificationTypes
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

/** True while one of the app's screens is visible (set from MainActivity.onStart / onStop). */
object AppForeground {
    @Volatile
    var visible: Boolean = false
}

/**
 * Phone alerts that work WITHOUT the Cloud Functions: the same in-app notification documents the notification
 * screen reads (`users/{uid}/notifications`) are turned into system notifications when the app is in the
 * background — through a live listener while the app process is alive, and through a periodic background
 * check ([NotificationSyncWorker]) when it is not. The Cloud Function push (instant) and this fallback never
 * double up: every notification id is remembered in [seen], whichever path shows it first wins.
 */
object NotificationSync {
    private const val TAG = "NotificationSync"
    private const val PREFS = "testo_push_state"
    private const val KEY_SEEN = "seen_ids"
    private const val KEY_WATERMARK = "watermark_"
    private const val MAX_SEEN = 300

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Marks [id] as shown; returns false if it was already shown before (so the caller must not show it again). */
    @Synchronized
    fun markShown(context: Context, id: String): Boolean {
        if (id.isBlank()) return true
        val p = prefs(context)
        val seen = p.getString(KEY_SEEN, "").orEmpty().split('|').filter { it.isNotBlank() }.toMutableList()
        if (id in seen) return false
        seen.add(id)
        val trimmed = if (seen.size > MAX_SEEN) seen.takeLast(MAX_SEEN) else seen
        p.edit().putString(KEY_SEEN, trimmed.joinToString("|")).apply()
        return true
    }

    /** Only notifications newer than this are shown, so turning the feature on never replays old history. */
    private fun watermark(context: Context, uid: String): Long {
        val p = prefs(context)
        val key = KEY_WATERMARK + uid
        if (!p.contains(key)) {
            val now = System.currentTimeMillis()
            p.edit().putLong(key, now).apply()
            return now
        }
        return p.getLong(key, 0L)
    }

    private fun advanceWatermark(context: Context, uid: String, to: Long) {
        val p = prefs(context)
        val key = KEY_WATERMARK + uid
        if (to > p.getLong(key, 0L)) p.edit().putLong(key, to).apply()
    }

    fun titleFor(type: String): String = when (type) {
        NotificationTypes.FRIEND_REQUEST -> "নতুন বন্ধুত্বের অনুরোধ"
        NotificationTypes.COMMENT -> "নতুন মন্তব্য"
        NotificationTypes.COMMENT_REPLY -> "মন্তব্যের উত্তর"
        NotificationTypes.BATTLE_REQUEST -> "ব্যাটল চ্যালেঞ্জ ⚔️"
        NotificationTypes.IMPOSTOR_INVITE -> "স্পট দ্য ইম্পোস্টর 🕵️"
        NotificationTypes.ACHIEVEMENT_LIKE, NotificationTypes.COMMENT_LIKE -> "নতুন ❤️"
        NotificationTypes.ACHIEVEMENT_SHARED -> "বন্ধুর নতুন অর্জন"
        else -> "Testo"
    }

    fun bodyFor(n: AppNotification): String {
        val who = n.fromName.ifBlank { "কেউ" }
        return when (n.type) {
            NotificationTypes.COMMENT -> "$who আপনার অর্জনে মন্তব্য করেছেন"
            NotificationTypes.COMMENT_REPLY -> "$who আপনার মন্তব্যের উত্তর দিয়েছেন"
            NotificationTypes.FRIEND_REQUEST -> "$who আপনাকে বন্ধুত্বের অনুরোধ পাঠিয়েছেন"
            NotificationTypes.BATTLE_REQUEST -> "$who আপনাকে ব্যাটেলে চ্যালেঞ্জ করেছেন"
            NotificationTypes.IMPOSTOR_INVITE -> "$who আপনাকে ইম্পোস্টর ম্যাচে ডেকেছেন"
            NotificationTypes.ACHIEVEMENT_LIKE -> "$who আপনার অর্জনে ❤️ দিয়েছেন"
            NotificationTypes.COMMENT_LIKE -> "$who আপনার মন্তব্যে ❤️ দিয়েছেন"
            NotificationTypes.ACHIEVEMENT_SHARED -> "$who একটি নতুন অর্জন শেয়ার করেছেন 🎉"
            else -> n.message.ifBlank { who }
        }
    }

    private fun showIfNew(context: Context, n: AppNotification): Boolean {
        if (n.read || n.id.isBlank()) return false
        if (!markShown(context, n.id)) return false
        PushNotifications.show(
            context = context.applicationContext,
            title = titleFor(n.type),
            body = bodyFor(n),
            id = n.id.hashCode(),
        )
        return true
    }

    /**
     * Live listener (call while signed in). Shows system notifications for new unread documents, but only while
     * the app is in the background (in the foreground the notification screen already shows them).
     */
    fun startListener(context: Context, uid: String): ListenerRegistration {
        val app = context.applicationContext
        val start = watermark(app, uid)
        return Firebase.firestore.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    if (error != null) Log.w(TAG, "listener: ${error.message}")
                    return@addSnapshotListener
                }
                var newest = 0L
                snapshot.documentChanges
                    .filter { it.type == DocumentChange.Type.ADDED }
                    .mapNotNull { runCatching { it.document.toObject(AppNotification::class.java) }.getOrNull() }
                    .filter { it.createdAtMillis > start }
                    .sortedBy { it.createdAtMillis }
                    .forEach { n ->
                        newest = maxOf(newest, n.createdAtMillis)
                        if (AppForeground.visible) {
                            markShown(app, n.id) // seen in the app; never alert for it later
                        } else {
                            showIfNew(app, n)
                        }
                    }
                if (newest > 0L) advanceWatermark(app, uid, newest)
            }
    }

    /** One background check (used by the periodic worker). Returns how many alerts were shown. */
    suspend fun checkNow(context: Context, uid: String): Int {
        val app = context.applicationContext
        val start = watermark(app, uid)
        val snapshot = Firebase.firestore.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .get().await()
        val fresh = snapshot.documents
            .mapNotNull { runCatching { it.toObject(AppNotification::class.java) }.getOrNull() }
            .filter { it.createdAtMillis > start }
            .sortedBy { it.createdAtMillis }
        var shown = 0
        fresh.forEach { n ->
            if (!AppForeground.visible && showIfNew(app, n)) shown++ else markShown(app, n.id)
        }
        fresh.maxOfOrNull { it.createdAtMillis }?.let { advanceWatermark(app, uid, it) }
        return shown
    }
}
