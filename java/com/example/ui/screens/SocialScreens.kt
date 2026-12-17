package com.example.ui.screens

import com.example.ui.components.PurpoEmptyState
import com.example.model.PurpoState
import com.example.model.hasQuizCreatorBadge
import com.example.ui.components.QuizCreatorBadge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Achievement
import com.example.model.AchievementComment
import com.example.model.FriendStatus
import com.example.model.FriendWithProfile
import com.example.model.MilestoneDef
import com.example.model.MilestoneType
import com.example.model.UiState
import com.example.model.UserMilestone
import com.example.model.UserSearchResult
import com.example.model.buildCommentThreads
import com.example.ui.components.AvatarImage
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald
import com.example.viewmodel.SocialViewModel

// ---------------------------------------------------------------------------------------------
// Shared small helpers
// ---------------------------------------------------------------------------------------------

internal fun milestoneIcon(type: MilestoneType?): ImageVector = when (type) {
    MilestoneType.STREAK -> Icons.Rounded.LocalFireDepartment
    MilestoneType.CORRECT -> Icons.Rounded.TaskAlt
    MilestoneType.EXAMS -> Icons.Rounded.FactCheck
    null -> Icons.Rounded.EmojiEvents
}

internal fun milestoneColor(type: MilestoneType?): Color = when (type) {
    MilestoneType.STREAK -> SemanticAmber
    MilestoneType.CORRECT -> SemanticEmerald
    else -> Color(0xFF4F7DF3)
}

