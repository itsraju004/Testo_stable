package com.example.push

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Ask for the notification permission once (Android 13+) and register this phone for pushes.
 * Call it only for signed-in (non-guest) users.
 */
@Composable
fun PushSetup(userId: String) {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Fallback that needs no server: alerts for new in-app notifications while the app is in the background,
    // plus a periodic check when the app is closed.
    androidx.compose.runtime.DisposableEffect(userId) {
        val registration = NotificationSync.startListener(context, userId)
        NotificationSyncWorker.schedule(context)
        onDispose { registration.remove() }
    }

    LaunchedEffect(userId) {
        PushNotifications.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PushNotifications.canPost(context) && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PushNotifications.register()
    }
}
