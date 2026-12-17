package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.Settings
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.audio.SoundEffects
import com.example.audio.Sfx
import com.example.model.CatAction
import com.example.model.CatTip
import com.example.model.PurpoReaction
import com.example.model.PurpoState
import com.example.model.toPurpoState
import com.example.ui.theme.LocalDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------------------------------------
// Artwork lookup
// ---------------------------------------------------------------------------------------------------------

/** One pose: a single still (frameMs = 0) or an animated clip played as a frame loop. */
private class PurpoArt(val ids: IntArray, val frameMs: Int = 0)

private val ArtWelcome = PurpoArt(PurpoFrames.WAVE, 180)
private val ArtHello = PurpoArt(PurpoFrames.HELLO)
private val ArtHappy = PurpoArt(PurpoFrames.IDLE)
private val ArtCheer = PurpoArt(PurpoFrames.JUMP, 180)
private val ArtCelebrate = PurpoArt(PurpoFrames.CELEBRATE, 90)
private val ArtDance = PurpoArt(PurpoFrames.DANCE, 180)
private val ArtStudy = PurpoArt(PurpoFrames.READ, 350)
private val ArtIdea = PurpoArt(PurpoFrames.IDEA)
private val ArtWin = PurpoArt(PurpoFrames.TROPHY)
private val ArtThumbs = PurpoArt(PurpoFrames.THUMBS)
private val ArtLove = PurpoArt(PurpoFrames.HEART)
private val ArtReward = PurpoArt(PurpoFrames.REWARD)
private val ArtSleep = PurpoArt(PurpoFrames.SLEEP)
private val ArtWorried = PurpoArt(PurpoFrames.SAD)
private val ArtCry = PurpoArt(PurpoFrames.CRY, 700)

private fun artFor(state: PurpoState): PurpoArt = when (state) {
    PurpoState.WELCOME -> ArtWelcome
    PurpoState.HELLO -> ArtHello
    PurpoState.HAPPY -> ArtHappy
    PurpoState.CHEER -> ArtCheer
    PurpoState.CELEBRATE -> ArtCelebrate
    PurpoState.DANCE -> ArtDance
    PurpoState.STUDY -> ArtStudy
    PurpoState.IDEA -> ArtIdea
    PurpoState.WIN -> ArtWin
    PurpoState.THUMBS_UP -> ArtThumbs
    PurpoState.LOVE -> ArtLove
    PurpoState.REWARD -> ArtReward
    PurpoState.SLEEP -> ArtSleep
    PurpoState.WORRIED -> ArtWorried
    PurpoState.CRY -> ArtCry
}

/** Decoded frames are shared by every Purpo on screen and kept in a small memory-bounded cache. */
private object PurpoBitmaps {
    private val cache = object : LruCache<Int, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    }

    fun peek(id: Int): Bitmap? = cache.get(id)

    fun load(context: Context, id: Int): Bitmap? {
        cache.get(id)?.let { return it }
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val decoded: Bitmap? = try {
            BitmapFactory.decodeResource(context.resources, id, opts)
        } catch (_: Throwable) {
            null
        }
        val bmp = decoded ?: return null
        cache.put(id, bmp)
        return bmp
    }
}

/** Respect the system "remove animations" setting: Purpo then shows a still pose. */
@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// The mascot
// ---------------------------------------------------------------------------------------------------------

/**
 * Purpo. Animated poses loop as a frame animation; still poses breathe gently. Works on light and dark
 * surfaces (transparent background; the ground shadow is drawn here and follows the theme).
 *
 * @param popIn   bounce in when first shown (nice for feedback and celebrations)
 * @param onClick makes Purpo tappable: it hops and plays a little "boop"
 */
