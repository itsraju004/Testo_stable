package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CommunityConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BadgeGreen = Color(0xFF118A64)
private val BadgeGreenLight = Color(0xFF17A076)
private val BadgeGreenDeep = Color(0xFF0C7352)
private val EmberLight = Color(0xFF6EE7B7)
private val EmberMid = Color(0xFF34D399)

/**
 * The one "Quiz Creator" badge used everywhere a profile / name / badge list is shown.
 *
 * Design: a green scalloped (flower-shaped) seal with a white light-bulb-and-check mark, and a few tiny green
 * embers that drift slowly upward from it. The motion is slow and low-contrast on purpose.
 *
 * @param compact true = just the seal (for next to a name); false = seal + "Quiz Creator" label on a soft green pill.
 */
@Composable
fun QuizCreatorBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    emblemSize: Dp = if (compact) 22.dp else 24.dp,
) {
    val description = CommunityConfig.BADGE_QUIZ_CREATOR
    if (compact) {
        CreatorSeal(size = emblemSize, modifier = modifier.semantics { contentDescription = description })
    } else {
        Surface(
            shape = RoundedCornerShape(50),
            color = BadgeGreen.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, BadgeGreen.copy(alpha = 0.45f)),
            modifier = modifier.semantics { contentDescription = description },
        ) {
            Row(
                modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CreatorSeal(size = emblemSize)
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkSurface()) EmberLight else BadgeGreenDeep,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.red < 0.5f

/** Green scalloped seal with a white bulb + check, breathing slowly, with green embers rising above it. */
@Composable
fun CreatorSeal(size: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "creator_seal")
    val rise by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "embers",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
        label = "breathe",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        // The seal sits in the lower part; the strip above it is where the embers rise.
        val sealSize = w * 0.82f
        val center = Offset(w / 2f, w - sealSize / 2f)

        // Embers first (behind the seal's top edge): 6 sparks, each on its own phase.
        for (i in 0 until 6) {
            val p = (rise + i / 6f) % 1f
            val sway = sin((p * 2.0 * PI + i * 1.9).toFloat()) * w * 0.07f
            val x = w * (0.22f + 0.112f * i) + sway
            val y = center.y - sealSize * 0.30f - p * (center.y - sealSize * 0.30f + w * 0.02f)
            val fadeIn = if (p < 0.12f) p / 0.12f else 1f
            val alpha = (1f - p) * fadeIn * 0.9f
            val r = (w * (0.045f - 0.022f * p)).coerceAtLeast(0.7f)
            drawCircle(
                color = (if (i % 2 == 0) EmberLight else EmberMid).copy(alpha = alpha),
                radius = r,
                center = Offset(x, y),
            )
        }

        scale(breathe, pivot = center) {
            drawSealBody(center, sealSize)
            drawBulbMark(center, sealSize)
        }
    }
}

/** 8-lobed scalloped blob: r(θ) = R · (0.90 + 0.10·cos 8θ). */
private fun DrawScope.drawSealBody(center: Offset, diameter: Float) {
    val radius = diameter / 2f
    val path = Path()
    val steps = 120
    for (i in 0..steps) {
        val t = (i.toFloat() / steps) * 2f * PI.toFloat()
        val r = radius * (0.90f + 0.10f * cos(8f * t))
        val x = center.x + r * cos(t)
        val y = center.y + r * sin(t)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path,
        Brush.linearGradient(
            colors = listOf(BadgeGreenLight, BadgeGreen, BadgeGreenDeep),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
    )
}

/** White light bulb (outline) with a check mark inside and a base line, as in the reference. */
private fun DrawScope.drawBulbMark(center: Offset, diameter: Float) {
    val d = diameter
    val left = center.x - d / 2f
    val top = center.y - d / 2f
    fun px(x: Float) = left + x * d
    fun py(y: Float) = top + y * d
    val stroke = Stroke(width = d * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val white = Color.White

    // Bulb: circle arc from lower-left, over the top, to lower-right.
    val bulbCx = 0.5f
    val bulbCy = 0.43f
    val bulbR = 0.22f
    drawArc(
        color = white,
        startAngle = 125f,
        sweepAngle = 290f,
        useCenter = false,
        topLeft = Offset(px(bulbCx - bulbR), py(bulbCy - bulbR)),
        size = Size(d * bulbR * 2f, d * bulbR * 2f),
        style = stroke,
    )
    // Neck.
    val neck = Path().apply {
        moveTo(px(0.385f), py(0.605f))
        lineTo(px(0.405f), py(0.675f))
        lineTo(px(0.595f), py(0.675f))
        lineTo(px(0.615f), py(0.605f))
    }
    drawPath(neck, white, style = stroke)
    // Base line.
    drawLine(white, Offset(px(0.43f), py(0.78f)), Offset(px(0.57f), py(0.78f)), strokeWidth = d * 0.075f, cap = StrokeCap.Round)
    // Check mark.
    val check = Path().apply {
        moveTo(px(0.415f), py(0.445f))
        lineTo(px(0.475f), py(0.505f))
        lineTo(px(0.59f), py(0.365f))
    }
    drawPath(check, white, style = stroke)
}
