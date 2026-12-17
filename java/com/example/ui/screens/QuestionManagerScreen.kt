package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.CommunityConfig
import com.example.model.Difficulty
import com.example.model.McqQuestion
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald
import com.example.ui.theme.SemanticCrimson

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionManagerScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    currentUserId: String,
    isGuest: Boolean,
    isAdminUser: Boolean,
    isBusy: Boolean,
    userProfile: UserProfile?,
    mergedQuestions: List<McqQuestion>,
    mySubmissionsState: UiState<List<McqQuestion>>,
    pendingModerationState: UiState<List<McqQuestion>>,
    onSignInWithGoogle: () -> Unit,
    onSeedBuiltInQuestions: () -> Unit,
    onSubmitCommunityQuestion: (
        questionId: String?,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        chapterId: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onApprovePendingQuestion: (
        questionId: String,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        chapterId: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onRejectPendingQuestion: (
        questionId: String,
        reason: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onSaveQuestion: (
        questionId: String?,
        subjectId: String,
        topic: String,
        difficulty: Difficulty,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        targetClasses: Set<StudyClass>,
        targetGroups: Set<StudyGroup>,
        publishGlobally: Boolean,
        chapterId: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSubjectFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }

    var editorMode by remember { mutableStateOf<QuestionEditorMode?>(null) }
    var editingQuestion by remember { mutableStateOf<McqQuestion?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingRejectQuestion by remember { mutableStateOf<McqQuestion?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }

    val submissionsList = (mySubmissionsState as? UiState.Success)?.data.orEmpty()
    val pendingList = (pendingModerationState as? UiState.Success)?.data.orEmpty()
    val cloudCount = remember(mergedQuestions) { mergedQuestions.count { it.isCloudSynced } }

    val displayedQuestions = remember(mergedQuestions, selectedSubjectFilter, searchQuery, activeClass, activeGroup) {
        val base = QuestionBank.questionsForSubject(
            subjectId = selectedSubjectFilter,
            studyClass = activeClass,
            studyGroup = activeGroup,
            pool = mergedQuestions,
        )
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) base
        else base.filter {
            it.question.contains(trimmed, ignoreCase = true) ||
                it.topic.contains(trimmed, ignoreCase = true) ||
                it.id.contains(trimmed, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "প্রশ্ন অবদান ও ব্যাংক",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = if (isAdminUser) {
                                "${activeClass.label} · ${activeGroup.label} · $cloudCount টি লাইভ প্রশ্ন"
                            } else {
                                "${activeClass.label} · ${activeGroup.label}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (!isGuest && selectedTab != 2) {
                FloatingActionButton(
                    onClick = {
                        editingQuestion = null
                        editorMode = if (isAdminUser && selectedTab == 1) {
                            QuestionEditorMode.ADMIN_DIRECT_SAVE
                        } else {
                            QuestionEditorMode.COMMUNITY_SUBMIT
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_question_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "নতুন প্রশ্ন যোগ করুন")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // "লাইভ ব্যাংক" and "রিভিউ" are visible to the admin only.
            // Everyone else only sees their own submissions (which stay Pending until approved).
            if (isAdminUser) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("আমার জমা (${submissionsList.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_my_submissions"),
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("লাইভ ব্যাংক", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_live_bank"),
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(
                                text = "রিভিউ (${pendingList.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.testTag("tab_admin_review"),
                    )
                }
            }

            when (if (isAdminUser) selectedTab else 0) {
                0 -> MySubmissionsTab(
                    isGuest = isGuest,
                    userProfile = userProfile,
                    activeClass = activeClass,
                    activeGroup = activeGroup,
                    mySubmissionsState = mySubmissionsState,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onOpenAddQuestion = {
                        editingQuestion = null
                        editorMode = QuestionEditorMode.COMMUNITY_SUBMIT
                    },
                    onEditPending = { q ->
                        editingQuestion = q
                        editorMode = QuestionEditorMode.COMMUNITY_SUBMIT
                    },
                    onDeleteSubmission = { id -> pendingDeleteId = id },
                )

                1 -> LiveBankTab(
                    isGuest = isGuest,
                    isAdminUser = isAdminUser,
                    isBusy = isBusy,
                    currentUserId = currentUserId,
                    activeClass = activeClass,
                    activeGroup = activeGroup,
                    activeSubjects = activeSubjects,
                    selectedSubjectFilter = selectedSubjectFilter,
                    onSelectSubject = { selectedSubjectFilter = it },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    displayedQuestions = displayedQuestions,
                    onSeedBuiltInQuestions = onSeedBuiltInQuestions,
                    onEditQuestion = { q ->
                        editingQuestion = q
                        editorMode = QuestionEditorMode.ADMIN_DIRECT_SAVE
                    },
                    onDeleteQuestion = { id -> pendingDeleteId = id },
                )

                2 -> AdminModerationTab(
                    isBusy = isBusy,
                    activeClass = activeClass,
                    activeGroup = activeGroup,
                    pendingModerationState = pendingModerationState,
                    onEditAndApprove = { q ->
                        editingQuestion = q
                        editorMode = QuestionEditorMode.ADMIN_APPROVE_SUBMISSION
                    },
                    onQuickApprove = { q ->
                        onApprovePendingQuestion(
                            q.id,
                            q.subjectId,
                            q.topic,
                            q.difficulty,
                            q.question,
                            q.options,
                            q.correctIndex,
                            q.explanation,
                            q.targetClasses,
                            q.targetGroups,
                            q.chapterId.orEmpty(),
                        ) {}
                    },
                    onOpenRejectDialog = { q ->
                        rejectionReasonInput = ""
                        pendingRejectQuestion = q
                    },
                )
            }
        }
    }

    val activeMode = editorMode
    if (activeMode != null) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        QuestionEditorSheet(
            mode = activeMode,
            initialQuestion = editingQuestion,
            activeClass = activeClass,
            activeGroup = activeGroup,
            isBusy = isBusy,
            onDismiss = { editorMode = null },
            onSubmit = { qId, subjectId, topic, difficulty, questionText, options, correctIndex, explanation, targetClasses, targetGroups, publishGlobally, chapterId ->
                when (activeMode) {
                    QuestionEditorMode.COMMUNITY_SUBMIT -> onSubmitCommunityQuestion(
                        qId, subjectId, topic, difficulty, questionText, options, correctIndex, explanation, targetClasses, targetGroups, chapterId
                    ) { editorMode = null }

                    QuestionEditorMode.ADMIN_DIRECT_SAVE -> onSaveQuestion(
                        qId, subjectId, topic, difficulty, questionText, options, correctIndex, explanation, targetClasses, targetGroups, publishGlobally, chapterId
                    ) { editorMode = null }

                    QuestionEditorMode.ADMIN_APPROVE_SUBMISSION -> {
                        val targetId = qId ?: return@QuestionEditorSheet
                        onApprovePendingQuestion(
                            targetId, subjectId, topic, difficulty, questionText, options, correctIndex, explanation, targetClasses, targetGroups, chapterId
                        ) { editorMode = null }
                    }
                }
            },
        )
        }
    }
    }

    val deleteTarget = pendingDeleteId
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("প্রশ্ন মুছে ফেলবেন?") },
            text = { Text("এই প্রশ্নটি Firebase থেকে স্থায়ীভাবে মুছে যাবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteQuestion(deleteTarget)
                        pendingDeleteId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("বাতিল") }
            },
        )
    }

    val rejectTarget = pendingRejectQuestion
    if (rejectTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRejectQuestion = null },
            title = { Text("প্রশ্ন প্রত্যাখ্যান (Reject)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "চাইলে লেখকের জন্য প্রত্যাখ্যানের কারণ উল্লেখ করুন (ঐচ্ছিক):",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        label = { Text("কারণ (ঐচ্ছিক)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectPendingQuestion(rejectTarget.id, rejectionReasonInput) {
                            pendingRejectQuestion = null
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("প্রত্যাখ্যান করুন") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRejectQuestion = null }) { Text("বাতিল") }
            },
        )
    }
}

