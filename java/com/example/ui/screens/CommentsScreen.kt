package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.PurpoMascot
import com.example.model.PurpoState
import com.example.model.Achievement
import com.example.model.AchievementComment
import com.example.model.CommentThread
import com.example.model.MilestoneType
import com.example.model.MonthlyRanking
import com.example.model.UiState
import com.example.model.buildCommentThreads
import com.example.model.hasQuizCreatorBadge
import com.example.ui.components.AvatarImage
import com.example.ui.components.QuizCreatorBadge
import com.example.ui.theme.LocalDarkTheme
import com.example.viewmodel.SocialViewModel

private const val COMMENT_LIMIT = 300
private val QUICK_EMOJIS = listOf("👏", "🔥", "❤️", "😍", "🎉", "💪")

/**
 * Full-screen comments page for one achievement.
 *
 * Layout: top bar (title + count pill) → scrolling list (hero summary card + threads) → pinned composer.
 * The composer sits in the Scaffold's bottomBar with IME + navigation-bar padding, and the list takes whatever
 * room is left, so nothing is cut off in landscape, with the keyboard open, or after a rotation. It is a normal
 * screen (not a sheet), so a swipe-down can't dismiss it half way; Back / the arrow close it. The draft and the
 * reply target survive rotation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsScreen(
    social: SocialViewModel,
    achievement: Achievement,
    canComment: Boolean,
    myName: String,
    myAvatarId: String?,
    myHasCreatorBadge: Boolean = false,
) {
    BackHandler(onBack = social::closeComments)
    val profiles by social.profileCache.collectAsStateWithLifecycle()
    val palette = commentsPalette()

    val commentsState by social.commentsState.collectAsStateWithLifecycle()
    val posting by social.isPostingComment.collectAsStateWithLifecycle()
    var draft by rememberSaveable(achievement.id) { mutableStateOf("") }
    // Only the id is kept; the comment is looked up in the live list (it may be deleted meanwhile).
    var replyingToId by rememberSaveable(achievement.id) { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val comments = (commentsState as? UiState.Success)?.data.orEmpty()
    val threads = remember(comments) { buildCommentThreads(comments) }
    val replyTarget = replyingToId?.let { id -> comments.firstOrNull { it.id == id } }
    // Commenters' profiles tell us who carries the Quiz Creator badge (loaded once, then cached).
    LaunchedEffect(comments.map { it.userId }.toSet(), achievement.userId) {
        social.loadRequestProfiles(comments.map { it.userId }.toSet() + achievement.userId)
    }
    fun hasBadge(uid: String): Boolean =
        if (uid == social.currentUserId) myHasCreatorBadge else profiles[uid]?.hasQuizCreatorBadge() == true

    LaunchedEffect(replyTarget?.id) {
        if (replyTarget != null) runCatching { focusRequester.requestFocus() }
    }

    // Scroll to the newest comment after a new one arrives (not on the first load).
    var lastCount by remember { mutableStateOf(-1) }
    LaunchedEffect(comments.size) {
        if (lastCount >= 0 && comments.size > lastCount) {
            runCatching { listState.animateScrollToItem(listState.layoutInfo.totalItemsCount) }
        }
        lastCount = comments.size
    }

    Scaffold(
        containerColor = palette.background,
        modifier = Modifier.fillMaxSize().testTag("comments_screen"),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
                navigationIcon = {
                    IconButton(onClick = social::closeComments, modifier = Modifier.testTag("comments_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                title = {
                    Text(
                        "মন্তব্য",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.chip,
                        modifier = Modifier.padding(end = 16.dp).testTag("comments_count"),
                    ) {
                        Text(
                            text = "${MonthlyRanking.toBn(comments.size)}টি",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                modifier = Modifier.imePadding(),
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    if (canComment) {
                        Composer(
                            draft = draft,
                            onDraftChange = { draft = it.take(COMMENT_LIMIT) },
                            replyName = replyTarget?.authorName,
                            replySnippet = replyTarget?.text,
                            onCancelReply = { replyingToId = null },
                            myName = myName,
                            myAvatarId = myAvatarId,
                            posting = posting,
                            focusRequester = focusRequester,
                            onSend = {
                                social.addComment(draft, replyTarget) {
                                    draft = ""
                                    replyingToId = null
                                }
                            },
                        )
                    } else {
                        Text(
                            text = "শুধু বন্ধুরা মন্তব্য করতে পারেন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val state = commentsState) {
                is UiState.Loading -> CircularProgressIndicator(
                    color = palette.accent,
                    modifier = Modifier.align(Alignment.Center),
                )
                is UiState.Error -> Text(
                    state.message,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )

                is UiState.Success -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "summary") { AchievementSummary(achievement, hasBadge(achievement.userId)) }
                    if (threads.isEmpty()) {
                        item(key = "empty") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PurpoMascot(state = PurpoState.HAPPY, size = 84.dp)
                                Text("এখনো কোনো মন্তব্য নেই", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (canComment) "প্রথম মন্তব্যটি আপনিই করুন!" else "বন্ধুরা এখানে মন্তব্য করতে পারবেন।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(threads, key = { it.comment.id }) { thread ->
                            CommentThreadItem(
                                thread = thread,
                                currentUserId = social.currentUserId,
                                canInteract = canComment,
                                achievementOwnerId = achievement.userId,
                                hasBadge = ::hasBadge,
                                onLike = { social.toggleCommentLike(it) },
                                onReply = { replyingToId = it.id },
                                onDelete = { social.deleteComment(it.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Palette ─────────────────────────────

/** Green palette of the comments page (light + dark), kept local so other screens are untouched. */
private class CommentsPalette(
    val background: Color,
    val chip: Color,
    val field: Color,
    val hero: Color,
    val accent: Color,
    val send: Color,
    val amber: Color,
    val heart: Color,
)

