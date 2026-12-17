package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PurpoReactions
import com.example.curriculum.Curriculum
import com.example.model.CivilDate
import com.example.model.DayStatus
import com.example.model.StreakCalendar
import com.example.model.StreakData
import com.example.model.StreakLogic
import com.example.model.isQuizCreator
import com.example.model.LeaderboardEntry
import com.example.ui.theme.SemanticAmber

private val FreezeBlue = Color(0xFF38BDF8)
private const val MAX_MONTHS_BACK = 24

/**
 * Monthly streak calendar + streak-freeze stock for the profile page.
 *
 * @param streakDays the profile's current streak (also used to mark the days of an older streak that were
 *  never logged day by day, so existing accounts do not start with an empty calendar).
 */
@Composable
fun StreakCalendarCard(
    streakDays: Long,
    lastStudyDate: String?,
    streakData: StreakData,
    modifier: Modifier = Modifier,
    /** Students from the leaderboard; used for the streak ranking at the bottom of the card. */
    leaderboard: List<LeaderboardEntry> = emptyList(),
) {
    val today = remember {
        val c = java.util.Calendar.getInstance()
        CivilDate.format(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            c.get(java.util.Calendar.DAY_OF_MONTH),
        )
    }
    val todayEpoch = remember(today) { CivilDate.parse(today) ?: 0L }
    val (curYear, curMonth) = remember(todayEpoch) { CivilDate.fromEpochDay(todayEpoch).let { it.first to it.second } }
    var monthsBack by rememberSaveable { mutableIntStateOf(0) }
    val (year, month) = StreakCalendar.shift(curYear, curMonth, -monthsBack)

    val studied = remember(lastStudyDate, streakDays, streakData) {
        StreakCalendar.studiedDays(lastStudyDate, streakDays, streakData)
    }
    val monthView = remember(year, month, studied, streakData.frozenDates, today) {
        StreakCalendar.buildMonth(year, month, studied, streakData.frozenDates, today)
    }
    val freezes = streakData.freezes.coerceIn(0, StreakLogic.MAX_FREEZES)
    val scheme = MaterialTheme.colorScheme

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("streak_calendar_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: flame tile + title, streak count on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFFE2B8), Color(0xFFFFC27A)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFE8590C),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "স্ট্রিক ক্যালেন্ডার",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "প্রতিদিনের অভ্যাসের হিসাব",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = SemanticAmber.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "${Curriculum.toBn(streakDays.coerceAtLeast(0L).toInt())} দিন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SemanticAmber,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("streak_calendar_streak"),
                    )
                }
            }

            // Purpo cheers the streak on (or gently nudges when today is still missing).
            PurpoSays(
                reaction = PurpoReactions.streak(streakDays, studiedToday = lastStudyDate == today),
                mascotSize = 76.dp,
            )

            // Streak freezes panel.
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FreezeBlue.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, FreezeBlue.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FreezeIcon(size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "স্ট্রিক ফ্রিজ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "প্রতি মাসের শুরুতে ${Curriculum.toBn(StreakLogic.MAX_FREEZES)}টি নতুন ফ্রিজ",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${Curriculum.toBn(freezes)}/${Curriculum.toBn(StreakLogic.MAX_FREEZES)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (com.example.ui.theme.LocalDarkTheme.current) Color(0xFF7DB8FF) else Color(0xFF1D6FD1),
                            modifier = Modifier.testTag("streak_freeze_count"),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("streak_freeze_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(StreakLogic.MAX_FREEZES) { i ->
                            FreezeIcon(size = 30.dp, active = i < freezes, mutedColor = scheme.outline)
                        }
                    }
                    Text(
                        text = "কোনো দিন মিস হলে একটি ফ্রিজ নিজে থেকেই স্ট্রিক বাঁচাবে। ব্যবহার না হলে মাস শেষে ফ্রিজ নতুন করে ৫টি হয়ে যাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // Month navigation.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavCircle(
                    enabled = monthsBack < MAX_MONTHS_BACK,
                    tag = "streak_calendar_prev",
                    onClick = { if (monthsBack < MAX_MONTHS_BACK) monthsBack++ },
                ) { Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "আগের মাস") }
                Text(
                    text = "${StreakCalendar.monthNamesBn[month - 1]} ${Curriculum.toBn(year)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("streak_calendar_month"),
                )
                NavCircle(
                    enabled = monthsBack > 0,
                    tag = "streak_calendar_next",
                    onClick = { if (monthsBack > 0) monthsBack-- },
                ) { Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "পরের মাস") }
            }

            // Weekday header.
            Row(modifier = Modifier.fillMaxWidth()) {
                StreakCalendar.weekdayLabelsBn.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // Day grid (week = 7 columns, starts on Saturday).
            val slots: List<com.example.model.DayCell?> =
                List(monthView.leadingBlanks) { null } + monthView.cells
            val padded = slots + List((7 - slots.size % 7) % 7) { null }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                padded.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        week.forEach { cell ->
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (cell != null) DayCircle(cell)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = scheme.outline.copy(alpha = 0.6f))

            Text(
                text = buildString {
                    append("এই মাসে ${Curriculum.toBn(monthView.studiedCount)} দিন পড়েছেন")
                    if (monthView.frozenCount > 0) append(" · ${Curriculum.toBn(monthView.frozenCount)} দিন ফ্রিজে বাঁচানো")
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag("streak_calendar_summary"),
            )

            // Legend.
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = scheme.primary, label = "পড়েছেন")
                LegendDot(color = FreezeBlue, label = "ফ্রিজ")
                LegendDot(color = scheme.outline, label = "মিস")
            }

            HorizontalDivider(color = scheme.outline.copy(alpha = 0.6f))
            StreakLeaderboardSection(leaderboard)
        }
    }
}

