package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.TestoCrimson

enum class AvatarStyle { CARTOON, ANIME }

enum class HairStyle { SHORT, SPIKY, SIDE_PART, LONG, BOB, PONYTAIL, BUN, CURLY, HIJAB, CAP }

enum class AvatarAccessory { NONE, GLASSES, HEADBAND, GRAD_CAP }

data class AvatarSpec(
    val id: String,
    val style: AvatarStyle,
    val background: Color,
    val skin: Color,
    val hair: Color,
    val outfit: Color,
    val hairStyle: HairStyle,
    val accessory: AvatarAccessory = AvatarAccessory.NONE,
    val eye: Color = Color(0xFF1F2937),
    val accent: Color = Color(0xFFD91E2A),
)

/**
 * All avatars are original characters drawn in code (no copyrighted anime / cartoon characters),
 * so they can safely be shipped in the Play Store.
 */
object AvatarCatalog {
    private val skinLight = Color(0xFFFFDBB4)
    private val skinWarm = Color(0xFFF1C27D)
    private val skinMedium = Color(0xFFE0AC69)
    private val skinTan = Color(0xFFC68642)
    private val skinDeep = Color(0xFF8D5524)
    private val skinPale = Color(0xFFFFE6D8)

    private val black = Color(0xFF1F2937)
    private val darkBrown = Color(0xFF4B2E1E)
    private val brown = Color(0xFF7C4A21)

    val cartoon: List<AvatarSpec> = listOf(
        AvatarSpec("toon_01", AvatarStyle.CARTOON, Color(0xFFDBEAFE), skinMedium, black, Color(0xFF2563EB), HairStyle.SHORT),
        AvatarSpec("toon_02", AvatarStyle.CARTOON, Color(0xFFFEE2E2), skinWarm, darkBrown, Color(0xFFD91E2A), HairStyle.PONYTAIL),
        AvatarSpec("toon_03", AvatarStyle.CARTOON, Color(0xFFDCFCE7), skinTan, black, Color(0xFF16A34A), HairStyle.SHORT, AvatarAccessory.GLASSES),
        AvatarSpec("toon_04", AvatarStyle.CARTOON, Color(0xFFCCFBF1), skinMedium, Color(0xFF0D9488), Color(0xFF0F766E), HairStyle.HIJAB),
        AvatarSpec("toon_05", AvatarStyle.CARTOON, Color(0xFFFFEDD5), skinLight, brown, Color(0xFFF97316), HairStyle.SPIKY),
        AvatarSpec("toon_06", AvatarStyle.CARTOON, Color(0xFFEDE9FE), skinTan, black, Color(0xFF7C3AED), HairStyle.BUN, AvatarAccessory.GLASSES),
        AvatarSpec("toon_07", AvatarStyle.CARTOON, Color(0xFFFEF3C7), skinDeep, black, Color(0xFFF59E0B), HairStyle.CAP, accent = Color(0xFFD91E2A)),
        AvatarSpec("toon_08", AvatarStyle.CARTOON, Color(0xFFE0F2FE), skinLight, black, Color(0xFF0EA5E9), HairStyle.BOB, AvatarAccessory.HEADBAND, accent = Color(0xFFEC4899)),
        AvatarSpec("toon_09", AvatarStyle.CARTOON, Color(0xFFFCE7F3), skinDeep, darkBrown, Color(0xFF16A34A), HairStyle.CURLY),
        AvatarSpec("toon_10", AvatarStyle.CARTOON, Color(0xFFE0E7FF), skinMedium, brown, Color(0xFF6366F1), HairStyle.LONG),
        AvatarSpec("toon_11", AvatarStyle.CARTOON, Color(0xFFE2E8F0), skinTan, black, Color(0xFF0F172A), HairStyle.SHORT, AvatarAccessory.GRAD_CAP, accent = Color(0xFFF59E0B)),
        AvatarSpec("toon_12", AvatarStyle.CARTOON, Color(0xFFFFF7ED), skinLight, Color(0xFF7C2D12), Color(0xFFD91E2A), HairStyle.LONG, AvatarAccessory.GRAD_CAP, accent = Color(0xFFF59E0B)),
    )

