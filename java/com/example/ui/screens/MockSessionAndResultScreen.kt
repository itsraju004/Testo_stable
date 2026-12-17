package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import com.example.model.PurpoReactions
import com.example.ui.components.PurpoMascot
import com.example.R
import com.example.data.QuestionBank
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimerStyle
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticCrimson
import com.example.ui.theme.SemanticCrimsonSoft
import com.example.ui.theme.SemanticEmerald
import com.example.viewmodel.MockResultReview
import com.example.viewmodel.MockSessionState
import java.util.Locale

private val MOCK_BANGLA_LABELS = listOf("ক", "খ", "গ", "ঘ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockSessionScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    session: MockSessionState,
    onSelectOption: (Int) -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onToggleReview: () -> Unit,
    onSubmitExam: () -> Unit,
    onExitExam: () -> Unit,
) {
    var showPalette by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler {
        showExitConfirm = true
    }

    val currentQuestion = session.questions[session.currentIndex]
    val selectedOption = session.selectedOptions[session.currentIndex]
    val isMarked = session.currentIndex in session.markedForReview
    val answeredCount = session.selectedOptions.count { it >= 0 }
    val mins = session.remainingSeconds / 60
    val secs = session.remainingSeconds % 60
    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val timerUrgent = session.remainingSeconds <= 60

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { showExitConfirm = true },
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
                                text = session.examTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$answeredCount/${session.questions.size} উত্তর দেওয়া হয়েছে",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        Surface(
                            color = if (timerUrgent) {
                                SemanticCrimsonSoft
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = if (timerUrgent) SemanticCrimson else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = timerText,
                                    style = MonoTimerStyle,
                                    color = if (timerUrgent) SemanticCrimson else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showPalette = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_palette_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = stringResource(id = R.string.cd_palette),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
            ) {
                // The bar's background runs under the system navigation bar, the buttons stay above it.
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onJumpToQuestion(session.currentIndex - 1) },
                            enabled = session.currentIndex > 0 && !session.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("পূর্ব")
                        }

                        if (session.currentIndex < session.questions.lastIndex) {
                            Button(
                                onClick = { onJumpToQuestion(session.currentIndex + 1) },
                                enabled = !session.isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Text("পরবর্তী")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            OutlinedButton(
                                onClick = { showSubmitConfirm = true },
                                enabled = !session.isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("সাবমিট", color = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Button(
                                onClick = { showSubmitConfirm = true },
                                enabled = !session.isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("submit_exam_button"),
                            ) {
                                if (session.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(stringResource(id = R.string.submit_exam))
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinearProgressIndicator(
                    progress = { (session.currentIndex + 1).toFloat() / session.questions.size.toFloat() },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }

            item {
                val subject = QuestionBank.subjectById(currentQuestion.subjectId, activeClass, activeGroup)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "প্রশ্ন ${session.currentIndex + 1} · ${subject.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )

                            TextButton(
                                onClick = onToggleReview,
                                modifier = Modifier.testTag("mark_review_button"),
                            ) {
                                Icon(
                                    imageVector = if (isMarked) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                                    contentDescription = null,
                                    tint = if (isMarked) SemanticAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isMarked) "চিহ্নিত" else "রিভিউ",
                                    color = if (isMarked) SemanticAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = currentQuestion.question,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            currentQuestion.options.forEachIndexed { idx, opt ->
                                val isPicked = selectedOption == idx
                                val optLabel = if (subject.isEnglishMedium) {
                                    ('A' + idx).toString()
                                } else {
                                    MOCK_BANGLA_LABELS.getOrElse(idx) { ('A' + idx).toString() }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isPicked) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        if (isPicked) 1.5.dp else 1.dp,
                                        if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onSelectOption(idx) }
                                        .testTag("mock_option_$idx"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = optLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isPicked) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = opt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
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

    if (showPalette) {
        ModalBottomSheet(
            onDismissRequest = { showPalette = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "কোশ্চেন প্যালেট",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PaletteLegendDot(color = SemanticEmerald, label = "উত্তরিত")
                    PaletteLegendDot(color = SemanticAmber, label = "চিহ্নিত")
                    PaletteLegendDot(color = MaterialTheme.colorScheme.surfaceVariant, label = "বাকি")
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 52.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(260.dp),
                ) {
                    items(session.questions.size) { index ->
                        val isAnswered = session.selectedOptions[index] >= 0
                        val marked = index in session.markedForReview
                        val isCurrent = index == session.currentIndex
                        val bg = when {
                            marked -> SemanticAmber
                            isAnswered -> SemanticEmerald
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = if (isCurrent) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onJumpToQuestion(index)
                                    showPalette = false
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (marked || isAnswered) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSubmitConfirm) {
        val skipped = session.selectedOptions.count { it < 0 }
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("মক টেস্ট সাবমিট করবেন?") },
            text = {
                Text(
                    "আপনি ${session.questions.size}টি প্রশ্নের মধ্যে ${answeredCount}টির উত্তর দিয়েছেন" +
                        if (skipped > 0) " ($skipped টি বাকি রয়েছে)।" else "।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmitExam()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("সাবমিট করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("আরো দেখুন")
                }
            },
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("পরীক্ষা থেকে বের হবেন?") },
            text = { Text("এখন বের হলে আপনার চলমান টাইমার ও উত্তরগুলো সেভ হবে না।") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitExam()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("বের হোন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("পরীক্ষা চালিয়ে যান")
                }
            },
        )
    }
}

@Composable
private fun PaletteLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = color, modifier = Modifier.size(12.dp)) {}
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockResultScreen(
    review: MockResultReview,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val attempt = review.attempt
    val accuracy = attempt.accuracyPercent.toInt().coerceIn(0, 100)
    val mins = attempt.durationSeconds / 60
    val secs = attempt.durationSeconds % 60
    val timeText = String.format(Locale.US, "%dm %02ds", mins, secs)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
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
                        Text(
                            text = "পরীক্ষার ফলাফল ও রিভিউ",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                val sweepColor = if (accuracy >= 60) SemanticEmerald else MaterialTheme.colorScheme.primary

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val purpo = PurpoReactions.result(accuracy)
                        PurpoMascot(state = purpo.state, size = 112.dp, popIn = true)
                        Text(
                            text = purpo.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(120.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 10.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = sweepColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * (accuracy / 100f),
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$accuracy%",
                                    style = MonoMetricStyle,
                                    color = sweepColor,
                                )
                                Text(
                                    text = "নির্ভুলতা",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = String.format(
                                Locale.US,
                                "মোট স্কোর: %.2f / %.0f",
                                attempt.score,
                                attempt.maxScore,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (attempt.negativeMarking) {
                            Text(
                                text = "ভুল উত্তরের জন্য -০.২৫ নেগেটিভ মার্কিং প্রযোজ্য হয়েছে",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            ResultStatChip("সঠিক", "${attempt.correctCount}", SemanticEmerald)
                            ResultStatChip("ভুল", "${attempt.wrongCount}", SemanticCrimson)
                            ResultStatChip("বাদ", "${attempt.skippedCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                            ResultStatChip("সময়", timeText, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "উত্তরপত্র পর্যালোচনা",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            itemsIndexed(review.questions) { index, question ->
                val picked = attempt.selectedOptions.getOrNull(index)?.toInt() ?: -1
                val isCorrect = picked == question.correctIndex
                val isSkipped = picked < 0

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSkipped -> MaterialTheme.colorScheme.outline
                            isCorrect -> SemanticEmerald.copy(alpha = 0.5f)
                            else -> SemanticCrimson.copy(alpha = 0.5f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "প্রশ্ন ${index + 1} · ${question.topic}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when {
                                        isCorrect -> Icons.Rounded.CheckCircle
                                        else -> Icons.Rounded.Cancel
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isCorrect -> SemanticEmerald
                                        else -> SemanticCrimson
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        isSkipped -> "বাদ দেওয়া হয়েছে"
                                        isCorrect -> "সঠিক"
                                        else -> "ভুল"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isCorrect -> SemanticEmerald
                                        else -> SemanticCrimson
                                    },
                                )
                            }
                        }
                        Text(
                            text = question.question,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        if (!isSkipped && !isCorrect) {
                            Text(
                                text = "আপনার উত্তর: ${('A' + picked)}. ${question.options.getOrElse(picked) { "" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SemanticCrimson,
                            )
                        }
                        Text(
                            text = "সঠিক উত্তর: ${('A' + question.correctIndex)}. ${question.options[question.correctIndex]}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SemanticEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("সম্পন্ন")
                }
            }
        }
    }
}

@Composable
private fun ResultStatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
