package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PurpoMascot
import com.example.model.PurpoState
import com.example.R
import com.example.model.CommunityConfig
import com.example.model.LeaderboardData
import com.example.model.LeaderboardEntry
import com.example.model.MonthlyRanking
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.UiState
import com.example.model.studyTrackLabel
import com.example.model.usesGroups
import com.example.ui.components.AvatarImage
import com.example.ui.components.QuizCreatorBadge
import com.example.ui.theme.SemanticAmber

// ── Visual tokens (match the reference design) ───────────────────────────────────────────────────
private val LbIndigo = Color(0xFF5B4BE6)
private val LbIndigoOnDark = Color(0xFF9A8CFF)
private val LbBarBadge = Color(0xFF6A5AF9)
private val LbShadow = Color(0x331E1B4B)

private const val SCOPE_GROUP = 0
private const val SCOPE_ALL = 1

@Composable
private fun isDarkLb(): Boolean = MaterialTheme.colorScheme.background.red < 0.5f

@Composable
private fun lbAccent(): Color = if (isDarkLb()) LbIndigoOnDark else LbIndigo

/** A leaderboard entry together with the rank it is shown with in the currently selected tab. */
private data class RankedRow(val displayRank: Int, val entry: LeaderboardEntry)

/** Soft white card: tinted drop shadow in light mode, hairline outline in dark mode. */
@Composable
private fun Modifier.lbSurface(
    shape: Shape,
    color: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 6.dp,
): Modifier {
    val dark = isDarkLb()
    return this
        .shadow(if (dark) 0.dp else elevation, shape, ambientColor = LbShadow, spotColor = LbShadow)
        .clip(shape)
        .background(color)
        .then(if (dark) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape) else Modifier)
}

