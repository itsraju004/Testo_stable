package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MilestoneGoals
import com.example.model.MonthlyRanking
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticEmerald

/**
 * "Next milestone" progress, shown in the Quiz Creator / contribution cards.
 *
 * It always shows the milestone that is closest to completion — a streak, correct-answers or mock-test milestone
 * or the Quiz Creator badge itself — and moves on to the next one by itself as soon as a goal is reached.
 */
@Composable
fun NextMilestoneBlock(
    streakDays: Long,
    totalCorrect: Long,
    examsCompleted: Long,
    approvedQuestions: Long,
    hasQuizCreatorBadge: Boolean,
    modifier: Modifier = Modifier,
) {
    val goal = remember(streakDays, totalCorrect, examsCompleted, approvedQuestions) {
        MilestoneGoals.closest(streakDays, totalCorrect, examsCompleted, approvedQuestions)
    }
    val scheme = MaterialTheme.colorScheme
    val accent = if (goal == null) SemanticEmerald else if (goal.isQuizCreator) SemanticEmerald else SemanticAmber

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("next_milestone_block"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (hasQuizCreatorBadge || goal?.isQuizCreator == true) {
                    QuizCreatorBadge(compact = true, emblemSize = 20.dp)
                }
                Text(
                    text = if (goal == null) "সব মাইলস্টোন সম্পন্ন 🎉" else "পরবর্তী মাইলস্টোন",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (goal != null) {
                Text(
                    text = "${MonthlyRanking.toBn(goal.current.coerceAtMost(goal.target))}/${MonthlyRanking.toBn(goal.target)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.testTag("next_milestone_count"),
                )
            }
        }
        if (goal != null) {
            Text(
                text = "${goal.title} · আর ${MonthlyRanking.toBn(goal.remaining)} ${goal.unit} বাকি",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.testTag("next_milestone_title"),
            )
        }
        LinearProgressIndicator(
            progress = { goal?.fraction ?: 1f },
            color = accent,
            trackColor = scheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
        )
    }
}