@Composable
private fun commentsPalette(): CommentsPalette {
    val scheme = MaterialTheme.colorScheme
    return if (LocalDarkTheme.current) {
        CommentsPalette(
            background = scheme.background,
            chip = scheme.surfaceVariant,
            field = scheme.surfaceVariant,
            hero = Color(0xFF0F3D31),
            accent = Color(0xFF3DD6A0),
            send = Color(0xFF12906B),
            amber = Color(0xFFFFB74D),
            heart = Color(0xFFFF6B7D),
        )
    } else {
        CommentsPalette(
            background = Color(0xFFF2F6F5),
            chip = Color(0xFFE4ECE9),
            field = Color(0xFFEEF1F0),
            hero = Color(0xFF0D4A3A),
            accent = Color(0xFF0E7357),
            send = Color(0xFF0E7357),
            amber = Color(0xFFFFAB40),
            heart = Color(0xFFD32F45),
        )
    }
}

// ───────────────────────────── Hero summary ─────────────────────────────

/** Dark-green card: who earned the achievement on the left, the milestone value on the right. */
@Composable
private fun AchievementSummary(achievement: Achievement, authorHasCreatorBadge: Boolean) {
    val palette = commentsPalette()
    val def = achievement.definition
    val subtitle = when (def?.type) {
        MilestoneType.STREAK -> "দারুণ ধারাবাহিকতা!"
        MilestoneType.CORRECT -> "দারুণ অগ্রগতি!"
        MilestoneType.EXAMS -> "চমৎকার পারফরম্যান্স!"
        null -> achievement.title
    }
    val unitLabel = when (def?.type) {
        MilestoneType.STREAK -> "দিনের স্ট্রিক 🔥"
        MilestoneType.CORRECT -> "টি সঠিক উত্তর 🎯"
        MilestoneType.EXAMS -> "টি পরীক্ষা সম্পন্ন 📝"
        null -> ""
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = palette.hero,
        modifier = Modifier.fillMaxWidth().testTag("comments_summary"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AvatarImage(avatarId = achievement.avatarId, fallbackName = achievement.authorName, size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        achievement.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (authorHasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (def != null) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 150.dp)) {
                    Text(
                        text = MonthlyRanking.toBn(def.threshold),
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.amber,
                        maxLines = 1,
                    )
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Icon(milestoneIcon(null), contentDescription = null, tint = palette.amber, modifier = Modifier.size(32.dp))
            }
        }
    }
}

// ───────────────────────────── Comment list ─────────────────────────────

/** One top-level comment followed by its replies (indented under the comment bubble). */
@Composable
private fun CommentThreadItem(
    thread: CommentThread,
    currentUserId: String,
    canInteract: Boolean,
    achievementOwnerId: String,
    hasBadge: (String) -> Boolean,
    onLike: (AchievementComment) -> Unit,
    onReply: (AchievementComment) -> Unit,
    onDelete: (AchievementComment) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        val top = thread.comment
        CommentRow(
            comment = top,
            avatarSize = 40.dp,
            startIndent = 0.dp,
            replyTo = null,
            hasBadge = hasBadge(top.userId),
            currentUserId = currentUserId,
            canInteract = canInteract,
            canDelete = top.userId == currentUserId || achievementOwnerId == currentUserId,
            onLike = { onLike(top) },
            onReply = { onReply(top) },
            onDelete = { onDelete(top) },
        )
        thread.replies.forEach { reply ->
            Spacer(Modifier.height(8.dp))
            CommentRow(
                comment = reply,
                avatarSize = 32.dp,
                // 40dp avatar + 10dp gap: replies start exactly under the parent's bubble.
                startIndent = 50.dp,
                replyTo = reply.replyToName,
                hasBadge = hasBadge(reply.userId),
                currentUserId = currentUserId,
                canInteract = canInteract,
                canDelete = reply.userId == currentUserId || achievementOwnerId == currentUserId,
                onLike = { onLike(reply) },
                onReply = { onReply(reply) },
                onDelete = { onDelete(reply) },
            )
        }
    }
}