@Composable
private fun MySubmissionsTab(
    isGuest: Boolean,
    userProfile: UserProfile?,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    mySubmissionsState: UiState<List<McqQuestion>>,
    onSignInWithGoogle: () -> Unit,
    onOpenAddQuestion: () -> Unit,
    onEditPending: (McqQuestion) -> Unit,
    onDeleteSubmission: (String) -> Unit,
) {
    val approvedCount = userProfile?.approvedQuestionsCount ?: 0L
    val totalAdded = userProfile?.questionsAddedCount ?: 0L
    val hasBadge = CommunityConfig.BADGE_QUIZ_CREATOR in (userProfile?.badges.orEmpty()) ||
        approvedCount >= CommunityConfig.QUIZ_CREATOR_MILESTONE
    val milestoneProgress = (approvedCount.toFloat() / CommunityConfig.QUIZ_CREATOR_MILESTONE.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Quiz Creator ব্যাজ অগ্রগতি",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            color = if (hasBadge) SemanticEmerald.copy(alpha = 0.16f) else SemanticAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = if (hasBadge) "Quiz Creator ✓" else "$approvedCount / ${CommunityConfig.QUIZ_CREATOR_MILESTONE}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasBadge) SemanticEmerald else SemanticAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { milestoneProgress },
                        color = if (hasBadge) SemanticEmerald else SemanticAmber,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Text(
                        text = "প্রতিটি প্রশ্ন অনুমোদিত হলে +${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP পাবেন। ১০০টি অনুমোদিত প্রশ্নে 'Quiz Creator' ব্যাজ আনলক হবে। মোট জমা: $totalAdded টি।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (isGuest) {
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("প্রশ্ন জমা দিতে সাইন-ইন করুন")
                        }
                    } else {
                        Button(
                            onClick = onOpenAddQuestion,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_community_question_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("নতুন প্রশ্ন জমা দিন (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP)")
                        }
                    }
                }
            }
        }

        if (!isGuest) {
            when (mySubmissionsState) {
                is UiState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Text(
                            text = mySubmissionsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SemanticCrimson,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                is UiState.Success -> {
                    val itemsList = mySubmissionsState.data
                    if (itemsList.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "আপনি এখনো কোনো কমিউনিটি প্রশ্ন জমা দেননি। উপরের বাটনে ক্লিক করে প্রথম প্রশ্ন জমা দিন!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp),
                                )
                            }
                        }
                    } else {
                        items(itemsList, key = { it.id }) { q ->
                            SubmissionStatusCard(
                                question = q,
                                activeClass = activeClass,
                                activeGroup = activeGroup,
                                onEdit = { onEditPending(q) },
                                onDelete = { onDeleteSubmission(q.id) },
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun SubmissionStatusCard(
    question: McqQuestion,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val subject = QuestionBank.subjectById(question.subjectId, activeClass, activeGroup)
    val (statusLabel, statusColor) = when (question.cloudStatus) {
        "approved" -> "অনুমোদিত (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP)" to SemanticEmerald
        "rejected" -> "প্রত্যাখ্যাত (Rejected)" to SemanticCrimson
        else -> "অপেক্ষমাণ (Pending)" to SemanticAmber
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                if (question.cloudStatus == "pending" || question.cloudStatus == "rejected") {
                    Row {
                        if (question.cloudStatus == "pending") {
                            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit submission", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete submission", tint = SemanticCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Text(
                text = "${subject.name} · ${question.targetClasses.joinToString("/") { it.label }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = question.question,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "সঠিক উত্তর: ${('A' + question.correctIndex)}. ${question.options.getOrElse(question.correctIndex) { "" }}",
                style = MaterialTheme.typography.bodySmall,
                color = SemanticEmerald,
                fontWeight = FontWeight.SemiBold,
            )
            if (question.cloudStatus == "rejected" && !question.rejectionReason.isNullOrBlank()) {
                Surface(
                    color = SemanticCrimson.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "কারণ: ${question.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SemanticCrimson,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveBankTab(
    isGuest: Boolean,
    isAdminUser: Boolean,
    isBusy: Boolean,
    currentUserId: String,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    activeSubjects: List<com.example.model.SubjectInfo>,
    selectedSubjectFilter: String,
    onSelectSubject: (String) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    displayedQuestions: List<McqQuestion>,
    onSeedBuiltInQuestions: () -> Unit,
    onEditQuestion: (McqQuestion) -> Unit,
    onDeleteQuestion: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isAdminUser) {
            item {
                OutlinedButton(
                    onClick = onSeedBuiltInQuestions,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("seed_questions_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ডিফল্ট প্রশ্ন Firebase-এ আপলোড করুন (${QuestionBank.allQuestions.size} টি)")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("প্রশ্ন বা টপিক খুঁজুন...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSubjectFilter == "all",
                            onClick = { onSelectSubject("all") },
                            label = { Text("সকল বিষয়") },
                        )
                    }
                    items(activeSubjects, key = { it.id }) { subject ->
                        FilterChip(
                            selected = selectedSubjectFilter == subject.id,
                            onClick = { onSelectSubject(subject.id) },
                            label = { Text(subject.name) },
                        )
                    }
                }
            }
        }

        items(displayedQuestions, key = { it.id }) { q ->
            val subject = QuestionBank.subjectById(q.subjectId, activeClass, activeGroup)
            val canEdit = !isGuest && (isAdminUser || (q.isCloudSynced && q.createdByUserId == currentUserId && q.cloudStatus == "private"))
            val canDelete = !isGuest && q.isCloudSynced && (isAdminUser || (q.createdByUserId == currentUserId && q.cloudStatus == "private"))

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            val badgeText = when {
                                q.cloudStatus == "approved" -> "Community"
                                q.cloudStatus == "private" -> "Private"
                                q.isCloudSynced -> "Firebase Live"
                                else -> "Built-in"
                            }
                            Surface(
                                color = if (q.isCloudSynced) SemanticEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (q.isCloudSynced) SemanticEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = "${subject.badgeLabel} · ${q.topic}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row {
                            if (canEdit) {
                                IconButton(onClick = { onEditQuestion(q) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit question", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (canDelete) {
                                IconButton(onClick = { onDeleteQuestion(q.id) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete question", tint = SemanticCrimson, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Text(text = q.question, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "সঠিক উত্তর: ${('A' + q.correctIndex)}. ${q.options.getOrElse(q.correctIndex) { "" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SemanticEmerald,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun AdminModerationTab(
    isBusy: Boolean,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    pendingModerationState: UiState<List<McqQuestion>>,
    onEditAndApprove: (McqQuestion) -> Unit,
    onQuickApprove: (McqQuestion) -> Unit,
    onOpenRejectDialog: (McqQuestion) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "অ্যাডমিন অনুমোদন করলে প্রশ্নটি লাইভ হবে এবং লেখক +${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP পাবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        when (pendingModerationState) {
            is UiState.Loading -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is UiState.Error -> {
                item { Text(pendingModerationState.message, color = SemanticCrimson, modifier = Modifier.padding(12.dp)) }
            }
            is UiState.Success -> {
                val queue = pendingModerationState.data
                if (queue.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = SemanticEmerald)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("কোনো Pending প্রশ্ন বাকি নেই। সব রিভিউ সম্পন্ন হয়েছে!")
                            }
                        }
                    }
                } else {
                    items(queue, key = { it.id }) { q ->
                        val subject = QuestionBank.subjectById(q.subjectId, activeClass, activeGroup)
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "লেখক: ${q.authorName ?: "Student"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "${q.targetClasses.joinToString("/") { it.label }} · ${q.targetGroups.joinToString("/") { it.label }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Text(
                                    text = "${subject.name} · ${q.topic} (${q.difficulty.banglaLabel})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(text = q.question, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)

                                q.options.forEachIndexed { idx, opt ->
                                    val isRight = idx == q.correctIndex
                                    Text(
                                        text = "${'A' + idx}. $opt ${if (isRight) "✓" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isRight) SemanticEmerald else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isRight) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                                if (q.explanation.isNotBlank()) {
                                    Text(
                                        text = "ব্যাখ্যা: ${q.explanation}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { onEditAndApprove(q) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("এডিট", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenRejectDialog(q) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SemanticCrimson),
                                        modifier = Modifier.weight(1f).testTag("admin_reject_button"),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("বাতিল", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onQuickApprove(q) },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SemanticEmerald),
                                        modifier = Modifier.weight(1.2f).testTag("admin_approve_button"),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("অনুমোদন", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
