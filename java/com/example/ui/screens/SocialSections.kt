package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Achievement
import com.example.model.FriendWithProfile
import com.example.model.UiState
import com.example.ui.components.AvatarImage

/**
 * The two social sections of the Profile page. They are deliberately separate cards: "Friends" (people,
 * requests, search) and "Achievement feed" (what friends achieved). Each opens its own screen.
 */
@Composable
fun FriendsSectionCard(
    isGuest: Boolean,
    friendCount: Int?,
    friends: List<FriendWithProfile>,
    pendingRequests: Int,
    onOpenFriends: () -> Unit,
    onFindFriends: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_friends_section"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BadgedBox(
                    badge = {
                        if (pendingRequests > 0) Badge { Text(pendingRequests.toString()) }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "বন্ধু",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when {
                            isGuest -> "বন্ধু যোগ করতে Google দিয়ে সাইন-ইন করুন"
                            pendingRequests > 0 -> "$pendingRequests টি নতুন বন্ধুত্বের অনুরোধ"
                            friendCount == null -> "লোড হচ্ছে..."
                            friendCount == 0 -> "এখনো কোনো বন্ধু নেই — বন্ধু যোগ করুন"
                            else -> "$friendCount জন বন্ধু"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("profile_friends_summary"),
                    )
                }
            }

            if (!isGuest && friends.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    friends.take(PREVIEW_AVATARS).forEach { friend ->
                        AvatarImage(
                            avatarId = friend.avatarId,
                            fallbackName = friend.displayName,
                            size = 34.dp,
                        )
                    }
                    val more = friends.size - PREVIEW_AVATARS
                    if (more > 0) {
                        Text(
                            text = "+$more",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenFriends,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_open_friends_button"),
                ) {
                    Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  বন্ধুরা", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onFindFriends,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_find_friends_button"),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  খুঁজুন", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun AchievementFeedSectionCard(
    isGuest: Boolean,
    feed: UiState<List<Achievement>>,
    authorNameOf: (Achievement) -> String,
    onOpenFeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_feed_section"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "অর্জন ফিড",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "আপনার ও বন্ধুদের মাইলস্টোন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when {
                isGuest -> FeedNote("অর্জন ফিড দেখতে Google দিয়ে সাইন-ইন করুন।")
                feed is UiState.Loading -> FeedNote("লোড হচ্ছে...")
                feed is UiState.Error -> FeedNote(feed.message)
                feed is UiState.Success -> {
                    val latest = feed.data.take(PREVIEW_ACHIEVEMENTS)
                    if (latest.isEmpty()) {
                        FeedNote("এখনো কোনো অর্জন নেই। মাইলস্টোন ছুঁলে এখানে দেখা যাবে।")
                    } else {
                        latest.forEach { achievement ->
                            FeedPreviewRow(achievement, authorNameOf(achievement))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenFeed,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_open_feed_button"),
            ) {
                Text("পুরো ফিড দেখুন")
            }
        }
    }
}

@Composable
private fun FeedNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FeedPreviewRow(achievement: Achievement, authorName: String) {
    val def = achievement.definition
    val tint = milestoneColor(def?.type)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(milestoneIcon(def?.type), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = authorName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = def?.titleBn ?: achievement.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = relativeTimeBn(achievement.createdAtMillis),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val PREVIEW_AVATARS = 6
private const val PREVIEW_ACHIEVEMENTS = 2
