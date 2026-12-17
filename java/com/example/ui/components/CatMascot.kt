package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CatAction
import com.example.model.CatMood
import com.example.model.CatTip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val CatFur = Color(0xFFF59E0B)
private val CatFurDark = Color(0xFFD97706)
private val CatBelly = Color(0xFFFEF3C7)
private val CatInk = Color(0xFF1F2937)
private val CatPink = Color(0xFFF9A8D4)

/** Little things the cat does on its own every few seconds. Which ones depends on its mood. */
private enum class CatAct { WAVE, JUMP, STRETCH, LOOK, WASH, WIGGLE, NOD, SHAKE, DANCE }

private fun actsFor(mood: CatMood): List<CatAct> = when (mood) {
    CatMood.HAPPY -> listOf(CatAct.WAVE, CatAct.LOOK, CatAct.WASH, CatAct.NOD, CatAct.STRETCH)
    CatMood.EXCITED -> listOf(CatAct.JUMP, CatAct.WIGGLE, CatAct.DANCE, CatAct.WAVE)
    CatMood.THINKING -> listOf(CatAct.LOOK, CatAct.NOD, CatAct.SHAKE)
    CatMood.WORRIED -> listOf(CatAct.SHAKE, CatAct.LOOK)
    CatMood.SLEEPY -> listOf(CatAct.STRETCH, CatAct.NOD)
    CatMood.PROUD -> listOf(CatAct.STRETCH, CatAct.NOD, CatAct.JUMP)
    CatMood.SAD -> listOf(CatAct.SHAKE, CatAct.LOOK)
    CatMood.LOVE -> listOf(CatAct.WIGGLE, CatAct.WAVE, CatAct.NOD)
}

/** Everything the drawing code needs for the current frame. */
private class CatPose(
    val breathe: Float,
    val tailAngle: Float,
    val eyeOpen: Float,
    val headRot: Float = 0f,
    val lookX: Float = 0f,
    val pawUp: Float = 0f,     // 0 = paw down, 1 = raised
    val pawAngle: Float = 0f,  // degrees, swings the raised paw
    val pawLen: Float = 0.26f,
)

/**
 * A friendly cat drawn in code (no image asset). It blinks, breathes and wags its tail, and every few seconds
 * does something different (wave, hop, stretch, look around, wash, wiggle, nod, shake, dance). Its face and the
 * choice of actions follow [mood].
 */