    val anime: List<AvatarSpec> = listOf(
        AvatarSpec("anime_01", AvatarStyle.ANIME, Color(0xFFC7D2FE), skinPale, Color(0xFF3B82F6), Color(0xFF1E293B), HairStyle.SPIKY, eye = Color(0xFF1D4ED8)),
        AvatarSpec("anime_02", AvatarStyle.ANIME, Color(0xFFFBCFE8), skinPale, Color(0xFFEC4899), Color(0xFF7C3AED), HairStyle.LONG, eye = Color(0xFFDB2777)),
        AvatarSpec("anime_03", AvatarStyle.ANIME, Color(0xFFE2E8F0), skinPale, Color(0xFFCBD5E1), Color(0xFF0F172A), HairStyle.SPIKY, eye = Color(0xFF0EA5E9)),
        AvatarSpec("anime_04", AvatarStyle.ANIME, Color(0xFFEDE9FE), skinLight, Color(0xFF8B5CF6), Color(0xFF0891B2), HairStyle.BOB, eye = Color(0xFF7C3AED)),
        AvatarSpec("anime_05", AvatarStyle.ANIME, Color(0xFFD1FAE5), skinLight, black, Color(0xFF2563EB), HairStyle.SIDE_PART, AvatarAccessory.GLASSES, eye = Color(0xFF16A34A)),
        AvatarSpec("anime_06", AvatarStyle.ANIME, Color(0xFFFFEDD5), skinPale, Color(0xFFF97316), Color(0xFFDC2626), HairStyle.PONYTAIL, eye = Color(0xFFF59E0B)),
        AvatarSpec("anime_07", AvatarStyle.ANIME, Color(0xFFCCFBF1), skinLight, Color(0xFF10B981), Color(0xFF065F46), HairStyle.SHORT, AvatarAccessory.HEADBAND, eye = Color(0xFF059669), accent = Color(0xFFEF4444)),
        AvatarSpec("anime_08", AvatarStyle.ANIME, Color(0xFFFEF3C7), skinPale, Color(0xFFFDE68A), Color(0xFFEC4899), HairStyle.BUN, eye = Color(0xFF2563EB)),
        AvatarSpec("anime_09", AvatarStyle.ANIME, Color(0xFFFEE2E2), skinLight, Color(0xFFDC2626), Color(0xFF334155), HairStyle.SIDE_PART, eye = Color(0xFFB91C1C)),
        AvatarSpec("anime_10", AvatarStyle.ANIME, Color(0xFFCCFBF1), skinPale, Color(0xFF14B8A6), Color(0xFF4F46E5), HairStyle.LONG, eye = Color(0xFF0D9488)),
        AvatarSpec("anime_11", AvatarStyle.ANIME, Color(0xFFE0E7FF), skinLight, Color(0xFF1E3A8A), Color(0xFF0F172A), HairStyle.SHORT, AvatarAccessory.GRAD_CAP, eye = Color(0xFF6366F1), accent = Color(0xFFF59E0B)),
        AvatarSpec("anime_12", AvatarStyle.ANIME, Color(0xFFDCFCE7), skinWarm, darkBrown, Color(0xFF16A34A), HairStyle.BOB, AvatarAccessory.GLASSES, eye = Color(0xFF92400E)),
    )

    val all: List<AvatarSpec> = cartoon + anime

    fun byId(id: String?): AvatarSpec? {
        if (id.isNullOrBlank()) return null
        return all.firstOrNull { it.id == id }
    }
}

@Composable
fun AvatarImage(
    avatarId: String?,
    fallbackName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    photoUrl: String? = null,
) {
    val spec = AvatarCatalog.byId(avatarId)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (spec != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawAvatar(spec)
            }
        } else if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = fallbackName.trim().firstOrNull()?.uppercase() ?: "T",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.42f).sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvatarPicker(
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 58.dp,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "কার্টুন Avatar",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarCatalog.cartoon.forEach { spec ->
                AvatarChoice(
                    spec = spec,
                    selected = spec.id == selectedId,
                    size = avatarSize,
                    onClick = { onSelect(spec.id) },
                )
            }
        }
        Text(
            text = "অ্যানিমে Avatar",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarCatalog.anime.forEach { spec ->
                AvatarChoice(
                    spec = spec,
                    selected = spec.id == selectedId,
                    size = avatarSize,
                    onClick = { onSelect(spec.id) },
                )
            }
        }
    }
}

