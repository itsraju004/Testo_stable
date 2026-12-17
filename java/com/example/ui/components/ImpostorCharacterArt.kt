package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ImpostorCharacter
import kotlinx.coroutines.delay

/** The drawable of each character (WebP in drawable-nodpi, so it is sharp on every screen density). */
@DrawableRes
fun ImpostorCharacter.drawableRes(): Int = when (this) {
    ImpostorCharacter.PURPLE_KING -> R.drawable.ch_purple_king
    ImpostorCharacter.GREEN_SPROUT -> R.drawable.ch_green_sprout
    ImpostorCharacter.BLUE_DJ -> R.drawable.ch_blue_dj
    ImpostorCharacter.PINK_HEART -> R.drawable.ch_pink_heart
    ImpostorCharacter.ANGEL_STAR -> R.drawable.ch_angel_star
    ImpostorCharacter.TEAL_SCHOLAR -> R.drawable.ch_teal_scholar
    ImpostorCharacter.ORANGE_WIZARD -> R.drawable.ch_orange_wizard
    ImpostorCharacter.SHADOW_NINJA -> R.drawable.ch_shadow_ninja
}

/** How a character reacts: the artwork is a still image, so feelings are shown with motion. */
enum class Reaction { IDLE, CHEER, HURT, SUSPECT }

/**
 * One character. IDLE breathes gently, CHEER hops, HURT shakes, SUSPECT leans in. [locked] greys it out and dims it
 * (for characters the student has not unlocked yet).
 */
@Composable
fun CharacterSprite(
    character: ImpostorCharacter,
    size: Dp,
    modifier: Modifier = Modifier,
    reaction: Reaction = Reaction.IDLE,
    locked: Boolean = false,
    phaseMillis: Int = 0,
) {
    val breathe = rememberInfiniteTransition(label = "breathe")
    val scale by breathe.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(tween(1500 + phaseMillis, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val hop = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(reaction) {
        when (reaction) {
            Reaction.CHEER -> {
                hop.snapTo(0f)
                hop.animateTo(-1f, tween(160))
                hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
            Reaction.HURT -> {
                repeat(3) {
                    shake.animateTo(1f, tween(55))
                    shake.animateTo(-1f, tween(55))
                }
                shake.animateTo(0f, tween(55))
            }
            else -> {
                hop.snapTo(0f)
                shake.snapTo(0f)
            }
        }
    }
    val lean = if (reaction == Reaction.SUSPECT) 5f else 0f
    val colorFilter = if (locked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    Image(
        painter = painterResource(character.drawableRes()),
        contentDescription = character.nameBn,
        contentScale = ContentScale.Fit,
        colorFilter = colorFilter,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = hop.value * size.toPx() * 0.16f
                translationX = shake.value * size.toPx() * 0.05f
                rotationZ = lean
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }
            .alpha(if (locked) 0.55f else 1f),
    )
}

/**
 * The opening splash of the game: the full-screen artwork fades in, holds, then calls [onDone]. Tapping skips it.
 * The artwork fills any screen size / density (Crop on a portrait image keeps the emblem centred).
 */
@Composable
fun ImpostorSplash(onDone: () -> Unit, holdMillis: Long = 2200L) {
    val fade = remember { Animatable(0f) }
    val pulse = rememberInfiniteTransition(label = "splash_pulse")
    val glow by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(450))
        delay(holdMillis)
        fade.animateTo(0f, tween(300))
        onDone()
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF05040F)).clickable(onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.splash_shhh),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = fade.value
                scaleX = glow
                scaleY = glow
            },
        )
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = 28.dp).alpha(fade.value),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "SPOT THE IMPOSTOR",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "ছোঁয়া দিয়ে এগিয়ে যাও",
                color = Color(0xB3FFFFFF),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}
