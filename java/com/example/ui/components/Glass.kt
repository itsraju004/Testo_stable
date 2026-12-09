package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassAccent
import com.example.ui.theme.GlassBase
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.GlassMint
import com.example.ui.theme.LocalDarkTheme

/** Very dark canvas with two soft colored glows. In light theme it is a plain background. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    if (!dark) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    Box(
        modifier
            .fillMaxSize()
            .background(GlassBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(GlassAccent.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(900f, 0f),
                    radius = 900f,
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(GlassMint.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(0f, 1800f),
                    radius = 900f,
                ),
            ),
    )
}

/** Translucent card: soft shadow, no border. Falls back to the normal surface in light theme. */
fun Modifier.glassSurface(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp), elevation: Dp = 10.dp): Modifier = this
    .shadow(elevation, shape, ambientColor = Color.Black, spotColor = Color.Black)
    .clip(shape)
    .background(GlassCardFill)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier = if (dark) modifier.glassSurface(shape) else modifier.clip(shape).background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}
