package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.SoundEffects
import com.example.audio.Sfx
import com.example.R
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.KnowledgeRunConfig
import com.example.model.KnowledgeRunEngine
import com.example.model.KnowledgeRunXp
import com.example.model.RunEvent
import com.example.model.RunItemType
import com.example.model.RunQuestion
import com.example.model.RunResult
import com.example.ui.components.AvatarImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

// ------------------------------------------------------------------------------------------------ palette

private val LaneColors = listOf(Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFF10B981))
private val LaneLetters = listOf("ক", "খ", "গ")

private val SkyTop = Color(0xFF58B7F5)
private val SkyHorizon = Color(0xFFD6F0FF)
private val GrassFar = Color(0xFF5FB760)
private val GrassNear = Color(0xFF3E9A47)
private val BrickA = Color(0xFFC97B45)
private val BrickB = Color(0xFFB96A38)
private val CurbColor = Color(0xFFCBD2D9)
private val PanelDark = Color(0xE6102A56)
private val PanelBorder = Color(0xFF6FE3FF)
private val GoodColor = Color(0xFF16A34A)
private val BadColor = Color(0xFFDC2626)
private val InfoColor = Color(0xFF2563EB)

// ------------------------------------------------------------------------------------------------ HUD state

/** Everything the HUD shows, copied out of the engine; equal snapshots do not cause a recomposition. */
private data class Hud(
    val score: Int,
    val distance: Int,
    val coins: Int,
    val lives: Int,
    val combo: Int,
    val shield: Boolean,
    val boostSeconds: Int,
    val answered: Int,
    val prompt: String,
    val options: List<String>,
    val questionNo: Int,
)

private fun KnowledgeRunEngine.hud(): Hud {
    val q = gate?.question
    return Hud(
        score = score,
        distance = distance.toInt(),
        coins = coins,
        lives = lives,
        combo = combo,
        shield = shield,
        boostSeconds = if (boostActive) kotlin.math.ceil(boostSecondsLeft).toInt() else 0,
        answered = answered,
        prompt = q?.prompt.orEmpty(),
        options = q?.options ?: emptyList(),
        questionNo = (gate?.index ?: answered) + 1,
    )
}

private data class RunToast(val id: Int, val title: String, val body: String?, val color: Color)

// ------------------------------------------------------------------------------------------------ screen

/**
 * One run of Knowledge Run: the lane runner itself. [questions] are the three-lane questions for this run; when the
 * run ends (out of lives, questions used up, or the player quits) [onRunEnded] is called exactly once.
 */
