package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Premium "ice crystal" streak-freeze icon: a faceted gem with a blue gradient, a glossy highlight and a fine
 * snowflake in the middle. [active] = false draws the same shape in muted tones (a used / empty freeze).
 */
@Composable
fun FreezeIcon(
    size: Dp,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    mutedColor: Color = Color(0xFF9AA5B1),
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val c = Offset(w / 2f, w / 2f)
        val r = w * 0.48f

        // Hexagon (pointy top) = the crystal body.
        val hex = Path().apply {
            for (i in 0 until 6) {
                val a = (-90.0 + 60.0 * i) * PI / 180.0
                val x = c.x + r * cos(a).toFloat()
                val y = c.y + r * sin(a).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        val top = if (active) Color(0xFF8BE0FF) else mutedColor.copy(alpha = 0.55f)
        val mid = if (active) Color(0xFF38A8F5) else mutedColor.copy(alpha = 0.75f)
        val bottom = if (active) Color(0xFF2358D8) else mutedColor
        drawPath(hex, Brush.verticalGradient(listOf(top, mid, bottom)))
        drawPath(
            hex,
            color = if (active) Color(0xFFD6F3FF) else mutedColor.copy(alpha = 0.9f),
            style = Stroke(width = w * 0.045f),
        )

        // Glossy facet on the upper-left.
        val gloss = Path().apply {
            moveTo(c.x, c.y - r)
            lineTo(c.x - r * 0.866f, c.y - r * 0.5f)
            lineTo(c.x - r * 0.866f * 0.35f, c.y + r * 0.05f)
            lineTo(c.x, c.y - r * 0.15f)
            close()
        }
        drawPath(gloss, Color.White.copy(alpha = if (active) 0.38f else 0.22f))

        // Snowflake: three crossing strokes with tiny tips.
        val flake = if (active) Color.White else Color.White.copy(alpha = 0.8f)
        val arm = r * 0.58f
        val stroke = w * 0.055f
        for (k in 0 until 3) {
            val a = (90.0 + 60.0 * k) * PI / 180.0
            val dx = (arm * cos(a)).toFloat()
            val dy = (arm * sin(a)).toFloat()
            drawLine(flake, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = stroke, cap = StrokeCap.Round)
            for (sign in listOf(-1f, 1f)) {
                // Two tiny side branches near the tip of each arm.
                val dir = if (sign > 0f) a else a + PI
                val mx = c.x + sign * dx * 0.68f
                val my = c.y + sign * dy * 0.68f
                val len = arm * 0.3f
                for (side in listOf(-1.0, 1.0)) {
                    val ang = dir + side * 50.0 * PI / 180.0
                    drawLine(
                        flake,
                        Offset(mx, my),
                        Offset(mx + len * cos(ang).toFloat(), my + len * sin(ang).toFloat()),
                        strokeWidth = stroke * 0.6f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        drawCircle(flake, radius = w * 0.04f, center = c)
    }
}
