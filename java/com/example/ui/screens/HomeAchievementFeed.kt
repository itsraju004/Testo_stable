package com.example.ui.screens

import com.example.ui.components.PurpoEmptyState
import com.example.model.PurpoState
import com.example.ui.theme.LocalDarkTheme
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import com.example.ui.components.QuizCreatorBadge
import com.example.model.hasQuizCreatorBadge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Achievement
import com.example.model.MilestoneType
import com.example.model.MonthlyRanking
import com.example.model.UiState
import com.example.ui.components.AvatarImage
import com.example.viewmodel.SocialViewModel

private const val HOME_FEED_LIMIT = 10

/**
 * "Activity" strip for the Home screen: recent achievements of me + my friends as swipeable cards
 * (heart / comment on each), with a "see all" link to the full feed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeAchievementFeed(
    social: SocialViewModel,
    myName: String,
    myAvatarId: String?,
    myHasCreatorBadge: Boolean = false,
    onSeeAll: () -> Unit,
    onOpenProfile: (userId: String, name: String, avatarId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val feed by social.feedState.collectAsStateWithLifecycle()
    val profiles by social.profileCache.collectAsStateWithLifecycle()
    val friends by social.friendIds.collectAsStateWithLifecycle()

    val items = (feed as? UiState.Success)?.data.orEmpty().take(HOME_FEED_LIMIT)

    // Hearts show a few faces; load the profiles of the people shown (cached after the first read).
    val wantedIds = remember(items) {
        items.flatMap { listOf(it.userId) + it.likedBy.take(3) }.filter { it.isNotBlank() }.toSet()
    }
    LaunchedEffect(wantedIds) { social.loadRequestProfiles(wantedIds) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_achievement_feed"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ফিড",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("home_feed_see_all"),
            ) {
                Text(
                    text = "সব দেখুন",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = feedBlue(),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = feedBlue(),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        when (val state = feed) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            is UiState.Error -> FeedMessage(state.message)
            is UiState.Success -> {
                if (items.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PurpoEmptyState(
                            state = PurpoState.IDEA,
                            title = "এখনো কোনো অর্জন নেই",
                            body = "বন্ধু যোগ করুন, আর মাইলস্টোন ছুঁলে এখানে দেখা যাবে।",
                            mascotSize = 88.dp,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    val cardWidth = (LocalConfiguration.current.screenWidthDp * 0.78f).coerceIn(240f, 320f).dp
                    LazyRow(
                        state = listState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
                        // Breathing room so the card edges and soft shadow are never clipped by the row.
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(items, key = { it.id }) { achievement ->
                            val mine = achievement.userId == social.currentUserId
                            val profile = profiles[achievement.userId]
                            val name = if (mine) myName else profile?.displayName ?: achievement.authorName
                            val avatar = if (mine) myAvatarId else profile?.avatarId ?: achievement.avatarId
                            HomeAchievementCard(
                                achievement = achievement,
                                authorName = name,
                                authorAvatarId = avatar,
                                authorHasCreatorBadge = if (mine) myHasCreatorBadge else profile?.hasQuizCreatorBadge() == true,
                                currentUserId = social.currentUserId,
                                canInteract = social.canInteractWith(achievement.userId, friends),
                                likerName = { uid ->
                                    if (uid == social.currentUserId) myName else profiles[uid]?.displayName ?: "বন্ধু"
                                },
                                likerAvatar = { uid ->
                                    if (uid == social.currentUserId) myAvatarId else profiles[uid]?.avatarId
                                },
                                onLike = { social.toggleLike(achievement) },
                                onComment = { social.openComments(achievement) },
                                onOpenAuthor = { onOpenProfile(achievement.userId, name, avatar) },
                                modifier = Modifier.width(cardWidth),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedMessage(text: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** Blue / crimson that stay readable on both the light and the dark app theme. */
@Composable
private fun feedBlue(): Color = if (LocalDarkTheme.current) Color(0xFF8DB4FF) else Color(0xFF1D4ED8)

@Composable
private fun feedCrimson(): Color = if (LocalDarkTheme.current) Color(0xFFFF7A95) else Color(0xFFBE123C)

/** Colours + wording of the big "hero" panel for each kind of milestone. */
private class HeroStyle(
    val from: Color,
    val to: Color,
    val accent: Color,
    val bar: Color,
    val line1: String,
    val line2: String,
)

