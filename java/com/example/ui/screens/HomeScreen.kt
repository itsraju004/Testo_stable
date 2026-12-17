package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.AppUpdate
import com.example.model.CommunityConfig
import com.example.model.Greeting
import com.example.model.McqQuestion
import com.example.model.MockExamTemplate
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.SubjectProgress
import com.example.model.UiState
import com.example.ui.components.QuizCreatorBadge
import com.example.model.MilestoneGoals
import com.example.model.xpLabel
import com.example.model.UserProfile
import java.util.Calendar
import com.example.model.CatAction
import com.example.model.CatCoach
import com.example.model.CatInput
import com.example.model.CatSubjectStat
import com.example.model.MockAttempt
import com.example.model.MonthlyRanking
import com.example.model.QuestionBookmark
import com.example.model.studyTrackLabel
import com.example.ui.components.PurpoCoachCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.components.AvatarImage
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald

@Composable
fun HomeScreen(
    displayName: String,
    photoUrl: String?,
    isGuest: Boolean,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    mergedQuestions: List<McqQuestion>,
    profileState: UiState<UserProfile?>,
    subjectProgressState: UiState<List<SubjectProgress>>,
    updatesState: UiState<List<AppUpdate>>,
    isAdminUser: Boolean,
    isBusy: Boolean,
    onOpenProfileSheet: () -> Unit,
    onQuickPractice: (String) -> Unit,
    onStartMockTemplate: (MockExamTemplate) -> Unit,
    onOpenMockHub: () -> Unit,
    onOpenQuestionManager: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onPostUpdate: (title: String, body: String, onSuccess: () -> Unit) -> Unit,
    onSendPush: ((title: String, body: String, onSuccess: () -> Unit) -> Unit)? = null,
    onDeleteUpdate: (String) -> Unit,
    unreadNotifications: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onOpenSocial: () -> Unit = {},
    mockAttempts: List<MockAttempt> = emptyList(),
    bookmarks: List<QuestionBookmark> = emptyList(),
    pendingBattleInvites: Int = 0,
    onOpenBattle: () -> Unit = {},
    onOpenKnowledgeRun: () -> Unit = {},
    onOpenSpotImpostor: () -> Unit = {},
    onPracticeMistakes: () -> Unit = {},
    mockTemplatesOverride: List<MockExamTemplate>? = null,
    /** The achievement ("Activity") feed, shown below the mock-test cards. */
    achievementFeed: (@Composable () -> Unit)? = null,
) {
    val profile = (profileState as? UiState.Success)?.data
    val progressBySubject = ((subjectProgressState as? UiState.Success)?.data.orEmpty())
        .associateBy { it.subjectId }
    // Only the subjects of the student's own group / stream (Science or Humanities), not every subject.
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsForHome(activeClass, activeGroup)
    }
    val groupedSubjects = remember(activeSubjects) {
        activeSubjects.groupBy { it.category }.toList()
    }
    val totalClassQuestions = remember(activeClass, activeGroup, mergedQuestions) {
        QuestionBank.questionsForSubject("all", activeClass, activeGroup, mergedQuestions).size
    }
    val builtInTemplates = remember(activeClass, activeGroup) {
        QuestionBank.mockTemplatesFor(activeClass, activeGroup)
    }
    val mockTemplates = mockTemplatesOverride ?: builtInTemplates

    // The cat's guidance is built from the same numbers the rest of this screen shows.
    val subjectQuestionCounts = remember(activeSubjects, activeClass, activeGroup, mergedQuestions) {
        activeSubjects.associate { subject ->
            subject.id to QuestionBank.questionsForSubject(subject.id, activeClass, activeGroup, mergedQuestions).size
        }
    }
    val catTips = remember(profile, progressBySubject, activeSubjects, subjectQuestionCounts, mockAttempts, bookmarks, pendingBattleInvites, isGuest) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val daysLeft = MonthlyRanking.countdown().days
        CatCoach.tips(
            CatInput(
                displayName = if (isGuest) "" else displayName,
                hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                todayIso = today,
                lastStudyDate = profile?.lastStudyDate,
                streakDays = profile?.streakDays ?: 0L,
                totalAnswered = profile?.totalAnswered ?: 0L,
                totalCorrect = profile?.totalCorrect ?: 0L,
                subjects = activeSubjects.map { subject ->
                    val progress = progressBySubject[subject.id]
                    CatSubjectStat(
                        subjectId = subject.id,
                        name = subject.name,
                        answered = progress?.answered ?: 0L,
                        correct = progress?.correct ?: 0L,
                        questionCount = subjectQuestionCounts[subject.id] ?: 0,
                    )
                },
                mockAttemptCount = mockAttempts.size,
                lastMockAccuracyPercent = mockAttempts.firstOrNull()?.accuracyPercent?.toInt(),
                missedQuestionCount = bookmarks.count { it.missed },
                daysLeftInSeason = daysLeft,
                pendingBattleInvites = pendingBattleInvites,
            )
        )
    }

    val totalAnswered = profile?.totalAnswered ?: 0L
    val totalCorrect = profile?.totalCorrect ?: 0L
    val accuracy = if (totalAnswered > 0L) ((totalCorrect * 100L) / totalAnswered).toInt() else 0
    val xp = profile?.xp ?: 0L
    val streak = profile?.streakDays ?: 1L
    val dailyGoal = (profile?.dailyGoal ?: 20L).coerceAtLeast(5L)
    val goalProgress = (totalAnswered.coerceAtMost(dailyGoal).toFloat() / dailyGoal.toFloat())
        .coerceIn(0f, 1f)
    val goalPercent = (goalProgress * 100f).toInt()

    val approvedQuestions = profile?.approvedQuestionsCount ?: 0L
    val creatorProgress = (approvedQuestions.toFloat() / CommunityConfig.QUIZ_CREATOR_MILESTONE.toFloat())
        .coerceIn(0f, 1f)
    val hasQuizCreatorBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (profile?.badges.orEmpty()) ||
        approvedQuestions >= CommunityConfig.QUIZ_CREATOR_MILESTONE

    val rankTitle = when {
        xp >= 1500 -> "Testo Crown"
        xp >= 600 -> "Exam Challenger"
        xp >= 200 -> "Rising Scholar"
        else -> "Aspirant"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Sapphire Clean Top Header (Wordmark + Class/Group Quick Switcher + Add Question + Avatar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val greeting = Greeting.forHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
                val greetingName = if (isGuest) "Guest" else displayName.trim().ifBlank { "Student" }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .testTag("home_greeting"),
                ) {
                    Text(
                        text = "$greeting,",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = greetingName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onOpenQuestionManager,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("home_header_add_question"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "প্রশ্ন জমা দিন",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("home_header_notifications"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge { Text(if (unreadNotifications > 99) "99+" else unreadNotifications.toString()) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "নোটিফিকেশন",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    // Profile: always the far-right item; opens the profile menu.
                    AvatarImage(
                        avatarId = profile?.avatarId,
                        fallbackName = displayName,
                        size = 40.dp,
                        photoUrl = photoUrl,
                        modifier = Modifier
                            .clickable(onClick = onOpenProfileSheet)
                            .testTag("profile_avatar_button"),
                    )
                }
            }
        }

        // Purpo (study buddy): guidance, weak-subject nudges and study tips
        item(key = "home_cat_coach") {
            PurpoCoachCard(
                tips = catTips,
                onAction = { action ->
                    when (action) {
                        is CatAction.PracticeSubject -> onQuickPractice(action.subjectId)
                        CatAction.OpenMockHub -> onOpenMockHub()
                        CatAction.OpenBattle -> onOpenBattle()
                        CatAction.OpenLeaderboard -> onOpenLeaderboard()
                        CatAction.PracticeMistakes -> onPracticeMistakes()
                        CatAction.OpenSocial -> onOpenSocial()
                    }
                },
            )
        }

        // Updates (notices posted by the admin). Students only see this section when there is something to read;
        // the admin always sees it (needs the "new update" button), and guests keep their sign-in hint.
        val hasUpdates = (updatesState as? UiState.Success)?.data?.isNotEmpty() == true
        if (isAdminUser || isGuest || hasUpdates) {
            item(key = "home_updates_section") {
                UpdatesSection(
                    isGuest = isGuest,
                    isAdminUser = isAdminUser,
                    isBusy = isBusy,
                    updatesState = updatesState,
                    onPostUpdate = onPostUpdate,
                    onSendPush = onSendPush,
                    onDeleteUpdate = onDeleteUpdate,
                )
            }
        }

        // Daily Study Goal + Streak + XP Compact Material 3 Card (Sapphire Clean)
        item {
            val primaryColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 5.5.dp.toPx()
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                    drawArc(
                                        color = primaryColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * goalProgress,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                }
                                Text(
                                    text = "$goalPercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(id = R.string.daily_goal_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${totalAnswered.coerceAtMost(dailyGoal)} / $dailyGoal প্রশ্ন",
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "আজকের অগ্রগতি",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenLeaderboard)
                                .testTag("home_rank_leaderboard_pill"),
                        ) {
                            Text(
                                text = rankTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // 3-Column Metric Strip with Vertical Hairlines
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeroMetricColumn(
                                icon = Icons.Rounded.LocalFireDepartment,
                                iconTint = SemanticAmber,
                                label = "স্ট্রিক",
                                value = "$streak দিন",
                                modifier = Modifier.weight(1f),
                            )
                            VerticalDivider(
                                modifier = Modifier.fillMaxHeight(),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            )
                            HeroMetricColumn(
                                icon = Icons.Rounded.AutoAwesome,
                                iconTint = MaterialTheme.colorScheme.primary,
                                label = "XP ($accuracy% সঠিক)",
                                value = profile?.xpLabel() ?: xp.toString(),
                                modifier = Modifier.weight(1f).padding(start = 10.dp),
                            )
                            VerticalDivider(
                                modifier = Modifier.fillMaxHeight(),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            )
                            HeroMetricColumn(
                                icon = Icons.Rounded.WorkspacePremium,
                                iconTint = SemanticEmerald,
                                label = "অবদান",
                                value = "$approvedQuestions/${CommunityConfig.QUIZ_CREATOR_MILESTONE}",
                                modifier = Modifier.weight(1f).padding(start = 10.dp),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    }

                    // Quiz Creator Progress Bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${CommunityConfig.BADGE_QUIZ_CREATOR} ব্যাজ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (hasQuizCreatorBadge) {
                                    "আনলক হয়েছে"
                                } else {
                                    "${(CommunityConfig.QUIZ_CREATOR_MILESTONE - approvedQuestions).coerceAtLeast(0)} প্রশ্ন বাকি"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { creatorProgress },
                            color = SemanticEmerald,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                    }
                }
            }
        }

        // Battle entry
        item(key = "home_battle_card") {
            BattleEntryCard(pendingInvites = pendingBattleInvites, onClick = onOpenBattle)
        }

        // Knowledge Run entry (3-lane study runner)
        item(key = "home_knowledge_run_card") {
            KnowledgeRunEntryCard(onClick = onOpenKnowledgeRun, tag = "home_knowledge_run_card")
        }

        // Spot the Impostor entry (deduction mini-game: Solo or 2-4 player Multiplayer)
        item(key = "home_spot_impostor_card") {
            SpotImpostorEntryCard(onClick = onOpenSpotImpostor, tag = "home_spot_impostor_card")
        }

        // Comics, right under the three games
        item(key = "home_comics") { LocalComicUi.current?.entry?.invoke() }

        // Quick Action Buttons (Primary Sapphire CTA + 2-column Secondary Actions)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onQuickPractice("all") },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("quick_practice_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(id = R.string.quick_practice),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenMockHub,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("open_mock_hub_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.nav_mocks),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenQuestionManager,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("home_add_question_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "প্রশ্ন জমা দিন",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Featured Mock Exams
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "মডেল টেস্ট (Mock Tests)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenMockHub)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "সব দেখুন",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(mockTemplates.take(4), key = { it.id }) { template ->
                    FeaturedMockCard(
                        template = template,
                        onStart = { onStartMockTemplate(template) },
                    )
                }
            }
        }

        if (achievementFeed != null) {
            item(key = "home_achievement_feed") { achievementFeed() }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
fun ClassGroupBadge(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("class_group_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = studyTrackLabel(activeClass, activeGroup),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(id = R.string.cd_change_class_group),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun HeroMetricColumn(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun SubjectListRow(
    subject: SubjectInfo,
    progress: SubjectProgress?,
    questionCount: Int,
    onClick: () -> Unit,
) {
    val answered = progress?.answered ?: 0L
    val correct = progress?.correct ?: 0L
    val acc = if (answered > 0L) ((correct * 100L) / answered).toInt() else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("subject_card_${subject.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append("$questionCount প্রশ্ন")
                        if (answered > 0L) {
                            append(" · $acc% সঠিক")
                        } else if (subject.subtitle.isNotBlank()) {
                            append(" · ${subject.subtitle}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun FeaturedMockCard(
    template: MockExamTemplate,
    onStart: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onStart)
            .testTag("featured_mock_${template.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = template.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (template.negativeMarking) {
                    Text(
                        text = "-0.25 নেগেটিভ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${template.questionCount} প্রশ্ন · ${template.durationMinutes} মি.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(id = R.string.start_mock_test),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun BattleEntryCard(pendingInvites: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("home_battle_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BadgedBox(
                badge = {
                    if (pendingInvites > 0) Badge { Text(pendingInvites.toString()) }
                },
            ) {
                Text("⚔️", style = MaterialTheme.typography.headlineSmall)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ব্যাটল",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = if (pendingInvites > 0) "$pendingInvites টি নতুন ব্যাটলের আমন্ত্রণ!" else "বন্ধু বা র‍্যান্ডম প্রতিপক্ষের সাথে ১০টি MCQ-তে মুখোমুখি",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