@Composable
fun KnowledgeRunGameScreen(
    questions: List<RunQuestion>,
    displayName: String,
    avatarId: String?,
    photoUrl: String?,
    level: Int,
    streakDays: Long,
    dailyGoal: Long,
    answeredBefore: Long,
    xpEarnedTodayQuarters: Long,
    onRunEnded: (RunResult) -> Unit,
) {
    val engine = remember(questions) { KnowledgeRunEngine(questions) }
    var frame by remember(engine) { mutableLongStateOf(0L) }
    var visLane by remember(engine) { mutableFloatStateOf(1f) }
    var flash by remember(engine) { mutableFloatStateOf(0f) }
    var hud by remember(engine) { mutableStateOf(engine.hud()) }
    var countdown by remember(engine) { mutableIntStateOf(3) }
    var paused by remember(engine) { mutableStateOf(false) }
    var showPauseDialog by remember(engine) { mutableStateOf(false) }
    var toast by remember(engine) { mutableStateOf<RunToast?>(null) }
    var toastCounter by remember(engine) { mutableIntStateOf(0) }
    var movedOnce by remember(engine) { mutableStateOf(false) }
    var finished by remember(engine) { mutableStateOf(false) }

    fun showToast(title: String, body: String?, color: Color) {
        toastCounter += 1
        toast = RunToast(toastCounter, title, body, color)
    }

    val mascot = ImageBitmap.imageResource(R.drawable.purpo_idle)

    fun finish() {
        if (finished) return
        finished = true
        onRunEnded(engine.result())
    }

    // Leaving the app (home button, a call, ...) must not let the runner keep running into walls.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, engine) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !engine.isOver && countdown == 0) {
                paused = true
                showPauseDialog = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = !finished) {
        paused = true
        showPauseDialog = true
    }

    // 3 - 2 - 1 before the first gate.
    LaunchedEffect(engine) {
        for (i in 3 downTo 1) {
            countdown = i
            SoundEffects.play(Sfx.TICK)
            delay(650)
        }
        countdown = 0
        SoundEffects.play(Sfx.GO)
    }

    // Toasts clear themselves.
    LaunchedEffect(toast?.id) {
        val current = toast ?: return@LaunchedEffect
        delay(if (current.body != null) 2800L else 1300L)
        if (toast?.id == current.id) toast = null
    }

    // The game loop: one pass per frame. It always animates the runner, but only advances the run while it is
    // neither paused nor counting down.
    LaunchedEffect(engine) {
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (!engine.isOver) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000.0).coerceIn(0.0, 0.05)
            last = now
            if (!paused && countdown == 0) {
                val coinsBefore = engine.coins
                val events = engine.tick(dt)
                if (engine.coins > coinsBefore) SoundEffects.play(Sfx.COIN)
                for (event in events) {
                    when (event) {
                        is RunEvent.GateAnswered -> {
                            SoundEffects.playAnswer(event.correct)
                            if (event.correct) {
                                val combo = if (event.combo >= 3) "  •  কম্বো ×${event.combo}" else ""
                                showToast("✔ সঠিক!  +${event.points}$combo", null, GoodColor)
                            } else if (event.shieldAbsorbed) {
                                showToast("🛡️ শিল্ড বাঁচাল! সঠিক: ${event.question.correctText}", event.question.explanation, InfoColor)
                            } else {
                                flash = 1f
                                showToast("✘ সঠিক উত্তর: ${event.question.correctText}", event.question.explanation, BadColor)
                            }
                        }
                        is RunEvent.ObstacleHit -> {
                            SoundEffects.play(Sfx.CRASH)
                            if (event.shieldAbsorbed) {
                                showToast("🛡️ শিল্ড বাধা আটকাল!", null, InfoColor)
                            } else {
                                flash = 1f
                                showToast("💥 বাধায় ধাক্কা! -১ ❤", null, BadColor)
                            }
                        }
                        is RunEvent.PowerUpTaken -> {
                            SoundEffects.play(Sfx.POWER)
                            if (event.type == RunItemType.SHIELD) showToast("🛡️ শিল্ড পেয়েছেন!", null, InfoColor)
                            else showToast("⚡ ২x বুস্ট চালু!", null, InfoColor)
                        }
                        is RunEvent.Ended -> SoundEffects.play(Sfx.OVER)
                    }
                }
            }
            visLane += (engine.lane - visLane) * min(1f, (dt * 16.0).toFloat())
            flash = max(0f, flash - (dt * 2.2).toFloat())
            frame += 1L
            hud = engine.hud()
        }
        // Let the last toast be seen for a moment, then hand over to the summary.
        delay(900)
        finish()
    }

    if (showPauseDialog) {
        AlertDialog(
            onDismissRequest = { },
            shape = RoundedCornerShape(24.dp),
            title = { Text("রান থামানো আছে") },
            text = { Text("চালিয়ে যাবেন, নাকি এখানেই রান শেষ করবেন? এখন পর্যন্ত অর্জিত XP আপনার প্রোফাইলে যোগ হবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        showPauseDialog = false
                        paused = false
                    },
                    modifier = Modifier.testTag("run_resume"),
                ) { Text("চালিয়ে যান") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPauseDialog = false
                        engine.quit()
                        finish()
                    },
                    modifier = Modifier.testTag("run_end"),
                ) { Text("রান শেষ করুন") }
            },
        )
    }

    val goalFraction = KnowledgeRunXp.goalFraction(answeredBefore + hud.answered, dailyGoal)
    val xpLeftQuarters = KnowledgeRunXp.remainingToday(xpEarnedTodayQuarters)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1B3A))
            .pointerInput(engine) {
                var dragSum = 0f
                val step = 40.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        if (!paused && countdown == 0) {
                            dragSum += amount
                            if (abs(dragSum) >= step) {
                                SoundEffects.play(Sfx.SWIPE)
                                engine.moveBy(if (dragSum > 0f) 1 else -1)
                                movedOnce = true
                                dragSum = 0f
                            }
                        }
                    },
                )
            }
            .pointerInput(engine) {
                detectTapGestures { offset ->
                    if (!paused && countdown == 0) {
                        val lane = (offset.x / (size.width / KnowledgeRunConfig.LANES.toFloat())).toInt()
                        engine.setLane(lane)
                        movedOnce = true
                    }
                }
            }
            .testTag("knowledge_run_game"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Reading `frame` makes the canvas redraw every frame.
            if (frame >= 0L) drawWorld(engine, visLane, flash, mascot)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            HudTop(
                hud = hud,
                level = level,
                streakDays = streakDays,
                goalFraction = goalFraction,
                displayName = displayName,
                avatarId = avatarId,
                photoUrl = photoUrl,
            )
            Spacer(Modifier.height(8.dp))
            QuestionPanel(hud = hud)
            Spacer(Modifier.height(6.dp))
            if (hud.combo >= 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    GlassPill(accent = Color(0xFFFFB020)) {
                        Text(
                            "🔥 কম্বো ×${hud.combo}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            toast?.let { t -> ToastCard(t) }
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                PowerBadge(
                    emoji = "🛡️",
                    label = if (hud.shield) "প্রস্তুত" else "শিল্ড",
                    active = hud.shield,
                    accent = Color(0xFF38BDF8),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!movedOnce && countdown == 0) {
                        GlassPill(accent = PanelBorder) {
                            Text(
                                "সোয়াইপ বা ট্যাপ করে লেন বেছে নিন!",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC102A56))
                            .border(1.5.dp, PanelBorder, CircleShape)
                            .clickable {
                                paused = true
                                showPauseDialog = true
                            }
                            .testTag("run_pause"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = "পজ", tint = Color.White)
                    }
                }
                PowerBadge(
                    emoji = "⚡",
                    label = if (hud.boostSeconds > 0) "২x · ${hud.boostSeconds}s" else "২x বুস্ট",
                    active = hud.boostSeconds > 0,
                    accent = Color(0xFFFFB020),
                )
            }
            if (xpLeftQuarters <= 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "আজকের গেম-XP সীমা শেষ — তবুও খেলা ও উত্তর গণনা হবে",
                    color = Color(0xFFFFD27A),
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (countdown > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = countdown.toString(),
                    color = Color.White,
                    fontSize = 88.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ HUD pieces

@Composable
private fun GlassPill(
    accent: Color = PanelBorder,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PanelDark)
            .border(1.2.dp, accent, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun HudTop(
    hud: Hud,
    level: Int,
    streakDays: Long,
    goalFraction: Float,
    displayName: String,
    avatarId: String?,
    photoUrl: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        // Player: avatar, level and the day streak.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(PanelDark)
                .border(1.2.dp, PanelBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AvatarImage(avatarId = avatarId, fallbackName = displayName, size = 32.dp, photoUrl = photoUrl)
            Column {
                Text("Lv. $level", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("🔥 $streakDays দিন", color = Color(0xFFFFD27A), fontSize = 11.sp)
            }
        }

        // Score, distance and the Daily Study Goal.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(128.dp)) {
            GlassPill {
                Text(
                    "SCORE: ${formatNumber(hud.score)}",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
            }
            Text("${hud.distance}m", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            LinearProgressIndicator(
                progress = { goalFraction },
                color = Color(0xFFFACC15),
                trackColor = Color(0x55FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
            )
            Text(
                "দৈনিক লক্ষ্য: ${(goalFraction * 100f).toInt()}%",
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }

        // Coins and hearts.
        Column(horizontalAlignment = Alignment.End) {
            GlassPill(accent = Color(0xFFFFB020)) {
                Text("🪙 ${formatNumber(hud.coins)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(4.dp))
            GlassPill(accent = Color(0xFFFB7185)) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(KnowledgeRunConfig.START_LIVES) { index ->
                        Text(if (index < hud.lives) "❤️" else "🖤", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionPanel(hud: Hud) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PanelDark)
                .border(1.5.dp, PanelBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = hud.prompt,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("run_question"),
            )
        }
        // The three answers, one above each lane.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (lane in 0 until KnowledgeRunConfig.LANES) {
                val text = hud.options.getOrNull(lane).orEmpty()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE60B1B3A))
                        .border(1.5.dp, LaneColors[lane], RoundedCornerShape(12.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(LaneColors[lane]),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(LaneLetters[lane], color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Text(
                        text = text,
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("run_option_$lane"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToastCard(toast: RunToast) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(toast.color.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("run_toast"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            toast.title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (toast.body != null) {
            Text(
                toast.body,
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PowerBadge(emoji: String, label: String, active: Boolean, accent: Color) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.35f) else PanelDark)
            .border(1.5.dp, if (active) accent else Color(0x66FFFFFF), RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 20.sp)
        Text(
            label,
            color = if (active) Color.White else Color(0xAAFFFFFF),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private fun formatNumber(value: Int): String = String.format(java.util.Locale.US, "%,d", value)

// ------------------------------------------------------------------------------------------------ drawing

/** Perspective: distances ahead of the runner (metres) become screen positions on a 3-lane road. */
private class Geo(val w: Float, val h: Float) {
    val cx = w / 2f
    val horizonY = h * 0.27f
    val playerY = h * 0.80f
    val roadHalf = w * 0.46f

    /** 1 at the runner, smaller the further away. */
    fun scale(z: Double): Float = (1.0 / (1.0 + z / 16.0)).toFloat()

    fun y(s: Float): Float = horizonY + (playerY - horizonY) * s
    fun half(s: Float): Float = roadHalf * s
    fun x(lane: Float, s: Float): Float = cx + (lane - 1f) * (roadHalf * 2f / 3f) * s
}

private const val NEAR_Z = -4.5

private fun DrawScope.drawWorld(engine: KnowledgeRunEngine, visLane: Float, flash: Float, mascot: ImageBitmap) {
    val g = Geo(size.width, size.height)
    val dist = engine.distance
    val boost = engine.boostActive

    // Sky and ground.
    drawRect(
        brush = Brush.verticalGradient(listOf(SkyTop, SkyHorizon), startY = 0f, endY = g.horizonY),
        size = Size(size.width, g.horizonY + 1f),
    )
    drawRect(
        brush = Brush.verticalGradient(listOf(GrassFar, GrassNear), startY = g.horizonY, endY = size.height),
        topLeft = Offset(0f, g.horizonY),
        size = Size(size.width, size.height - g.horizonY),
    )
    drawCircle(Color(0xFFFFE27A), size.width * 0.07f, Offset(size.width * 0.82f, g.horizonY * 0.3f))
    for (i in 0 until 3) {
        val x = ((i * 0.4f + engine.elapsedSeconds.toFloat() * 0.015f) % 1.2f - 0.1f) * size.width
        val y = g.horizonY * (0.25f + 0.17f * i)
        val r = size.width * 0.035f
        for (j in -1..1) drawCircle(Color(0xDDFFFFFF), r * (if (j == 0) 1.4f else 1f), Offset(x + j * r * 1.2f, y))
    }
    drawSkyline(g)

    // Road: alternating brick bands that scroll towards the runner.
    val band = 6.0
    val phase = dist % band
    val baseIdx = floor(dist / band).toInt()
    for (k in 13 downTo 0) {
        val zNear = max(k * band - phase, NEAR_Z)
        val zFar = k * band - phase + band
        if (zFar <= NEAR_Z) continue
        val sN = g.scale(zNear)
        val sF = g.scale(zFar)
        val path = Path().apply {
            moveTo(g.cx - g.half(sF), g.y(sF))
            lineTo(g.cx + g.half(sF), g.y(sF))
            lineTo(g.cx + g.half(sN), g.y(sN))
            lineTo(g.cx - g.half(sN), g.y(sN))
            close()
        }
        drawPath(path, if ((baseIdx + k) % 2 == 0) BrickA else BrickB)
        // Pavement strips on both sides.
        for (side in intArrayOf(-1, 1)) {
            val curb = Path().apply {
                moveTo(g.cx + side * g.half(sF), g.y(sF))
                lineTo(g.cx + side * g.half(sF) * 1.13f, g.y(sF))
                lineTo(g.cx + side * g.half(sN) * 1.13f, g.y(sN))
                lineTo(g.cx + side * g.half(sN), g.y(sN))
                close()
            }
            drawPath(curb, CurbColor)
        }
    }

    // Lane dividers (dashes).
    val dash = 4.0
    val dashPhase = dist % dash
    for (boundary in floatArrayOf(0.5f, 1.5f)) {
        for (k in 0..18) {
            val z0 = max(k * dash - dashPhase, NEAR_Z)
            val z1 = k * dash - dashPhase + 2.0
            if (z1 <= NEAR_Z) continue
            val s0 = g.scale(z0)
            val s1 = g.scale(z1)
            drawLine(
                color = Color(0xCCFFFFFF),
                start = Offset(g.x(boundary, s0), g.y(s0)),
                end = Offset(g.x(boundary, s1), g.y(s1)),
                strokeWidth = max(1f, 7f * s0),
            )
        }
    }

    drawScenery(g, dist)

    // The question gate is the farthest thing on the road; everything else is nearer.
    engine.gate?.let { gate -> drawGate(g, gate.distance - dist) }

    for (i in engine.items.indices.reversed()) {
        val item = engine.items[i]
        val z = item.distance - dist
        if (z > 80.0 || z < NEAR_Z) continue
        drawItem(g, item.type, item.lane, z, engine.elapsedSeconds)
    }

    drawRunner(g, mascot, visLane, engine.elapsedSeconds, engine.shield, boost)

    if (boost) {
        // Speed lines at the edges while 2x Boost is on.
        for (i in 0 until 10) {
            val side = if (i % 2 == 0) -1f else 1f
            val t = ((engine.elapsedSeconds * 2.2 + i * 0.37) % 1.0).toFloat()
            val x = g.cx + side * size.width * (0.30f + 0.2f * ((i * 7) % 5) / 5f)
            val y0 = size.height * (0.25f + 0.6f * t)
            drawLine(Color(0x66FFE08A), Offset(x, y0), Offset(x, y0 + size.height * 0.07f), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }
    if (flash > 0f) {
        drawRect(Color(0xFFEF4444).copy(alpha = flash * 0.38f), size = size)
    }
}

private fun DrawScope.drawSkyline(g: Geo) {
    // A low row of distant buildings on the horizon.
    val colors = listOf(Color(0xFF9DB8D6), Color(0xFFB3C7DE), Color(0xFF8FA9C9))
    var x = 0f
    var i = 0
    while (x < size.width) {
        val bw = size.width * (0.07f + 0.02f * (i % 3))
        val bh = g.horizonY * (0.16f + 0.07f * ((i * 5) % 4))
        drawRect(colors[i % 3], topLeft = Offset(x, g.horizonY - bh), size = Size(bw, bh + 1f))
        x += bw
        i += 1
    }
}

private fun DrawScope.drawScenery(g: Geo, dist: Double) {
    val spacing = 14.0
    val phase = dist % spacing
    val idx = floor(dist / spacing).toInt()
    for (k in 7 downTo 0) {
        val z = k * spacing - phase
        if (z < -4.0) continue
        val s = g.scale(z)
        val u = size.width * 0.11f * s
        val y = g.y(s)
        for (side in intArrayOf(-1, 1)) {
            val n = idx + k + (if (side > 0) 3 else 0)
            if (n % 3 != 1) {
                drawHouse(g.cx + side * g.roadHalf * 1.62f * s, y, u, side, n)
            } else {
                // A tree.
                val tx = g.cx + side * g.roadHalf * 1.34f * s
                drawRect(Color(0xFF7A4A21), topLeft = Offset(tx - u * 0.12f, y - u * 0.95f), size = Size(u * 0.24f, u * 0.95f))
                drawCircle(Color(0xFF2E8B3E), radius = u * 0.62f, center = Offset(tx, y - u * 1.35f))
                drawCircle(Color(0xFF3FA650), radius = u * 0.42f, center = Offset(tx - u * 0.18f, y - u * 1.5f))
            }
        }
    }
}

private fun DrawScope.drawGate(g: Geo, z: Double) {
    if (z > 85.0 || z < NEAR_Z) return
    val s = g.scale(z)
    val yb = g.y(s)
    val hh = size.height * 0.2f * s
    for (lane in 0 until KnowledgeRunConfig.LANES) {
        val left = g.x(lane - 0.5f, s)
        val right = g.x(lane + 0.5f, s)
        drawRect(LaneColors[lane].copy(alpha = 0.30f), topLeft = Offset(left, yb - hh), size = Size(right - left, hh))
        drawRect(
            LaneColors[lane],
            topLeft = Offset(left, yb - hh),
            size = Size(right - left, hh),
            style = Stroke(width = max(1.5f, 4f * s)),
        )
    }
    val postW = max(3f, 14f * s)
    drawRect(Color(0xFF1E3A8A), topLeft = Offset(g.x(-0.5f, s) - postW, yb - hh - postW), size = Size(postW, hh + postW))
    drawRect(Color(0xFF1E3A8A), topLeft = Offset(g.x(2.5f, s), yb - hh - postW), size = Size(postW, hh + postW))
    drawRect(
        Color(0xFF1E3A8A),
        topLeft = Offset(g.x(-0.5f, s) - postW, yb - hh - postW * 1.4f),
        size = Size(g.x(2.5f, s) - g.x(-0.5f, s) + postW * 2f, postW * 1.4f),
    )
    // A glowing line on the ground where the answer is locked in.
    drawLine(
        Color(0xAA6FE3FF),
        start = Offset(g.x(-0.5f, s), yb),
        end = Offset(g.x(2.5f, s), yb),
        strokeWidth = max(2f, 6f * s),
    )
}

private fun DrawScope.drawItem(g: Geo, type: RunItemType, lane: Int, z: Double, t: Double) {
    val s = g.scale(z)
    val cx = g.x(lane.toFloat(), s)
    val yb = g.y(s)
    when (type) {
        RunItemType.COIN -> {
            val r = size.width * 0.04f * s
            val squash = max(0.25f, abs(cos(t * 5.0 + z * 0.3)).toFloat())
            val c = Offset(cx, yb - r * 1.6f)
            drawOval(Color(0xFFF5B301), topLeft = Offset(c.x - r * squash, c.y - r), size = Size(r * 2f * squash, r * 2f))
            drawOval(
                Color(0xFFFFE27A),
                topLeft = Offset(c.x - r * squash * 0.62f, c.y - r * 0.62f),
                size = Size(r * 1.24f * squash, r * 1.24f),
            )
        }
        RunItemType.OBSTACLE -> {
            val w = size.width * 0.20f * s
            val h = size.height * 0.075f * s
            drawRect(Color(0xFFDC2626), topLeft = Offset(cx - w / 2f, yb - h), size = Size(w, h))
            for (i in 0 until 3) {
                drawRect(
                    Color.White,
                    topLeft = Offset(cx - w / 2f + w * (0.12f + 0.3f * i), yb - h),
                    size = Size(w * 0.14f, h),
                )
            }
            drawRect(Color(0xFF7F1D1D), topLeft = Offset(cx - w / 2f, yb - h), size = Size(w, h), style = Stroke(max(1f, 3f * s)))
            drawRect(Color(0xFF475569), topLeft = Offset(cx - w * 0.42f, yb - 0.1f), size = Size(w * 0.1f, h * 0.35f))
            drawRect(Color(0xFF475569), topLeft = Offset(cx + w * 0.32f, yb - 0.1f), size = Size(w * 0.1f, h * 0.35f))
        }
        RunItemType.SHIELD -> {
            val r = size.width * 0.06f * s
            val c = Offset(cx, yb - r * 1.7f + sin(t * 4.0).toFloat() * r * 0.15f)
            drawCircle(Color(0x6638BDF8), radius = r * 1.35f, center = c)
            drawCircle(Color(0xFF0EA5E9), radius = r, center = c)
            val a = r * 0.55f
            val p = Path().apply {
                moveTo(c.x - a, c.y - a * 0.8f)
                lineTo(c.x + a, c.y - a * 0.8f)
                lineTo(c.x + a, c.y + a * 0.1f)
                quadraticTo(c.x + a, c.y + a * 0.9f, c.x, c.y + a * 1.2f)
                quadraticTo(c.x - a, c.y + a * 0.9f, c.x - a, c.y + a * 0.1f)
                close()
            }
            drawPath(p, Color.White)
        }
        RunItemType.BOOST -> {
            val r = size.width * 0.06f * s
            val c = Offset(cx, yb - r * 1.7f + sin(t * 4.0 + 1.0).toFloat() * r * 0.15f)
            drawCircle(Color(0x66FFB020), radius = r * 1.35f, center = c)
            drawCircle(Color(0xFFF59E0B), radius = r, center = c)
            val a = r * 0.6f
            val bolt = Path().apply {
                moveTo(c.x + a * 0.15f, c.y - a)
                lineTo(c.x - a * 0.6f, c.y + a * 0.1f)
                lineTo(c.x - a * 0.05f, c.y + a * 0.1f)
                lineTo(c.x - a * 0.2f, c.y + a)
                lineTo(c.x + a * 0.6f, c.y - a * 0.15f)
                lineTo(c.x + a * 0.05f, c.y - a * 0.15f)
                close()
            }
            drawPath(bolt, Color.White)
        }
    }
}

/** Purpo, the app mascot, hopping along with little running feet. */
private fun DrawScope.drawRunner(g: Geo, mascot: ImageBitmap, visLane: Float, t: Double, shield: Boolean, boost: Boolean) {
    val u = size.height * 0.045f
    val x = g.x(visLane, 1f)
    val swing = sin(t * 14.0).toFloat()
    val hop = abs(swing) * u * 0.5f
    drawOval(Color(0x55000000), Offset(x - u * 1.3f, g.playerY - u * 0.2f), Size(u * 2.6f, u * 0.6f))
    for (side in intArrayOf(-1, 1)) {
        drawCircle(Color(0xFF6D4BD1), u * 0.38f, Offset(x + side * u * 0.6f, g.playerY - u * 0.2f - max(0f, side * swing) * u * 0.8f))
    }
    val h = u * 4.4f
    val w = h * mascot.width / mascot.height
    rotate(swing * 5f, Offset(x, g.playerY)) {
        drawImage(mascot, dstOffset = IntOffset((x - w / 2f).toInt(), (g.playerY - h - hop).toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
    }
    val c = Offset(x, g.playerY - h / 2f - hop)
    if (shield) {
        drawCircle(Color(0x3338BDF8), u * 3f, c)
        drawCircle(Color(0xCC38BDF8), u * 3f, c, style = Stroke(max(2f, u * 0.14f)))
    }
    if (boost) drawCircle(Color(0x99FFB020), u * (3.3f + 0.3f * swing), c, style = Stroke(max(2f, u * 0.2f)))
}

/** A roadside building with a side wall, windows, awning, door and a Bangla signboard. */
private fun DrawScope.drawHouse(bx: Float, y: Float, u: Float, side: Int, n: Int) {
    val kind = n % 5
    val wall = listOf(Color(0xFFE8B04B), Color(0xFFC8553D), Color(0xFF4F9DA6), Color(0xFFF2E3C6), Color(0xFF8E7CC3))[kind]
    val bw = u * 2.4f
    val bh = u * (3.2f + (n % 4) * 0.55f)
    val left = bx - bw / 2f
    val top = y - bh
    val edge = if (side < 0) left + bw else left
    val depth = -side * u * 0.55f
    drawPath(Path().apply {
        moveTo(edge, top); lineTo(edge + depth, top + u * 0.4f); lineTo(edge + depth, y - u * 0.2f); lineTo(edge, y); close()
    }, wall)
    drawRect(Color(0x55000000), Offset(minOf(edge, edge + depth), top + u * 0.4f), Size(abs(depth), bh - u * 0.6f))
    drawRect(wall, Offset(left, top), Size(bw, bh))
    drawRect(Color(0xFF5B3A29), Offset(left - u * 0.1f, top - u * 0.2f), Size(bw + u * 0.2f, u * 0.25f))
    var wy = top + u * 0.8f
    while (wy < y - u * 1.9f) {
        for (col in 0 until 3) {
            val o = Offset(left + bw * (0.1f + col * 0.3f), wy)
            drawRect(Color.White, o, Size(bw * 0.2f, u * 0.5f))
            drawRect(Color(0xFF5AA9E6), o + Offset(u * 0.04f, u * 0.04f), Size(bw * 0.2f - u * 0.08f, u * 0.42f))
        }
        wy += u * 0.8f
    }
    drawRect(Color(0xFF4A2C17), Offset(bx - u * 0.3f, y - u * 0.9f), Size(u * 0.6f, u * 0.9f))
    for (i in 0 until 6) {
        drawRect(if (i % 2 == 0) Color(0xFFDC2626) else Color.White, Offset(left + i * bw / 6f, y - u * 1.3f), Size(bw / 6f, u * 0.3f))
    }
    if (u > 6f) {
        drawRect(Color(0xFF1E3A8A), Offset(left + bw * 0.1f, top + u * 0.1f), Size(bw * 0.8f, u * 0.55f))
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = u * 0.4f
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.drawText(listOf("স্কুল", "লাইব্রেরি", "বইঘর", "কলেজ", "বিজ্ঞানাগার")[kind], bx, top + u * 0.52f, paint)
    }
}
