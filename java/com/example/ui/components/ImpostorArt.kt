package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Hand-drawn (Canvas) art for "Spot the Impostor": no bitmap assets, so it stays sharp on every screen density,
 * costs no APK size and looks the same in light and dark mode (the game scene is always a dark space station).
 */
object StationPalette {
    val Deep = Color(0xFF070D1A)
    val Hull = Color(0xFF12203A)
    val HullLight = Color(0xFF1F3254)
    val Metal = Color(0xFF2B3F63)
    val Alert = Color(0xFFEF4444)
    val Gold = Color(0xFFF5B301)
    val Mint = Color(0xFF22C55E)
    val Ice = Color(0xFF7DD3FC)
    val Crew = listOf(Color(0xFF3B82F6), Color(0xFFF5B301), Color(0xFFEF4444), Color(0xFF22C55E))
}

// ------------------------------------------------------------------------------------------------ backdrop

/** The room behind the game: deep-space gradient, stars, two observation windows, ceiling lights, a perspective floor. */
@Composable
fun SpaceStationBackdrop(modifier: Modifier = Modifier.fillMaxSize()) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(StationPalette.Deep, StationPalette.Hull, Color(0xFF0E1830))))

        // Back wall panels
        val panelH = h * 0.16f
        var y = h * 0.04f
        var row = 0
        while (y < h * 0.74f) {
            drawLine(Color.White.copy(alpha = 0.035f), Offset(0f, y), Offset(w, y), 1.5f)
            val offset = if (row % 2 == 0) 0f else w * 0.09f
            var x = -offset
            while (x < w) {
                drawLine(Color.White.copy(alpha = 0.025f), Offset(x, y), Offset(x, y + panelH), 1f)
                x += w * 0.18f
            }
            y += panelH
            row++
        }

        // Observation windows (left and right) with their own star field
        val rnd = Random(11)
        listOf(w * 0.05f, w * 0.69f).forEach { left ->
            val ww = w * 0.26f
            val top = h * 0.12f
            val wh = h * 0.30f
            val corner = CornerRadius(18f, 18f)
            drawRoundRect(Color(0xFF0A1224), Offset(left - 8f, top - 8f), Size(ww + 16f, wh + 16f), corner)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF02040A), Color(0xFF0B1B3A))), Offset(left, top), Size(ww, wh), corner)
            repeat(26) {
                val sx = left + rnd.nextFloat() * ww
                val sy = top + rnd.nextFloat() * wh
                drawCircle(Color.White.copy(alpha = 0.25f + rnd.nextFloat() * 0.6f), 0.8f + rnd.nextFloat() * 1.6f, Offset(sx, sy))
            }
            // glass reflection
            val glare = Path().apply {
                moveTo(left + ww * 0.1f, top)
                lineTo(left + ww * 0.38f, top)
                lineTo(left + ww * 0.14f, top + wh)
                lineTo(left, top + wh)
                close()
            }
            clipRect(left, top, left + ww, top + wh) { drawPath(glare, Color.White.copy(alpha = 0.05f)) }
            drawRoundRect(StationPalette.Metal, Offset(left - 8f, top - 8f), Size(ww + 16f, wh + 16f), corner, style = Stroke(5f))
            drawLine(StationPalette.Metal, Offset(left + ww / 2, top), Offset(left + ww / 2, top + wh), 4f)
        }

        // Ceiling light strips
        listOf(0.22f, 0.5f, 0.78f).forEach { cx ->
            val lw = w * 0.2f
            val lx = w * cx - lw / 2
            drawRoundRect(Color(0xFFBFE8FF).copy(alpha = 0.16f), Offset(lx - 6f, 4f), Size(lw + 12f, 22f), CornerRadius(12f, 12f))
            drawRoundRect(Color(0xFFE6F6FF).copy(alpha = 0.55f), Offset(lx, 8f), Size(lw, 10f), CornerRadius(6f, 6f))
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFFBFE8FF).copy(alpha = 0.10f), Color.Transparent), startY = 20f, endY = h * 0.3f),
                topLeft = Offset(lx, 20f),
                size = Size(lw, h * 0.3f),
            )
        }

        // Perspective floor
        val horizon = h * 0.76f
        drawRect(Brush.verticalGradient(listOf(Color(0xFF16233F), Color(0xFF0B1426)), startY = horizon, endY = h), Offset(0f, horizon), Size(w, h - horizon))
        drawLine(StationPalette.Ice.copy(alpha = 0.25f), Offset(0f, horizon), Offset(w, horizon), 2f)
        for (i in -8..8) {
            drawLine(Color.White.copy(alpha = 0.05f), Offset(w / 2 + i * w * 0.05f, horizon), Offset(w / 2 + i * w * 0.35f, h), 1.2f)
        }
        var fy = horizon
        var step = (h - horizon) * 0.06f
        while (fy < h) {
            fy += step
            step *= 1.35f
            drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, fy), Offset(w, fy), 1.2f)
        }

        // Vignette
        drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                center = Offset(w / 2, h * 0.45f),
                radius = maxOf(w, h) * 0.75f,
            ),
        )
    }
}

