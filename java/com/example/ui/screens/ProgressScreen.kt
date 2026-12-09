package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.CommunityConfig
import com.example.model.LeaderboardData
import com.example.model.MockAttempt
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectProgress
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoGold
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProgressScreen(
    displayName: String,
    photoUrl: String?,
    isGuest: Boolean,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    leaderboardState: UiState<LeaderboardData>,
    profileState: UiState<UserProfile?>,
    subjectProgressState: UiState<List<SubjectProgress>>,
    mockAttemptsState: UiState<List<MockAttempt>>,
    bookmarksState: UiState<List<QuestionBookmark>>,
    onOpenClassGroupSwitcher: () -> Unit,
    onOpenBookmarksPractice: () -> Unit,
    onOpenMistakesPractice: () -> Unit,
    onOpenAttemptReview: (MockAttempt) -> Unit,
    onDeleteAttempt: (String) -> Unit,
    onOpenProfileSheet: () -> Unit,
    onOpenQuestionManager: () -> Unit,
) {
    val profile = (profileState as? UiState.Success)?.data
    val progressList = (subjectProgressState as? UiState.Success)?.data.orEmpty()
    val progressMap = progressList.associateBy { it.subjectId }
    val attempts = (mockAttemptsState as? UiState.Success)?.data.orEmpty()
    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }

    val bookmarkedCount = bookmarks.count { it.bookmarked }
    val mistakesCount = bookmarks.count { it.missed }
    val totalAnswered = profile?.totalAnswered ?: 0L
    val totalCorrect = profile?.totalCorrect ?: 0L
    val overallAcc = if (totalAnswered > 0L) ((totalCorrect * 100L) / totalAnswered).toInt() else 0
    val bestMockAcc = attempts.maxOfOrNull { it.accuracyPercent.toInt() } ?: 0

    val leaderboardData = (leaderboardState as? UiState.Success)?.data
    val myEntry = leaderboardData?.currentUserEntry
    val rankText = if (isGuest || leaderboardData == null || myEntry == null) {
        "—"
    } else if (leaderboardData.isRankBeyondLimit) {
        "#100+"
    } else {
        "#${myEntry.rank}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "প্রোফাইল",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ClassGroupBadge(
                        activeClass = activeClass,
                        activeGroup = activeGroup,
                        onClick = onOpenClassGroupSwitcher,
                    )
                    IconButton(
                        onClick = onOpenProfileSheet,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_account_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ManageAccounts,
                            contentDescription = "Account and study goal",
                        )
                    }
                }
            }
        }

        // Profile summary (avatar, name, class, rank)
        item {
            val summaryApproved = profile?.approvedQuestionsCount ?: 0L
            ProfileSummaryCard(
                displayName = displayName,
                avatarId = profile?.avatarId,
                photoUrl = photoUrl,
                classText = "${activeClass.label} · ${activeGroup.label}",
                rankText = rankText,
                xp = profile?.xp ?: 0L,
                streakDays = profile?.streakDays ?: 1L,
                accuracyPercent = overallAcc,
                hasQuizCreatorBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (profile?.badges.orEmpty()) ||
                    summaryApproved >= CommunityConfig.QUIZ_CREATOR_MILESTONE,
            )
        }

        // Overview Metrics Card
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
                    ProgressMetric(label = "Overall Acc.", value = "$overallAcc%", color = TestoEmerald)
                    ProgressMetric(label = "Mocks Taken", value = "${attempts.size}", color = MaterialTheme.colorScheme.primary)
                    ProgressMetric(label = "Best Mock", value = "$bestMockAcc%", color = TestoGold)
                }
            }
        }

        // Revision Banks (Bookmarks & Mistakes)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RevisionBankCard(
                    title = "Bookmarks",
                    count = bookmarkedCount,
                    icon = Icons.Rounded.Bookmark,
                    accent = TestoGold,
                    onClick = onOpenBookmarksPractice,
                    modifier = Modifier.weight(1f),
                )
                RevisionBankCard(
                    title = "Mistakes Bank",
                    count = mistakesCount,
                    icon = Icons.Rounded.ErrorOutline,
                    accent = TestoCrimson,
                    onClick = onOpenMistakesPractice,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Community Contribution & Quiz Creator Badge Card
        item {
            val approvedCount = profile?.approvedQuestionsCount ?: 0L
            val totalSubmitted = profile?.questionsAddedCount ?: 0L
            val currentXp = profile?.xp ?: 0L
            val hasBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (profile?.badges.orEmpty()) ||
                approvedCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
            val badgeProgress = (approvedCount.toFloat() / CommunityConfig.QUIZ_CREATOR_MILESTONE.toFloat()).coerceIn(0f, 1f)

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = TestoGold,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Quiz Creator ব্যাজ ও অবদান",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            color = if (hasBadge) TestoEmerald.copy(alpha = 0.16f) else TestoGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = if (hasBadge) "Quiz Creator ✓" else "$approvedCount / ${CommunityConfig.QUIZ_CREATOR_MILESTONE}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasBadge) TestoEmerald else TestoGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { badgeProgress },
                        color = if (hasBadge) TestoEmerald else TestoGold,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Text(
                        text = "মোট XP: $currentXp · অনুমোদিত প্রশ্ন: $approvedCount/${CommunityConfig.QUIZ_CREATOR_MILESTONE} · জমা দেওয়া: $totalSubmitted টি",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = onOpenQuestionManager,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        Text("প্রশ্ন জমা ও স্ট্যাটাস দেখুন (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP)")
                    }
                }
            }
        }

        // Subject Mastery Canvas Chart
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
                        text = "Subject Mastery Breakdown",
                        style = MaterialTheme.typography.titleLarge,
                    )

                    activeSubjects.forEach { subject ->
                        val prog = progressMap[subject.id]
                        val ans = prog?.answered ?: 0L
                        val cor = prog?.correct ?: 0L
                        val pct = if (ans > 0L) (cor.toFloat() / ans.toFloat()).coerceIn(0f, 1f) else 0f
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
                                )
                                Text(
                                    text = if (ans > 0L) "$cor/$ans ($pctInt%)" else "Not practiced",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (ans > 0L) subject.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        size = Size(width = (size.width * pct).coerceAtLeast(size.height), height = size.height),
                                        cornerRadius = radius,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Mock Test History",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        if (attempts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HistoryEdu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = stringResource(id = R.string.no_attempts_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(id = R.string.no_attempts_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(attempts, key = { it.id.ifBlank { "${it.examId}_${it.durationSeconds}" } }) { attempt ->
                MockAttemptRow(
                    attempt = attempt,
                    onClick = { onOpenAttemptReview(attempt) },
                    onDelete = {
                        if (attempt.id.isNotBlank()) onDeleteAttempt(attempt.id)
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ProgressMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MonoMetricStyle, color = color)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RevisionBankCard(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = "$count Qs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MockAttemptRow(
    attempt: MockAttempt,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = attempt.createdAt?.toDate()?.let { date ->
        SimpleDateFormat("MMM d, h:mm a", Locale.US).format(date)
    } ?: "Just now"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (attempt.accuracyPercent >= 60L) TestoEmerald.copy(alpha = 0.14f)
                else TestoCrimson.copy(alpha = 0.14f),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${attempt.accuracyPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (attempt.accuracyPercent >= 60L) TestoEmerald else TestoCrimson,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attempt.examTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Score %.2f/%.0f · %d/%d correct · %s",
                        attempt.score,
                        attempt.maxScore,
                        attempt.correctCount,
                        attempt.totalQuestions,
                        dateLabel,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete attempt",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

