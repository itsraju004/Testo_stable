package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PurpoReaction
import com.example.model.PurpoReactions
import com.example.model.PurpoState
import com.example.ui.components.PurpoSays
import com.example.model.KnowledgeRunConfig
import com.example.model.KnowledgeRunXp
import com.example.model.McqQuestion
import com.example.model.RunCategory
import com.example.model.RunEndReason
import com.example.model.RunLifetimeStats
import com.example.model.RunMiss
import com.example.model.RunQuestion
import com.example.model.RunQuestionBuilder
import com.example.model.RunResult
import com.example.model.RunXpSettlement
import com.example.model.StudyClass
import com.example.model.StudyGroup
import com.example.model.SubjectInfo
import com.example.model.UserProfile
import com.example.model.XpRules

private sealed interface RunStage {
    data object Setup : RunStage

    data class Playing(
        val source: List<RunQuestionBuilder.Source>,
        val questions: List<RunQuestion>,
    ) : RunStage

    data class Over(
        val source: List<RunQuestionBuilder.Source>,
        val result: RunResult,
        val settlement: RunXpSettlement,
    ) : RunStage
}

private const val ALL_SUBJECTS = "all"

/**
 * "Knowledge Run": setup (group / category + subject) -> the lane runner -> game-over summary. Opened full screen
 * from the Home screen and the Practice tab. It never changes the student's own class / group.
 */