@Composable
fun PurpoMascot(
    state: PurpoState,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    animate: Boolean = true,
    shadow: Boolean = true,
    popIn: Boolean = false,
    bounceTrigger: Int = 0,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val art = artFor(state)
    val reduced = rememberReducedMotion()

    val initial = remember(state) {
        val cached = art.ids.mapNotNull { PurpoBitmaps.peek(it)?.asImageBitmap() }
        if (cached.size == art.ids.size) cached else emptyList()
    }
    val frames by produceState(initialValue = initial, key1 = state) {
        if (value.isEmpty()) {
            value = withContext(Dispatchers.IO) {
                art.ids.mapNotNull { PurpoBitmaps.load(context, it)?.asImageBitmap() }
            }
        }
    }

    var index by remember(state) { mutableIntStateOf(0) }
    LaunchedEffect(frames, animate, reduced) {
        index = 0
        if (!animate || reduced || art.frameMs <= 0 || frames.size < 2) return@LaunchedEffect
        while (true) {
            delay(art.frameMs.toLong())
            index = (index + 1) % frames.size
        }
    }

    // Still poses: a slow "breathing" so Purpo never looks frozen.
    val still = art.frameMs <= 0
    val breathe = if (still && animate && !reduced) {
        val infinite = rememberInfiniteTransition(label = "purpoBreath")
        val v by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.028f,
            animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "purpoBreathScale",
        )
        v
    } else 1f

    val hop = remember { Animatable(0f) }
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger > 0 && !reduced) {
            hop.snapTo(-14f)
            hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    val pop = remember { Animatable(if (popIn && !reduced) 0.55f else 1f) }
    LaunchedEffect(Unit) {
        if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                SoundEffects.play(Sfx.PURPO)
                onClick()
            },
        )
    } else Modifier

    val dark = LocalDarkTheme.current
    val shadowColor = if (dark) Color.Black.copy(alpha = 0.42f) else Color(0xFF6D4CC4).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .graphicsLayer {
                translationY = hop.value * density
                scaleX = pop.value
                scaleY = pop.value * breathe
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .testTag("purpo_mascot"),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (shadow) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.52f)
                    .height(size * 0.07f)
                    .clip(CircleShape)
                    .background(shadowColor),
            )
        }
        val bmp: ImageBitmap? = frames.getOrNull(index.coerceAtLeast(0)) ?: frames.firstOrNull()
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = size * 0.025f),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Speech bubble + reusable layouts
// ---------------------------------------------------------------------------------------------------------

@Composable
fun PurpoBubble(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Surface(
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

/** Purpo on the left, a speech bubble on the right. Use it for short reactions inside existing cards. */
@Composable
fun PurpoSays(
    reaction: PurpoReaction,
    modifier: Modifier = Modifier,
    mascotSize: Dp = 72.dp,
    popIn: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("purpo_says"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PurpoMascot(state = reaction.state, size = mascotSize, popIn = popIn)
        PurpoBubble(
            text = reaction.message,
            modifier = Modifier.weight(1f),
            containerColor = containerColor,
            contentColor = contentColor,
        )
    }
}

/** Friendly empty state: Purpo above a title and a hint. */
@Composable
fun PurpoEmptyState(
    state: PurpoState,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    mascotSize: Dp = 112.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("purpo_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PurpoMascot(state = state, size = mascotSize)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Home coach (replaces the old cat card; the tips themselves still come from CatCoach)
// ---------------------------------------------------------------------------------------------------------

/**
 * Purpo with a speech bubble. Tap Purpo for the next tip; the bubble may offer a quick action
 * (e.g. "practise Physics"). [tips] is already ordered by [com.example.model.CatCoach.tips].
 */
@Composable
fun PurpoCoachCard(
    tips: List<CatTip>,
    onAction: (CatAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tips.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(0) }
    var bounce by remember { mutableIntStateOf(0) }
    val tip = tips[index.coerceIn(0, tips.lastIndex)]
    val scope = rememberCoroutineScope()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cat_coach_card"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PurpoMascot(
                state = tip.mood.toPurpoState(),
                size = 92.dp,
                bounceTrigger = bounce,
                contentDescription = "পার্পো",
                onClick = {
                    scope.launch {
                        index = (index + 1) % tips.size
                        bounce++
                    }
                },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Crossfade(targetState = tip, label = "purpoTip") { current ->
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val action = tip.action
                    if (action != null) {
                        TextButton(
                            onClick = { onAction(action) },
                            modifier = Modifier.testTag("cat_action_button"),
                        ) {
                            Text(tip.actionLabel ?: "চলো", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text(" ")
                    }
                    Text(
                        text = "ছুঁয়ে দেখো 💜",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// Achievement unlock
// ---------------------------------------------------------------------------------------------------------

/** Full celebration for newly unlocked badges. [titles] are the badge names (already in Bengali). */
@Composable
fun PurpoMilestoneDialog(
    titles: List<String>,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(Unit) { SoundEffects.play(Sfx.CORRECT) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.testTag("purpo_milestone_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PurpoMascot(state = PurpoState.CELEBRATE, size = 150.dp, popIn = true)
                Text(
                    text = "অভিনন্দন! 🎉",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (titles.size > 1) "তুমি নতুন ব্যাজ অর্জন করেছ" else "তুমি একটি নতুন ব্যাজ অর্জন করেছ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                titles.forEach { title ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "🏅 $title",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("purpo_milestone_ok"),
                ) {
                    Text("দারুণ!", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