private fun heroStyleFor(type: MilestoneType?): HeroStyle = when (type) {
    MilestoneType.CORRECT -> HeroStyle(
        Color(0xFF03402E), Color(0xFF0E7A6E), Color(0xFF6EE7B7), Color(0xFF34D399),
        "টি সঠিক", "উত্তর দিয়েছে",
    )
    MilestoneType.STREAK -> HeroStyle(
        Color(0xFF55200A), Color(0xFFC2410C), Color(0xFFFFD6A0), Color(0xFFFDBA74),
        "দিনের স্ট্রিক", "গড়ে তুলেছে",
    )
    MilestoneType.EXAMS -> HeroStyle(
        Color(0xFF1E1B4B), Color(0xFF3B5BDB), Color(0xFFC7D2FE), Color(0xFFA5B4FC),
        "টি পরীক্ষা", "সম্পন্ন করেছে",
    )
    null -> HeroStyle(
        Color(0xFF1F2937), Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFFCBD5E1),
        "নতুন ব্যাজ", "অর্জন করেছে",
    )
}

/** Faint check-in-a-circle pattern behind the hero text (fixed positions, so it never jumps around). */
private val PatternDots = listOf(
    Triple(0.06f, 0.10f, 14f), Triple(0.30f, 0.02f, 11f), Triple(0.58f, 0.12f, 15f), Triple(0.84f, 0.04f, 12f),
    Triple(0.97f, 0.30f, 13f), Triple(0.45f, 0.30f, 10f), Triple(0.70f, 0.42f, 16f), Triple(0.04f, 0.45f, 12f),
    Triple(0.22f, 0.62f, 15f), Triple(0.52f, 0.66f, 12f), Triple(0.88f, 0.70f, 14f), Triple(0.35f, 0.90f, 13f),
    Triple(0.68f, 0.92f, 11f), Triple(0.96f, 0.95f, 12f), Triple(0.10f, 0.92f, 10f),
)

@Composable
private fun HomeAchievementCard(
    achievement: Achievement,
    authorName: String,
    authorAvatarId: String?,
    authorHasCreatorBadge: Boolean,
    currentUserId: String,
    canInteract: Boolean,
    likerName: (String) -> String,
    likerAvatar: (String) -> String?,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onOpenAuthor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = heroStyleFor(achievement.definition?.type)
    val liked = currentUserId in achievement.likedBy
    val likers = achievement.likedBy

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = modifier.testTag("home_achievement_${achievement.id}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Hero panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(style.from, style.to))),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val line = Color.White.copy(alpha = 0.10f)
                    PatternDots.forEach { (fx, fy, r) ->
                        val c = Offset(size.width * fx, size.height * fy)
                        val radius = r.dp.toPx()
                        drawCircle(line, radius = radius, center = c, style = Stroke(width = 2.dp.toPx()))
                        val tick = Path().apply {
                            moveTo(c.x - radius * 0.38f, c.y + radius * 0.02f)
                            lineTo(c.x - radius * 0.08f, c.y + radius * 0.32f)
                            lineTo(c.x + radius * 0.42f, c.y - radius * 0.30f)
                        }
                        drawPath(tick, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAuthor),
                    ) {
                        AvatarImage(avatarId = authorAvatarId, fallbackName = authorName, size = 40.dp)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = authorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (authorHasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                            }
                            Text(
                                text = relativeTimeBn(achievement.createdAtMillis),
                                style = MaterialTheme.typography.bodyMedium,
                                color = style.accent.copy(alpha = 0.9f),
                                maxLines = 1,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = MonthlyRanking.toBn(achievement.threshold),
                            fontSize = 44.sp,
                            lineHeight = 50.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = style.accent,
                            maxLines = 1,
                            modifier = Modifier.testTag("home_feed_number_${achievement.id}"),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(style.line1, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text(style.line2, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(style.bar),
                    )
                }
            }

            // Who hearted it
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .height(38.dp),
            ) {
                if (likers.isEmpty()) {
                    Text(
                        text = "এখনো কেউ ❤️ দেয়নি",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val first = likers.first()
                    AvatarImage(avatarId = likerAvatar(first), fallbackName = likerName(first), size = 32.dp)
                    val extra = likers.size - 1
                    Text(
                        text = if (extra > 0) "${likerName(first)} ও আরও ${MonthlyRanking.toBn(extra)} জন" else likerName(first),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Actions: two equal soft pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FeedPillButton(
                    modifier = Modifier.weight(1f),
                    icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    tint = feedCrimson(),
                    count = achievement.likedBy.size.toLong(),
                    enabled = canInteract,
                    onClick = onLike,
                    tag = "home_feed_like_${achievement.id}",
                )
                FeedPillButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ChatBubbleOutline,
                    tint = feedBlue(),
                    count = achievement.commentCount,
                    enabled = true,
                    onClick = onComment,
                    tag = "home_feed_comment_${achievement.id}",
                )
            }
        }
    }
}

@Composable
private fun FeedPillButton(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    count: Long,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            Icon(icon, contentDescription = null, tint = if (enabled) tint else tint.copy(alpha = 0.5f), modifier = Modifier.size(22.dp))
            Text(
                text = MonthlyRanking.toBn(count),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) tint else tint.copy(alpha = 0.5f),
            )
        }
    }
}
