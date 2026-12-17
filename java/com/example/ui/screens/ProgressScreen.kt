package com.example.ui.screens

import com.example.ui.components.NextMilestoneBlock
import com.example.ui.components.QuizCreatorBadge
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.Achievement
import com.example.model.CommunityConfig
import com.example.model.FriendWithProfile
import com.example.model.LeaderboardData
import com.example.model.MockAttempt
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectProgress
import com.example.model.StreakData
import com.example.model.UiState
import com.example.ui.components.StreakCalendarCard
import com.example.model.UserProfile
import com.example.model.studyTrackLabel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticCrimson
import com.example.ui.theme.SemanticCrimsonSoft
import com.example.ui.theme.SemanticEmerald
import com.example.ui.theme.SemanticEmeraldSoft
import java.text.SimpleDateFormat
import java.util.Locale

/** Parts of the profile / progress page that can be opened on their own from the profile menu. */
enum class ProgressFocus { CALENDAR, MISTAKES_ACCURACY, MOCK_HISTORY }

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
    streakData: StreakData = StreakData(),
    // When set, only that part of the profile page is shown (used by the profile menu shortcuts).
    focus: ProgressFocus? = null,
    // Social sections (moved here from Home). All optional so the screen still works on its own.
    friendCount: Int? = null,
    friends: List<FriendWithProfile> = emptyList(),
    pendingFriendRequests: Int = 0,
    feedState: UiState<List<Achievement>> = UiState.Success(emptyList()),
    feedAuthorNameOf: (Achievement) -> String = { it.authorName },
    onOpenFriends: () -> Unit = {},
    onFindFriends: () -> Unit = {},
    onOpenAchievementFeed: () -> Unit = {},
) {
    val profile = (profileState as? UiState.Success)?.data
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }
    val progressList = (subjectProgressState as? UiState.Success)?.data.orEmpty()
    val progressMap = progressList.associateBy { it.subjectId }
    val attempts = (mockAttemptsState as? UiState.Success)?.data.orEmpty()
    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()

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
        if (focus == null) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "অগ্রগতি ও প্রোফাইল",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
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
                            .size(42.dp)
                            .testTag("open_account_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ManageAccounts,
                            contentDescription = "Account and study goal",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Profile Summary Card
        item {
            val summaryApproved = profile?.approvedQuestionsCount ?: 0L
            ProfileSummaryCard(
                displayName = displayName,
                avatarId = profile?.avatarId,
                photoUrl = photoUrl,
                classText = studyTrackLabel(activeClass, activeGroup),
                institution = profile?.institution,
                rankText = rankText,
                xp = profile?.xp ?: 0L,
                streakDays = profile?.streakDays ?: 1L,
                accuracyPercent = overallAcc,
                hasQuizCreatorBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (profile?.badges.orEmpty()) ||
                    summaryApproved >= CommunityConfig.QUIZ_CREATOR_MILESTONE,
                friendCount = if (isGuest) null else friendCount?.toLong(),
            )
        }

        // Overview Metrics Card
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
                    ProgressMetric(label = "সামগ্রিক নির্ভুলতা", value = "$overallAcc%", color = SemanticEmerald)
                    ProgressMetric(label = "মোট মক টেস্ট", value = "${attempts.size}", color = MaterialTheme.colorScheme.primary)
                    ProgressMetric(label = "সর্বোচ্চ মক", value = "$bestMockAcc%", color = SemanticAmber)
                }
            }
        }

        // Friends: its own section (list, requests, search)
        item(key = "profile_friends_section") {
            FriendsSectionCard(
                isGuest = isGuest,
                friendCount = friendCount,
                friends = friends,
                pendingRequests = pendingFriendRequests,
                onOpenFriends = onOpenFriends,
                onFindFriends = onFindFriends,
            )
        }

        // Achievement feed: a separate section of its own
        item(key = "profile_feed_section") {
            AchievementFeedSectionCard(
                isGuest = isGuest,
                feed = feedState,
                authorNameOf = feedAuthorNameOf,
                onOpenFeed = onOpenAchievementFeed,
            )
        }

        }

        if (focus == null || focus == ProgressFocus.CALENDAR) {
        // Monthly streak calendar + streak freezes
        item(key = "profile_streak_calendar") {
            StreakCalendarCard(
                leaderboard = (leaderboardState as? UiState.Success)?.data?.entries.orEmpty().let { list ->
                    val me = (leaderboardState as? UiState.Success)?.data?.currentUserEntry
                    if (me != null && list.none { it.userId == me.userId }) list + me else list
                },
                streakDays = profile?.streakDays ?: 1L,
                lastStudyDate = profile?.lastStudyDate,
                streakData = streakData,
            )
        }

        }

        if (focus == null || focus == ProgressFocus.MISTAKES_ACCURACY) {
        // Revision Banks (Bookmarks & Mistakes)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RevisionBankCard(
                    title = "বুকমার্ক",
                    count = bookmarkedCount,
                    icon = Icons.Rounded.Bookmark,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenBookmarksPractice,
                    modifier = Modifier.weight(1f),
                )
                RevisionBankCard(
                    title = "ভুল প্রশ্ন",
                    count = mistakesCount,
                    icon = Icons.Rounded.ErrorOutline,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    iconTint = SemanticCrimson,
                    onClick = onOpenMistakesPractice,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        }

        if (focus == null) {
        // Community Contribution & Quiz Creator Badge Card
        item {
            val approvedCount = profile?.approvedQuestionsCount ?: 0L
            val totalSubmitted = profile?.questionsAddedCount ?: 0L
            val currentXp = profile?.xp ?: 0L
            val hasBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (profile?.badges.orEmpty()) ||
                approvedCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
            val badgeProgress = (approvedCount.toFloat() / CommunityConfig.QUIZ_CREATOR_MILESTONE.toFloat())
                .coerceIn(0f, 1f)

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NextMilestoneBlock(
                        streakDays = profile?.streakDays ?: 0L,
                        totalCorrect = profile?.totalCorrect ?: 0L,
                        examsCompleted = ((mockAttemptsState as? UiState.Success)?.data?.size ?: 0).toLong(),
                        approvedQuestions = approvedCount,
                        hasQuizCreatorBadge = hasBadge,
                    )

                    Text(
                        text = "মোট XP: $currentXp · অনুমোদিত প্রশ্ন: $approvedCount/${CommunityConfig.QUIZ_CREATOR_MILESTONE} · জমা দেওয়া: $totalSubmitted টি",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = onOpenQuestionManager,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text("প্রশ্ন জমা ও স্ট্যাটাস দেখুন (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP)")
                    }
                }
            }
        }

        }

        if (focus == null || focus == ProgressFocus.MISTAKES_ACCURACY) {
        // Subject-wise Accuracy Card (Unified Sapphire Clean Bars)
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
                    Column {
                        Text(
                            text = "বিষয়ভিত্তিক নির্ভুলতা (Accuracy)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "প্রতিটি বিষয়ে আপনার সঠিক উত্তরের হার",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    activeSubjects.forEach { subject ->
                        val prog = progressMap[subject.id]
                        val ans = prog?.answered ?: 0L
                        val cor = prog?.correct ?: 0L
                        val pct = if (ans > 0L) (cor.toFloat() / ans.toFloat()).coerceIn(0f, 1f) else 0f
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
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (ans > 0L) "$pctInt% ($cor/$ans)" else "০%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ans > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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

        if (focus == null || focus == ProgressFocus.MOCK_HISTORY) {
        item {
            Text(
                text = "মক টেস্ট হিস্ট্রি",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (attempts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            modifier = Modifier.size(38.dp),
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RevisionBankCard(
    title: String,
    count: Int,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                color = containerColor,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "$count প্রশ্ন",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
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
    } ?: "এইমাত্র"
    val isLight = MaterialTheme.colorScheme.background.red >= 0.5f
    val passed = attempt.accuracyPercent >= 60L

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (passed) {
                    if (isLight) SemanticEmeraldSoft else SemanticEmerald.copy(alpha = 0.2f)
                } else {
                    if (isLight) SemanticCrimsonSoft else SemanticCrimson.copy(alpha = 0.2f)
                },
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${attempt.accuracyPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (passed) SemanticEmerald else SemanticCrimson,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attempt.examTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "স্কোর %.2f/%.0f · %d/%d সঠিক · %s",
                        attempt.score,
                        attempt.maxScore,
                        attempt.correctCount,
                        attempt.totalQuestions,
                        dateLabel,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(44.dp),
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
