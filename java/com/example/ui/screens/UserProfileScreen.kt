package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.CommunityConfig
import com.example.model.LeaderboardEntry
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectProgress
import com.example.model.UiState
import com.example.ui.components.AvatarImage
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoGold

/**
 * Shared header used on the user's own Profile page and when visiting another user's profile.
 */
@Composable
fun ProfileSummaryCard(
    displayName: String,
    avatarId: String?,
    photoUrl: String?,
    classText: String,
    rankText: String,
    xp: Long,
    streakDays: Long,
    accuracyPercent: Int,
    hasQuizCreatorBadge: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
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
                    size = 72.dp,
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hasQuizCreatorBadge) {
                        Surface(
                            color = TestoEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = TestoEmerald,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = CommunityConfig.BADGE_QUIZ_CREATOR,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TestoEmerald,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ProfileStat(label = "Rank", value = rankText, color = TestoCrimson, tag = "profile_rank_value")
                ProfileStat(label = "XP", value = "$xp", color = TestoGold, tag = "profile_xp_value")
                ProfileStat(label = "Streak", value = "${streakDays}d", color = TestoEmerald, tag = "profile_streak_value")
                ProfileStat(
                    label = "Accuracy",
                    value = "$accuracyPercent%",
                    color = MaterialTheme.colorScheme.primary,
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
            style = MaterialTheme.typography.labelMedium,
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
) {
    BackHandler(onBack = onClose)

    val studyClass = StudyClass.fromId(entry.selectedClass)
    val studyGroup = StudyGroup.fromId(entry.selectedGroup)
    val classText = listOfNotNull(studyClass?.label, studyGroup?.label).joinToString(" · ").ifBlank { "—" }
    val accuracy = if (entry.totalAnswered > 0L) {
        ((entry.totalCorrect * 100L) / entry.totalAnswered).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val hasBadge = CommunityConfig.BADGE_QUIZ_CREATOR in entry.badges ||
        entry.approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
        modifier = Modifier
            .fillMaxSize()
            .testTag("user_profile_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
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
                    text = "প্রোফাইল",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    ProfileSummaryCard(
                        displayName = entry.displayName,
                        avatarId = entry.avatarId,
                        photoUrl = null,
                        classText = classText,
                        rankText = "#${entry.rank}",
                        xp = entry.xp,
                        streakDays = entry.streakDays,
                        accuracyPercent = accuracy,
                        hasQuizCreatorBadge = hasBadge,
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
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
                                label = "MCQ Solved",
                                value = "${entry.totalAnswered}",
                                color = MaterialTheme.colorScheme.primary,
                                tag = "user_profile_answered",
                            )
                            ProfileStat(
                                label = "Correct",
                                value = "${entry.totalCorrect}",
                                color = TestoEmerald,
                                tag = "user_profile_correct",
                            )
                            ProfileStat(
                                label = "Approved Qs",
                                value = "${entry.approvedQuestionsCount}",
                                color = TestoGold,
                                tag = "user_profile_approved",
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Subject Progress",
                                style = MaterialTheme.typography.titleLarge,
                            )

                            when (progressState) {
                                is UiState.Loading -> {
                                    Text(
                                        text = "লোড হচ্ছে...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                is UiState.Error -> {
                                    Text(
                                        text = "প্রোগ্রেস লোড করা যায়নি।",
                                        style = MaterialTheme.typography.bodyMedium,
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
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        practiced.forEach { prog ->
                                            val subject = QuestionBank.subjectById(
                                                id = prog.subjectId,
                                                studyClass = studyClass ?: StudyClass.HSC,
                                                studyGroup = studyGroup ?: StudyGroup.SCIENCE,
                                            )
                                            val pct = (prog.correct.toFloat() / prog.answered.toFloat()).coerceIn(0f, 1f)
                                            val pctInt = (pct * 100).toInt()
                                            val trackColor = MaterialTheme.colorScheme.surfaceVariant

                                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = subject.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${prog.correct}/${prog.answered} ($pctInt%)",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = subject.accentColor,
                                                    )
                                                }
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(10.dp)
                                                ) {
                                                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                                    drawRoundRect(
                                                        color = trackColor,
                                                        size = size,
                                                        cornerRadius = radius,
                                                    )
                                                    if (pct > 0f) {
                                                        drawRoundRect(
                                                            color = subject.accentColor,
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

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