// ------------------------------------------------------------------------------------------------ panels

/**
 * A brushed-metal station panel: gradient plate, fine horizontal grain, a top highlight, a glowing [accent] edge,
 * an inner bevel line and four rivets. Text on it should be light.
 */
fun Modifier.stationPanel(accent: Color, corner: Dp = 14.dp, lit: Boolean = false, dim: Boolean = false): Modifier =
    this
        .clip(RoundedCornerShape(corner))
        .drawBehind {
            val r = CornerRadius(corner.toPx(), corner.toPx())
            val top = if (dim) Color(0xFF1A2236) else if (lit) accent.copy(alpha = 0.38f).compositeOver(Color(0xFF1B2B49)) else Color(0xFF22355A)
            val bottom = if (dim) Color(0xFF111827) else if (lit) accent.copy(alpha = 0.22f).compositeOver(Color(0xFF0F1A31)) else Color(0xFF111D36)
            drawRoundRect(Brush.verticalGradient(listOf(top, bottom)), cornerRadius = r)

            // brushed grain
            val gap = 3.dp.toPx()
            var y = 0f
            var i = 0
            while (y < size.height) {
                drawLine(Color.White.copy(alpha = if (i % 4 == 0) 0.05f else 0.018f), Offset(0f, y), Offset(size.width, y), 1f)
                y += gap
                i++
            }
            // top sheen
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent), endY = size.height * 0.45f),
                cornerRadius = r,
            )
            // edges
            val edge = if (dim) Color(0xFF475569) else accent
            drawRoundRect(edge.copy(alpha = if (lit) 0.95f else 0.6f), cornerRadius = r, style = Stroke(2.dp.toPx()))
            val inset = 4.dp.toPx()
            drawRoundRect(
                Color.White.copy(alpha = 0.10f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius(r.x - 2f, r.y - 2f),
                style = Stroke(1.dp.toPx()),
            )
            // rivets
            val rv = 7.dp.toPx()
            listOf(
                Offset(rv, rv), Offset(size.width - rv, rv),
                Offset(rv, size.height - rv), Offset(size.width - rv, size.height - rv),
            ).forEach { c ->
                drawCircle(Color(0xFF060B16), 2.6.dp.toPx(), c)
                drawCircle(Color.White.copy(alpha = 0.28f), 1.1.dp.toPx(), c - Offset(0.7.dp.toPx(), 0.7.dp.toPx()))
            }
        }

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}

/** A yellow/black warning-tape strip for section dividers. */
@Composable
fun HazardStripe(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color(0xFF111111))
        val stripe = size.height * 1.4f
        var x = -size.height
        while (x < size.width) {
            val p = Path().apply {
                moveTo(x, size.height)
                lineTo(x + stripe, size.height)
                lineTo(x + stripe + size.height, 0f)
                lineTo(x + size.height, 0f)
                close()
            }
            drawPath(p, StationPalette.Gold)
            x += stripe * 2
        }
        drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * 0.7f), size = Size(size.width, size.height * 0.3f))
    }
}

// ------------------------------------------------------------------------------------------------ crewmate

enum class CrewMood { NORMAL, SUSPECT, CHEER, HURT }

/**
 * A small astronaut drawn with Canvas: backpack, suit, boots, glass helmet with a reflective visor and a chest
 * panel. [mortarboard] gives the "scholar" cap from the mockup. [mood] tints the visor glow and changes the eyes.
 */
