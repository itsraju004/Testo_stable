package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Sapphire Clean — 60-30-10 Design System
val SapphirePrimary = Color(0xFF2563EB)
val SapphirePrimaryDark = Color(0xFF1D4ED8)
val SapphireContainer = Color(0xFFDBEAFE)
val SapphireOnContainer = Color(0xFF1E3A8A)

val SapphireDarkPrimary = Color(0xFF60A5FA)
val SapphireDarkContainer = Color(0xFF1E3A8A)
val SapphireDarkOnContainer = Color(0xFFDBEAFE)

// Semantic Feedback Colors (status/accuracy only, never decorative)
val SemanticEmerald = Color(0xFF059669)
val SemanticEmeraldSoft = Color(0xFFD1FAE5)
val SemanticAmber = Color(0xFFD97706)
val SemanticAmberSoft = Color(0xFFFEF3C7)
val SemanticCrimson = Color(0xFFDC2626)
val SemanticCrimsonSoft = Color(0xFFFEE2E2)

// Light Surfaces & Ink
val LightBackground = Color(0xFFF6F8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEEF2F7)
val LightOutline = Color(0xFFE2E8F0)
val SlateInk = Color(0xFF0F172A)
val SlateMuted = Color(0xFF64748B)

// Clean Dark Surfaces (no neon blobs)
val DarkBackground = Color(0xFF0B0D12)
val DarkSurface = Color(0xFF131720)
val DarkSurfaceVariant = Color(0xFF1B202C)
val DarkOutline = Color(0xFF272D3D)
val DarkInk = Color(0xFFF8FAFC)
val DarkMuted = Color(0xFF94A3B8)

// Compatibility aliases mapped cleanly to Sapphire Clean tokens
val TestoCrimson = SemanticCrimson
val TestoCrimsonDark = Color(0xFF991B1B)
val TestoCrimsonSoft = SemanticCrimsonSoft

val TestoSlate = SlateInk
val TestoSlateSurface = DarkSurfaceVariant
val TestoSlateMuted = SlateMuted

val TestoGold = SemanticAmber
val TestoGoldSoft = SemanticAmberSoft

val TestoEmerald = SemanticEmerald
val TestoEmeraldSoft = SemanticEmeraldSoft

val TestoCobalt = SapphirePrimary
val TestoCobaltSoft = SapphireContainer

val GlassBase = DarkBackground
val GlassSurface = DarkSurface
val GlassSurfaceHigh = DarkSurfaceVariant
val GlassCardFill = DarkSurface
val GlassOutline = DarkOutline
val GlassAccent = SapphireDarkPrimary
val GlassAccentAlt = SapphirePrimary
val GlassMint = SemanticEmerald
val GlassTextSecondary = DarkMuted
