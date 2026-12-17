@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.curriculum.Curriculum
import com.example.data.QuestionBank
import com.example.model.CloudMockTemplate
import com.example.model.MasteryContext
import com.example.model.McqQuestion
import com.example.model.MockExamTemplate
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.ui.components.ChapterPickerSheet
import com.example.ui.components.ChapterSelectorRow
import com.example.model.mergeMockTemplates
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockTestHubScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    mergedQuestions: List<McqQuestion>,
    onOpenClassGroupSwitcher: () -> Unit,
    onStartMockTemplate: (MockExamTemplate) -> Unit,
    onStartCustomMock: (
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        chapterIds: Set<String>,
    ) -> Unit,
    masteryContext: MasteryContext = MasteryContext(),
    onResetExamProgress: (examKey: String) -> Unit = {},
    cloudTemplates: List<CloudMockTemplate> = emptyList(),
    isAdmin: Boolean = false,
    adminBusy: Boolean = false,
    onAddTemplate: (
        title: String,
        subtitle: String,
        subjectId: String,
        questionCount: Int,
        durationMinutes: Int,
        negativeMarking: Boolean,
        tag: String,
        targetClasses: List<String>,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteTemplate: (templateId: String) -> Unit = {},
) {
    var showCustomBuilder by remember { mutableStateOf(false) }
    var showAddTemplate by remember { mutableStateOf(false) }
    val activeSubjects = remember(activeClass, activeGroup) {
        QuestionBank.subjectsFor(activeClass, activeGroup)
    }
    val mockTemplates = remember(activeClass, activeGroup, cloudTemplates, activeSubjects) {
        mergeMockTemplates(
            builtIn = QuestionBank.mockTemplatesFor(activeClass, activeGroup),
            cloud = cloudTemplates,
            studyClass = activeClass,
            availableSubjectIds = activeSubjects.map { it.id }.toSet(),
        )
    }
    val correctIndexById = remember(mergedQuestions) { mergedQuestions.associate { it.id to it.correctIndex } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "মডেল ও মক টেস্ট",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    ClassGroupBadge(
                        activeClass = activeClass,
                        activeGroup = activeGroup,
                        onClick = onOpenClassGroupSwitcher,
                    )
                }
                Text(
                    text = "টাইমার ও -০.২৫ নেগেটিভ মার্কিংসহ আসল পরীক্ষার পরিবেশে নিজেকে যাচাই করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Custom Mock Test Builder Banner (Sapphire Clean)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showCustomBuilder = true }
                    .testTag("open_custom_mock_builder"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.custom_mock_builder),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "নিজের মতো বিষয়, প্রশ্ন সংখ্যা, সময় ও -০.২৫ নেগেটিভ মার্কিং সেট করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(id = R.string.custom_mock_builder),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                OutlinedButton(
                    onClick = { showAddTemplate = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_add_mock_button"),
                ) { Text("+ নতুন মক টেস্ট যোগ করুন (অ্যাডমিন)") }
            }
        }

        item {
            Text(
                text = "রেডিমেড মডেল টেস্ট",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        items(mockTemplates, key = { it.id }) { template ->
            val (mastered, total) = remember(template, masteryContext, mergedQuestions, activeClass, activeGroup) {
                val pool = QuestionBank.questionsForSubject(
                    subjectId = template.subjectId,
                    studyClass = activeClass,
                    studyGroup = activeGroup,
                    pool = mergedQuestions,
                ).map { it.id }.toSet()
                val done = masteryContext.masteredIds(template.id) { correctIndexById[it] }
                done.count { it in pool } to pool.size
            }
            MockTemplateRowCard(
                template = template,
                masteredCount = mastered,
                totalCount = total,
                onResetProgress = { onResetExamProgress(template.id) },
                onStart = { onStartMockTemplate(template) },
                onDelete = if (isAdmin && template.id.startsWith(CloudMockTemplate.CLOUD_PREFIX)) {
                    { onDeleteTemplate(template.id) }
                } else null,
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAddTemplate && isAdmin) {
        AddMockTemplateSheet(
            subjects = activeSubjects,
            busy = adminBusy,
            onSubmit = { title, subtitle, subjectId, count, minutes, negative, tag, classes ->
                onAddTemplate(title, subtitle, subjectId, count, minutes, negative, tag, classes)
                showAddTemplate = false
            },
            onDismiss = { showAddTemplate = false },
        )
    }

    if (showCustomBuilder) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedSubject by remember { mutableStateOf("all") }
        var selectedCount by remember { mutableIntStateOf(10) }
        var selectedMinutes by remember { mutableIntStateOf(10) }
        var negativeMarking by remember { mutableStateOf(true) }
        // Marked chapters of the chosen subject (empty = whole subject); cleared whenever the subject changes.
        var selectedChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
        var showChapterPicker by remember { mutableStateOf(false) }
        val chapterSubject = activeSubjects.firstOrNull { it.id == selectedSubject }
            ?.takeIf { Curriculum.subjectForApp(it.id) != null }

        val maxAvailable = QuestionBank.questionsForSubject(
            subjectId = selectedSubject,
            studyClass = activeClass,
            studyGroup = activeGroup,
            pool = mergedQuestions,
            chapterIds = selectedChapters,
        ).size
        // Custom counts live only here (practice is always 10): presets + a stepper up to what exists.
        val maxCount = maxAvailable.coerceIn(1, MAX_CUSTOM_MOCK_QUESTIONS)
        val countPresets = listOf(5, 10, 15, 20, 30, 50, 100).filter { it <= maxCount }
            .ifEmpty { listOf(maxCount) }
        val effectiveCount = selectedCount.coerceIn(1, maxCount)
        val scheme = MaterialTheme.colorScheme

        ModalBottomSheet(
            onDismissRequest = { showCustomBuilder = false },
            sheetState = sheetState,
            containerColor = scheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = scheme.primary)
                    }
                    Column {
                        Text(
                            text = "কাস্টম মক বিল্ডার",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "নিজের মতো করে পরীক্ষা সাজিয়ে নিন",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                BuilderSection(step = "১", title = "বিষয় নির্বাচন") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectPill(
                            label = "সকল বিষয়",
                            selected = selectedSubject == "all",
                            onClick = {
                                selectedSubject = "all"
                                selectedChapters = emptySet()
                            },
                        )
                        activeSubjects.forEach { subject ->
                            SelectPill(
                                label = subject.name,
                                selected = selectedSubject == subject.id,
                                onClick = {
                                    if (selectedSubject != subject.id) selectedChapters = emptySet()
                                    selectedSubject = subject.id
                                },
                            )
                        }
                    }
                    if (chapterSubject != null) {
                        ChapterSelectorRow(
                            summary = Curriculum.describe(selectedChapters),
                            onClick = { showChapterPicker = true },
                            modifier = Modifier.testTag("mock_chapter_selector"),
                        )
                    }
                    Text(
                        text = "এই নির্বাচনে মোট ${Curriculum.toBn(maxAvailable)} টি প্রশ্ন আছে",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }

                BuilderSection(step = "২", title = "প্রশ্ন সংখ্যা") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        countPresets.forEach { count ->
                            SelectPill(
                                label = "${Curriculum.toBn(count)} টি",
                                selected = effectiveCount == count,
                                onClick = { selectedCount = count },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "নিজের সংখ্যা দিন",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StepperButton(
                                icon = Icons.Rounded.Remove,
                                enabled = effectiveCount > 1,
                                tag = "mock_count_minus",
                            ) { selectedCount = (effectiveCount - 1).coerceAtLeast(1) }
                            Text(
                                text = Curriculum.toBn(effectiveCount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .width(48.dp)
                                    .testTag("mock_count_value"),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            StepperButton(
                                icon = Icons.Rounded.Add,
                                enabled = effectiveCount < maxCount,
                                tag = "mock_count_plus",
                            ) { selectedCount = (effectiveCount + 1).coerceAtMost(maxCount) }
                        }
                    }
                }

                BuilderSection(step = "৩", title = "সময়সীমা") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5, 10, 15, 20, 30, 45, 60).forEach { mins ->
                            SelectPill(
                                label = "${Curriculum.toBn(mins)} মি.",
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("নেগেটিভ মার্কিং (-০.২৫)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "প্রতিটি ভুল উত্তরের জন্য ০.২৫ নম্বর কাটা হবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = negativeMarking,
                            onCheckedChange = { negativeMarking = it },
                        )
                    }
                }

                Button(
                    onClick = {
                        showCustomBuilder = false
                        onStartCustomMock(selectedSubject, effectiveCount, selectedMinutes, negativeMarking, selectedChapters)
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_custom_mock_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "কাস্টম পরীক্ষা শুরু (${Curriculum.toBn(effectiveCount)} প্রশ্ন · ${Curriculum.toBn(selectedMinutes)} মি.)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (showChapterPicker && chapterSubject != null) {
            ChapterPickerSheet(
                subjectId = chapterSubject.id,
                subjectName = chapterSubject.name,
                questions = QuestionBank.questionsForSubject(chapterSubject.id, activeClass, activeGroup, mergedQuestions),
                initialSelection = selectedChapters,
                confirmLabel = "নিশ্চিত করুন",
                onConfirm = { chapters ->
                    selectedChapters = chapters
                    showChapterPicker = false
                },
                onDismiss = { showChapterPicker = false },
            )
        }
    }
}

private const val MAX_CUSTOM_MOCK_QUESTIONS = 100

/** A numbered card ("১ · বিষয় নির্বাচন") that groups one part of the builder. */
@Composable
private fun BuilderSection(
    step: String,
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(step, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

/** Rounded selectable pill; the selected one is filled and shows a check mark. */
@Composable
private fun SelectPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.6f),
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outline),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun MockTemplateRowCard(
    template: MockExamTemplate,
    masteredCount: Int,
    totalCount: Int,
    onResetProgress: () -> Unit,
    onStart: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mock_template_card_${template.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = template.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (template.negativeMarking) "-০.২৫ নেগেটিভ" else "নেগেটিভ ছাড়া",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (template.negativeMarking) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Medium,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (masteredCount > 0 && totalCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mock_mastery_${template.id}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "সঠিক উত্তর দেওয়া: $masteredCount/$totalCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    androidx.compose.material3.TextButton(
                        onClick = onResetProgress,
                        modifier = Modifier.testTag("mock_reset_${template.id}"),
                    ) { Text("রিসেট") }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${template.questionCount} প্রশ্ন",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${template.durationMinutes} মিনিট",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("start_mock_${template.id}"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("শুরু")
                }
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete, modifier = Modifier.testTag("admin_delete_${template.id}")) {
                    Text("এই টেস্ট মুছুন (অ্যাডমিন)", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