@Composable
fun CatMascot(
    mood: CatMood,
    modifier: Modifier = Modifier,
    size: Dp = 92.dp,
    bounceTrigger: Int = 0,
    onClick: (() -> Unit)? = null,
) {
    val infinite = rememberInfiniteTransition(label = "cat")
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (mood == CatMood.SLEEPY) 2600 else 1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val tailMs = when (mood) {
        CatMood.EXCITED -> 420
        CatMood.LOVE, CatMood.PROUD -> 700
        CatMood.SAD, CatMood.SLEEPY -> 2200
        else -> 1100
    }
    val tail by infinite.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(tailMs, easing = LinearEasing), RepeatMode.Reverse),
        label = "tail",
    )
    // 1 = eyes open, 0 = closed. A quick blink every ~3.5 s.
    val blink by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 3500
                1f at 0
                1f at 3250
                0.05f at 3350
                1f at 3450
            },
        ),
        label = "blink",
    )

    val hop = remember { Animatable(0f) }        // vertical offset, dp (negative = up)
    val headRot = remember { Animatable(0f) }    // degrees
    val sway = remember { Animatable(0f) }       // whole-body rotation, degrees
    val stretchY = remember { Animatable(1f) }   // whole-body vertical scale
    val lookX = remember { Animatable(0f) }      // -1..1
    val pawUp = remember { Animatable(0f) }
    val pawAngle = remember { Animatable(0f) }
    val pawLen = remember { Animatable(0.26f) }

    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger > 0) {
            hop.snapTo(-18f)
            hop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }

    // Idle behaviour: wait a bit, do one action that suits the mood, settle, repeat.
    LaunchedEffect(mood) {
        val acts = actsFor(mood)
        var last: CatAct? = null
        delay(1200)
        while (true) {
            val act = acts.filter { it != last }.ifEmpty { acts }.random()
            last = act
            when (act) {
                CatAct.WAVE -> {
                    pawLen.snapTo(0.26f)
                    pawUp.animateTo(1f, tween(250))
                    repeat(3) {
                        pawAngle.animateTo(20f, tween(180))
                        pawAngle.animateTo(-10f, tween(180))
                    }
                    pawAngle.animateTo(0f, tween(120))
                    pawUp.animateTo(0f, tween(250))
                }
                CatAct.JUMP -> repeat(2) {
                    hop.animateTo(-16f, tween(220, easing = LinearEasing))
                    hop.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                    delay(120)
                }
                CatAct.STRETCH -> {
                    stretchY.animateTo(1.10f, tween(600))
                    delay(500)
                    stretchY.animateTo(0.95f, tween(250))
                    stretchY.animateTo(1f, tween(300))
                }
                CatAct.LOOK -> {
                    lookX.animateTo(-1f, tween(350))
                    headRot.animateTo(-8f, tween(300))
                    delay(500)
                    lookX.animateTo(1f, tween(600))
                    headRot.animateTo(8f, tween(600))
                    delay(500)
                    lookX.animateTo(0f, tween(300))
                    headRot.animateTo(0f, tween(300))
                }
                CatAct.WASH -> {
                    pawLen.snapTo(0.17f)
                    pawAngle.snapTo(-38f)
                    pawUp.animateTo(1f, tween(300))
                    repeat(4) {
                        pawAngle.animateTo(-28f, tween(160))
                        pawAngle.animateTo(-44f, tween(160))
                    }
                    pawUp.animateTo(0f, tween(300))
                    pawAngle.snapTo(0f)
                    pawLen.snapTo(0.26f)
                }
                CatAct.WIGGLE -> repeat(4) {
                    sway.animateTo(7f, tween(140))
                    sway.animateTo(-7f, tween(140))
                }.also { sway.animateTo(0f, tween(120)) }
                CatAct.NOD -> repeat(2) {
                    hop.animateTo(2.5f, tween(260))
                    hop.animateTo(0f, tween(260))
                }
                CatAct.SHAKE -> {
                    repeat(3) {
                        headRot.animateTo(9f, tween(130))
                        headRot.animateTo(-9f, tween(130))
                    }
                    headRot.animateTo(0f, tween(130))
                }
                CatAct.DANCE -> repeat(3) {
                    sway.animateTo(9f, tween(170))
                    hop.animateTo(-8f, tween(170))
                    sway.animateTo(-9f, tween(170))
                    hop.animateTo(0f, tween(170))
                }.also { sway.animateTo(0f, tween(120)) }
            }
            delay(Random.nextLong(2200, 4800))
        }
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                com.example.audio.SoundEffects.play(com.example.audio.Sfx.MEOW)
                onClick()
            },
        )
    } else Modifier

    Canvas(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .graphicsLayer {
                translationY = hop.value * density
                rotationZ = sway.value
                scaleY = stretchY.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .testTag("cat_mascot"),
    ) {
        drawCat(
            mood = mood,
            pose = CatPose(
                breathe = breathe,
                tailAngle = tail,
                eyeOpen = if (mood == CatMood.SLEEPY) 0f else blink,
                headRot = headRot.value,
                lookX = lookX.value,
                pawUp = pawUp.value,
                pawAngle = pawAngle.value,
                pawLen = pawLen.value,
            ),
        )
    }
}

private fun DrawScope.drawHeart(center: Offset, r: Float, color: Color) {
    drawCircle(color, r * 0.55f, Offset(center.x - r * 0.5f, center.y - r * 0.2f))
    drawCircle(color, r * 0.55f, Offset(center.x + r * 0.5f, center.y - r * 0.2f))
    val tri = Path().apply {
        moveTo(center.x - r * 1.02f, center.y - r * 0.05f)
        lineTo(center.x + r * 1.02f, center.y - r * 0.05f)
        lineTo(center.x, center.y + r * 1.15f)
        close()
    }
    drawPath(tri, color)
}

