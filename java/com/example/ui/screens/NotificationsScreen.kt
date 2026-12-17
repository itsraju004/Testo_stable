package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.PurpoEmptyState
import com.example.model.PurpoState
import com.example.model.AppNotification
import com.example.model.NotificationTypes
import com.example.model.UiState
import com.example.ui.components.AvatarImage
import com.example.viewmodel.SocialViewModel

@Composable
fun NotificationsScreen(
    social: SocialViewModel,
    isGuest: Boolean,
    onOpenNotification: (AppNotification) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val state by social.notificationsState.collectAsStateWithLifecycle()
    val unread by social.unreadNotificationCount.collectAsStateWithLifecycle()

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("notifications_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notifications_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "নোটিফিকেশন",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (unread > 0) {
                    TextButton(
                        onClick = social::markAllNotificationsRead,
                        modifier = Modifier.testTag("notifications_mark_all"),
                    ) { Text("সব পড়া হয়েছে") }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            if (isGuest || !social.isAvailable) {
                CenteredMessage("নোটিফিকেশন পেতে Google দিয়ে সাইন-ইন করুন।")
                return@Column
            }
            when (val s = state) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                is UiState.Error -> CenteredMessage(s.message)
                is UiState.Success -> if (s.data.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        PurpoEmptyState(
                            state = PurpoState.SLEEP,
                            title = "কোনো নোটিফিকেশন নেই",
                            body = "নতুন কিছু এলে এখানে দেখতে পাবে।",
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(s.data, key = { it.id }) { item ->
                            NotificationRow(item) {
                                social.markNotificationRead(item)
                                onOpenNotification(item)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NotificationRow(item: AppNotification, onClick: () -> Unit) {
    val highlight = if (item.read) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    }
    val text = when {
        item.message.isNotBlank() -> item.message
        item.type == NotificationTypes.COMMENT -> "${item.fromName} আপনার অর্জনে মন্তব্য করেছেন"
        item.type == NotificationTypes.COMMENT_REPLY -> "${item.fromName} আপনার মন্তব্যের উত্তর দিয়েছেন"
        item.type == NotificationTypes.FRIEND_REQUEST -> "${item.fromName} আপনাকে বন্ধুত্বের অনুরোধ পাঠিয়েছেন"
        item.type == NotificationTypes.ACHIEVEMENT_LIKE -> "${item.fromName} আপনার অর্জনে ❤️ দিয়েছেন"
        item.type == NotificationTypes.COMMENT_LIKE -> "${item.fromName} আপনার মন্তব্যে ❤️ দিয়েছেন"
        item.type == NotificationTypes.ACHIEVEMENT_SHARED -> "${item.fromName} একটি নতুন অর্জন শেয়ার করেছেন 🎉"
        else -> item.fromName
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlight)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("notification_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AvatarImage(avatarId = item.fromAvatarId, fallbackName = item.fromName, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold,
            )
            Text(
                relativeTimeBn(item.createdAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!item.read) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