@Composable
fun CrewmateFigure(
    suit: Color,
    modifier: Modifier = Modifier.size(64.dp),
    mood: CrewMood = CrewMood.NORMAL,
    mortarboard: Boolean = false,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val dark = suit.copy(red = suit.red * 0.62f, green = suit.green * 0.62f, blue = suit.blue * 0.62f)
        val light = suit.copy(
            red = suit.red + (1 - suit.red) * 0.35f,
            green = suit.green + (1 - suit.green) * 0.35f,
            blue = suit.blue + (1 - suit.blue) * 0.35f,
        )

        // ground shadow
        drawOval(Color.Black.copy(alpha = 0.35f), Offset(w * 0.18f, h * 0.9f), Size(w * 0.64f, h * 0.08f))

        // backpack
        drawRoundRect(dark, Offset(w * 0.08f, h * 0.46f), Size(w * 0.2f, h * 0.34f), CornerRadius(w * 0.07f))
        drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(w * 0.1f, h * 0.48f), Size(w * 0.05f, h * 0.3f), CornerRadius(w * 0.03f))

        // boots + legs
        drawRoundRect(dark, Offset(w * 0.3f, h * 0.72f), Size(w * 0.17f, h * 0.2f), CornerRadius(w * 0.06f))
        drawRoundRect(dark, Offset(w * 0.53f, h * 0.72f), Size(w * 0.17f, h * 0.2f), CornerRadius(w * 0.06f))
        drawRoundRect(Color(0xFF0F172A), Offset(w * 0.28f, h * 0.86f), Size(w * 0.21f, h * 0.07f), CornerRadius(w * 0.04f))
        drawRoundRect(Color(0xFF0F172A), Offset(w * 0.51f, h * 0.86f), Size(w * 0.21f, h * 0.07f), CornerRadius(w * 0.04f))

        // torso
        drawRoundRect(
            Brush.horizontalGradient(listOf(light, suit, dark), startX = w * 0.22f, endX = w * 0.78f),
            Offset(w * 0.22f, h * 0.44f),
            Size(w * 0.56f, h * 0.38f),
            CornerRadius(w * 0.17f),
        )
        // arms
        drawRoundRect(suit, Offset(w * 0.12f, h * 0.5f), Size(w * 0.13f, h * 0.24f), CornerRadius(w * 0.06f))
        drawRoundRect(dark, Offset(w * 0.75f, h * 0.5f), Size(w * 0.13f, h * 0.24f), CornerRadius(w * 0.06f))
        // belt + chest panel
        drawRect(Color.Black.copy(alpha = 0.28f), Offset(w * 0.23f, h * 0.68f), Size(w * 0.54f, h * 0.035f))
        drawRoundRect(Color(0xFF0F172A), Offset(w * 0.38f, h * 0.54f), Size(w * 0.24f, h * 0.1f), CornerRadius(w * 0.02f))
        listOf(StationPalette.Alert, StationPalette.Gold, StationPalette.Mint).forEachIndexed { i, c ->
            drawCircle(c, w * 0.018f, Offset(w * (0.43f + i * 0.07f), h * 0.59f))
        }

        // helmet
        val hc = Offset(w * 0.5f, h * 0.3f)
        val hr = w * 0.3f
        drawCircle(Brush.radialGradient(listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF94A3B8)), center = hc - Offset(hr * 0.3f, hr * 0.3f), radius = hr * 1.5f), hr, hc)
        drawCircle(Color.Black.copy(alpha = 0.25f), hr, hc, style = Stroke(w * 0.012f))
        // neck ring in suit colour
        drawRoundRect(suit, Offset(w * 0.34f, h * 0.5f), Size(w * 0.32f, h * 0.05f), CornerRadius(w * 0.025f))

        // visor
        val visorTint = when (mood) {
            CrewMood.SUSPECT -> Color(0xFF7F1D1D)
            CrewMood.CHEER -> Color(0xFF14532D)
            CrewMood.HURT -> Color(0xFF3F3F46)
            CrewMood.NORMAL -> Color(0xFF1E3A5F)
        }
        val vTop = Offset(w * 0.3f, h * 0.2f)
        val vSize = Size(w * 0.4f, h * 0.17f)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF020617), visorTint), startY = vTop.y, endY = vTop.y + vSize.height),
            vTop, vSize, CornerRadius(w * 0.09f),
        )
        // eyes
        val eyeY = vTop.y + vSize.height * 0.52f
        val eyeC = Color.White.copy(alpha = 0.92f)
        when (mood) {
            CrewMood.CHEER -> listOf(0.41f, 0.59f).forEach { ex ->
                drawArc(eyeC, 200f, 140f, false, Offset(w * ex - w * 0.03f, eyeY - w * 0.02f), Size(w * 0.06f, w * 0.06f), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
            }
            CrewMood.HURT -> listOf(0.41f, 0.59f).forEach { ex ->
                drawLine(eyeC, Offset(w * ex - w * 0.02f, eyeY - w * 0.02f), Offset(w * ex + w * 0.02f, eyeY + w * 0.02f), w * 0.012f, StrokeCap.Round)
                drawLine(eyeC, Offset(w * ex + w * 0.02f, eyeY - w * 0.02f), Offset(w * ex - w * 0.02f, eyeY + w * 0.02f), w * 0.012f, StrokeCap.Round)
            }
            else -> listOf(0.41f, 0.59f).forEach { ex ->
                drawOval(eyeC, Offset(w * ex - w * 0.018f, eyeY - w * 0.03f), Size(w * 0.036f, w * 0.06f))
            }
        }
        // visor glare
        val glare = Path().apply {
            moveTo(w * 0.34f, h * 0.215f)
            lineTo(w * 0.47f, h * 0.215f)
            lineTo(w * 0.40f, h * 0.30f)
            lineTo(w * 0.33f, h * 0.30f)
            close()
        }
        drawPath(glare, Color.White.copy(alpha = 0.22f))

        if (mortarboard) {
            val cap = Path().apply {
                moveTo(w * 0.5f, h * 0.0f)
                lineTo(w * 0.86f, h * 0.075f)
                lineTo(w * 0.5f, h * 0.15f)
                lineTo(w * 0.14f, h * 0.075f)
                close()
            }
            drawPath(cap, Color(0xFF111827))
            drawPath(cap, Color.White.copy(alpha = 0.12f), style = Stroke(w * 0.01f))
            drawRoundRect(Color(0xFF111827), Offset(w * 0.34f, h * 0.1f), Size(w * 0.32f, h * 0.07f), CornerRadius(w * 0.03f))
            drawLine(StationPalette.Gold, Offset(w * 0.84f, h * 0.08f), Offset(w * 0.86f, h * 0.2f), w * 0.012f, StrokeCap.Round)
            drawCircle(StationPalette.Gold, w * 0.022f, Offset(w * 0.86f, h * 0.21f))
        }
    }
}