private fun DrawScope.drawStar(center: Offset, r: Float, color: Color) {
    val path = Path()
    for (i in 0 until 8) {
        val rr = if (i % 2 == 0) r else r * 0.4f
        val ang = Math.PI / 4 * i - Math.PI / 2
        val x = center.x + (rr * cos(ang)).toFloat()
        val y = center.y + (rr * sin(ang)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawZ(topLeft: Offset, w: Float, color: Color) {
    val z = Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(topLeft.x + w, topLeft.y)
        lineTo(topLeft.x, topLeft.y + w)
        lineTo(topLeft.x + w, topLeft.y + w)
    }
    drawPath(z, color, style = Stroke(width = w * 0.22f, cap = StrokeCap.Round))
}

private fun DrawScope.drawCat(mood: CatMood, pose: CatPose) {
    val s = size.minDimension
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    val breathe = pose.breathe
    val eyeOpen = pose.eyeOpen

    // Tail (behind the body)
    val tailPath = Path().apply {
        moveTo(0.70f * s, 0.80f * s)
        cubicTo(0.98f * s, 0.78f * s, 0.98f * s, 0.46f * s, 0.84f * s, 0.42f * s)
    }
    // A sad / sleepy cat lets its tail hang lower.
    val tailBase = if (mood == CatMood.SAD || mood == CatMood.SLEEPY) 18f else 0f
    rotate(pose.tailAngle * (if (tailBase > 0f) 0.4f else 1f) + tailBase, o(0.70f, 0.80f)) {
        drawPath(tailPath, CatFurDark, style = Stroke(width = 0.10f * s, cap = StrokeCap.Round))
    }

    // Body
    val bodyShift = breathe * 0.012f * s
    drawOval(CatFur, topLeft = o(0.22f, 0.56f).copy(y = 0.56f * s - bodyShift), size = Size(0.56f * s, 0.40f * s + bodyShift))
    drawOval(CatBelly, topLeft = o(0.34f, 0.70f), size = Size(0.32f * s, 0.24f * s))
    // Paws
    drawCircle(CatBelly, 0.065f * s, o(0.37f, 0.95f))
    drawCircle(CatBelly, 0.065f * s, o(0.63f, 0.95f))

    // Raised paw (wave / wash)
    if (pose.pawUp > 0.01f) {
        val shoulder = o(0.68f, 0.74f)
        val a = Math.toRadians((28f + pose.pawAngle).toDouble())
        val len = pose.pawLen * s * pose.pawUp
        val end = Offset(shoulder.x + (len * sin(a)).toFloat(), shoulder.y - (len * cos(a)).toFloat())
        drawLine(CatFur, shoulder, end, 0.095f * s, StrokeCap.Round)
        drawCircle(CatBelly, 0.06f * s, end)
    }

    // Head (ears, face) tilts and turns as one piece
    rotate(pose.headRot, o(0.5f, 0.74f)) {
        // Ears: droop when sad / worried
        val droop = if (mood == CatMood.SAD || mood == CatMood.WORRIED) 0.035f else 0f
        val leftEar = Path().apply {
            moveTo(0.20f * s, 0.34f * s); lineTo((0.24f - droop) * s, (0.07f + droop * 2) * s); lineTo(0.44f * s, 0.22f * s); close()
        }
        val rightEar = Path().apply {
            moveTo(0.80f * s, 0.34f * s); lineTo((0.76f + droop) * s, (0.07f + droop * 2) * s); lineTo(0.56f * s, 0.22f * s); close()
        }
        drawPath(leftEar, CatFur)
        drawPath(rightEar, CatFur)
        val leftInner = Path().apply {
            moveTo(0.25f * s, 0.29f * s); lineTo(0.27f * s, 0.15f * s); lineTo(0.38f * s, 0.24f * s); close()
        }
        val rightInner = Path().apply {
            moveTo(0.75f * s, 0.29f * s); lineTo(0.73f * s, 0.15f * s); lineTo(0.62f * s, 0.24f * s); close()
        }
        drawPath(leftInner, CatPink)
        drawPath(rightInner, CatPink)

        drawOval(CatFur, topLeft = o(0.16f, 0.18f), size = Size(0.68f * s, 0.58f * s))
        val sw = 0.022f * s
        drawLine(CatFurDark, o(0.50f, 0.19f), o(0.50f, 0.27f), sw, StrokeCap.Round)
        drawLine(CatFurDark, o(0.43f, 0.20f), o(0.44f, 0.26f), sw, StrokeCap.Round)
        drawLine(CatFurDark, o(0.57f, 0.20f), o(0.56f, 0.26f), sw, StrokeCap.Round)

        // Cheeks (rosier when in love / proud)
        val blush = if (mood == CatMood.LOVE || mood == CatMood.PROUD) 1f else 0.7f
        val cheekR = if (mood == CatMood.LOVE) 0.058f else 0.045f
        drawCircle(CatPink.copy(alpha = blush), cheekR * s, o(0.26f, 0.60f))
        drawCircle(CatPink.copy(alpha = blush), cheekR * s, o(0.74f, 0.60f))

        // Eyes
        val eyeY = 0.47f
        val look = pose.lookX * 0.025f * s
        val leftEye = o(0.36f, eyeY).let { Offset(it.x + look, it.y) }
        val rightEye = o(0.64f, eyeY).let { Offset(it.x + look, it.y) }
        val lw = 0.025f * s
        when {
            mood == CatMood.LOVE -> {
                val pulse = 1f + 0.12f * breathe
                drawHeart(leftEye, 0.055f * s * pulse, Color(0xFFEF4444))
                drawHeart(rightEye, 0.055f * s * pulse, Color(0xFFEF4444))
            }
            mood == CatMood.PROUD -> {
                // happy closed eyes: ^ ^
                for (e in listOf(leftEye, rightEye)) {
                    val arc = Path().apply {
                        moveTo(e.x - 0.05f * s, e.y + 0.02f * s)
                        quadraticBezierTo(e.x, e.y - 0.05f * s, e.x + 0.05f * s, e.y + 0.02f * s)
                    }
                    drawPath(arc, CatInk, style = Stroke(width = lw, cap = StrokeCap.Round))
                }
            }
            eyeOpen < 0.25f -> {
                // closed (blink / sleepy)
                if (mood == CatMood.SLEEPY) {
                    for (e in listOf(leftEye, rightEye)) {
                        val arc = Path().apply {
                            moveTo(e.x - 0.045f * s, e.y - 0.01f * s)
                            quadraticBezierTo(e.x, e.y + 0.035f * s, e.x + 0.045f * s, e.y - 0.01f * s)
                        }
                        drawPath(arc, CatInk, style = Stroke(width = lw, cap = StrokeCap.Round))
                    }
                } else {
                    drawLine(CatInk, leftEye.copy(x = leftEye.x - 0.045f * s), leftEye.copy(x = leftEye.x + 0.045f * s), lw, StrokeCap.Round)
                    drawLine(CatInk, rightEye.copy(x = rightEye.x - 0.045f * s), rightEye.copy(x = rightEye.x + 0.045f * s), lw, StrokeCap.Round)
                }
            }
            else -> {
                val big = if (mood == CatMood.EXCITED || mood == CatMood.WORRIED) 1.2f else 1f
                val rx = 0.050f * s * big
                val ry = 0.062f * s * big * eyeOpen * (if (mood == CatMood.SAD) 0.85f else 1f)
                drawOval(CatInk, topLeft = Offset(leftEye.x - rx, leftEye.y - ry), size = Size(rx * 2, ry * 2))
                drawOval(CatInk, topLeft = Offset(rightEye.x - rx, rightEye.y - ry), size = Size(rx * 2, ry * 2))
                drawCircle(Color.White, 0.016f * s * big, Offset(leftEye.x + 0.015f * s, leftEye.y - 0.02f * s))
                drawCircle(Color.White, 0.016f * s * big, Offset(rightEye.x + 0.015f * s, rightEye.y - 0.02f * s))
                if (mood == CatMood.EXCITED) {
                    drawCircle(Color.White, 0.009f * s, Offset(leftEye.x - 0.02f * s, leftEye.y + 0.02f * s))
                    drawCircle(Color.White, 0.009f * s, Offset(rightEye.x - 0.02f * s, rightEye.y + 0.02f * s))
                }
            }
        }

        // Brows
        val brow = 0.02f * s
        when (mood) {
            CatMood.WORRIED -> {
                drawLine(CatInk, o(0.30f, 0.37f), o(0.42f, 0.34f), brow, StrokeCap.Round)
                drawLine(CatInk, o(0.70f, 0.37f), o(0.58f, 0.34f), brow, StrokeCap.Round)
            }
            CatMood.SAD -> {
                drawLine(CatInk, o(0.29f, 0.36f), o(0.43f, 0.32f), brow, StrokeCap.Round)
                drawLine(CatInk, o(0.71f, 0.36f), o(0.57f, 0.32f), brow, StrokeCap.Round)
            }
            CatMood.THINKING -> {
                drawLine(CatInk, o(0.58f, 0.34f), o(0.70f, 0.31f), brow, StrokeCap.Round)
            }
            CatMood.EXCITED -> {
                drawLine(CatInk, o(0.30f, 0.33f), o(0.42f, 0.32f), brow, StrokeCap.Round)
                drawLine(CatInk, o(0.70f, 0.33f), o(0.58f, 0.32f), brow, StrokeCap.Round)
            }
            else -> Unit
        }

        // Nose
        val nose = Path().apply {
            moveTo(0.46f * s, 0.55f * s); lineTo(0.54f * s, 0.55f * s); lineTo(0.50f * s, 0.595f * s); close()
        }
        drawPath(nose, CatPink)

        // Mouth
        val mouth = Path()
        when (mood) {
            CatMood.EXCITED -> {
                mouth.moveTo(0.40f * s, 0.62f * s)
                mouth.quadraticBezierTo(0.50f * s, 0.74f * s, 0.60f * s, 0.62f * s)
                mouth.close()
                drawPath(mouth, CatInk)
                drawOval(CatPink, topLeft = o(0.45f, 0.67f), size = Size(0.10f * s, 0.045f * s))
            }
            CatMood.PROUD -> {
                mouth.moveTo(0.41f * s, 0.63f * s)
                mouth.quadraticBezierTo(0.50f * s, 0.73f * s, 0.59f * s, 0.63f * s)
                drawPath(mouth, CatInk, style = Stroke(width = 0.02f * s, cap = StrokeCap.Round))
            }
            CatMood.WORRIED, CatMood.SAD -> {
                mouth.moveTo(0.44f * s, 0.68f * s)
                mouth.quadraticBezierTo(0.50f * s, 0.62f * s, 0.56f * s, 0.68f * s)
                drawPath(mouth, CatInk, style = Stroke(width = 0.018f * s, cap = StrokeCap.Round))
            }
            CatMood.SLEEPY -> {
                drawOval(CatInk, topLeft = o(0.47f, 0.64f), size = Size(0.06f * s, 0.05f * s * (0.6f + breathe * 0.6f)))
            }
            else -> {
                mouth.moveTo(0.50f * s, 0.595f * s)
                mouth.lineTo(0.50f * s, 0.63f * s)
                mouth.moveTo(0.42f * s, 0.64f * s)
                mouth.quadraticBezierTo(0.50f * s, 0.70f * s, 0.50f * s, 0.63f * s)
                mouth.quadraticBezierTo(0.50f * s, 0.70f * s, 0.58f * s, 0.64f * s)
                drawPath(mouth, CatInk, style = Stroke(width = 0.018f * s, cap = StrokeCap.Round))
            }
        }

        // Whiskers
        val w = 0.012f * s
        drawLine(CatInk.copy(alpha = 0.55f), o(0.28f, 0.58f), o(0.10f, 0.55f), w, StrokeCap.Round)
        drawLine(CatInk.copy(alpha = 0.55f), o(0.28f, 0.62f), o(0.10f, 0.64f), w, StrokeCap.Round)
        drawLine(CatInk.copy(alpha = 0.55f), o(0.72f, 0.58f), o(0.90f, 0.55f), w, StrokeCap.Round)
        drawLine(CatInk.copy(alpha = 0.55f), o(0.72f, 0.62f), o(0.90f, 0.64f), w, StrokeCap.Round)

        // Mood extras
        when (mood) {
            CatMood.SAD -> {
                // a tear that slowly slides down the cheek
                val ty = (0.52f + 0.10f * breathe) * s
                drawOval(Color(0xFF60A5FA), topLeft = Offset(0.30f * s, ty), size = Size(0.03f * s, 0.045f * s))
            }
            CatMood.WORRIED -> {
                drawOval(Color(0xFF93C5FD), topLeft = o(0.76f, 0.26f), size = Size(0.035f * s, 0.055f * s))
            }
            CatMood.EXCITED -> {
                drawStar(o(0.12f, 0.20f + 0.02f * breathe), 0.05f * s, Color(0xFFFBBF24))
                drawStar(o(0.90f, 0.14f - 0.02f * breathe), 0.04f * s, Color(0xFFFBBF24))
            }
            CatMood.THINKING -> {
                drawCircle(Color(0xFF94A3B8), 0.012f * s, o(0.84f, 0.20f))
                drawCircle(Color(0xFF94A3B8), 0.018f * s, o(0.88f, 0.13f))
                drawCircle(Color(0xFF94A3B8), 0.026f * s, o(0.93f, 0.04f))
            }
            else -> Unit
        }
    }

    // Floating "z z" while sleepy
    if (mood == CatMood.SLEEPY) {
        val rise = breathe * 0.05f
        drawZ(o(0.80f, 0.20f - rise), 0.07f * s, Color(0xFF64748B))
        drawZ(o(0.88f, 0.08f - rise), 0.05f * s, Color(0xFF94A3B8))
    }
    // Floating hearts while in love
    if (mood == CatMood.LOVE) {
        drawHeart(o(0.88f, 0.16f - breathe * 0.05f), 0.035f * s, Color(0xFFF472B6))
    }
}

/**
 * The cat with a speech bubble. Tap the cat for the next tip; the bubble may offer a quick action
 * (e.g. "practise Physics"). [tips] is already ordered by [com.example.model.CatCoach.tips].
 */
@Composable
fun CatCoachCard(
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
            CatMascot(
                mood = tip.mood,
                size = 88.dp,
                bounceTrigger = bounce,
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
                    Crossfade(targetState = tip, label = "catTip") { current ->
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
                        text = "ছুঁয়ে দেখো 🐾",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
