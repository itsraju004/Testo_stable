package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuestionBank
import com.example.model.Difficulty
import com.example.model.McqQuestion
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.UiState
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoCrimsonSoft
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoEmeraldSoft
import com.example.ui.theme.TestoGold
import com.example.viewmodel.PracticeMode
import com.example.viewmodel.PracticeSessionState

@Composable
fun PracticeScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    practiceState: PracticeSessionState,
    bookmarksState: UiState<List<QuestionBookmark>>,
    mergedQuestions: List<McqQuestion>,
    onBackToSubjects: () -> Unit,
    onOpenClassGroupSwitcher: () -> Unit,
    onOpenQuestionManager: () -> Unit,
    onSelectFilter: (subjectId: String, difficulty: Difficulty?, mode: PracticeMode) -> Unit,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onToggleBookmark: (McqQuestion) -> Unit,
    onRestartSession: () -> Unit,
    onGoToMockTests: () -> Unit,
) {
    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
    val bookmarkedSet = bookmarks.filter { it.bookmarked }.map { it.questionId }.toSet()
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }

    // Step 1: the student first chooses a subject; practice only starts after that.
    if (!practiceState.started) {
        SubjectPickerContent(
            activeClass = activeClass,
            activeGroup = activeGroup,
            subjects = activeSubjects,
            mergedQuestions = mergedQuestions,
            practiceState = practiceState,
            onOpenClassGroupSwitcher = onOpenClassGroupSwitcher,
            onOpenQuestionManager = onOpenQuestionManager,
            onSelectFilter = onSelectFilter,
        )
        return
    }

    val currentSubjectName = if (practiceState.subjectFilter == "all") {
        "সকল বিষয়"
    } else {
        activeSubjects.firstOrNull { it.id == practiceState.subjectFilter }?.name ?: "অনুশীলন"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header (back to subjects) + filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBackToSubjects,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("practice_back_to_subjects"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "বিষয় তালিকায় ফিরে যান",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSubjectName,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                        )
                        Text(
                            text = "MCQ অনুশীলন",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Mode + Difficulty filters (subject is already chosen)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PracticeMode.entries) { mode ->
                        FilterChip(
                            selected = practiceState.mode == mode,
                            onClick = {
                                onSelectFilter(practiceState.subjectFilter, practiceState.difficultyFilter, mode)
                            },
                            label = { Text(mode.label) },
                        )
                    }
                    items(Difficulty.entries) { diff ->
                        val isSelected = practiceState.difficultyFilter == diff
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onSelectFilter(
                                    practiceState.subjectFilter,
                                    if (isSelected) null else diff,
                                    practiceState.mode,
                                )
                            },
                            label = { Text(diff.label) },
                        )
                    }
                }
            }
        }

        if (practiceState.questions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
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
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = when (practiceState.mode) {
                                PracticeMode.BOOKMARKS -> stringResource(id = R.string.no_bookmarks_title)
                                PracticeMode.MISTAKES -> "No missed questions right now"
                                PracticeMode.ALL -> "No matching MCQs found"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = when (practiceState.mode) {
                                PracticeMode.BOOKMARKS -> stringResource(id = R.string.no_bookmarks_hint)
                                PracticeMode.MISTAKES -> "Questions you miss during practice appear here automatically until you master them."
                                PracticeMode.ALL -> "Try resetting subject or difficulty filters."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = { onSelectFilter("all", null, PracticeMode.ALL) },
                        ) {
                            Text("Show All MCQs")
                        }
                    }
                }
            }
        } else if (practiceState.sessionFinished) {
            item {
                PracticeSummaryCard(
                    state = practiceState,
                    onPracticeAgain = onRestartSession,
                    onGoToMockTests = onGoToMockTests,
                )
            }
        } else {
            val question = practiceState.questions[practiceState.currentIndex]
            val subject = QuestionBank.subjectById(question.subjectId, activeClass, activeGroup)
            val isBookmarked = question.id in bookmarkedSet
            val answered = practiceState.selectedOption != null

            // Progress header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Question ${practiceState.currentIndex + 1} of ${practiceState.questions.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "+${practiceState.sessionXpEarned} XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = TestoGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            (practiceState.currentIndex + 1).toFloat() / practiceState.questions.size.toFloat()
                        },
                        color = TestoCrimson,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                }
            }

            // Question Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = subject.accentColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "${subject.name} · ${question.topic}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = subject.accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = question.difficulty.banglaLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onToggleBookmark(question) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("bookmark_question_button"),
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(id = R.string.cd_bookmark),
                                    tint = if (isBookmarked) TestoGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = question.question,
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            question.options.forEachIndexed { idx, optionText ->
                                PracticeOptionRow(
                                    label = ('A' + idx).toString(),
                                    text = optionText,
                                    index = idx,
                                    selectedIndex = practiceState.selectedOption,
                                    correctIndex = question.correctIndex,
                                    onClick = { onSelectOption(idx) },
                                )
                            }
                        }

                        // Instant Explanation
                        AnimatedVisibility(visible = answered) {
                            val isCorrect = practiceState.selectedOption == question.correctIndex
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isCorrect) TestoEmeraldSoft.copy(alpha = 0.7f)
                                else TestoCrimsonSoft.copy(alpha = 0.7f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCorrect) TestoEmerald else TestoCrimson
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = if (isCorrect) TestoEmerald else TestoCrimson,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isCorrect) "Spot on! +15 XP" else "Explanation · +4 XP",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = question.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (answered) {
                            Button(
                                onClick = onNextQuestion,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("practice_next_button"),
                            ) {
                                Text(
                                    text = if (practiceState.currentIndex + 1 >= practiceState.questions.size) {
                                        "Finish Practice Set"
                                    } else {
                                        "Next Question"
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PracticeOptionRow(
    label: String,
    text: String,
    index: Int,
    selectedIndex: Int?,
    correctIndex: Int,
    onClick: () -> Unit,
) {
    val isAnswered = selectedIndex != null
    val isSelected = selectedIndex == index
    val isCorrectOption = index == correctIndex

    val bgColor = when {
        !isAnswered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        isCorrectOption -> TestoEmerald.copy(alpha = 0.14f)
        isSelected && !isCorrectOption -> TestoCrimson.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    }

    val borderColor = when {
        !isAnswered -> MaterialTheme.colorScheme.outline
        isCorrectOption -> TestoEmerald
        isSelected && !isCorrectOption -> TestoCrimson
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !isAnswered, onClick = onClick)
            .testTag("practice_option_$index"),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = when {
                    isAnswered && isCorrectOption -> TestoEmerald
                    isAnswered && isSelected -> TestoCrimson
                    else -> MaterialTheme.colorScheme.surface
                },
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAnswered && (isCorrectOption || isSelected)) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (isAnswered && isCorrectOption) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Correct",
                    tint = TestoEmerald,
                    modifier = Modifier.size(22.dp),
                )
            } else if (isAnswered && isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Cancel,
                    contentDescription = "Incorrect",
                    tint = TestoCrimson,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PracticeSummaryCard(
    state: PracticeSessionState,
    onPracticeAgain: () -> Unit,
    onGoToMockTests: () -> Unit,
) {
    val accuracy = if (state.sessionAnswered > 0) {
        (state.sessionCorrect * 100) / state.sessionAnswered
    } else 0

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = TestoGold.copy(alpha = 0.18f),
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = TestoGold,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = "Practice Set Complete!",
                style = MaterialTheme.typography.headlineSmall,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${state.sessionCorrect}/${state.sessionAnswered}", style = MonoMetricStyle)
                    Text("Correct", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$accuracy%", style = MonoMetricStyle, color = TestoEmerald)
                    Text("Accuracy", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("+${state.sessionXpEarned}", style = MonoMetricStyle, color = TestoGold)
                    Text("XP Earned", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onPracticeAgain,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Practice Again")
                }
                Button(
                    onClick = onGoToMockTests,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Mock Tests")
                }
            }
        }
    }
}


@Composable
private fun SubjectPickerContent(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    subjects: List<SubjectInfo>,
    mergedQuestions: List<McqQuestion>,
    practiceState: PracticeSessionState,
    onOpenClassGroupSwitcher: () -> Unit,
    onOpenQuestionManager: () -> Unit,
    onSelectFilter: (subjectId: String, difficulty: Difficulty?, mode: PracticeMode) -> Unit,
) {
    // Pick-screen filters are remembered locally and applied when a subject is tapped.
    var mode by remember { mutableStateOf(PracticeMode.ALL) }
    var difficulty by remember { mutableStateOf<Difficulty?>(null) }

    val counts = remember(subjects, mergedQuestions, activeClass, activeGroup) {
        subjects.associate { sub ->
            sub.id to QuestionBank.questionsForSubject(sub.id, activeClass, activeGroup, mergedQuestions).size
        }
    }
    val totalCount = remember(mergedQuestions, activeClass, activeGroup) {
        QuestionBank.questionsForSubject("all", activeClass, activeGroup, mergedQuestions).size
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("practice_subject_picker"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MCQ অনুশীলন",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = "প্রথমে একটি বিষয় বেছে নিন",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ClassGroupBadge(
                            activeClass = activeClass,
                            activeGroup = activeGroup,
                            onClick = onOpenClassGroupSwitcher,
                        )
                        IconButton(
                            onClick = onOpenQuestionManager,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_question_manager_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Manage Firebase MCQs",
                                tint = TestoCrimson,
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PracticeMode.entries) { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                        )
                    }
                    items(Difficulty.entries) { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = if (difficulty == d) null else d },
                            label = { Text(d.label) },
                        )
                    }
                }
            }
        }

        item {
            SubjectPickRow(
                title = "সকল বিষয়",
                subtitle = "সব বিষয় একসাথে",
                count = totalCount,
                accent = TestoCrimson,
                badge = "All",
                tag = "practice_subject_all",
                onClick = { onSelectFilter("all", difficulty, mode) },
            )
        }

        items(subjects, key = { it.id }) { subject ->
            SubjectPickRow(
                title = subject.name,
                subtitle = subject.subtitle,
                count = counts[subject.id] ?: 0,
                accent = subject.accentColor,
                badge = subject.badgeLabel,
                tag = "practice_subject_${subject.id}",
                onClick = { onSelectFilter(subject.id, difficulty, mode) },
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SubjectPickRow(
    title: String,
    subtitle: String,
    count: Int,
    accent: Color,
    badge: String,
    tag: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = badge.take(3),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "$count টি",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = accent,
            )
        }
    }
}
