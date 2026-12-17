package com.example.ui.screens

import com.example.ui.components.QuizCreatorBadge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.QuestionBank
import com.example.model.Achievement
import com.example.model.CommunityConfig
import com.example.model.FriendStatus
import com.example.model.LeaderboardEntry
import com.example.model.ProfileSocialData
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectProgress
import com.example.model.UiState
import com.example.ui.components.AvatarImage
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald

/**
 * Shared header used on the user's own Profile page and when visiting another user's profile.
 */
@Composable
fun ProfileSummaryCard(
    displayName: String,
    avatarId: String?,
    photoUrl: String?,
    classText: String,
    institution: String? = null,
    rankText: String,
    xp: Long,
    streakDays: Long,
    accuracyPercent: Int,
    hasQuizCreatorBadge: Boolean,
    modifier: Modifier = Modifier,
    /** Total friends; null while unknown (then nothing is shown). */
    friendCount: Long? = null,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_summary_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AvatarImage(
                    avatarId = avatarId,
                    fallbackName = displayName,
                    size = 64.dp,
                    photoUrl = photoUrl,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = classText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!institution.isNullOrBlank()) {
                        Text(
                            text = "🏫 $institution",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_institution"),
                        )
                    }
                    if (friendCount != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("profile_friend_count"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.People,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$friendCount জন বন্ধু",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (hasQuizCreatorBadge) {
                        QuizCreatorBadge()
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ProfileStat(
                    label = "র‍্যাংক",
                    value = rankText,
                    color = MaterialTheme.colorScheme.primary,
                    tag = "profile_rank_value",
                )
                ProfileStat(
                    label = "XP",
                    value = "$xp",
                    color = SemanticAmber,
                    tag = "profile_xp_value",
                )
                ProfileStat(
                    label = "স্ট্রিক",
                    value = "${streakDays}d",
                    color = SemanticEmerald,
                    tag = "profile_streak_value",
                )
                ProfileStat(
                    label = "নির্ভুলতা",
                    value = "$accuracyPercent%",
                    color = MaterialTheme.colorScheme.onSurface,
                    tag = "profile_accuracy_value",
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(
    label: String,
    value: String,
    color: Color,
    tag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag(tag),
    ) {
        Text(text = value, style = MonoMetricStyle, color = color)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Read-only profile of another student, opened by tapping a name in the Ranking list.
 */
@Composable
fun UserProfileScreen(
    entry: LeaderboardEntry,
    progressState: UiState<List<SubjectProgress>>,
    onClose: () -> Unit,
    social: ProfileSocialData? = null,
    friendStatus: FriendStatus = FriendStatus.SELF,
    currentUserId: String = "",
    canInteract: Boolean = false,
    onAddFriend: () -> Unit = {},
    onAcceptFriend: () -> Unit = {},
    onCancelRequest: () -> Unit = {},
    onRemoveFriend: () -> Unit = {},
    onLikeAchievement: (Achievement) -> Unit = {},
    onCommentAchievement: (Achievement) -> Unit = {},
) {
    BackHandler(onBack = onClose)
    var confirmRemoveFriend by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    if (confirmRemoveFriend) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRemoveFriend = false },
            title = { Text("বন্ধুত্ব মুছবেন?") },
            text = { Text("${entry.displayName} আপনার বন্ধুতালিকা থেকে সরে যাবেন।") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        confirmRemoveFriend = false
                        onRemoveFriend()
                    },
                    modifier = Modifier.testTag("profile_remove_friend_confirm"),
                ) { Text("মুছুন") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmRemoveFriend = false }) { Text("থাক") }
            },
        )
    }
    val studyClass = StudyClass.fromId(entry.selectedClass)
    val studyGroup = StudyGroup.fromId(entry.selectedGroup)
    val classText = listOfNotNull(studyClass?.label, studyGroup?.label)
        .joinToString(" · ")
        .ifBlank { "—" }
    val accuracy = if (entry.totalAnswered > 0L) {
        ((entry.totalCorrect * 100L) / entry.totalAnswered).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val hasBadge = CommunityConfig.BADGE_QUIZ_CREATOR in entry.badges ||
        entry.approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("user_profile_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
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
                                .testTag("user_profile_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                        Text(
                            text = "শিক্ষার্থীর প্রোফাইল",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    ProfileSummaryCard(
                        displayName = entry.displayName,
                        avatarId = entry.avatarId,
                        photoUrl = null,
                        classText = classText,
                        institution = entry.institution,
                        rankText = if (entry.rank > 0) "#${entry.rank}" else "—",
                        xp = entry.xp,
                        streakDays = entry.streakDays,
                        accuracyPercent = accuracy,
                        hasQuizCreatorBadge = hasBadge,
                        friendCount = social?.friendCount,
                    )
                }

                if (friendStatus != FriendStatus.SELF) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FriendActionButton(
                                status = friendStatus,
                                onAdd = onAddFriend,
                                onAccept = onAcceptFriend,
                                onCancel = onCancelRequest,
                                modifier = Modifier.weight(1f),
                            )
                            if (friendStatus == FriendStatus.FRIENDS) {
                                androidx.compose.material3.TextButton(
                                    onClick = { confirmRemoveFriend = true },
                                    modifier = Modifier.testTag("profile_remove_friend"),
                                ) { Text("বন্ধুত্ব মুছুন") }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ProfileStat(
                                label = "সমাধান",
                                value = "${entry.totalAnswered}",
                                color = MaterialTheme.colorScheme.primary,
                                tag = "user_profile_answered",
                            )
                            ProfileStat(
                                label = "সঠিক",
                                value = "${entry.totalCorrect}",
                                color = SemanticEmerald,
                                tag = "user_profile_correct",
                            )
                            ProfileStat(
                                label = "অনুমোদিত প্রশ্ন",
                                value = "${entry.approvedQuestionsCount}",
                                color = SemanticAmber,
                                tag = "user_profile_approved",
                            )
                        }
                    }
                }

                item {
                    val fillColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "বিষয়ভিত্তিক অগ্রগতি",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )

                            when (progressState) {
                                is UiState.Loading -> {
                                    Text(
                                        text = "লোড হচ্ছে...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                is UiState.Error -> {
                                    Text(
                                        text = "প্রোগ্রেস লোড করা যায়নি।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }

                                is UiState.Success -> {
                                    val practiced = progressState.data
                                        .filter { it.answered > 0L }
                                        .sortedByDescending { it.answered }
                                    if (practiced.isEmpty()) {
                                        Text(
                                            text = "এখনো কোনো বিষয়ে প্র্যাকটিস করেনি।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        practiced.forEach { prog ->
                                            val subject = QuestionBank.subjectById(
                                                id = prog.subjectId,
                                                studyClass = studyClass ?: StudyClass.HSC,
                                                studyGroup = studyGroup ?: StudyGroup.SCIENCE,
                                            )
                                            val pct = (prog.correct.toFloat() / prog.answered.toFloat())
                                                .coerceIn(0f, 1f)
                                            val pctInt = (pct * 100).toInt()
                                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = subject.name,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${prog.correct}/${prog.answered} ($pctInt%)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(7.dp),
                                                ) {
                                                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                                    drawRoundRect(
                                                        color = trackColor,
                                                        size = size,
                                                        cornerRadius = radius,
                                                    )
                                                    if (pct > 0f) {
                                                        drawRoundRect(
                                                            color = fillColor,
                                                            size = Size(
                                                                width = (size.width * pct).coerceAtLeast(size.height),
                                                                height = size.height,
                                                            ),
                                                            cornerRadius = radius,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (social != null) {
                    item { BadgesSection(social.milestones) }
                    item {
                        Text(
                            text = "অর্জন",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("profile_achievements_title"),
                        )
                    }
                    when (val a = social.achievements) {
                        is UiState.Loading -> item {
                            Text(
                                "লোড হচ্ছে...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        is UiState.Error -> item {
                            Text(a.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }

                        is UiState.Success -> if (a.data.isEmpty()) {
                            item {
                                Text(
                                    "এখনো কোনো অর্জন শেয়ার করা হয়নি।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(a.data, key = { it.id }) { achievement ->
                                AchievementCard(
                                    achievement = achievement,
                                    authorName = entry.displayName,
                                    authorAvatarId = entry.avatarId,
                                    authorHasCreatorBadge = hasBadge,
                                    currentUserId = currentUserId,
                                    canInteract = canInteract,
                                    onLike = { onLikeAchievement(achievement) },
                                    onComment = { onCommentAchievement(achievement) },
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