@Composable
private fun AvatarChoice(
    spec: AvatarSpec,
    selected: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size + 8.dp)
            .clip(CircleShape)
            .border(
                width = 3.dp,
                color = if (selected) TestoCrimson else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .testTag("avatar_${spec.id}"),
        contentAlignment = Alignment.Center,
    ) {
        AvatarImage(
            avatarId = spec.id,
            fallbackName = "",
            size = size,
            modifier = Modifier.padding(0.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawAvatar(spec: AvatarSpec) {
    val s = size.minDimension
    val anime = spec.style == AvatarStyle.ANIME
    val dark = Color(0xFF1F2937)
    val skinShade = Color(
        red = spec.skin.red * 0.88f,
        green = spec.skin.green * 0.84f,
        blue = spec.skin.blue * 0.82f,
        alpha = 1f,
    )

    fun o(x: Float, y: Float): Offset = Offset(x * s, y * s)
    fun sz(w: Float, h: Float): Size = Size(w * s, h * s)

    // 1. Background
    drawCircle(color = spec.background, radius = s / 2f, center = Offset(s / 2f, s / 2f))

    // 2. Hair / scarf behind the head
    when (spec.hairStyle) {
        HairStyle.LONG -> {
            drawRoundRect(
                color = spec.hair,
                topLeft = o(0.2f, 0.2f),
                size = sz(0.6f, 0.7f),
                cornerRadius = CornerRadius(0.3f * s, 0.3f * s),
            )
        }
        HairStyle.BOB -> {
            drawRoundRect(
                color = spec.hair,
                topLeft = o(0.2f, 0.2f),
                size = sz(0.6f, 0.5f),
                cornerRadius = CornerRadius(0.25f * s, 0.25f * s),
            )
        }
        HairStyle.PONYTAIL -> {
            drawOval(
                color = spec.hair,
                topLeft = o(0.68f, 0.3f),
                size = sz(0.2f, 0.36f),
            )
        }
        HairStyle.BUN -> {
            drawCircle(color = spec.hair, radius = 0.09f * s, center = o(0.5f, 0.14f))
        }
        HairStyle.HIJAB -> {
            drawOval(
                color = spec.hair,
                topLeft = o(0.14f, 0.12f),
                size = sz(0.72f, 0.9f),
            )
        }
        else -> Unit
    }

    // 3. Outfit (shoulders) + neck
    drawOval(
        color = spec.outfit,
        topLeft = o(0.12f, 0.74f),
        size = sz(0.76f, 0.6f),
    )
    drawRoundRect(
        color = skinShade,
        topLeft = o(0.44f, 0.62f),
        size = sz(0.12f, 0.16f),
        cornerRadius = CornerRadius(0.04f * s, 0.04f * s),
    )
    // collar
    val collar = Path().apply {
        moveTo(0.4f * s, 0.76f * s)
        lineTo(0.5f * s, 0.88f * s)
        lineTo(0.6f * s, 0.76f * s)
        lineTo(0.5f * s, 0.74f * s)
        close()
    }
    drawPath(path = collar, color = Color.White)

    // 4. Ears + head
    if (spec.hairStyle != HairStyle.HIJAB) {
        drawCircle(color = spec.skin, radius = 0.045f * s, center = o(0.265f, 0.47f))
        drawCircle(color = spec.skin, radius = 0.045f * s, center = o(0.735f, 0.47f))
    }
    if (anime) {
        drawOval(color = spec.skin, topLeft = o(0.27f, 0.2f), size = sz(0.46f, 0.52f))
    } else {
        drawOval(color = spec.skin, topLeft = o(0.26f, 0.22f), size = sz(0.48f, 0.47f))
    }

    // 5. Face
    if (anime) {
        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.28f), radius = 0.036f * s, center = o(0.34f, 0.58f))
        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.28f), radius = 0.036f * s, center = o(0.66f, 0.58f))
        val eyeCenters = listOf(0.395f, 0.605f)
        eyeCenters.forEach { cx ->
            val cy = 0.48f
            drawOval(color = Color.White, topLeft = o(cx - 0.055f, cy - 0.07f), size = sz(0.11f, 0.14f))
            drawOval(color = spec.eye, topLeft = o(cx - 0.042f, cy - 0.058f), size = sz(0.084f, 0.122f))
            drawOval(color = dark, topLeft = o(cx - 0.022f, cy - 0.03f), size = sz(0.044f, 0.07f))
            drawCircle(color = Color.White, radius = 0.015f * s, center = o(cx - 0.012f, cy - 0.032f))
            drawCircle(color = Color.White, radius = 0.007f * s, center = o(cx + 0.016f, cy + 0.024f))
            drawArc(
                color = dark,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = o(cx - 0.058f, cy - 0.075f),
                size = sz(0.116f, 0.15f),
                style = Stroke(width = 0.014f * s, cap = StrokeCap.Round),
            )
        }
        drawArc(
            color = dark,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = o(0.465f, 0.595f),
            size = sz(0.07f, 0.04f),
            style = Stroke(width = 0.012f * s, cap = StrokeCap.Round),
        )
    } else {
        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.4f), radius = 0.036f * s, center = o(0.33f, 0.56f))
        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.4f), radius = 0.036f * s, center = o(0.67f, 0.56f))
        drawCircle(color = dark, radius = 0.028f * s, center = o(0.41f, 0.47f))
        drawCircle(color = dark, radius = 0.028f * s, center = o(0.59f, 0.47f))
        drawCircle(color = Color.White, radius = 0.01f * s, center = o(0.402f, 0.46f))
        drawCircle(color = Color.White, radius = 0.01f * s, center = o(0.582f, 0.46f))
        drawArc(
            color = dark,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = o(0.42f, 0.5f),
            size = sz(0.16f, 0.12f),
            style = Stroke(width = 0.016f * s, cap = StrokeCap.Round),
        )
    }

    // 6. Front hair
    val fringe = Path().apply {
        moveTo(0.24f * s, 0.4f * s)
        cubicTo(0.2f * s, 0.1f * s, 0.8f * s, 0.08f * s, 0.76f * s, 0.4f * s)
        cubicTo(0.7f * s, 0.3f * s, 0.54f * s, 0.25f * s, 0.4f * s, 0.32f * s)
        cubicTo(0.34f * s, 0.35f * s, 0.28f * s, 0.38f * s, 0.24f * s, 0.4f * s)
        close()
    }
    when (spec.hairStyle) {
        HairStyle.SHORT -> {
            drawArc(
                color = spec.hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = o(0.245f, 0.16f),
                size = sz(0.51f, 0.36f),
            )
        }
        HairStyle.SPIKY -> {
            val spikes = Path().apply {
                moveTo(0.25f * s, 0.38f * s)
                lineTo(0.26f * s, 0.2f * s)
                lineTo(0.34f * s, 0.26f * s)
                lineTo(0.39f * s, 0.1f * s)
                lineTo(0.47f * s, 0.24f * s)
                lineTo(0.55f * s, 0.07f * s)
                lineTo(0.6f * s, 0.24f * s)
                lineTo(0.69f * s, 0.12f * s)
                lineTo(0.74f * s, 0.38f * s)
                cubicTo(0.62f * s, 0.3f * s, 0.4f * s, 0.3f * s, 0.25f * s, 0.38f * s)
                close()
            }
            drawPath(path = spikes, color = spec.hair)
        }
        HairStyle.SIDE_PART, HairStyle.LONG, HairStyle.BOB, HairStyle.PONYTAIL, HairStyle.BUN -> {
            drawPath(path = fringe, color = spec.hair)
        }
        HairStyle.CURLY -> {
            drawArc(
                color = spec.hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = o(0.25f, 0.18f),
                size = sz(0.5f, 0.32f),
            )
            val curls = listOf(
                0.27f to 0.3f,
                0.33f to 0.2f,
                0.42f to 0.14f,
                0.5f to 0.12f,
                0.58f to 0.14f,
                0.67f to 0.2f,
                0.73f to 0.3f,
            )
            curls.forEach { (cx, cy) ->
                drawCircle(color = spec.hair, radius = 0.07f * s, center = o(cx, cy))
            }
        }
        HairStyle.HIJAB -> {
            drawArc(
                color = spec.hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = o(0.23f, 0.15f),
                size = sz(0.54f, 0.42f),
            )
        }
        HairStyle.CAP -> {
            drawArc(
                color = spec.accent,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = o(0.24f, 0.14f),
                size = sz(0.52f, 0.38f),
            )
            drawRoundRect(
                color = spec.accent,
                topLeft = o(0.2f, 0.315f),
                size = sz(0.6f, 0.045f),
                cornerRadius = CornerRadius(0.02f * s, 0.02f * s),
            )
        }
    }

    // 7. Accessories
    when (spec.accessory) {
        AvatarAccessory.GLASSES -> {
            val rim = Stroke(width = 0.014f * s)
            drawCircle(color = dark, radius = 0.085f * s, center = o(0.4f, 0.48f), style = rim)
            drawCircle(color = dark, radius = 0.085f * s, center = o(0.6f, 0.48f), style = rim)
            drawLine(
                color = dark,
                start = o(0.485f, 0.48f),
                end = o(0.515f, 0.48f),
                strokeWidth = 0.014f * s,
            )
        }
        AvatarAccessory.HEADBAND -> {
            drawRoundRect(
                color = spec.accent,
                topLeft = o(0.255f, 0.285f),
                size = sz(0.49f, 0.04f),
                cornerRadius = CornerRadius(0.02f * s, 0.02f * s),
            )
        }
        AvatarAccessory.GRAD_CAP -> {
            drawOval(color = dark, topLeft = o(0.32f, 0.17f), size = sz(0.36f, 0.1f))
            val board = Path().apply {
                moveTo(0.5f * s, 0.06f * s)
                lineTo(0.82f * s, 0.17f * s)
                lineTo(0.5f * s, 0.28f * s)
                lineTo(0.18f * s, 0.17f * s)
                close()
            }
            drawPath(path = board, color = dark)
            drawLine(
                color = spec.accent,
                start = o(0.8f, 0.18f),
                end = o(0.8f, 0.34f),
                strokeWidth = 0.014f * s,
                cap = StrokeCap.Round,
            )
            drawCircle(color = spec.accent, radius = 0.02f * s, center = o(0.8f, 0.35f))
        }
        AvatarAccessory.NONE -> Unit
    }
}