@Composable
fun KnowledgeRunScreen(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    displayName: String,
    avatarId: String?,
    photoUrl: String?,
    profile: UserProfile?,
    stats: RunLifetimeStats,
    /** Changes when the question bank changes, so the question counts on the setup screen refresh. */
    poolVersion: Int,
    subjectsFor: (RunCategory) -> List<SubjectInfo>,
    questionsFor: (RunCategory, String) -> List<McqQuestion>,
    onFinishRun: (RunResult) -> RunXpSettlement,
    onRefreshStats: () -> Unit,
    onClose: () -> Unit,
) {
    var stage by remember { mutableStateOf<RunStage>(RunStage.Setup) }
    var categoryId by rememberSaveable { mutableStateOf(RunCategory.forSelection(activeClass, activeGroup).id) }
    var subjectId by rememberSaveable { mutableStateOf(ALL_SUBJECTS) }
    var notEnough by remember { mutableStateOf(false) }
    val category = RunCategory.fromId(categoryId) ?: RunCategory.forSelection(activeClass, activeGroup)

    when (val current = stage) {
        RunStage.Setup -> {
            BackHandler(onBack = onClose)
            RunSetup(
                category = category,
                onCategory = {
                    categoryId = it.id
                    subjectId = ALL_SUBJECTS
                    notEnough = false
                },
                subjectId = subjectId,
                onSubject = {
                    subjectId = it
                    notEnough = false
                },
                poolVersion = poolVersion,
                subjectsFor = subjectsFor,
                questionsFor = questionsFor,
                stats = stats,
                notEnough = notEnough,
                onStart = {
                    val source = questionsFor(category, subjectId).map {
                        RunQuestionBuilder.Source(
                            id = it.id,
                            subjectId = it.subjectId,
                            prompt = it.question,
                            options = it.options,
                            correctIndex = it.correctIndex,
                            explanation = it.explanation,
                        )
                    }
                    val built = RunQuestionBuilder.buildSet(source)
                    if (built.size < KnowledgeRunConfig.MIN_QUESTIONS) {
                        notEnough = true
                    } else {
                        onRefreshStats()
                        stage = RunStage.Playing(source, built)
                    }
                },
                onClose = onClose,
            )
        }

        is RunStage.Playing -> {
            KnowledgeRunGameScreen(
                questions = current.questions,
                displayName = displayName,
                avatarId = avatarId,
                photoUrl = photoUrl,
                level = KnowledgeRunXp.levelForXp(profile?.xp ?: 0L),
                streakDays = profile?.streakDays ?: 1L,
                dailyGoal = profile?.dailyGoal ?: 20L,
                answeredBefore = profile?.totalAnswered ?: 0L,
                xpEarnedTodayQuarters = stats.xpTodayQuarters,
                onRunEnded = { result ->
                    val settlement = onFinishRun(result)
                    stage = RunStage.Over(current.source, result, settlement)
                },
            )
        }

        is RunStage.Over -> {
            BackHandler(onBack = onClose)
            RunSummary(
                result = current.result,
                settlement = current.settlement,
                stats = stats,
                onPlayAgain = {
                    val built = RunQuestionBuilder.buildSet(current.source)
                    if (built.size >= KnowledgeRunConfig.MIN_QUESTIONS) {
                        onRefreshStats()
                        stage = RunStage.Playing(current.source, built)
                    } else {
                        stage = RunStage.Setup
                    }
                },
                onChangeSetup = { stage = RunStage.Setup },
                onClose = onClose,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------ setup

@Composable
private fun RunSetup(
    category: RunCategory,
    onCategory: (RunCategory) -> Unit,
    subjectId: String,
    onSubject: (String) -> Unit,
    poolVersion: Int,
    subjectsFor: (RunCategory) -> List<SubjectInfo>,
    questionsFor: (RunCategory, String) -> List<McqQuestion>,
    stats: RunLifetimeStats,
    notEnough: Boolean,
    onStart: () -> Unit,
    onClose: () -> Unit,
) {
    val subjects = remember(category, poolVersion) { subjectsFor(category) }
    val counts = remember(category, poolVersion) {
        val bySubject = subjects.associate { it.id to questionsFor(category, it.id).size }
        bySubject + (ALL_SUBJECTS to questionsFor(category, ALL_SUBJECTS).size)
    }
    val available = counts[if (subjectId == ALL_SUBJECTS || category.isGeneralKnowledge) ALL_SUBJECTS else subjectId] ?: 0
    val canStart = available >= KnowledgeRunConfig.MIN_QUESTIONS
    val capQuarters = KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("knowledge_run_setup"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("run_setup_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
            }
            Text(
                "নলেজ রান",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))))
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🏃  Knowledge Run", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text(
                        "৩টি লেনে দৌড়াও, প্রশ্নের গেটে সঠিক উত্তরের লেনে যাও। ভুল লেনে গেলে ১টি ❤ যাবে — আর সঙ্গে সঙ্গে সঠিক উত্তরের ছোট ব্যাখ্যা দেখবে।",
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeroStat("🏆", "সেরা স্কোর", stats.bestScore.toString())
                        HeroStat("🪙", "মোট কয়েন", stats.totalCoins.toString())
                        HeroStat(
                            "⭐",
                            "আজকের গেম-XP",
                            "${XpRules.formatQuarters(stats.xpTodayQuarters.coerceAtMost(capQuarters))}/${XpRules.formatQuarters(capQuarters)}",
                        )
                    }
                }
            }

            // Purpo gets you ready
            PurpoSays(
                reaction = PurpoReaction(
                    PurpoState.CHEER,
                    if (stats.bestScore > 0) "তৈরি? সেরা স্কোর ${stats.bestScore} — আজ কি ভাঙবে? 🏃" else "তৈরি? চলো দৌড় শুরু করি! 🏃",
                ),
                mascotSize = 72.dp,
            )

            // Category
            RunSectionLabel("গ্রুপ / ক্যাটাগরি")
            TwoColumnGrid(RunCategory.entries.toList()) { item, modifier ->
                ChoicePill(
                    text = item.label,
                    selected = item == category,
                    modifier = modifier.testTag("run_category_${item.id}"),
                    onClick = { onCategory(item) },
                )
            }

            // Subject / topic
            if (!category.isGeneralKnowledge) {
                RunSectionLabel("বিষয় / টপিক")
                TwoColumnGrid(listOf<SubjectInfo?>(null) + subjects) { item, modifier ->
                    if (item == null) {
                        ChoicePill(
                            text = "🎲 মিশ্র (সব বিষয়)",
                            subtitle = "${counts[ALL_SUBJECTS] ?: 0} টি প্রশ্ন",
                            selected = subjectId == ALL_SUBJECTS,
                            modifier = modifier.testTag("run_subject_all"),
                            onClick = { onSubject(ALL_SUBJECTS) },
                        )
                    } else {
                        ChoicePill(
                            text = item.name,
                            subtitle = "${counts[item.id] ?: 0} টি প্রশ্ন",
                            selected = subjectId == item.id,
                            modifier = modifier.testTag("run_subject_${item.id}"),
                            onClick = { onSubject(item.id) },
                        )
                    }
                }
            } else {
                Text(
                    "সব ট্র্যাকের সাধারণ জ্ঞান (HSC, ভর্তি ও BCS) থেকে মিশ্র প্রশ্ন আসবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("কীভাবে XP মেলে?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(
                        "সঠিক উত্তরে বেস XP + টানা সঠিক উত্তরের কম্বো বোনাস (২x বুস্টে দ্বিগুণ) + রান সম্পন্ন করার ছোট বোনাস। " +
                            "ভুল উত্তরে আগে পাওয়া XP কাটা যায় না। গেম থেকে দিনে সর্বোচ্চ ${XpRules.formatQuarters(capQuarters)} XP — " +
                            "নিয়মিত কুইজ ও মক টেস্টই মূল XP-র উৎস।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (notEnough || !canStart) {
                Text(
                    "এই নির্বাচনে খেলার মতো যথেষ্ট প্রশ্ন নেই (কমপক্ষে ${KnowledgeRunConfig.MIN_QUESTIONS}টি লাগবে)। অন্য বিষয় বা মিশ্র বেছে নিন।",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = onStart,
                enabled = canStart,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("run_start"),
            ) {
                Text(
                    if (canStart) "রান শুরু করুন  •  $available টি প্রশ্ন" else "রান শুরু করুন",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HeroStat(emoji: String, label: String, value: String) {
    Column {
        Text("$emoji $value", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(label, color = Color(0xCCFFFFFF), fontSize = 10.sp)
    }
}

@Composable
private fun RunSectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun <T> TwoColumnGrid(items: List<T>, content: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { item -> content(item, Modifier.weight(1f)) }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChoicePill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(
                1.5.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle != null) {
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ------------------------------------------------------------------------------------------------ game over

@Composable
private fun RunSummary(
    result: RunResult,
    settlement: RunXpSettlement,
    stats: RunLifetimeStats,
    onPlayAgain: () -> Unit,
    onChangeSetup: () -> Unit,
    onClose: () -> Unit,
) {
    val title = when (result.endReason) {
        RunEndReason.OUT_OF_LIVES -> "গেম ওভার"
        RunEndReason.POOL_CLEARED -> "সব প্রশ্ন শেষ — দারুণ!"
        RunEndReason.QUIT -> "রান শেষ"
    }
    val accuracy = if (result.answered > 0) (result.correct * 100) / result.answered else 0
    val xp = settlement.breakdown

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("knowledge_run_summary"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("run_summary_close")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "বন্ধ করুন")
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Score
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("মোট স্কোর", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    Text(
                        String.format(java.util.Locale.US, "%,d", result.score),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 40.sp,
                        modifier = Modifier.testTag("run_score"),
                    )
                    if (result.score >= stats.bestScore && result.score > 0) {
                        Text("🏆 নতুন সেরা স্কোর!", color = Color(0xFFFFE08A), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            PurpoSays(
                reaction = PurpoReactions.knowledgeRun(
                    newBest = result.score >= stats.bestScore && result.score > 0,
                    poolCleared = result.endReason == RunEndReason.POOL_CLEARED,
                    outOfLives = result.endReason == RunEndReason.OUT_OF_LIVES,
                    accuracyPercent = accuracy,
                ),
                mascotSize = 76.dp,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("📏", "দূরত্ব", "${result.distanceMeters}m", Modifier.weight(1f))
                StatTile("🪙", "কয়েন", result.coins.toString(), Modifier.weight(1f))
                StatTile("✅", "সঠিক", "${result.correct}/${result.answered}", Modifier.weight(1f))
                StatTile("🔥", "সেরা কম্বো", "×${result.bestCombo}", Modifier.weight(1f))
            }
            if (result.answered > 0) {
                Text(
                    "নির্ভুলতা $accuracy%  •  সময় ${result.durationSeconds / 60}মি ${result.durationSeconds % 60}সে",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // XP breakdown
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_xp_breakdown"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("XP হিসাব", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    XpRow("বেস XP (সঠিক উত্তর)", xp.baseQuarters)
                    XpRow("কম্বো বোনাস", xp.comboQuarters)
                    XpRow("২x বুস্ট বোনাস", xp.boostQuarters)
                    XpRow(
                        "রান সম্পন্ন বোনাস" +
                            if (xp.completionQuarters == 0L) " (${KnowledgeRunConfig.COMPLETION_MIN_ANSWERS}টি উত্তরে)" else "",
                        xp.completionQuarters,
                    )
                    HorizontalDivider()
                    XpRow("মোট অর্জিত XP", xp.totalQuarters, bold = true)
                    if (settlement.lostToCapQuarters > 0L) {
                        XpRow("দৈনিক গেম-XP সীমা", -settlement.lostToCapQuarters, color = MaterialTheme.colorScheme.error)
                    }
                    HorizontalDivider()
                    XpRow(
                        "প্রোফাইলে যোগ হয়েছে",
                        settlement.awardedQuarters,
                        bold = true,
                        color = Color(0xFF16A34A),
                        testTag = "run_xp_total",
                    )
                    Text(
                        "আজ গেম থেকে: ${XpRules.formatQuarters(settlement.earnedTodayAfterQuarters)} / ${
                            XpRules.formatQuarters(KnowledgeRunConfig.DAILY_XP_CAP_QUARTERS)
                        } XP" + if (settlement.capReached) " — আজকের সীমা পূর্ণ, কাল আবার চেষ্টা করুন।" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (result.answered > 0) {
                        Text(
                            "${result.answered}টি উত্তর আপনার ডেইলি স্টাডি গোল ও স্ট্রিকে যোগ হয়েছে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Review of missed questions
            Text(
                if (result.misses.isEmpty()) "ভুল প্রশ্ন" else "ভুল প্রশ্নের রিভিউ (${result.misses.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (result.misses.isEmpty()) {
                Text(
                    if (result.answered == 0) "এই রানে কোনো প্রশ্নের উত্তর দেওয়া হয়নি।" else "কোনো ভুল নেই! 🎉",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                result.misses.forEach { miss -> MissedCard(miss) }
                Text(
                    "এগুলো আপনার \"ভুল প্রশ্ন\" তালিকায় যোগ হয়েছে — প্র্যাকটিসে আবার চর্চা করতে পারবেন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPlayAgain,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("run_again"),
            ) { Text("আবার খেলুন", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = onChangeSetup,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("run_change_setup"),
            ) { Text("বিষয় / ক্যাটাগরি বদলান") }
        }
    }
}

@Composable
private fun StatTile(emoji: String, label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 18.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun XpRow(
    label: String,
    quarters: Long,
    bold: Boolean = false,
    color: Color = Color.Unspecified,
    testTag: String? = null,
) {
    val sign = if (quarters > 0L) "+" else if (quarters < 0L) "−" else ""
    val amount = XpRules.formatQuarters(kotlin.math.abs(quarters))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Text(
            "$sign$amount XP",
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = color,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun MissedCard(miss: RunMiss) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(miss.question.prompt, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("✘ আপনার উত্তর:", fontSize = 12.sp, color = Color(0xFFDC2626))
                Text(miss.chosenText, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("✔ সঠিক উত্তর:", fontSize = 12.sp, color = Color(0xFF16A34A), fontWeight = FontWeight.SemiBold)
                Text(miss.question.correctText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            Text(
                miss.question.explanation,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------ entry card

/** The "Knowledge Run" card shown on the Home screen and at the top of the Practice tab. */
@Composable
fun KnowledgeRunEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "knowledge_run_entry",
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("🏃", style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "নলেজ রান",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = "৩ লেনে দৌড়াও, সঠিক উত্তরের লেনে যাও — মজার ছলে পড়া ঝালাই করো",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}
