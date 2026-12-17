package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PurpoReactions
import com.example.model.PurpoState
import com.example.ui.components.PurpoMascot
import com.example.ui.components.PurpoSays
import com.example.R
import com.example.curriculum.Curriculum
import com.example.model.XpRules
import com.example.data.QuestionBank
import com.example.model.Difficulty
import com.example.model.McqQuestion
import com.example.model.PracticeLimits
import com.example.model.QuestionBookmark
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.UiState
import com.example.ui.components.ChapterPickerSheet
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticCrimson
import com.example.ui.theme.SemanticCrimsonSoft
import com.example.ui.theme.SemanticEmerald
import com.example.ui.theme.SemanticEmeraldSoft
import com.example.viewmodel.PracticeMode
import com.example.viewmodel.PracticeSessionState

private val BANGLA_OPTION_LABELS = listOf("ক", "খ", "গ", "ঘ")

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
    /** A new session picked from the subject list (the app asks "how many questions?" first). */
    onStartPractice: (subjectId: String, difficulty: Difficulty?, mode: PracticeMode, chapterIds: Set<String>) -> Unit =
        { subjectId, difficulty, mode, _ -> onSelectFilter(subjectId, difficulty, mode) },
    /** "Battle" chosen after picking a subject / chapters; null hides the Battle option. */
    onStartBattle: ((subjectId: String, chapterIds: Set<String>) -> Unit)? = null,
    /** "Knowledge Run" (3-lane runner) card at the top of the subject list; null hides it. */
    onOpenKnowledgeRun: (() -> Unit)? = null,
    /** "Spot the Impostor" (deduction game) card next to it; null hides it. */
    onOpenSpotImpostor: (() -> Unit)? = null,
) {
    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
    val bookmarkedSet = bookmarks.filter { it.bookmarked }.map { it.questionId }.toSet()
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }

    if (!practiceState.started) {
        SubjectPickerContent(
            activeClass = activeClass,
            activeGroup = activeGroup,
            subjects = activeSubjects,
            mergedQuestions = mergedQuestions,
            practiceState = practiceState,
            bookmarks = bookmarks,
            onOpenClassGroupSwitcher = onOpenClassGroupSwitcher,
            onOpenQuestionManager = onOpenQuestionManager,
            onSelectFilter = onStartPractice,
            onStartBattle = onStartBattle,
            onOpenKnowledgeRun = onOpenKnowledgeRun,
            onOpenSpotImpostor = onOpenSpotImpostor,
        )
        return
    }

    val currentSubjectName = if (practiceState.subjectFilter == "all") {
        "সকল বিষয়"
    } else {
        activeSubjects.firstOrNull { it.id == practiceState.subjectFilter }?.name ?: "অনুশীলন"
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Filter Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            IconButton(
                                onClick = onBackToSubjects,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("practice_back_to_subjects"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "বিষয় তালিকায় ফিরে যান",
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text(
                                    text = currentSubjectName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "MCQ অনুশীলন · ${activeClass.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (practiceState.questions.isNotEmpty() && !practiceState.sessionFinished) {
                            Text(
                                text = "${practiceState.currentIndex + 1}/${practiceState.questions.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PracticeMode.entries) { mode ->
                            FilterChip(
                                selected = practiceState.mode == mode,
                                onClick = {
                                    onSelectFilter(
                                        practiceState.subjectFilter,
                                        practiceState.difficultyFilter,
                                        mode,
                                    )
                                },
                                label = { Text(mode.label) },
                                colors = chipColors,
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
                                label = { Text(diff.banglaLabel) },
                                colors = chipColors,
                            )
                        }
                    }
                }
            }
        }

        if (practiceState.questions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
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
                        PurpoMascot(
                            state = when (practiceState.mode) {
                                PracticeMode.BOOKMARKS -> PurpoState.STUDY
                                PracticeMode.MISTAKES -> PurpoState.THUMBS_UP
                                PracticeMode.ALL -> PurpoState.IDEA
                            },
                            size = 112.dp,
                        )
                        Text(
                            text = when (practiceState.mode) {
                                PracticeMode.BOOKMARKS -> stringResource(id = R.string.no_bookmarks_title)
                                PracticeMode.MISTAKES -> "কোনো ভুল প্রশ্ন জমা নেই"
                                PracticeMode.ALL -> "এই ফিল্টারে কোনো প্রশ্ন নেই"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = when (practiceState.mode) {
                                PracticeMode.BOOKMARKS -> stringResource(id = R.string.no_bookmarks_hint)
                                PracticeMode.MISTAKES -> "প্র্যাকটিসের সময় ভুল উত্তর দিলে প্রশ্নগুলো স্বয়ংক্রিয়ভাবে এখানে জমা হবে।"
                                PracticeMode.ALL -> "অন্য বিষয় বা কাঠিন্য নির্বাচন করে দেখুন।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { onSelectFilter("all", null, PracticeMode.ALL) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("সব প্রশ্ন দেখুন")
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

            // Session Progress Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "প্রশ্ন ${practiceState.currentIndex + 1} / ${practiceState.questions.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "+${XpRules.formatQuarters(practiceState.sessionXpEarned.toLong())} XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = SemanticEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            (practiceState.currentIndex + 1).toFloat() / practiceState.questions.size.toFloat()
                        },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                }
            }

            // Question Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Clean unboxed metadata + Bookmark button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${subject.name} · ${question.topic} · ${question.difficulty.banglaLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isBookmarked) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isBookmarked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleBookmark(question) }
                                    .testTag("bookmark_question_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = stringResource(id = R.string.cd_bookmark),
                                        tint = if (isBookmarked) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = question.question,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        com.example.ui.components.ContributorLabel(question.authorName)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            question.options.forEachIndexed { idx, optionText ->
                                val optionLabel = if (subject.isEnglishMedium) {
                                    ('A' + idx).toString()
                                } else {
                                    BANGLA_OPTION_LABELS.getOrElse(idx) { ('A' + idx).toString() }
                                }
                                PracticeOptionRow(
                                    label = optionLabel,
                                    text = optionText,
                                    index = idx,
                                    selectedIndex = practiceState.selectedOption,
                                    correctIndex = question.correctIndex,
                                    onClick = {
                                        com.example.audio.SoundEffects.playAnswer(idx == question.correctIndex)
                                        onSelectOption(idx)
                                    },
                                )
                            }
                        }

                        // Instant Explanation Card
                        AnimatedVisibility(visible = answered) {
                            val isCorrect = practiceState.selectedOption == question.correctIndex
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    PurpoSays(
                                        reaction = PurpoReactions.answer(isCorrect, question.id.hashCode()),
                                        mascotSize = 60.dp,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isCorrect) {
                                                "সঠিক উত্তর · +15 XP"
                                            } else {
                                                "ব্যাখ্যা · +4 XP"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isCorrect) SemanticEmerald else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        text = question.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (answered) {
                            Button(
                                onClick = onNextQuestion,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("practice_next_button"),
                            ) {
                                Text(
                                    text = if (practiceState.currentIndex + 1 >= practiceState.questions.size) {
                                        "অনুশীলন শেষ করুন"
                                    } else {
                                        "পরবর্তী প্রশ্ন"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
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
    val isLight = MaterialTheme.colorScheme.background.red >= 0.5f

    val bgColor = when {
        !isAnswered -> MaterialTheme.colorScheme.surface
        isCorrectOption -> if (isLight) SemanticEmeraldSoft.copy(alpha = 0.55f) else SemanticEmerald.copy(alpha = 0.18f)
        isSelected && !isCorrectOption -> if (isLight) SemanticCrimsonSoft.copy(alpha = 0.55f) else SemanticCrimson.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = when {
        !isAnswered -> MaterialTheme.colorScheme.outline
        isCorrectOption -> SemanticEmerald
        isSelected && !isCorrectOption -> SemanticCrimson
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }
    val badgeBg = when {
        isAnswered && isCorrectOption -> SemanticEmerald
        isAnswered && isSelected -> SemanticCrimson
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeText = if (isAnswered && (isCorrectOption || isSelected)) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (isAnswered && (isCorrectOption || isSelected)) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isAnswered, onClick = onClick)
            .testTag("practice_option_$index"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeText,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (isAnswered && !isCorrectOption && !isSelected) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
            if (isAnswered && isCorrectOption) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Correct",
                    tint = SemanticEmerald,
                    modifier = Modifier.size(20.dp),
                )
            } else if (isAnswered && isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Cancel,
                    contentDescription = "Incorrect",
                    tint = SemanticCrimson,
                    modifier = Modifier.size(20.dp),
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val purpo = PurpoReactions.result(accuracy)
            PurpoMascot(state = purpo.state, size = 124.dp, popIn = true)
            Text(
                text = "অনুশীলন সেট সম্পন্ন!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = purpo.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${state.sessionCorrect}/${state.sessionAnswered}", style = MonoMetricStyle)
                    Text("সঠিক", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$accuracy%", style = MonoMetricStyle, color = SemanticEmerald)
                    Text("নির্ভুলতা", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("+${XpRules.formatQuarters(state.sessionXpEarned.toLong())}", style = MonoMetricStyle, color = SemanticAmber)
                    Text("অর্জিত XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onPracticeAgain,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("আবার করুন")
                }
                Button(
                    onClick = onGoToMockTests,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("মক টেস্ট")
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
    bookmarks: List<QuestionBookmark>,
    onOpenClassGroupSwitcher: () -> Unit,
    onOpenQuestionManager: () -> Unit,
    onSelectFilter: (subjectId: String, difficulty: Difficulty?, mode: PracticeMode, chapterIds: Set<String>) -> Unit,
    onStartBattle: ((subjectId: String, chapterIds: Set<String>) -> Unit)? = null,
    onOpenKnowledgeRun: (() -> Unit)? = null,
    onOpenSpotImpostor: (() -> Unit)? = null,
) {
    var mode by remember { mutableStateOf(PracticeMode.ALL) }
    // After a subject (and chapters) is chosen the student picks Quick Practice or Battle. Saved so a rotation keeps it.
    var choiceSubjectId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var choiceChapters by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var difficulty by remember { mutableStateOf<Difficulty?>(null) }
    // A subject with a curriculum opens the part / chapter picker first; the others start straight away.
    var chapterPickerSubject by remember { mutableStateOf<SubjectInfo?>(null) }

    val counts = remember(subjects, mergedQuestions, activeClass, activeGroup) {
        subjects.associate { sub ->
            sub.id to QuestionBank.questionsForSubject(sub.id, activeClass, activeGroup, mergedQuestions).size
        }
    }
    val totalCount = remember(mergedQuestions, activeClass, activeGroup) {
        QuestionBank.questionsForSubject("all", activeClass, activeGroup, mergedQuestions).size
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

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
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "প্রথমে একটি বিষয় বেছে নিন",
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
                        IconButton(
                            onClick = onOpenQuestionManager,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("open_question_manager_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Manage Firebase MCQs",
                                tint = MaterialTheme.colorScheme.primary,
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
                            colors = chipColors,
                        )
                    }
                    items(Difficulty.entries) { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = if (difficulty == d) null else d },
                            label = { Text(d.banglaLabel) },
                            colors = chipColors,
                        )
                    }
                }
            }
        }

        if (onOpenKnowledgeRun != null) {
            item(key = "practice_knowledge_run") {
                KnowledgeRunEntryCard(onClick = onOpenKnowledgeRun, tag = "practice_knowledge_run_card")
            }
        }

        if (onOpenSpotImpostor != null) {
            item(key = "practice_spot_impostor") {
                SpotImpostorEntryCard(onClick = onOpenSpotImpostor, tag = "practice_spot_impostor_card")
            }
        }

        item(key = "practice_comics") { LocalComicUi.current?.entry?.invoke() }

        item {
            SubjectPickRow(
                title = "সকল বিষয়",
                subtitle = "সব বিষয় একসাথে",
                count = totalCount,
                highlighted = true,
                tag = "practice_subject_all",
                onClick = { choiceChapters = ""; choiceSubjectId = "all" },
            )
        }

        items(subjects, key = { it.id }) { subject ->
            SubjectPickRow(
                title = subject.name,
                subtitle = subject.subtitle,
                count = counts[subject.id] ?: 0,
                highlighted = false,
                tag = "practice_subject_${subject.id}",
                onClick = {
                    if (Curriculum.subjectForApp(subject.id) != null) {
                        chapterPickerSubject = subject
                    } else {
                        choiceChapters = ""
                        choiceSubjectId = subject.id
                    }
                },
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    chapterPickerSubject?.let { subject ->
        val modeIds: Set<String>? = when (mode) {
            PracticeMode.ALL -> null
            PracticeMode.BOOKMARKS -> bookmarks.filter { it.bookmarked }.map { it.questionId }.toSet()
            PracticeMode.MISTAKES -> bookmarks.filter { it.missed }.map { it.questionId }.toSet()
        }
        val pickerQuestions = QuestionBank
            .questionsForSubject(subject.id, activeClass, activeGroup, mergedQuestions)
            .filter { q -> (difficulty == null || q.difficulty == difficulty) && (modeIds == null || q.id in modeIds) }
        ChapterPickerSheet(
            subjectId = subject.id,
            subjectName = subject.name,
            questions = pickerQuestions,
            initialSelection = emptySet(),
            confirmLabel = "শুরু করুন",
            onConfirm = { chapters ->
                chapterPickerSubject = null
                choiceChapters = Curriculum.encode(chapters)
                choiceSubjectId = subject.id
            },
            onDismiss = { chapterPickerSubject = null },
        )
    }

    choiceSubjectId?.let { sid ->
        val chapters = Curriculum.decode(choiceChapters)
        val name = if (sid == "all") "সকল বিষয়" else subjects.firstOrNull { it.id == sid }?.name ?: sid
        val canBattle = onStartBattle != null && mode == PracticeMode.ALL
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { choiceSubjectId = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (chapters.isEmpty()) "কীভাবে এগোতে চান?" else Curriculum.describe(chapters),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PracticeChoiceCard(
                        emoji = "⚡",
                        title = "১. কুইক প্র্যাকটিস",
                        subtitle = "নিজের গতিতে প্রশ্ন সমাধান করুন",
                        tag = "practice_choice_quick",
                        onClick = {
                            choiceSubjectId = null
                            onSelectFilter(sid, difficulty, mode, chapters)
                        },
                    )
                    if (canBattle) {
                        PracticeChoiceCard(
                            emoji = "⚔️",
                            title = "২. ব্যাটল",
                            subtitle = "প্রতিপক্ষ বেছে এই টপিকে প্রতিযোগিতা করুন",
                            tag = "practice_choice_battle",
                            onClick = {
                                choiceSubjectId = null
                                onStartBattle?.invoke(sid, chapters)
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choiceSubjectId = null }) { Text("বাতিল") } },
        )
    }
}

@Composable
private fun PracticeChoiceCard(
    emoji: String,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(emoji, style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SubjectPickRow(
    title: String,
    subtitle: String,
    count: Int,
    highlighted: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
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
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "$count টি",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}


/**
 * "How many questions?" — shown before a practice session starts. [initial] is the pre-selected count
 * (null = all questions). [onConfirm] gets the chosen count, or null for all of them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeCountDialog(
    title: String,
    available: Int,
    initial: Int?,
    onConfirm: (count: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    var custom by remember { mutableStateOf("") }
    val typed = PracticeLimits.parseCustom(custom, available)
    val usingCustom = custom.isNotBlank()
    // null from `typed` while the box is non-empty means the text is not a usable number.
    val canStart = !usingCustom || typed != null
    val effective: Int? = if (usingCustom) typed?.takeIf { it < available } else selected

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("practice_count_dialog"),
        title = { Text("কতগুলো প্রশ্ন অনুশীলন করবেন?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "$title · মোট $available টি প্রশ্ন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PracticeLimits.presetsFor(available).forEach { count ->
                        FilterChip(
                            selected = !usingCustom && selected == count,
                            onClick = {
                                custom = ""
                                selected = count
                            },
                            label = { Text("$count") },
                            colors = chipColors,
                            modifier = Modifier.testTag("practice_count_$count"),
                        )
                    }
                    FilterChip(
                        selected = !usingCustom && selected == null,
                        onClick = {
                            custom = ""
                            selected = null
                        },
                        label = { Text("সব ($available)") },
                        colors = chipColors,
                        modifier = Modifier.testTag("practice_count_all"),
                    )
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it.filter { ch -> ch in '0'..'9' }.take(4) },
                    label = { Text("অথবা নিজে লিখুন (১ – $available)") },
                    singleLine = true,
                    isError = usingCustom && typed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("practice_count_custom"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(effective) },
                enabled = canStart,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("practice_count_start"),
            ) {
                val label = effective?.let { "$it" } ?: "সব ($available)"
                Text("শুরু করুন · $label")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("practice_count_cancel")) {
                Text("বাতিল")
            }
        },
    )
}
