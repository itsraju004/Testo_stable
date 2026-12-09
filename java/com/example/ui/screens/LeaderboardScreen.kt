package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CommunityConfig
import com.example.model.LeaderboardData
import com.example.model.LeaderboardEntry
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.UiState
import com.example.ui.components.AvatarImage
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoGold

private val GoldAccent = Color(0xFFD97706)
private val GoldBgTop = Color(0xFFFFFBEB)
private val GoldBgBottom = Color(0xFFFEF3C7)

private val SilverAccent = Color(0xFF475569)
private val SilverBg = Color(0xFFF1F5F9)
private val SilverBorder = Color(0xFFCBD5E1)

private val BronzeAccent = Color(0xFFB45309)
private val BronzeBg = Color(0xFFFFF7ED)
private val BronzeBorder = Color(0xFFFDBA74)

@Composable
fun LeaderboardScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    isGuest: Boolean,
    isRefreshing: Boolean,
    leaderboardState: UiState<LeaderboardData>,
    onRefresh: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onOpenClassGroupSwitcher: () -> Unit,
    onOpenUserProfile: (LeaderboardEntry) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("leaderboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Row with Title, Class/Group Badge & Refresh Action
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "লিডারবোর্ড",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "সব শ্রেণির শিক্ষার্থীদের XP র‍্যাংকিং একসাথে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ClassGroupBadge(
                        activeClass = activeClass,
                        activeGroup = activeGroup,
                        onClick = onOpenClassGroupSwitcher,
                    )
                    if (!isGuest) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("refresh_leaderboard_button"),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = TestoCrimson,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "লিডারবোর্ড রিফ্রেশ করুন",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isGuest) {
            val guestEntry = (leaderboardState as? UiState.Success)?.data?.currentUserEntry
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = TestoGold.copy(alpha = 0.16f),
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        Text(
                            text = "আপনার গেস্ট XP: ${guestEntry?.xp ?: 0L} XP",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "সারা দেশের শিক্ষার্থীদের সাথে XP র‍্যাংকিংয়ে অংশ নিতে এবং আপনার স্কোর ও ব্যাজ সেভ রাখতে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("leaderboard_guest_sign_in_button"),
                        ) {
                            Text("Google দিয়ে সাইন-ইন করুন")
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
            return@LazyColumn
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = TestoCrimson)
                            Text(
                                text = "লিডারবোর্ড লোড হচ্ছে...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, TestoCrimson.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = TestoCrimson,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = "লিডারবোর্ড লোড করা যায়নি",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = leaderboardState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = onRefresh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("retry_leaderboard_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("আবার চেষ্টা করুন")
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val data = leaderboardState.data
                val currentUserEntry = data.currentUserEntry

                // Pinned Current User Status Card
                if (currentUserEntry != null) {
                    item(key = "current_user_status_card") {
                        CurrentUserRankCard(
                            entry = currentUserEntry,
                            isRankBeyondLimit = data.isRankBeyondLimit,
                            onClick = { onOpenUserProfile(currentUserEntry) },
                        )
                    }
                }

                if (data.entries.isEmpty()) {
                    item(key = "empty_leaderboard_card") {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = TestoGold,
                                    modifier = Modifier.size(44.dp),
                                )
                                Text(
                                    text = "এখনো কোনো র‍্যাংকিং তৈরি হয়নি",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "MCQ অনুশীলন, মক টেস্ট অথবা প্রশ্ন জমা দিয়ে XP অর্জন করুন এবং শীর্ষে আসুন!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "all_ranks_header") {
                        Text(
                            text = "সকল র‍্যাংক (${data.entries.size} জন)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    items(data.entries, key = { it.userId }) { entry ->
                        LeaderboardRowCard(
                            entry = entry,
                            onClick = { onOpenUserProfile(entry) },
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun CurrentUserRankCard(
    entry: LeaderboardEntry,
    isRankBeyondLimit: Boolean,
    onClick: () -> Unit,
) {
    val rankLabel = if (isRankBeyondLimit) "#100+" else "#${entry.rank}"
    val hasQuizCreator = entry.hasQuizCreatorBadge()

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, TestoCrimson.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("current_user_rank_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        if (MaterialTheme.colorScheme.background.red < 0.5f) {
                            listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)
                        } else {
                            listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)
                        },
                    ),
                )
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TestoCrimson,
                        ) {
                            Text(
                                text = rankLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        AvatarImage(
                            avatarId = entry.avatarId,
                            fallbackName = entry.displayName,
                            size = 40.dp,
                        )
                        Column {
                            Text(
                                text = "আপনার অবস্থান",
                                style = MaterialTheme.typography.labelSmall,
                                color = TestoCrimson,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${entry.xp} XP",
                            style = MonoMetricStyle,
                            color = GoldAccent,
                        )
                        Text(
                            text = "${entry.approvedQuestionsCount} প্রশ্ন অনুমোদিত",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (hasQuizCreator || entry.badges.isNotEmpty() || entry.streakDays > 0L) {
                    BadgeRow(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    entry: LeaderboardEntry,
    onClick: () -> Unit,
) {
    val borderColor = if (entry.isCurrentUser) TestoCrimson.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
    val containerColor = if (entry.isCurrentUser && MaterialTheme.colorScheme.background.red >= 0.5f) {
        Color(0xFFFFF5F5)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val medalColor: Color? = when (entry.rank) {
        1 -> GoldAccent
        2 -> SilverAccent
        3 -> BronzeAccent
        else -> null
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (entry.isCurrentUser) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("leaderboard_rank_${entry.rank}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = medalColor
                    ?: if (entry.isCurrentUser) TestoCrimson else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.width(46.dp),
            ) {
                Text(
                    text = "#${entry.rank}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (medalColor != null || entry.isCurrentUser) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            AvatarImage(
                avatarId = entry.avatarId,
                fallbackName = entry.displayName,
                size = 42.dp,
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.isCurrentUser) {
                        YouChip()
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${entry.approvedQuestionsCount} প্রশ্ন অনুমোদিত",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (entry.streakDays > 0L) {
                        Text(
                            text = "· ${entry.streakDays}d স্ট্রিক",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (entry.hasQuizCreatorBadge()) {
                    QuizCreatorBadgePill()
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    color = TestoGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = "${entry.xp} XP",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                ClassPill(classId = entry.selectedClass)
            }
        }
    }
}

@Composable
private fun ClassPill(classId: String?) {
    val studyClass = StudyClass.fromId(classId)
    val label = studyClass?.label ?: "—"
    val accent = when (studyClass) {
        StudyClass.SSC -> Color(0xFF2563EB)
        StudyClass.HSC -> TestoCrimson
        StudyClass.ADMISSION -> Color(0xFFD97706)
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.testTag("leaderboard_class_pill"),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeRow(entry: LeaderboardEntry) {
    val badgesToShow = buildList {
        if (entry.hasQuizCreatorBadge()) {
            add(CommunityConfig.BADGE_QUIZ_CREATOR)
        }
        entry.badges.forEach { badge ->
            if (!badge.equals(CommunityConfig.BADGE_QUIZ_CREATOR, ignoreCase = true) && badge !in this) {
                add(badge)
            }
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        badgesToShow.forEach { badge ->
            if (badge == CommunityConfig.BADGE_QUIZ_CREATOR) {
                QuizCreatorBadgePill()
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
            shape = RoundedCornerShape(50),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Quiz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${entry.approvedQuestionsCount} প্রশ্ন",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (entry.streakDays > 0L) {
            Surface(
                color = TestoCrimson.copy(alpha = 0.1f),
                shape = RoundedCornerShape(50),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = TestoCrimson,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${entry.streakDays} দিন",
                        style = MaterialTheme.typography.labelSmall,
                        color = TestoCrimson,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizCreatorBadgePill() {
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
                contentDescription = CommunityConfig.BADGE_QUIZ_CREATOR,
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

@Composable
private fun YouChip() {
    Surface(
        color = TestoCrimson.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = "আপনি",
            style = MaterialTheme.typography.labelSmall,
            color = TestoCrimson,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

private fun LeaderboardEntry.hasQuizCreatorBadge(): Boolean {
    return CommunityConfig.BADGE_QUIZ_CREATOR in badges ||
        approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
}
