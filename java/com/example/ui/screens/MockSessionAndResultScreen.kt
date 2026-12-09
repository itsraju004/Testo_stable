package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import com.example.R
import com.example.data.QuestionBank
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimerStyle
import com.example.ui.theme.TestoCobalt
import com.example.ui.theme.TestoCrimson
import com.example.ui.theme.TestoEmerald
import com.example.ui.theme.TestoGold
import com.example.viewmodel.MockResultReview
import com.example.viewmodel.MockSessionState
import java.util.Locale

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
        topBar = {
            TopAppBar(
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$answeredCount/${session.questions.size} answered",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    Surface(
                        color = if (timerUrgent) TestoCrimson.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (timerUrgent) TestoCrimson else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = timerText,
                                style = MonoTimerStyle,
                                color = if (timerUrgent) TestoCrimson else MaterialTheme.colorScheme.onSurface,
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
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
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
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Prev")
                    }

                    if (session.currentIndex < session.questions.lastIndex) {
                        Button(
                            onClick = { onJumpToQuestion(session.currentIndex + 1) },
                            enabled = !session.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TestoCobalt),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Button(
                            onClick = { showSubmitConfirm = true },
                            enabled = !session.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("submit_exam_button"),
                        ) {
                            if (session.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(stringResource(id = R.string.submit_exam))
                            }
                        }
                    }

                    if (session.currentIndex < session.questions.lastIndex) {
                        Button(
                            onClick = { showSubmitConfirm = true },
                            enabled = !session.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Finish")
                        }
                    }
                }
            }
        }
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
                    color = TestoCrimson,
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
                            Surface(
                                color = subject.accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = "Q${session.currentIndex + 1} · ${subject.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = subject.accentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }

                            TextButton(
                                onClick = onToggleReview,
                                modifier = Modifier.testTag("mark_review_button"),
                            ) {
                                Icon(
                                    imageVector = if (isMarked) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                                    contentDescription = null,
                                    tint = if (isMarked) TestoGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isMarked) "Marked" else "Review",
                                    color = if (isMarked) TestoGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = currentQuestion.question,
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            currentQuestion.options.forEachIndexed { idx, opt ->
                                val isPicked = selectedOption == idx
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isPicked) {
                                        TestoCobalt.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isPicked) TestoCobalt else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectOption(idx) }
                                        .testTag("mock_option_$idx"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isPicked) TestoCobalt else MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = ('A' + idx).toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isPicked) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = opt,
                                            style = MaterialTheme.typography.bodyLarge,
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
        ModalBottomSheet(onDismissRequest = { showPalette = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Question Palette", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PaletteLegendDot(color = TestoEmerald, label = "Answered")
                    PaletteLegendDot(color = TestoGold, label = "Marked")
                    PaletteLegendDot(color = MaterialTheme.colorScheme.surfaceVariant, label = "Unvisited")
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
                            marked -> TestoGold
                            isAnswered -> TestoEmerald
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = if (isCurrent) BorderStroke(2.5.dp, TestoCrimson) else null,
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
            title = { Text("Submit Mock Test?") },
            text = {
                Text(
                    "You have answered $answeredCount out of ${session.questions.size} questions" +
                        if (skipped > 0) " ($skipped skipped)." else "."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmitExam()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                ) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("Keep Reviewing")
                }
            },
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave Mock Test?") },
            text = { Text("Your current exam timer and answers will not be saved if you exit now.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitExam()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                ) {
                    Text("Exit Exam")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Continue Exam")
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
                    Text(
                        text = "Exam Score Report",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = attempt.examTitle,
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(132.dp),
                        ) {
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            val sweepColor = if (accuracy >= 60) TestoEmerald else TestoCrimson
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 14.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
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
                                    color = if (accuracy >= 60) TestoEmerald else TestoCrimson,
                                )
                                Text(
                                    text = "Accuracy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = String.format(
                                Locale.US,
                                "Net Score: %.2f / %.0f",
                                attempt.score,
                                attempt.maxScore,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        if (attempt.negativeMarking) {
                            Text(
                                text = "Includes -0.25 negative marking for wrong answers",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            ResultStatChip("Correct", "${attempt.correctCount}", TestoEmerald)
                            ResultStatChip("Wrong", "${attempt.wrongCount}", TestoCrimson)
                            ResultStatChip("Skipped", "${attempt.skippedCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                            ResultStatChip("Time", timeText, TestoCobalt)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Answer Sheet Review",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            itemsIndexed(review.questions) { index, question ->
                val picked = attempt.selectedOptions.getOrNull(index)?.toInt() ?: -1
                val isCorrect = picked == question.correctIndex
                val isSkipped = picked < 0

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSkipped -> MaterialTheme.colorScheme.outline
                            isCorrect -> TestoEmerald.copy(alpha = 0.6f)
                            else -> TestoCrimson.copy(alpha = 0.6f)
                        }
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
                                text = "Q${index + 1} · ${question.topic}",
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
                                        isCorrect -> TestoEmerald
                                        else -> TestoCrimson
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        isSkipped -> "Skipped"
                                        isCorrect -> "Correct"
                                        else -> "Wrong"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isCorrect -> TestoEmerald
                                        else -> TestoCrimson
                                    },
                                )
                            }
                        }

                        Text(
                            text = question.question,
                            style = MaterialTheme.typography.titleSmall,
                        )

                        if (!isSkipped && !isCorrect) {
                            Text(
                                text = "Your answer: ${('A' + picked)}. ${question.options.getOrElse(picked) { "" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TestoCrimson,
                            )
                        }
                        Text(
                            text = "Correct answer: ${('A' + question.correctIndex)}. ${question.options[question.correctIndex]}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TestoEmerald,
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
                    colors = ButtonDefaults.buttonColors(containerColor = TestoCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun ResultStatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
