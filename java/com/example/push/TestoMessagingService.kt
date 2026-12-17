package com.example.push

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TestoMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        scope.launch { PushNotifications.saveToken(uid, token) }
    }

    /**
     * The Cloud Functions send data-only messages, so this runs whether the app is open, in the background or
     * closed, and the tray notification is always built here (same channel, same look). [NotificationSync.markShown]
     * keeps the server push and the on-device fallback from alerting twice for the same notification.
     */
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.data["title"] ?: message.notification?.title.orEmpty()
        val body = message.data["body"] ?: message.notification?.body.orEmpty()
        if (body.isBlank() && title.isBlank()) return
        val nid = message.data["nid"].orEmpty()
        if (nid.isNotBlank() && !NotificationSync.markShown(applicationContext, nid)) return
        PushNotifications.show(
            applicationContext, title, body,
            id = if (nid.isNotBlank()) nid.hashCode() else System.currentTimeMillis().toInt(),
        )
    }
}