/** "My group" = same class + group as the one currently selected (BCS: same class only); always includes the signed-in user. */
private fun LeaderboardEntry.inStudyGroup(activeClass: StudyClass, activeGroup: StudyGroup): Boolean =
    isCurrentUser ||
        (selectedClass.equals(activeClass.id, ignoreCase = true) &&
            // BCS has no science / humanities split, so its group is just everyone preparing for BCS.
            (!activeClass.usesGroups || selectedGroup.equals(activeGroup.id, ignoreCase = true)))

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
    var scope by rememberSaveable { mutableIntStateOf(SCOPE_GROUP) }
    val isGroupScope = scope == SCOPE_GROUP

    val data: LeaderboardData? = (leaderboardState as? UiState.Success)?.data
    val scoped: List<RankedRow> = remember(data, scope, activeClass, activeGroup) {
        if (data == null) {
            emptyList()
        } else if (scope == SCOPE_GROUP) {
            data.entries
                .filter { it.inStudyGroup(activeClass, activeGroup) }
                .mapIndexed { idx, e -> RankedRow(idx + 1, e) }
        } else {
            data.entries.map { RankedRow(it.rank, it) }
        }
    }
    val currentUserEntry = data?.currentUserEntry
    val showBar = !isGuest && data != null && currentUserEntry != null

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("leaderboard_screen"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = if (showBar) 92.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: title, class/group chip & refresh
            item(key = "lb_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "লিডারবোর্ড",
                            style = MaterialTheme.typography.headlineSmall,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "এই মাসের XP র‍্যাংকিং",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ClassGroupChip(
                            activeClass = activeClass,
                            activeGroup = activeGroup,
                            onClick = onOpenClassGroupSwitcher,
                        )
                        if (!isGuest) {
                            RefreshButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
                        }
                    }
                }
            }

            item(key = "season_countdown") { SeasonCountdownCard() }

            if (isGuest) {
                val guestEntry = (leaderboardState as? UiState.Success)?.data?.currentUserEntry
                item(key = "guest_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .lbSurface(RoundedCornerShape(28.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                        Text(
                            text = "আপনার গেস্ট XP: ${guestEntry?.xp ?: 0L} XP",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "সারা দেশের শিক্ষার্থীদের সাথে XP র‍্যাংকিংয়ে অংশ নিতে এবং আপনার স্কোর ও ব্যাজ সেভ রাখতে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("leaderboard_guest_sign_in_button"),
                        ) {
                            Text("Google দিয়ে সাইন-ইন করুন")
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
                return@LazyColumn
            }

            // "আমার গ্রুপ" / "সকল" segmented switch
            item(key = "scope_tabs") {
                ScopeTabs(selected = scope, onSelect = { scope = it })
            }

            when (leaderboardState) {
                is UiState.Loading -> {
                    item(key = "lb_loading") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .lbSurface(RoundedCornerShape(24.dp))
                                .padding(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = lbAccent())
                            Text(
                                text = "লিডারবোর্ড লোড হচ্ছে...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "lb_error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .lbSurface(RoundedCornerShape(24.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                    RoundedCornerShape(24.dp),
                                )
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(38.dp),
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
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("retry_leaderboard_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("আবার চেষ্টা করুন")
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    item(key = "scope_info") {
                        ScopeInfoStrip(
                            emoji = if (isGroupScope) "👥" else "🌐",
                            title = if (isGroupScope) "আমার স্টাডি গ্রুপ" else "সকল শিক্ষার্থী",
                            trailing = if (isGroupScope) {
                                "${MonthlyRanking.toBn(scoped.size)} জন সদস্য"
                            } else {
                                "${MonthlyRanking.toBn(scoped.size)} জন"
                            },
                        )
                    }

                    if (scoped.isEmpty()) {
                        item(key = "empty_leaderboard_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .lbSurface(RoundedCornerShape(24.dp))
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PurpoMascot(state = PurpoState.IDEA, size = 104.dp)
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
                    } else {
                        item(key = "all_ranks_header") {
                            Text(
                                text = "সকল র‍্যাংক (${MonthlyRanking.toBn(scoped.size)} জন)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        val maxXp = scoped.first().entry.xp
                        items(scoped, key = { it.entry.userId }) { row ->
                            LeaderboardRowCard(
                                row = row,
                                maxXp = maxXp,
                                onClick = { onOpenUserProfile(row.entry) },
                            )
                        }
                    }
                }
            }
        }

        // Pinned "your position" bar
        if (showBar && data != null && currentUserEntry != null) {
            val myIndex = scoped.indexOfFirst { it.entry.isCurrentUser }
            val rankLabel = if (isGroupScope) {
                if (myIndex >= 0) {
                    "#${myIndex + 1}"
                } else {
                    "#${scoped.size + 1}${if (data.isRankBeyondLimit) "+" else ""}"
                }
            } else {
                if (data.isRankBeyondLimit) "#100+" else "#${currentUserEntry.rank}"
            }
            CurrentUserBar(
                entry = currentUserEntry,
                rankLabel = rankLabel,
                scopeCaption = if (isGroupScope) "গ্রুপে আপনার অবস্থান" else "সবার মধ্যে আপনার অবস্থান",
                onClick = { onOpenUserProfile(currentUserEntry) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            )
        }
    }
}

// ── Header controls ──────────────────────────────────────────────────────────────────────────────

@Composable
private fun ClassGroupChip(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .lbSurface(shape, elevation = 5.dp)
            .clickable(onClick = onClick)
            .testTag("class_group_badge")
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = studyTrackLabel(activeClass, activeGroup),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(id = R.string.cd_change_class_group),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RefreshButton(isRefreshing: Boolean, onRefresh: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .lbSurface(CircleShape, elevation = 5.dp)
            .clickable(enabled = !isRefreshing, onClick = onRefresh)
            .testTag("refresh_leaderboard_button"),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = lbAccent(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "লিডারবোর্ড রিফ্রেশ করুন",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// ── Tabs & info strip ────────────────────────────────────────────────────────────────────────────

@Composable
private fun ScopeTabs(selected: Int, onSelect: (Int) -> Unit) {
    val dark = isDarkLb()
    val trackColor = if (dark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFE7EAF6)
    val pillColor = if (dark) Color(0xFF2B3144) else MaterialTheme.colorScheme.surface
    val pillShape = RoundedCornerShape(20.dp)
    val labels = listOf("আমার গ্রুপ", "সকল")
    val tags = listOf("leaderboard_tab_group", "leaderboard_tab_all")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(trackColor)
            .padding(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(
                        if (isSelected && !dark) {
                            Modifier.shadow(4.dp, pillShape, ambientColor = LbShadow, spotColor = LbShadow)
                        } else {
                            Modifier
                        },
                    )
                    .clip(pillShape)
                    .background(if (isSelected) pillColor else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .testTag(tags[index]),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun ScopeInfoStrip(emoji: String, title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lbSurface(RoundedCornerShape(20.dp), elevation = 4.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("leaderboard_scope_info"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$emoji $title",
            style = MaterialTheme.typography.titleSmall,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── Rank rows  ─────────────────────────────────────────────────────────────

@Composable
private fun LeaderboardRowCard(
    row: RankedRow,
    maxXp: Long,
    onClick: () -> Unit,
) {
    val entry = row.entry
    val isMe = entry.isCurrentUser
    val accent = lbAccent()
    val shape = RoundedCornerShape(16.dp)
    val dark = isDarkLb()
    val container = when {
        isMe && dark -> Color(0xFF262150)
        isMe -> Color(0xFFEFEDFF)
        else -> MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lbSurface(shape, color = container)
            .then(if (isMe) Modifier.border(2.dp, accent, shape) else Modifier)
            .clickable(onClick = onClick)
            .testTag("leaderboard_rank_${entry.rank}")
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${row.displayRank}",
            style = MaterialTheme.typography.titleMedium,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(30.dp),
        )
        AvatarImage(
            avatarId = entry.avatarId,
            fallbackName = entry.displayName,
            size = 36.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isMe) {
                    Text(
                        text = "(আপনি)",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                if (entry.hasQuizCreatorBadge()) {
                    QuizCreatorBadge(compact = true, emblemSize = 18.dp)
                }
            }
            val classLabel = StudyClass.fromId(entry.selectedClass)?.label ?: "—"
            val streak = if (entry.streakDays > 0L) " · 🔥 ${entry.streakDays}d" else ""
            Text(
                text = "$classLabel · ${entry.approvedQuestionsCount} প্রশ্ন$streak",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            XpProgressBar(
                fraction = if (maxXp > 0L) entry.xp.toFloat() / maxXp.toFloat() else 0f,
                fill = accent,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${entry.xp}",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "XP",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun XpProgressBar(fraction: Float, fill: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(fill),
        )
    }
}

// ── Pinned current-user bar ──────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentUserBar(
    entry: LeaderboardEntry,
    rankLabel: String,
    scopeCaption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkLb()
    val shape = RoundedCornerShape(20.dp)
    val barColor = if (dark) Color(0xFF1C2132) else Color(0xFF0F1222)
    val otherBadges = entry.badges
        .filter { !it.equals(CommunityConfig.BADGE_QUIZ_CREATOR, ignoreCase = true) }
        .distinct()
    val caption = buildString {
        append(scopeCaption)
        if (entry.streakDays > 0L) {
            append(" · 🔥 ")
            append(MonthlyRanking.toBn(entry.streakDays))
            append(" দিন স্ট্রিক")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
            .clip(shape)
            .background(barColor)
            .then(if (dark) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape) else Modifier)
            .clickable(onClick = onClick)
            .testTag("current_user_rank_card")
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LbBarBadge)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = rankLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.hasQuizCreatorBadge()) {
                        QuizCreatorBadge(compact = true, emblemSize = 18.dp)
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.xp} XP",
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = "${entry.approvedQuestionsCount} প্রশ্ন অনুমোদিত",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
        if (otherBadges.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                otherBadges.forEach { badge ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LbIndigoOnDark,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun LeaderboardEntry.hasQuizCreatorBadge(): Boolean {
    return CommunityConfig.BADGE_QUIZ_CREATOR in badges ||
        approvedQuestionsCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
}
