package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.curriculum.Curriculum
import com.example.model.McqQuestion

/**
 * Subject -> Part -> Chapter picker shared by Practice, Battle and Mock tests.
 *
 * Selection rule (the same everywhere): **nothing marked = the whole subject**, exactly like before chapters
 * existed. Marking chapters narrows the questions to those chapters.
 *
 * @param subjectId app subject id (e.g. "physics", "civics_governance").
 * @param questions the questions that could be drawn for this subject; only used to show per-chapter counts.
 * @param initialSelection the chapters that are already marked (empty = whole subject).
 * @param onConfirm called with the final selection (empty = whole subject).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterPickerSheet(
    subjectId: String,
    subjectName: String,
    questions: List<McqQuestion>,
    initialSelection: Set<String>,
    confirmLabel: String,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val curriculumSubject = Curriculum.subjectForApp(subjectId) ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme

    val knownIds = remember(curriculumSubject) { Curriculum.chapterIdsOf(curriculumSubject) }
    val counts: Map<String, Int> = remember(questions, knownIds) {
        val map = HashMap<String, Int>()
        questions.forEach { q ->
            val key = q.chapterId?.takeIf { it in knownIds } ?: Curriculum.GENERAL_ID
            map[key] = (map[key] ?: 0) + 1
        }
        map
    }
    val generalCount = counts[Curriculum.GENERAL_ID] ?: 0

    var selected by remember { mutableStateOf(Curriculum.normalize(subjectId, initialSelection)) }
    var openPartId by remember {
        mutableStateOf(
            selected.firstNotNullOfOrNull { Curriculum.partOf(it)?.id } ?: curriculumSubject.parts.first().id,
        )
    }
    val openPart = curriculumSubject.parts.firstOrNull { it.id == openPartId } ?: curriculumSubject.parts.first()
    val partIds = remember(openPart) { Curriculum.chapterIdsOf(openPart) }
    val partAllSelected = selected.containsAll(partIds)
    val grouped = remember(openPart) { openPart.chapters.groupBy { it.group } }
    // Stable 1..n numbering of the open part's chapters (list items are composed lazily, so no running counter).
    val numbers = remember(openPart) { openPart.chapters.mapIndexed { i, c -> c.id to i + 1 }.toMap() }

    val selectedQuestionCount = if (selected.isEmpty()) questions.size else selected.sumOf { counts[it] ?: 0 }
    val canConfirm = selected.isEmpty() || selectedQuestionCount > 0

    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun finish() {
        // Every chapter marked by hand means "everything", so older untagged questions are not dropped by accident.
        onConfirm(if (selected.containsAll(knownIds)) emptySet() else Curriculum.normalize(subjectId, selected))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.background,
        modifier = Modifier.testTag("chapter_picker_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: tinted icon tile, subject name and a live "what is selected" pill.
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
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = scheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        subjectName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "পত্র ও অধ্যায় বেছে নিন। কিছু না বাছলে সব অধ্যায় থেকে প্রশ্ন আসবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            if (curriculumSubject.parts.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(curriculumSubject.parts, key = { it.id }) { part ->
                        val marked = part.chapters.count { it.id in selected }
                        val isOpen = part.id == openPart.id
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOpen) scheme.primary else scheme.surface,
                            contentColor = if (isOpen) scheme.onPrimary else scheme.onSurface,
                            border = BorderStroke(1.dp, if (isOpen) scheme.primary else scheme.outline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { openPartId = part.id }
                                .testTag("chapter_part_${part.id}"),
                        ) {
                            Text(
                                text = if (marked > 0) {
                                    "${part.name} · ${Curriculum.toBn(marked)}/${Curriculum.toBn(part.chapters.size)}"
                                } else {
                                    part.name
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${Curriculum.toBn(openPart.chapters.size)}টি অধ্যায়",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftActionPill(
                        text = if (partAllSelected) "সব বাদ দিন" else "সব বাছুন",
                        tag = "chapter_toggle_part",
                        onClick = { selected = if (partAllSelected) selected - partIds else selected + partIds },
                    )
                    if (selected.isNotEmpty()) {
                        SoftActionPill(text = "সব মুছুন", tag = "chapter_clear_all", onClick = { selected = emptySet() })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                grouped.forEach { (group, chapters) ->
                    if (group != null) {
                        item(key = "group_${openPart.id}_$group") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 6.dp),
                            ) {
                                Text(
                                    group,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.dp)
                                        .background(scheme.outline.copy(alpha = 0.6f)),
                                )
                            }
                        }
                    }
                    items(chapters, key = { it.id }) { chapter ->
                        ChapterCard(
                            index = numbers[chapter.id],
                            label = chapter.name,
                            count = counts[chapter.id] ?: 0,
                            checked = chapter.id in selected,
                            onToggle = { toggle(chapter.id) },
                            modifier = Modifier.testTag("chapter_row_${chapter.id}"),
                            onComic = com.example.ui.screens.LocalComicUi.current?.badge?.invoke(subjectId, chapter.id),
                        )
                    }
                }
                if (generalCount > 0) {
                    item(key = "general_row") {
                        ChapterCard(
                            index = null,
                            label = "অধ্যায় নির্ধারিত নেই (সাধারণ প্রশ্ন)",
                            count = generalCount,
                            checked = Curriculum.GENERAL_ID in selected,
                            onToggle = { toggle(Curriculum.GENERAL_ID) },
                            modifier = Modifier.testTag("chapter_row_general"),
                        )
                    }
                }
            }

            Button(
                onClick = { finish() },
                enabled = canConfirm,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("chapter_confirm"),
            ) {
                Text(
                    text = when {
                        selected.isEmpty() ->
                            "$confirmLabel · সব অধ্যায় (${Curriculum.toBn(questions.size)} টি প্রশ্ন)"
                        !canConfirm -> "বাছা অধ্যায়গুলোতে প্রশ্ন নেই"
                        else ->
                            "$confirmLabel · ${Curriculum.toBn(selected.size)}টি অধ্যায় (${Curriculum.toBn(selectedQuestionCount)} টি প্রশ্ন)"
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.navigationBarsPadding())
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SoftActionPill(text: String, tag: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** One chapter as a tappable card: number badge, name, question count and a round check mark. */
@Composable
private fun ChapterCard(
    index: Int?,
    label: String,
    count: Int,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onComic: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = if (checked) scheme.primaryContainer.copy(alpha = 0.6f) else scheme.surface,
        border = BorderStroke(if (checked) 1.5.dp else 1.dp, if (checked) scheme.primary else scheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (checked) scheme.primary.copy(alpha = 0.15f) else scheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = index?.let { Curriculum.toBn(it) } ?: "•",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (checked) scheme.primary else scheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (count == 0) scheme.onSurfaceVariant else scheme.onSurface,
                )
                Text(
                    text = if (count == 0) "প্রশ্ন নেই" else "${Curriculum.toBn(count)} টি প্রশ্ন",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (onComic != null) {
                androidx.compose.material3.TextButton(onClick = onComic) { Text("📖 Comic") }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (checked) scheme.primary else Color.Transparent)
                    .border(1.5.dp, if (checked) scheme.primary else scheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * One-line "অধ্যায়: …" row that opens [ChapterPickerSheet]; used by the Battle hub and the mock-test builder.
 */
@Composable
fun ChapterSelectorRow(
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "পত্র ও অধ্যায়",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    summary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "বদলান",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.primary,
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.primary)
        }
    }
}
