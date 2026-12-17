package com.example.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Phone (system tray) notifications through Firebase Cloud Messaging.
 *
 * The app only stores this device's FCM token under `users/{uid}/fcmTokens/{token}`; the Cloud Functions in
 * `/functions` do the actual sending (friend request, comment, reply, heart, shared achievement, announcement,
 * admin broadcast). Nothing here touches existing data, and every call is best-effort: a failure is logged and
 * never breaks the app.
 */
object PushNotifications {
    const val CHANNEL_ID = "testo_general"
    const val TOPIC_ALL = "all"
    private const val TAG = "Push"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Testo নোটিফিকেশন", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "বন্ধুর অনুরোধ, মন্তব্য, লাইক ও ঘোষণা"
            }
        )
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Saves this device's token for the signed-in user and subscribes to the "all users" topic. */
    suspend fun register() {
        try {
            val uid = Firebase.auth.currentUser?.uid ?: return
            val token = FirebaseMessaging.getInstance().token.await()
            saveToken(uid, token)
            FirebaseMessaging.getInstance().subscribeToTopic(TOPIC_ALL).await()
        } catch (e: Exception) {
            Log.w(TAG, "register failed: ${e.message}")
        }
    }

    /** Called from [TestoMessagingService.onNewToken]. */
    suspend fun saveToken(uid: String, token: String) {
        try {
            Firebase.firestore.collection("users").document(uid)
                .collection("fcmTokens").document(token)
                .set(mapOf("token" to token, "platform" to "android", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "saveToken failed: ${e.message}")
        }
    }

    /** Stops pushes for the account that is signing out (must run while still signed in). */
    suspend fun unregister() {
        try {
            val uid = Firebase.auth.currentUser?.uid ?: return
            val token = FirebaseMessaging.getInstance().token.await()
            Firebase.firestore.collection("users").document(uid)
                .collection("fcmTokens").document(token).delete().await()
            FirebaseMessaging.getInstance().unsubscribeFromTopic(TOPIC_ALL).await()
        } catch (e: Exception) {
            Log.w(TAG, "unregister failed: ${e.message}")
        }
    }

    fun show(context: Context, title: String, body: String, id: Int = System.currentTimeMillis().toInt()) {
        if (!canPost(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Testo" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // permission revoked meanwhile
        }
    }
}
