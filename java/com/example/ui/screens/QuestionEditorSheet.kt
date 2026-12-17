package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.curriculum.Curriculum
import com.example.data.QuestionBank
import com.example.model.CommunityConfig
import com.example.model.Difficulty
import com.example.model.McqQuestion
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.ui.theme.SemanticEmerald

enum class QuestionEditorMode {
    COMMUNITY_SUBMIT,
    ADMIN_DIRECT_SAVE,
    ADMIN_APPROVE_SUBMISSION,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionEditorSheet(
    mode: QuestionEditorMode,
    initialQuestion: McqQuestion?,
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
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
    ) -> Unit,
) {
    var targetClasses by remember(initialQuestion, activeClass) {
        mutableStateOf(initialQuestion?.targetClasses ?: setOf(activeClass))
    }
    var targetGroups by remember(initialQuestion, activeGroup) {
        mutableStateOf(initialQuestion?.targetGroups ?: setOf(activeGroup))
    }

    val subjectOptions: List<SubjectInfo> = remember(targetClasses, targetGroups, initialQuestion) {
        val combined = linkedMapOf<String, SubjectInfo>()
        targetClasses.forEach { cls ->
            targetGroups.forEach { grp ->
                QuestionBank.subjectsFor(cls, grp).forEach { sub ->
                    combined.putIfAbsent(sub.id, sub)
                }
            }
        }
        if (combined.isEmpty()) {
            QuestionBank.subjectsFor(activeClass, activeGroup).forEach { combined.putIfAbsent(it.id, it) }
        }
        if (initialQuestion != null && !combined.containsKey(initialQuestion.subjectId)) {
            combined[initialQuestion.subjectId] = QuestionBank.subjectById(
                initialQuestion.subjectId,
                activeClass,
                activeGroup,
            )
        }
        combined.values.toList()
    }

    var subjectId by remember(initialQuestion) {
        mutableStateOf(initialQuestion?.subjectId ?: subjectOptions.firstOrNull()?.id ?: "bangla")
    }
    // Chapter (Subject -> Part -> Chapter). Only subjects that exist in the curriculum offer it; a chapter
    // belongs to exactly one subject, so it is dropped as soon as the subject changes.
    val curriculumSubject = remember(subjectId) { Curriculum.subjectForApp(subjectId) }
    var pickedChapterId by remember(initialQuestion) { mutableStateOf(initialQuestion?.chapterId.orEmpty()) }
    val chapterId = if (curriculumSubject != null && Curriculum.isChapterOfAppSubject(pickedChapterId, subjectId)) pickedChapterId else ""
    var openPartId by remember(initialQuestion, subjectId) {
        mutableStateOf(Curriculum.partOf(chapterId)?.id ?: curriculumSubject?.parts?.firstOrNull()?.id)
    }
    var topic by remember(initialQuestion) { mutableStateOf(initialQuestion?.topic ?: "") }
    var difficulty by remember(initialQuestion) { mutableStateOf(initialQuestion?.difficulty ?: Difficulty.MEDIUM) }
    var questionText by remember(initialQuestion) { mutableStateOf(initialQuestion?.question ?: "") }
    var opt0 by remember(initialQuestion) { mutableStateOf(initialQuestion?.options?.getOrNull(0) ?: "") }
    var opt1 by remember(initialQuestion) { mutableStateOf(initialQuestion?.options?.getOrNull(1) ?: "") }
    var opt2 by remember(initialQuestion) { mutableStateOf(initialQuestion?.options?.getOrNull(2) ?: "") }
    var opt3 by remember(initialQuestion) { mutableStateOf(initialQuestion?.options?.getOrNull(3) ?: "") }
    var correctIndex by remember(initialQuestion) { mutableIntStateOf(initialQuestion?.correctIndex ?: 0) }
    var explanation by remember(initialQuestion) { mutableStateOf(initialQuestion?.explanation ?: "") }
    var publishGlobally by remember(initialQuestion, mode) {
        mutableStateOf(
            when (mode) {
                QuestionEditorMode.ADMIN_DIRECT_SAVE -> initialQuestion?.cloudStatus != "private"
                QuestionEditorMode.ADMIN_APPROVE_SUBMISSION -> true
                QuestionEditorMode.COMMUNITY_SUBMIT -> false
            }
        )
    }

    val isFormValid = questionText.trim().length >= 3 &&
        opt0.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank() && opt3.isNotBlank() &&
        targetClasses.isNotEmpty() && targetGroups.isNotEmpty()

    // Full-screen page (not a bottom sheet) so it can't be swiped away by accident.
    BackHandler(onBack = onDismiss)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = when (mode) {
                            QuestionEditorMode.COMMUNITY_SUBMIT ->
                                if (initialQuestion == null) "নতুন MCQ প্রশ্ন জমা দিন" else "জমা দেওয়া প্রশ্ন আপডেট করুন"
                            QuestionEditorMode.ADMIN_DIRECT_SAVE ->
                                if (initialQuestion == null) "নতুন MCQ যোগ করুন" else "MCQ প্রশ্ন আপডেট করুন"
                            QuestionEditorMode.ADMIN_APPROVE_SUBMISSION ->
                                "প্রশ্ন রিভিউ ও অনুমোদন করুন"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

            Text("কোন শ্রেণির জন্য প্রযোজ্য", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyClass.entries.forEach { cls ->
                    val picked = cls in targetClasses
                    FilterChip(
                        selected = picked,
                        onClick = {
                            targetClasses = if (picked && targetClasses.size > 1) {
                                targetClasses - cls
                            } else {
                                targetClasses + cls
                            }
                        },
                        label = { Text(cls.label) },
                    )
                }
            }

            Text("বিভাগ নির্বাচন করুন", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyGroup.entries.forEach { grp ->
                    val picked = grp in targetGroups
                    FilterChip(
                        selected = picked,
                        onClick = {
                            targetGroups = if (picked && targetGroups.size > 1) {
                                targetGroups - grp
                            } else {
                                targetGroups + grp
                            }
                        },
                        label = { Text(grp.banglaLabel) },
                    )
                }
            }

            Text("বিষয় নির্বাচন করুন", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjectOptions, key = { it.id }) { sub ->
                    FilterChip(
                        selected = subjectId == sub.id,
                        onClick = { subjectId = sub.id },
                        label = { Text(sub.name) },
                    )
                }
            }

            if (curriculumSubject != null) {
                Text("পত্র ও অধ্যায় (ঐচ্ছিক)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(curriculumSubject.parts, key = { it.id }) { part ->
                        FilterChip(
                            selected = openPartId == part.id,
                            onClick = { openPartId = part.id },
                            label = { Text(part.name) },
                        )
                    }
                }
                val openPart = curriculumSubject.parts.firstOrNull { it.id == openPartId }
                    ?: curriculumSubject.parts.first()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_chapter_list"),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ChapterChoiceRow(
                            label = "কোনো নির্দিষ্ট অধ্যায় নয়",
                            selected = chapterId.isBlank(),
                            onClick = { pickedChapterId = "" },
                        )
                        openPart.chapters.forEach { ch ->
                            ChapterChoiceRow(
                                label = ch.name,
                                selected = chapterId == ch.id,
                                onClick = {
                                    pickedChapterId = ch.id
                                    if (topic.isBlank()) topic = ch.name.take(80)
                                },
                                modifier = Modifier.testTag("editor_chapter_${ch.id}"),
                            )
                        }
                    }
                }
            }

            Text("কঠিন্যের মাত্রা", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = difficulty == diff,
                        onClick = { difficulty = diff },
                        label = { Text(diff.banglaLabel) },
                    )
                }
            }

            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("অধ্যায় / টপিক") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = questionText,
                onValueChange = { questionText = it },
                label = { Text("প্রশ্ন * (বাংলা বা ইংরেজি)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_question_input"),
            )

            Text("অপশনসমূহ (সঠিক উত্তর সিলেক্ট করুন)", style = MaterialTheme.typography.titleSmall)
            listOf(
                0 to (opt0 to { v: String -> opt0 = v }),
                1 to (opt1 to { v: String -> opt1 = v }),
                2 to (opt2 to { v: String -> opt2 = v }),
                3 to (opt3 to { v: String -> opt3 = v }),
            ).forEach { (idx, pair) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RadioButton(
                        selected = correctIndex == idx,
                        onClick = { correctIndex = idx },
                        modifier = Modifier.testTag("editor_correct_radio_$idx"),
                    )
                    OutlinedTextField(
                        value = pair.first,
                        onValueChange = pair.second,
                        label = { Text("Option ${'A' + idx} *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_option_input_$idx"),
                    )
                }
            }

            OutlinedTextField(
                value = explanation,
                onValueChange = { explanation = it },
                label = { Text("সংক্ষিপ্ত ব্যাখ্যা (ঐচ্ছিক)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (mode == QuestionEditorMode.COMMUNITY_SUBMIT) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SemanticEmerald.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "জমা দেওয়ার পর প্রশ্নটি Pending হিসেবে সংরক্ষিত হবে। অ্যাডমিন অনুমোদন করলে এটি সবার জন্য লাইভ হবে এবং আপনি +${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP পাবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else if (mode == QuestionEditorMode.ADMIN_DIRECT_SAVE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("সবার জন্য পাবলিশ করুন (Published)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "অন করলে সব ব্যবহারকারী প্রশ্নটি দেখতে পাবেন",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = publishGlobally,
                        onCheckedChange = { publishGlobally = it },
                    )
                }
            }

            Button(
                onClick = {
                    onSubmit(
                        initialQuestion?.id,
                        subjectId,
                        topic,
                        difficulty,
                        questionText,
                        listOf(opt0, opt1, opt2, opt3),
                        correctIndex,
                        explanation,
                        targetClasses,
                        targetGroups,
                        publishGlobally,
                        chapterId,
                    )
                },
                enabled = isFormValid && !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == QuestionEditorMode.ADMIN_APPROVE_SUBMISSION) SemanticEmerald else MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_question_button"),
            ) {
                Text(
                    when (mode) {
                        QuestionEditorMode.COMMUNITY_SUBMIT ->
                            if (initialQuestion == null) "জমা দিন (Pending Review)" else "সাবমিশন আপডেট করুন"
                        QuestionEditorMode.ADMIN_DIRECT_SAVE ->
                            if (initialQuestion == null) "Firebase-এ সেভ করুন" else "আপডেট সেভ করুন"
                        QuestionEditorMode.ADMIN_APPROVE_SUBMISSION ->
                            "অনুমোদন ও লাইভ করুন (+${CommunityConfig.APPROVED_QUESTION_XP_REWARD} XP)"
                    }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ChapterChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}