/** Avatar on the left; bubble with the actions row underneath on the right. */
@Composable
private fun CommentRow(
    comment: AchievementComment,
    avatarSize: androidx.compose.ui.unit.Dp,
    startIndent: androidx.compose.ui.unit.Dp,
    replyTo: String?,
    hasBadge: Boolean,
    currentUserId: String,
    canInteract: Boolean,
    canDelete: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = startIndent),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AvatarImage(avatarId = comment.avatarId, fallbackName = comment.authorName, size = avatarSize)
        Column(modifier = Modifier.weight(1f)) {
            CommentBubble(comment = comment, hasCreatorBadge = hasBadge, replyTo = replyTo)
            CommentActions(
                comment = comment,
                currentUserId = currentUserId,
                canInteract = canInteract,
                canDelete = canDelete,
                onLike = onLike,
                onReply = onReply,
                onDelete = onDelete,
            )
        }
    }
}

/** White rounded bubble: name + time on the first line, the message below (with a green @mention on replies). */
@Composable
private fun CommentBubble(
    comment: AchievementComment,
    hasCreatorBadge: Boolean,
    replyTo: String?,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = commentsPalette()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        modifier = Modifier.fillMaxWidth().testTag("comment_${comment.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    comment.authorName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasCreatorBadge) QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                Text(
                    relativeTimeBn(comment.createdAtMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            val body = if (replyTo.isNullOrBlank()) {
                buildAnnotatedString { append(comment.text) }
            } else {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = palette.accent, fontWeight = FontWeight.Bold)) { append("@$replyTo") }
                    append(" ")
                    append(comment.text)
                }
            }
            Text(body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Heart + count, "উত্তর দিন" text button, and a trash icon on the far right. */
@Composable
private fun CommentActions(
    comment: AchievementComment,
    currentUserId: String,
    canInteract: Boolean,
    canDelete: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = commentsPalette()
    val liked = currentUserId in comment.likedBy
    val likeCount = comment.likedBy.size
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canInteract || likeCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(enabled = canInteract, onClick = onLike)
                    .padding(horizontal = 10.dp)
                    .testTag("comment_like_${comment.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "লাইক",
                    tint = palette.heart,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    MonthlyRanking.toBn(likeCount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.heart,
                )
            }
        }
        if (canInteract) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onReply)
                    .padding(horizontal = 12.dp)
                    .testTag("comment_reply_${comment.id}"),
            ) {
                Text(
                    "উত্তর দিন",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (canDelete) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete)
                    .testTag("comment_delete_${comment.id}"),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "মুছুন",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

// ───────────────────────────── Composer ─────────────────────────────

/** Reply banner, round emoji chips, pill text box and a round green send button. */
@Composable
private fun Composer(
    draft: String,
    onDraftChange: (String) -> Unit,
    replyName: String?,
    replySnippet: String?,
    onCancelReply: () -> Unit,
    myName: String,
    myAvatarId: String?,
    posting: Boolean,
    focusRequester: FocusRequester,
    onSend: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = commentsPalette()
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (replyName != null) {
            Surface(
                color = palette.accent.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("comment_reply_banner"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${replyName}-কে উত্তর দিচ্ছেন",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!replySnippet.isNullOrBlank()) {
                            Text(
                                replySnippet,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onCancelReply, modifier = Modifier.size(36.dp).testTag("comment_reply_cancel")) {
                        Icon(Icons.Rounded.Close, contentDescription = "উত্তর বাতিল", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Quick emoji chips: 6 × 48dp circles spread evenly across the width.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QUICK_EMOJIS.forEach { emoji ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.chip)
                        .clickable { onDraftChange(draft + emoji) },
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                }
            }
        }

        if (draft.length >= COMMENT_LIMIT - 60) {
            Text(
                "${MonthlyRanking.toBn(draft.length)}/${MonthlyRanking.toBn(COMMENT_LIMIT)}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(end = 64.dp),
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                AvatarImage(avatarId = myAvatarId, fallbackName = myName, size = 40.dp)
            }
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .testTag("comment_input"),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(palette.field)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                if (replyName != null) "উত্তর লিখুন..." else "মন্তব্য লিখুন...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            val canSend = draft.isNotBlank() && !posting
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) palette.send else palette.send.copy(alpha = 0.35f))
                    .clickable(enabled = canSend, onClick = onSend)
                    .testTag("comment_send"),
            ) {
                if (posting) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "পাঠান",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