/** A crewmate that gently floats up and down, for the briefing and waiting scenes. */
@Composable
fun FloatingCrewmate(suit: Color, size: Dp, phaseMillis: Int, mood: CrewMood = CrewMood.NORMAL, mortarboard: Boolean = false) {
    val t = rememberInfiniteTransition(label = "crew_float")
    val dy by t.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1400 + phaseMillis, easing = LinearEasing), RepeatMode.Reverse),
        label = "dy",
    )
    CrewmateFigure(
        suit = suit,
        mood = mood,
        mortarboard = mortarboard,
        modifier = Modifier.size(size).offset { IntOffset(0, dy.dp.roundToPx()) },
    )
}

// ------------------------------------------------------------------------------------------------ timer + button

/** Circular countdown: the arc shrinks and turns green -> amber -> red. */
@Composable
fun TimerRing(secondsLeft: Int, totalSeconds: Int, modifier: Modifier = Modifier.size(54.dp), label: String) {
    val frac = (secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    val color = when {
        secondsLeft <= 8 -> StationPalette.Alert
        secondsLeft <= 15 -> StationPalette.Gold
        else -> StationPalette.Mint
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.12f
            drawCircle(Color(0xFF0B1224), size.minDimension / 2)
            drawCircle(Color.White.copy(alpha = 0.10f), size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * frac,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawCircle(color.copy(alpha = 0.12f), size.minDimension / 2 - stroke * 1.4f)
        }
        androidx.compose.material3.Text(
            label,
            color = Color.White,
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp),
        )
    }
}

/** The big red "emergency meeting" style vote button: bevelled, glossy, and visibly pressed-in when disabled. */
@Composable
fun VoteButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val r = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                val top = if (enabled) Color(0xFFFF6B6B) else Color(0xFF475569)
                val bottom = if (enabled) Color(0xFFB91C1C) else Color(0xFF1E293B)
                drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(0f, 4.dp.toPx()), Size(size.width, size.height - 2.dp.toPx()), r)
                drawRoundRect(Brush.verticalGradient(listOf(top, bottom)), size = Size(size.width, size.height - 4.dp.toPx()), cornerRadius = r)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = if (enabled) 0.35f else 0.12f), Color.Transparent), endY = size.height * 0.5f),
                    size = Size(size.width, size.height - 4.dp.toPx()),
                    cornerRadius = r,
                )
                drawRoundRect(
                    if (enabled) Color(0xFFFFD1D1).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.15f),
                    size = Size(size.width, size.height - 4.dp.toPx()),
                    cornerRadius = r,
                    style = Stroke(1.5.dp.toPx()),
                )
            }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Text(
            text,
            color = if (enabled) Color.White else Color(0xFFCBD5E1),
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp),
        )
    }
}