/** "🏆 স্ট্রিক লিডারবোর্ড": students ranked by current streak; top 5, expandable to 15, plus "you" if further down. */
@Composable
private fun StreakLeaderboardSection(leaderboard: List<LeaderboardEntry>) {
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    val ranked = remember(leaderboard) {
        leaderboard.filter { it.streakDays > 0L }
            .sortedWith(compareByDescending<LeaderboardEntry> { it.streakDays }.thenByDescending { it.xp })
    }
    val shown = ranked.take(if (expanded) 15 else 5)
    val me = ranked.indexOfFirst { it.isCurrentUser }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("streak_leaderboard"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "🏆 স্ট্রিক লিডারবোর্ড",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (ranked.size > 5) {
                Text(
                    text = if (expanded) "কম দেখুন" else "আরও দেখুন",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("streak_leaderboard_toggle"),
                )
            }
        }
        if (ranked.isEmpty()) {
            Text(
                text = "লিডারবোর্ড লোড হলে স্ট্রিক র‍্যাংকিং এখানে দেখা যাবে।",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            shown.forEachIndexed { index, entry -> StreakRankRow(index + 1, entry) }
            if (me >= shown.size) {
                Text("⋯", color = scheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                StreakRankRow(me + 1, ranked[me])
            }
        }
    }
}

@Composable
private fun StreakRankRow(rank: Int, entry: LeaderboardEntry) {
    val scheme = MaterialTheme.colorScheme
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> null
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (entry.isCurrentUser) scheme.primaryContainer.copy(alpha = 0.5f) else scheme.surfaceVariant.copy(alpha = 0.4f),
        border = if (entry.isCurrentUser) BorderStroke(1.dp, scheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = medal ?: Curriculum.toBn(rank),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(30.dp),
                textAlign = TextAlign.Center,
            )
            AvatarImage(avatarId = entry.avatarId, fallbackName = entry.displayName, size = 34.dp)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (entry.isCurrentUser) "${entry.displayName} (আপনি)" else entry.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (entry.isQuizCreator()) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
            }
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFE8590C), modifier = Modifier.size(18.dp))
            Text(
                text = "${Curriculum.toBn(entry.streakDays.toInt())} দিন",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = SemanticAmber,
            )
        }
    }
}

@Composable
private fun NavCircle(
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(scheme.surfaceVariant.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f),
        ) { content() }
    }
}

@Composable
private fun DayCircle(cell: com.example.model.DayCell) {
    val scheme = MaterialTheme.colorScheme
    val fg = when (cell.status) {
        DayStatus.STUDIED -> scheme.onPrimary
        DayStatus.FROZEN -> Color(0xFF14558F)
        DayStatus.MISSED -> scheme.onSurfaceVariant
        DayStatus.FUTURE -> scheme.onSurfaceVariant.copy(alpha = 0.4f)
    }
    val fill: Modifier = when (cell.status) {
        DayStatus.STUDIED -> Modifier.background(
            Brush.verticalGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.78f))),
            CircleShape,
        )
        DayStatus.FROZEN -> Modifier
            .background(FreezeBlue.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, FreezeBlue.copy(alpha = 0.6f), CircleShape)
        DayStatus.MISSED -> Modifier.background(scheme.surfaceVariant.copy(alpha = 0.55f), CircleShape)
        DayStatus.FUTURE -> Modifier
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .then(fill)
            .then(if (cell.isToday) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier)
            .testTag("streak_day_${cell.iso}_${cell.status.name.lowercase()}"),
    ) {
        if (cell.status == DayStatus.FROZEN) {
            FreezeIcon(size = 20.dp)
        } else {
            Text(
                text = Curriculum.toBn(cell.day),
                color = fg,
                fontSize = 12.sp,
                fontWeight = if (cell.status == DayStatus.STUDIED || cell.isToday) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