/** "এখনই", "5 মিনিট আগে", "2 ঘণ্টা আগে", "3 দিন আগে" … */
internal fun relativeTimeBn(millis: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - millis).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "এইমাত্র"
        minutes < 60L -> "$minutes মিনিট আগে"
        hours < 24L -> "$hours ঘণ্টা আগে"
        days < 30L -> "$days দিন আগে"
        else -> "${days / 30L} মাস আগে"
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit, backTag: String) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(backTag),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun CenteredNote(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Badges (shown only on a visited profile)
// ---------------------------------------------------------------------------------------------

@Composable
fun BadgesSection(milestones: UiState<List<UserMilestone>>, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_badges_section"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ব্যাজ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            when (milestones) {
                is UiState.Loading -> Text(
                    "লোড হচ্ছে...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is UiState.Error -> Text(
                    milestones.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )

                is UiState.Success -> {
                    val earned = milestones.data
                        .mapNotNull { m -> m.definition?.let { it to m } }
                        .sortedWith(compareBy({ it.first.type.ordinal }, { it.first.threshold }))
                    if (earned.isEmpty()) {
                        Text(
                            "এখনো কোনো ব্যাজ অর্জিত হয়নি।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        earned.forEach { (def, _) -> BadgeRow(def) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeRow(def: MilestoneDef) {
    val tint = milestoneColor(def.type)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("badge_${def.id}"),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(milestoneIcon(def.type), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(def.titleBn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                def.descriptionBn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Achievements
// ---------------------------------------------------------------------------------------------

@Composable
fun AchievementCard(
    achievement: Achievement,
    authorName: String,
    authorAvatarId: String?,
    currentUserId: String,
    canInteract: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAuthor: (() -> Unit)? = null,
    authorHasCreatorBadge: Boolean = false,
) {
    val def = achievement.definition
    val tint = milestoneColor(def?.type)
    val liked = currentUserId in achievement.likedBy
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("achievement_${achievement.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (onOpenAuthor != null) Modifier.clickable(onClick = onOpenAuthor) else Modifier),
            ) {
                AvatarImage(avatarId = authorAvatarId, fallbackName = authorName, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (authorHasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                    }
                    Text(
                        text = relativeTimeBn(achievement.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.10f))
                    .padding(12.dp),
            ) {
                Icon(milestoneIcon(def?.type), contentDescription = null, tint = tint, modifier = Modifier.size(30.dp))
                Column {
                    Text(
                        text = def?.titleBn ?: achievement.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = def?.descriptionBn ?: "নতুন ব্যাজ অর্জন করেছেন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onLike,
                    enabled = canInteract,
                    modifier = Modifier.testTag("achievement_like_${achievement.id}"),
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "লাইক",
                        tint = if (liked) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${achievement.likedBy.size}")
                }
                // The comment list is readable by anyone; only friends / the owner can add to it.
                TextButton(
                    onClick = onComment,
                    modifier = Modifier.testTag("achievement_comment_${achievement.id}"),
                ) {
                    Text("মন্তব্য · ${achievement.commentCount}")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    social: SocialViewModel,
    achievement: Achievement,
    canComment: Boolean,
) {
    val commentsState by social.commentsState.collectAsStateWithLifecycle()
    val posting by social.isPostingComment.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by rememberSaveable(achievement.id) { mutableStateOf("") }
    // Only the id is remembered; the comment itself is looked up in the live list (it may be deleted meanwhile).
    var replyingToId by rememberSaveable(achievement.id) { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val comments = (commentsState as? UiState.Success)?.data.orEmpty()
    val replyTarget = replyingToId?.let { id -> comments.firstOrNull { it.id == id } }

    LaunchedEffect(replyTarget?.id) {
        if (replyTarget != null) runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = social::closeComments,
        sheetState = sheetState,
        modifier = Modifier.testTag("comments_sheet"),
    ) {
        // The comment list takes at most ~40% of the screen height, so the title, the reply banner and the
        // input box always stay on screen after a rotation (a fixed 360dp list used to push them out).
        val listMaxHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.4f)
            .coerceIn(80f, 360f).dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "মন্তব্য",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Box(modifier = Modifier.heightIn(min = minOf(80.dp, listMaxHeight), max = listMaxHeight)) {
                when (val state = commentsState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    is UiState.Error -> CenteredNote(state.message)
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            CenteredNote("এখনো কোনো মন্তব্য নেই।")
                        } else {
                            val threads = remember(state.data) { buildCommentThreads(state.data) }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(threads, key = { it.comment.id }) { thread ->
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CommentRow(
                                            comment = thread.comment,
                                            currentUserId = social.currentUserId,
                                            canInteract = canComment,
                                            canDelete = thread.comment.userId == social.currentUserId ||
                                                achievement.userId == social.currentUserId,
                                            onLike = { social.toggleCommentLike(thread.comment) },
                                            onReply = { replyingToId = thread.comment.id },
                                            onDelete = { social.deleteComment(thread.comment.id) },
                                        )
                                        thread.replies.forEach { reply ->
                                            key(reply.id) {
                                                CommentRow(
                                                    comment = reply,
                                                    currentUserId = social.currentUserId,
                                                    canInteract = canComment,
                                                    canDelete = reply.userId == social.currentUserId ||
                                                        achievement.userId == social.currentUserId,
                                                    onLike = { social.toggleCommentLike(reply) },
                                                    onReply = { replyingToId = reply.id },
                                                    onDelete = { social.deleteComment(reply.id) },
                                                    modifier = Modifier.padding(start = 42.dp),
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
            if (canComment) {
                if (replyTarget != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comment_reply_banner"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
                        ) {
                            Text(
                                text = "↪ ${replyTarget.authorName}-কে উত্তর দিচ্ছেন",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { replyingToId = null },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("comment_reply_cancel"),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "উত্তর বাতিল",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(300) },
                        placeholder = { Text(if (replyTarget != null) "উত্তর লিখুন..." else "মন্তব্য লিখুন...") },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag("comment_input"),
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                    )
                    IconButton(
                        onClick = {
                            social.addComment(draft, replyTarget) {
                                draft = ""
                                replyingToId = null
                            }
                        },
                        enabled = draft.isNotBlank() && !posting,
                        modifier = Modifier.testTag("comment_send"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "পাঠান")
                    }
                }
            } else {
                Text(
                    text = "শুধু বন্ধুরা মন্তব্য করতে পারেন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One comment or reply, with its heart button, a "reply" action and (when allowed) delete. */
@Composable
internal fun CommentRow(
    comment: AchievementComment,
    currentUserId: String,
    canInteract: Boolean,
    canDelete: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    hasCreatorBadge: Boolean = false,
) {
    val liked = currentUserId in comment.likedBy
    val likeCount = comment.likedBy.size
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .testTag("comment_${comment.id}"),
    ) {
        AvatarImage(
            avatarId = comment.avatarId,
            fallbackName = comment.authorName,
            size = if (comment.isReply) 26.dp else 32.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    comment.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 14.dp)
                Text(
                    relativeTimeBn(comment.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (comment.isReply && !comment.replyToName.isNullOrBlank()) {
                Text(
                    text = "↪ ${comment.replyToName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
            if (canInteract || likeCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = canInteract, onClick = onLike)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("comment_like_${comment.id}"),
                    ) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "লাইক",
                            tint = if (liked) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        if (likeCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "$likeCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (canInteract) {
                        Text(
                            text = "উত্তর দিন",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onReply)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("comment_reply_${comment.id}"),
                        )
                    }
                }
            }
        }
        if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "মুছুন",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Two separate screens, both opened from the Profile page: Friends (list | find) and the Achievement feed
// ---------------------------------------------------------------------------------------------

/** Tab indexes of [FriendsScreen]. */
const val FRIENDS_TAB_LIST = 0
const val FRIENDS_TAB_FIND = 1

@Composable
fun FriendsScreen(
    social: SocialViewModel,
    isGuest: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenProfile: (userId: String, name: String, avatarId: String?) -> Unit,
    onClose: () -> Unit,
    onChallengeFriend: ((userId: String, name: String, avatarId: String?) -> Unit)? = null,
) {
    BackHandler(onBack = onClose)
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("friends_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            ScreenHeader("বন্ধু", onClose, "friends_back_button")
            if (isGuest || !social.isAvailable) {
                CenteredNote("বন্ধু যোগ করতে Google দিয়ে সাইন-ইন করুন।")
                return@Column
            }
            val incoming by social.incomingRequests.collectAsStateWithLifecycle()
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == FRIENDS_TAB_LIST,
                    onClick = { onSelectTab(FRIENDS_TAB_LIST) },
                    text = { Text(if (incoming.isNotEmpty()) "বন্ধুরা (${incoming.size})" else "বন্ধুরা") },
                )
                Tab(
                    selected = selectedTab == FRIENDS_TAB_FIND,
                    onClick = { onSelectTab(FRIENDS_TAB_FIND) },
                    text = { Text("খুঁজুন") },
                )
            }
            when (selectedTab) {
                FRIENDS_TAB_LIST -> FriendsTab(social, onOpenProfile, onChallengeFriend)
                else -> FindTab(social, onOpenProfile)
            }
        }
    }
}

@Composable
fun AchievementFeedScreen(
    social: SocialViewModel,
    isGuest: Boolean,
    myName: String,
    myAvatarId: String?,
    onOpenProfile: (userId: String, name: String, avatarId: String?) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("achievement_feed_screen"),
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            ScreenHeader("অর্জন ফিড", onClose, "feed_back_button")
            if (isGuest || !social.isAvailable) {
                CenteredNote("অর্জন ফিড দেখতে Google দিয়ে সাইন-ইন করুন।")
                return@Column
            }
            FeedTab(social, myName, myAvatarId, onOpenProfile)
        }
    }
}

@Composable
private fun FeedTab(
    social: SocialViewModel,
    myName: String,
    myAvatarId: String?,
    onOpenProfile: (String, String, String?) -> Unit,
) {
    val feed by social.feedState.collectAsStateWithLifecycle()
    val profiles by social.profileCache.collectAsStateWithLifecycle()
    val friends by social.friendIds.collectAsStateWithLifecycle()

    when (val state = feed) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        is UiState.Error -> CenteredNote(state.message)
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                PurpoEmptyState(
                    state = PurpoState.IDEA,
                    title = "এখনো কোনো অর্জন নেই",
                    body = "বন্ধু যোগ করুন, আর মাইলস্টোন ছুঁলে এখানে দেখা যাবে।",
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.data, key = { it.id }) { achievement ->
                        val mine = achievement.userId == social.currentUserId
                        val profile = profiles[achievement.userId]
                        val name = if (mine) myName else profile?.displayName ?: achievement.authorName
                        val avatar = if (mine) myAvatarId else profile?.avatarId ?: achievement.avatarId
                        AchievementCard(
                            achievement = achievement,
                            authorName = name,
                            authorAvatarId = avatar,
                            currentUserId = social.currentUserId,
                            canInteract = social.canInteractWith(achievement.userId, friends),
                            onLike = { social.toggleLike(achievement) },
                            onComment = { social.openComments(achievement) },
                            onOpenAuthor = { onOpenProfile(achievement.userId, name, avatar) },
                            authorHasCreatorBadge = profile?.hasQuizCreatorBadge() == true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsTab(
    social: SocialViewModel,
    onOpenProfile: (String, String, String?) -> Unit,
    onChallengeFriend: ((String, String, String?) -> Unit)? = null,
) {
    val friendsState by social.friendsState.collectAsStateWithLifecycle()
    val friends by social.friendList.collectAsStateWithLifecycle()
    val incoming by social.incomingRequests.collectAsStateWithLifecycle()
    val outgoing by social.outgoingRequests.collectAsStateWithLifecycle()
    val profileCache by social.profileCache.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf<FriendWithProfile?>(null) }

    // Names / avatars may have changed since the list was last read.
    androidx.compose.runtime.LaunchedEffect(Unit) { social.refreshFriendProfiles() }
    // Sent requests only store the other person's id, so their name / picture are looked up.
    val outgoingIds = outgoing.map { it.toUserId }
    androidx.compose.runtime.LaunchedEffect(outgoingIds) { social.loadRequestProfiles(outgoingIds) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (incoming.isNotEmpty()) {
            item { SectionLabel("বন্ধুত্বের অনুরোধ") }
            items(incoming, key = { "in_" + it.id }) { request ->
                PersonRow(
                    name = request.fromName,
                    avatarId = request.fromAvatarId,
                    subtitle = "আপনাকে অনুরোধ পাঠিয়েছেন",
                    onClick = { onOpenProfile(request.fromUserId, request.fromName, request.fromAvatarId) },
                ) {
                    Button(
                        onClick = { social.acceptFriendRequest(request.fromUserId) },
                        modifier = Modifier.testTag("friend_accept_${request.fromUserId}"),
                    ) { Text("গ্রহণ") }
                    TextButton(onClick = { social.declineFriendRequest(request.fromUserId) }) { Text("বাতিল") }
                }
            }
        }
        if (outgoing.isNotEmpty()) {
            item { SectionLabel("পাঠানো অনুরোধ") }
            items(outgoing, key = { "out_" + it.id }) { request ->
                val target = profileCache[request.toUserId]
                val targetName = target?.displayName?.takeIf { it.isNotBlank() } ?: "লোড হচ্ছে…"
                PersonRow(
                    name = targetName,
                    avatarId = target?.avatarId,
                    subtitle = "অপেক্ষমাণ",
                    onClick = if (target != null) {
                        { onOpenProfile(request.toUserId, targetName, target.avatarId) }
                    } else {
                        null
                    },
                ) {
                    TextButton(onClick = { social.cancelFriendRequest(request.toUserId) }) { Text("প্রত্যাহার") }
                }
            }
        }
        item { SectionLabel("বন্ধুরা (${friends.size})") }
        when {
            friendsState is UiState.Loading -> item { CenteredNote("লোড হচ্ছে...") }
            friendsState is UiState.Error -> item { CenteredNote((friendsState as UiState.Error).message) }
            friends.isEmpty() -> item {
                PurpoEmptyState(
                    state = PurpoState.WELCOME,
                    title = "এখনো কোনো বন্ধু নেই",
                    body = "“খুঁজুন” ট্যাব থেকে বন্ধু যোগ করুন।",
                    modifier = Modifier.padding(24.dp),
                )
            }
            else -> items(friends, key = { it.userId }) { friend ->
                PersonRow(
                    name = friend.displayName,
                    avatarId = friend.avatarId,
                    subtitle = "XP ${friend.xp} · স্ট্রিক ${friend.streakDays} দিন",
                    onClick = { onOpenProfile(friend.userId, friend.displayName, friend.avatarId) },
                    hasCreatorBadge = friend.hasQuizCreator,
                ) {
                    if (onChallengeFriend != null) {
                        TextButton(
                            onClick = { onChallengeFriend(friend.userId, friend.displayName, friend.avatarId) },
                            modifier = Modifier.testTag("friend_battle_${friend.userId}"),
                        ) { Text("⚔️ ব্যাটল") }
                    }
                    TextButton(onClick = { confirmRemove = friend }) { Text("মুছুন") }
                }
            }
        }
    }

    confirmRemove?.let { friend ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("বন্ধুত্ব মুছবেন?") },
            text = { Text("${friend.displayName} আপনার বন্ধুতালিকা থেকে সরে যাবেন।") },
            confirmButton = {
                TextButton(onClick = {
                    social.removeFriend(friend.userId)
                    confirmRemove = null
                }) { Text("মুছুন") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("থাক") } },
        )
    }
}

@Composable
private fun FindTab(social: SocialViewModel, onOpenProfile: (String, String, String?) -> Unit) {
    val search by social.searchState.collectAsStateWithLifecycle()
    val friends by social.friendIds.collectAsStateWithLifecycle()
    val incoming by social.incomingRequests.collectAsStateWithLifecycle()
    val outgoing by social.outgoingRequests.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("নাম লিখে খুঁজুন") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { social.search(query) }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("friend_search_input"),
                shape = RoundedCornerShape(14.dp),
            )
            IconButton(onClick = { social.search(query) }, modifier = Modifier.testTag("friend_search_button")) {
                Icon(Icons.Rounded.Search, contentDescription = "খুঁজুন")
            }
        }
        when {
            search.isLoading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            search.error != null -> CenteredNote(search.error.orEmpty())
            search.results == null -> CenteredNote("নামের প্রথম কয়েকটি অক্ষর লিখে খুঁজুন।")
            search.results.orEmpty().isEmpty() -> CenteredNote("কাউকে পাওয়া যায়নি।")
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(search.results.orEmpty(), key = { it.userId }) { result: UserSearchResult ->
                    val status = social.statusOf(result.userId, friends, incoming, outgoing)
                    PersonRow(
                        name = result.displayName,
                        avatarId = result.avatarId,
                        subtitle = "XP ${result.xp}",
                        onClick = { onOpenProfile(result.userId, result.displayName, result.avatarId) },
                    ) {
                        FriendActionButton(
                            status = status,
                            onAdd = { social.sendFriendRequest(result.userId) },
                            onAccept = { social.acceptFriendRequest(result.userId) },
                        )
                    }
                }
            }
        }
    }
}

/** The one-tap relationship button used in search results and on a visited profile. */
@Composable
fun FriendActionButton(
    status: FriendStatus,
    onAdd: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
) {
    when (status) {
        FriendStatus.SELF -> Unit
        FriendStatus.NONE -> Button(onClick = onAdd, modifier = modifier.testTag("friend_add_button")) { Text("যোগ করুন") }
        FriendStatus.REQUEST_RECEIVED -> Button(onClick = onAccept, modifier = modifier) { Text("গ্রহণ করুন") }
        FriendStatus.REQUEST_SENT ->
            if (onCancel != null) {
                OutlinedButton(onClick = onCancel, modifier = modifier) { Text("অনুরোধ পাঠানো হয়েছে") }
            } else {
                OutlinedButton(onClick = {}, enabled = false, modifier = modifier) { Text("অনুরোধ পাঠানো হয়েছে") }
            }

        FriendStatus.FRIENDS -> OutlinedButton(onClick = {}, enabled = false, modifier = modifier) { Text("বন্ধু") }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun PersonRow(
    name: String,
    avatarId: String?,
    subtitle: String,
    onClick: (() -> Unit)?,
    hasCreatorBadge: Boolean = false,
    actions: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarImage(avatarId = avatarId, fallbackName = name, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
    }
}
