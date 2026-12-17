package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.curriculum.Curriculum
import com.example.data.QuestionBank
import com.example.model.BattleConfig
import com.example.model.BattleFeedback
import com.example.model.BattleOutcome
import com.example.model.BattlePhase
import com.example.model.BattleRoom
import com.example.model.BattleScoring
import com.example.model.BattleSession
import com.example.model.FriendWithProfile
import com.example.model.McqQuestion
import com.example.model.MonthlyRanking
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.ui.components.AvatarImage
import com.example.ui.components.ChapterPickerSheet
import com.example.ui.components.ChapterSelectorRow
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald
import kotlinx.coroutines.launch

/** A friend picked from the Friends tab ("Battle" button); the hub then only asks for the subject. */
data class BattleFriendTarget(val userId: String, val name: String, val avatarId: String?)

// ---------------------------------------------------------------------------------------------
// Hub: choose subject + opponent
// ---------------------------------------------------------------------------------------------

private const val ALL_SUBJECTS_ID = "all"

/** How much of the battle's 10 questions the chosen subject can supply. */
private enum class SubjectSupply { FULL, PARTIAL, NONE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleHubScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    mergedQuestions: List<McqQuestion>,
    friends: List<FriendWithProfile>,
    presetFriend: BattleFriendTarget?,
    friendBattlesAvailable: Boolean,
    invites: List<BattleRoom>,
    onStartBot: (subjectId: String, subjectName: String, subjectQuestions: List<McqQuestion>, pool: List<McqQuestion>) -> Unit,
    onChallengeFriend: (friend: BattleFriendTarget, subjectId: String, subjectName: String, subjectQuestions: List<McqQuestion>, pool: List<McqQuestion>) -> Unit,
    onAcceptInvite: (BattleRoom) -> Unit,
    onDeclineInvite: (BattleRoom) -> Unit,
    onClose: () -> Unit,
    /** Opened from practice ("Battle" after choosing a subject / chapters): start with that topic selected. */
    initialSubjectId: String? = null,
    initialChapterIds: Set<String> = emptySet(),
) {
    BackHandler(onBack = onClose)
    val subjects = remember(activeClass, activeGroup) { QuestionBank.subjectsFor(activeClass, activeGroup) }
    var savedSubjectId by rememberSaveable { mutableStateOf(initialSubjectId ?: ALL_SUBJECTS_ID) }
    var showSubjectSheet by rememberSaveable { mutableStateOf(false) }
    // Falls back to "all" if the remembered subject isn't part of the current class/group.
    val subjectId = if (savedSubjectId == ALL_SUBJECTS_ID || subjects.any { it.id == savedSubjectId }) savedSubjectId else ALL_SUBJECTS_ID
    val pool = remember(activeClass, activeGroup, mergedQuestions) {
        QuestionBank.questionsForSubject(ALL_SUBJECTS_ID, activeClass, activeGroup, mergedQuestions)
    }
    // Counted per subject (not from `pool`) because a named HSC / Admission subject is open to every group.
    val countBySubject = remember(subjects, activeClass, activeGroup, mergedQuestions) {
        subjects.associate { sub ->
            sub.id to QuestionBank.questionsForSubject(sub.id, activeClass, activeGroup, mergedQuestions).size
        }
    }
    // Marked chapters of the chosen subject (kept as a plain String so rememberSaveable can store it).
    var savedChapters by rememberSaveable {
        mutableStateOf(if (initialChapterIds.isEmpty()) "" else Curriculum.encode(initialChapterIds))
    }
    var showChapterSheet by rememberSaveable { mutableStateOf(false) }
    val hasChapters = subjectId != ALL_SUBJECTS_ID && Curriculum.subjectForApp(subjectId) != null
    val chapterIds = remember(savedChapters, subjectId, hasChapters) {
        if (hasChapters) Curriculum.normalize(subjectId, Curriculum.decode(savedChapters)) else emptySet()
    }
    val subjectQuestions = remember(subjectId, pool, chapterIds, activeClass, activeGroup, mergedQuestions) {
        if (subjectId == ALL_SUBJECTS_ID) {
            pool
        } else {
            QuestionBank.questionsForSubject(subjectId, activeClass, activeGroup, mergedQuestions, chapterIds)
        }
    }
    val selectedSubject = subjects.firstOrNull { it.id == subjectId }
    val baseSubjectName = if (subjectId == ALL_SUBJECTS_ID) "সব বিষয়" else selectedSubject?.name ?: subjectId
    val subjectName = if (chapterIds.isEmpty()) baseSubjectName else "$baseSubjectName · ${Curriculum.describe(chapterIds)}"
    val canPlay = pool.size >= BattleConfig.QUESTION_COUNT

    val count = subjectQuestions.size
    val supply = when {
        !canPlay -> SubjectSupply.NONE
        count >= BattleConfig.QUESTION_COUNT -> SubjectSupply.FULL
        else -> SubjectSupply.PARTIAL
    }
    val supplyText = when (supply) {
        SubjectSupply.NONE -> "এই শ্রেণিতে ব্যাটলের জন্য যথেষ্ট প্রশ্ন নেই।"
        SubjectSupply.FULL -> "$subjectName: ${MonthlyRanking.toBn(count)} টি প্রশ্ন আছে।"
        SubjectSupply.PARTIAL -> "$subjectName-এ ${MonthlyRanking.toBn(count)} টি প্রশ্ন আছে; বাকিগুলো অন্য বিষয়/অধ্যায় থেকে নেওয়া হবে।"
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag("battle_hub_screen")) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            BattleHeader(title = "ব্যাটল ⚔️", onBack = onClose)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (invites.isNotEmpty()) {
                    item {
                        Text("আমন্ত্রণ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(invites, key = { "inv_" + it.id }) { room ->
                        InviteRow(room, onAcceptInvite, onDeclineInvite)
                    }
                }

                item {
                    BattleHeroCard(challengeName = presetFriend?.name)
                }

                // ── Step 1: subject ─────────────────────────────────────────────
                item {
                    StepHeader(number = 1, title = "বিষয় বেছে নাও")
                }
                item {
                    SubjectSelectorCard(
                        title = if (subjectId == ALL_SUBJECTS_ID) "সব বিষয় (মিশ্র)" else subjectName,
                        subtitle = when {
                            subjectId == ALL_SUBJECTS_ID -> "সব বিষয় থেকে এলোমেলো প্রশ্ন"
                            selectedSubject?.subtitle.isNullOrBlank() -> selectedSubject?.category?.title.orEmpty()
                            else -> selectedSubject?.subtitle.orEmpty()
                        },
                        accent = selectedSubject?.accentColor ?: MaterialTheme.colorScheme.primary,
                        isAll = subjectId == ALL_SUBJECTS_ID,
                        countText = "${MonthlyRanking.toBn(count)} টি প্রশ্ন",
                        supply = supply,
                        supplyText = supplyText,
                        onClick = { showSubjectSheet = true },
                    )
                }
                if (hasChapters) {
                    item {
                        ChapterSelectorRow(
                            summary = Curriculum.describe(chapterIds),
                            onClick = { showChapterSheet = true },
                            modifier = Modifier.testTag("battle_chapter_selector"),
                        )
                    }
                }

                // ── Step 2: opponent ────────────────────────────────────────────
                item {
                    StepHeader(number = 2, title = if (presetFriend != null) "চ্যালেঞ্জ পাঠাও" else "প্রতিপক্ষ বেছে নাও")
                }
                if (presetFriend != null) {
                    item {
                        FriendCard(presetFriend.name, presetFriend.avatarId, "চ্যালেঞ্জ করা হচ্ছে") {
                            Button(
                                enabled = canPlay,
                                onClick = { onChallengeFriend(presetFriend, subjectId, subjectName, subjectQuestions, pool) },
                                modifier = Modifier.testTag("battle_send_request"),
                            ) { Text("অনুরোধ পাঠাও") }
                        }
                    }
                } else {
                    item {
                        Button(
                            enabled = canPlay,
                            onClick = { onStartBot(subjectId, subjectName, subjectQuestions, pool) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("battle_random_opponent"),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("র‍্যান্ডম প্রতিপক্ষ", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    item {
                        Text(
                            "অথবা বন্ধুকে চ্যালেঞ্জ করো",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    when {
                        !friendBattlesAvailable -> item {
                            Text("বন্ধুর সাথে ব্যাটল করতে Google দিয়ে সাইন-ইন করুন।", style = MaterialTheme.typography.bodySmall)
                        }
                        friends.isEmpty() -> item {
                            Text("এখনো কোনো বন্ধু নেই। “বন্ধু ও অর্জন” থেকে বন্ধু যোগ করো।", style = MaterialTheme.typography.bodySmall)
                        }
                        else -> items(friends, key = { "fr_" + it.userId }) { friend ->
                            FriendCard(friend.displayName, friend.avatarId, "XP ${friend.xp}", hasCreatorBadge = friend.hasQuizCreator) {
                                Button(
                                    enabled = canPlay,
                                    onClick = {
                                        onChallengeFriend(
                                            BattleFriendTarget(friend.userId, friend.displayName, friend.avatarId),
                                            subjectId, subjectName, subjectQuestions, pool,
                                        )
                                    },
                                    modifier = Modifier.testTag("battle_challenge_${friend.userId}"),
                                ) { Text("ডাকো") }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    if (showSubjectSheet) {
        BattleSubjectSheet(
            subjects = subjects,
            countBySubject = countBySubject,
            totalCount = pool.size,
            selectedId = subjectId,
            onSelect = {
                if (it != savedSubjectId) savedChapters = ""
                savedSubjectId = it
            },
            onDismiss = { showSubjectSheet = false },
        )
    }

    if (showChapterSheet && hasChapters) {
        ChapterPickerSheet(
            subjectId = subjectId,
            subjectName = baseSubjectName,
            questions = QuestionBank.questionsForSubject(subjectId, activeClass, activeGroup, mergedQuestions),
            initialSelection = chapterIds,
            confirmLabel = "নিশ্চিত করুন",
            onConfirm = { chapters ->
                savedChapters = Curriculum.encode(chapters)
                showChapterSheet = false
            },
            onDismiss = { showChapterSheet = false },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Hub building blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun BattleHeroCard(challengeName: String?) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.78f))))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(onPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) { Text("⚔️", style = MaterialTheme.typography.titleLarge) }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (challengeName != null) "$challengeName-কে চ্যালেঞ্জ করো" else "মুখোমুখি লড়াইয়ের জন্য তৈরি?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = onPrimary,
                )
                Text(
                    text = "বিষয় বেছে নাও, তারপর প্রতিপক্ষের মুখোমুখি হও।",
                    style = MaterialTheme.typography.bodySmall,
                    color = onPrimary.copy(alpha = 0.85f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroPill(Icons.Rounded.Quiz, "${MonthlyRanking.toBn(BattleConfig.QUESTION_COUNT)} টি MCQ")
            HeroPill(Icons.Rounded.Timer, "প্রতি প্রশ্নে ${MonthlyRanking.toBn(BattleConfig.SECONDS_PER_QUESTION)} সেকেন্ড")
        }
    }
}

@Composable
private fun HeroPill(icon: ImageVector, text: String) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(onPrimary.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = onPrimary, modifier = Modifier.size(15.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = onPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StepHeader(number: Int, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                MonthlyRanking.toBn(number),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Rounded tile with a tinted icon; used for the selected subject and for every row in the picker. */
@Composable
private fun SubjectBadge(accent: Color, isAll: Boolean, size: Dp = 44.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isAll) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.MenuBook,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
private fun SubjectSelectorCard(
    title: String,
    subtitle: String,
    accent: Color,
    isAll: Boolean,
    countText: String,
    supply: SubjectSupply,
    supplyText: String,
    onClick: () -> Unit,
) {
    val statusColor = when (supply) {
        SubjectSupply.FULL -> SemanticEmerald
        SubjectSupply.PARTIAL -> SemanticAmber
        SubjectSupply.NONE -> MaterialTheme.colorScheme.error
    }
    val statusIcon = when (supply) {
        SubjectSupply.FULL -> Icons.Rounded.CheckCircle
        SubjectSupply.PARTIAL -> Icons.Rounded.Info
        SubjectSupply.NONE -> Icons.Rounded.Warning
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick, onClickLabel = "বিষয় বদলাও")
                    .padding(14.dp)
                    .testTag("battle_subject_selector"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubjectBadge(accent = accent, isAll = isAll, size = 48.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "নির্বাচিত বিষয়",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "$countText${if (subtitle.isNotBlank()) " · $subtitle" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.UnfoldMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        "বদলাও",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(statusColor.copy(alpha = 0.10f))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
                Text(supplyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Subject picker (bottom sheet): "all" on top, then subjects grouped by category
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BattleSubjectSheet(
    subjects: List<SubjectInfo>,
    countBySubject: Map<String, Int>,
    totalCount: Int,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val grouped = remember(subjects) { subjects.groupBy { it.category }.toList() }

    fun pick(id: String) {
        onSelect(id)
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("battle_subject_sheet"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "sheet_title") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("বিষয় নির্বাচন", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "যে বিষয়ে ব্যাটল খেলতে চাও সেটি বেছে নাও।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "sheet_all") {
                PickerGroupSurface {
                    SubjectOptionRow(
                        title = "সব বিষয় (মিশ্র)",
                        detail = "${MonthlyRanking.toBn(totalCount)} টি প্রশ্ন · সব বিষয় থেকে এলোমেলো",
                        accent = MaterialTheme.colorScheme.primary,
                        isAll = true,
                        selected = selectedId == ALL_SUBJECTS_ID,
                        onClick = { pick(ALL_SUBJECTS_ID) },
                        modifier = Modifier.testTag("battle_subject_$ALL_SUBJECTS_ID"),
                    )
                }
            }
            grouped.forEach { (category, inCategory) ->
                item(key = "sheet_cat_${category.name}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                category.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${MonthlyRanking.toBn(inCategory.size)} বিষয়",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PickerGroupSurface {
                            inCategory.forEachIndexed { index, subject ->
                                val qCount = countBySubject[subject.id] ?: 0
                                SubjectOptionRow(
                                    title = subject.name,
                                    detail = if (qCount == 0) "এখনো প্রশ্ন নেই" else "${MonthlyRanking.toBn(qCount)} টি প্রশ্ন",
                                    accent = subject.accentColor,
                                    isAll = false,
                                    selected = selectedId == subject.id,
                                    dimmed = qCount == 0,
                                    onClick = { pick(subject.id) },
                                    modifier = Modifier.testTag("battle_subject_${subject.id}"),
                                )
                                if (index < inCategory.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                                }
                            }
                        }
                    }
                }
            }
            item(key = "sheet_bottom_space") { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun PickerGroupSurface(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun SubjectOptionRow(
    title: String,
    detail: String,
    accent: Color,
    isAll: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected) accent.copy(alpha = 0.09f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SubjectBadge(accent = accent, isAll = isAll, size = 40.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "নির্বাচিত",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun BattleHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("battle_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "পেছনে")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FriendCard(
    name: String,
    avatarId: String?,
    subtitle: String,
    hasCreatorBadge: Boolean = false,
    action: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarImage(avatarId = avatarId, fallbackName = name, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        name,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasCreatorBadge) com.example.ui.components.QuizCreatorBadge(compact = true, emblemSize = 16.dp)
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            action()
        }
    }
}

@Composable
private fun InviteRow(room: BattleRoom, onAccept: (BattleRoom) -> Unit, onDecline: (BattleRoom) -> Unit) {
    FriendCard(room.hostName, room.hostAvatarId, "${room.subjectName} · ব্যাটলে ডেকেছে") {
        Row {
            TextButton(onClick = { onDecline(room) }) { Text("না") }
            Button(onClick = { onAccept(room) }, modifier = Modifier.testTag("battle_accept_${room.id}")) { Text("চলো") }
        }
    }
}

/** Pops up anywhere in the app when a friend challenges the student. */
@Composable
fun BattleInviteDialog(room: BattleRoom, onAccept: () -> Unit, onDecline: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        shape = RoundedCornerShape(24.dp),
        title = { Text("⚔️ ব্যাটলের আমন্ত্রণ") },
        text = {
            Text("${room.hostName} তোমাকে ${room.subjectName} বিষয়ে ${MonthlyRanking.toBn(BattleConfig.QUESTION_COUNT)} টি MCQ-র ব্যাটলে ডেকেছে। যোগ দেবে?")
        },
        confirmButton = {
            Button(onClick = onAccept, modifier = Modifier.testTag("battle_invite_accept")) { Text("হ্যাঁ, চলো!") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onLater) { Text("পরে") }
                TextButton(onClick = onDecline) { Text("না") }
            }
        },
    )
}

// ---------------------------------------------------------------------------------------------
// Flow: waiting -> playing -> result
// ---------------------------------------------------------------------------------------------

@Composable
fun BattleFlowScreen(
    session: BattleSession,
    onAnswer: (Int) -> Unit,
    onCancelWaiting: () -> Unit,
    onLeave: () -> Unit,
) {
    when (session.phase) {
        BattlePhase.WAITING_FOR_FRIEND -> BattleWaitingScreen(session, onCancelWaiting)
        BattlePhase.PLAYING -> BattlePlayScreen(session, onAnswer, onLeave)
        BattlePhase.FINISHED -> BattleResultScreen(session, onLeave)
    }
}

@Composable
private fun BattleWaitingScreen(session: BattleSession, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag("battle_waiting_screen")) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AvatarImage(avatarId = session.opponent.avatarId, fallbackName = session.opponent.name, size = 84.dp)
            Spacer(Modifier.height(16.dp))
            Text(session.opponent.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "${session.subjectName} ব্যাটলের অনুরোধ পাঠানো হয়েছে। গ্রহণ করলেই খেলা শুরু হবে…",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator()
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("battle_cancel_waiting")) { Text("অনুরোধ বাতিল করো") }
        }
    }
}

@Composable
private fun PlayerChip(name: String, avatarId: String?, progress: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AvatarImage(avatarId = avatarId, fallbackName = name, size = 36.dp)
        Column {
            Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(progress, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BattlePlayScreen(session: BattleSession, onAnswer: (Int) -> Unit, onLeave: () -> Unit) {
    var confirmExit by remember { mutableStateOf(false) }
    BackHandler { confirmExit = true }
    val question = session.questions.getOrNull(session.currentIndex)

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag("battle_play_screen")) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerChip(
                    name = session.me.name, avatarId = session.me.avatarId,
                    progress = "${MonthlyRanking.toBn(session.currentIndex + 1)}/${MonthlyRanking.toBn(session.total)}",
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (session.secondsLeft <= 5) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        "⏱ ${MonthlyRanking.toBn(session.secondsLeft)}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).testTag("battle_timer"),
                        fontWeight = FontWeight.Bold,
                    )
                }
                PlayerChip(
                    name = session.opponent.name, avatarId = session.opponent.avatarId,
                    progress = "${MonthlyRanking.toBn(session.oppAnswered)}/${MonthlyRanking.toBn(session.total)} উত্তর",
                    modifier = Modifier.weight(1f),
                )
            }
            LinearProgressIndicator(
                progress = { (session.currentIndex).toFloat() / session.total.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )

            if (question != null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(question.topic, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(question.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        com.example.ui.components.ContributorLabel(question.authorName)
                    }
                }
                val revealed = session.revealedOption
                question.options.forEachIndexed { i, option ->
                    val isCorrect = i == question.correctIndex
                    val isPickedWrong = revealed != null && revealed == i && !isCorrect
                    val container = when {
                        revealed != null && isCorrect -> SemanticEmerald.copy(alpha = 0.18f)
                        isPickedWrong -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        revealed != null && isCorrect -> SemanticEmerald
                        isPickedWrong -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = container,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = revealed == null) {
                                com.example.audio.SoundEffects.playAnswer(isCorrect)
                                onAnswer(i)
                            }
                            .testTag("battle_option_$i"),
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(listOf("ক", "খ", "গ", "ঘ").getOrElse(i) { "•" } + ".", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(10.dp))
                            Text(option, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (revealed == BattleScoring.UNANSWERED) {
                    Text("সময় শেষ! ⌛", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("ব্যাটল ছেড়ে দেবে?") },
            text = { Text("এখন বের হলে বাকি প্রশ্নগুলো উত্তরহীন ধরা হবে।") },
            confirmButton = {
                Button(
                    onClick = { confirmExit = false; onLeave() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("হ্যাঁ, বের হব") }
            },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("খেলা চালিয়ে যাব") } },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Result + performance analysis
// ---------------------------------------------------------------------------------------------

@Composable
private fun BattleResultScreen(session: BattleSession, onLeave: () -> Unit) {
    BackHandler(onBack = onLeave)
    val analysis = remember(session.questions, session.myAnswers, session.myTimesMs) {
        BattleScoring.analyse(session.questions, session.myAnswers, session.myTimesMs)
    }
    val outcome = BattleScoring.outcome(session.myCorrect, session.oppCorrect)
    val feedback = BattleFeedback.build(outcome, analysis, session.opponent.name, session.oppDone)

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag("battle_result_screen")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(feedback.emoji, style = MaterialTheme.typography.displaySmall)
                        Text(
                            feedback.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("battle_feedback_title"),
                        )
                        Text(
                            feedback.message,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            item { Scoreboard(session, outcome) }
            if (session.bonusXp > 0L) {
                item {
                    Text(
                        "🎁 ব্যাটল বোনাস: +${MonthlyRanking.toBn(session.bonusXp)} XP",
                        fontWeight = FontWeight.SemiBold,
                        color = SemanticEmerald,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Text("তোমার পারফরম্যান্স", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("সঠিক", MonthlyRanking.toBn(analysis.correct), Modifier.weight(1f))
                    StatBox("ভুল", MonthlyRanking.toBn(analysis.wrong), Modifier.weight(1f))
                    StatBox("বাদ", MonthlyRanking.toBn(analysis.skipped), Modifier.weight(1f))
                    StatBox("নির্ভুলতা", "${MonthlyRanking.toBn(analysis.accuracyPercent)}%", Modifier.weight(1f))
                }
            }
            item {
                val avg = String.format(java.util.Locale.US, "%.1f", analysis.avgSecondsPerQuestion)
                Text(
                    "প্রতি প্রশ্নে গড় সময়: ${toBnDecimal(avg)} সেকেন্ড",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (analysis.topicStats.isNotEmpty()) {
                item { Text("টপিকভিত্তিক ফল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                items(analysis.topicStats, key = { "topic_" + it.topic }) { stat ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stat.topic, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${MonthlyRanking.toBn(stat.correct)}/${MonthlyRanking.toBn(stat.total)}", fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = { stat.percent / 100f },
                            color = if (stat.percent >= 60) SemanticEmerald else MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                        )
                    }
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("💡 পরামর্শ", fontWeight = FontWeight.SemiBold)
                        feedback.tips.forEach { tip -> Text("• $tip", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            item { Text("প্রশ্ন রিভিউ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(session.questions.size, key = { "review_$it" }) { i ->
                ReviewCard(i, session.questions[i], session.myAnswers.getOrNull(i) ?: BattleScoring.UNANSWERED)
            }
            item {
                Button(
                    onClick = onLeave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("battle_result_done"),
                ) { Text("ঠিক আছে", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

private fun toBnDecimal(text: String): String = text.map { ch ->
    when (ch) {
        in '0'..'9' -> "০১২৩৪৫৬৭৮৯"[ch - '0']
        '.' -> '.'
        else -> ch
    }
}.joinToString("")

@Composable
private fun Scoreboard(session: BattleSession, outcome: BattleOutcome) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ScoreSide(session.me.name, session.me.avatarId, MonthlyRanking.toBn(session.myCorrect), highlight = session.oppDone && outcome == BattleOutcome.WIN)
            Text("VS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (session.oppDone) {
                ScoreSide(session.opponent.name, session.opponent.avatarId, MonthlyRanking.toBn(session.oppCorrect), highlight = outcome == BattleOutcome.LOSE)
            } else {
                ScoreSide(session.opponent.name, session.opponent.avatarId, "…", highlight = false, note = "${MonthlyRanking.toBn(session.oppAnswered)}/${MonthlyRanking.toBn(session.total)} খেলেছে")
            }
        }
    }
}

@Composable
private fun ScoreSide(name: String, avatarId: String?, score: String, highlight: Boolean, note: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvatarImage(avatarId = avatarId, fallbackName = name, size = 52.dp)
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        Text(
            score,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) SemanticEmerald else MaterialTheme.colorScheme.onSurface,
        )
        if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Column(Modifier.padding(10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReviewCard(index: Int, question: McqQuestion, picked: Int) {
    val correct = picked == question.correctIndex
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (correct) SemanticEmerald else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "${MonthlyRanking.toBn(index + 1)}. ${question.question}",
                fontWeight = FontWeight.SemiBold,
            )
            com.example.ui.components.ContributorLabel(question.authorName)
            val mine = if (picked == BattleScoring.UNANSWERED) "উত্তর দেওয়া হয়নি" else question.options.getOrElse(picked) { "-" }
            Text(
                (if (correct) "✅ তোমার উত্তর: " else "❌ তোমার উত্তর: ") + mine,
                color = if (correct) SemanticEmerald else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!correct) {
                Text("সঠিক উত্তর: ${question.options.getOrElse(question.correctIndex) { "-" }}", style = MaterialTheme.typography.bodyMedium)
            }
            if (question.explanation.isNotBlank()) {
                Text(question.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
