/*
 * Copyright 2026 The Yoru Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.lin.agent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lin.agent.R

/*
 * Yoru's look: soot-black grounds, aged brass for the one primary action, copper as the second
 * metal and verdigris for anything that is live (a server answering, a step that worked).
 * Dark is the default; light swaps the ground to parchment and darkens the metals so they stay
 * readable as text. The rim colour (`outline`) is the brass edge the dial and cards are drawn
 * with.
 *
 * The rule the colours keep: a state that matters is never signalled by hue alone.
 */

// Dark theme tokens.
private val Soot = Color(0xFF14110D)
private val SootRaised = Color(0xFF1B150E)
private val SootCard = Color(0xFF211A12)
private val SootHigh = Color(0xFF2C2318)
private val SootLine = Color(0xFF4A3A20)
private val Parchment = Color(0xFFEDE3CC)
private val ParchmentMuted = Color(0xFFB3A382)
private val BrassBright = Color(0xFFE3A63A)
private val BrassRim = Color(0xFF8C6A2A)
private val Copper = Color(0xFFD98A3D)
private val Verdigris = Color(0xFF58C4AA)
private val Danger = Color(0xFFFF8A70)
private val BloodRed = Color(0xFF4A1A12)
private val CopperDeep = Color(0xFF33200F)

/**
 * Shared with the home screen widgets, which are drawn by the launcher and so cannot read this
 * app's theme: they build their own colours from these two schemes. One palette, two frames.
 */
internal val LinDark =
  darkColorScheme(
    primary = BrassBright,
    onPrimary = Soot,
    // The person's own bubble: a darker brass-brown, never a second accent.
    primaryContainer = SootHigh,
    onPrimaryContainer = Parchment,
    secondary = Copper,
    onSecondary = Soot,
    // Where a staged action lives: written, not sent.
    secondaryContainer = CopperDeep,
    onSecondaryContainer = Parchment,
    tertiary = Verdigris,
    onTertiary = Soot,
    tertiaryContainer = Color(0xFF14302B),
    onTertiaryContainer = Parchment,
    background = Soot,
    onBackground = Parchment,
    surface = Soot,
    onSurface = Parchment,
    surfaceContainerLowest = Color(0xFF0E0C09),
    surfaceContainerLow = SootRaised,
    surfaceContainer = SootCard,
    surfaceContainerHigh = SootHigh,
    surfaceContainerHighest = Color(0xFF3A2E1E),
    surfaceVariant = SootRaised,
    onSurfaceVariant = ParchmentMuted,
    outline = BrassRim,
    outlineVariant = SootLine,
    error = Danger,
    onError = Soot,
    errorContainer = BloodRed,
    onErrorContainer = Parchment,
  )

internal val LinLight =
  lightColorScheme(
    // Brass darkened until it reads as text on parchment.
    primary = Color(0xFF7A4D06),
    onPrimary = Color(0xFFF7EFD9),
    primaryContainer = Color(0xFFE4D6B0),
    onPrimaryContainer = Color(0xFF1E1710),
    secondary = Color(0xFF9A4A1E),
    onSecondary = Color(0xFFF7EFD9),
    secondaryContainer = Color(0xFFF0DCC0),
    onSecondaryContainer = Color(0xFF1E1710),
    tertiary = Color(0xFF1F6F63),
    onTertiary = Color(0xFFF7EFD9),
    tertiaryContainer = Color(0xFFCDE6DD),
    onTertiaryContainer = Color(0xFF0D2A25),
    background = Color(0xFFEFE4C8),
    onBackground = Color(0xFF1E1710),
    surface = Color(0xFFEFE4C8),
    onSurface = Color(0xFF1E1710),
    surfaceContainerLowest = Color(0xFFE6DABB),
    surfaceContainerLow = Color(0xFFF7EFD9),
    surfaceContainer = Color(0xFFF7EFD9),
    surfaceContainerHigh = Color(0xFFE9DDBE),
    surfaceContainerHighest = Color(0xFFDDCFA8),
    surfaceVariant = Color(0xFFF7EFD9),
    onSurfaceVariant = Color(0xFF5E4F34),
    outline = Color(0xFF8A6A2A),
    outlineVariant = Color(0xFFCDBE97),
    error = Color(0xFFB3261E),
    onError = Color(0xFFF7EFD9),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
  )

/**
 * Three voices, each used for what it is good at.
 *
 *  - The phone's own sans-serif for everything that is read: chat, settings, buttons. Long
 *    answers set in a monospace face tire the eye and read as a terminal; a proportional face
 *    at a generous line height reads as a person talking.
 *  - BigBlue Terminal, the pixel face from the Astrid-design system, for the wordmark and the
 *    big greeting: the brand's one loud moment, never for body copy.
 *  - IBM Plex Mono for the small, technical things: chips, captions, overlines and code.
 */
private val Sans = FontFamily.Default

private val Mono =
  FontFamily(
    Font(R.font.blex_mono_regular, FontWeight.Normal),
    Font(R.font.blex_mono_medium, FontWeight.Medium),
    Font(R.font.blex_mono_semibold, FontWeight.SemiBold),
    Font(R.font.blex_mono_bold, FontWeight.Bold),
  )

/** BigBlue Terminal, a 1980s PC pixel face, by VileR: titles only, at multiples of 16. */
private val Display = FontFamily(Font(R.font.big_blue_terminal, FontWeight.Normal))

private fun display(size: Int, line: Int, spacing: Float = 0f) =
  TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em)

private fun sans(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) =
  TextStyle(fontFamily = Sans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em)

private fun mono(size: Float, line: Float, weight: FontWeight = FontWeight.Medium, spacing: Float = 0.02f) =
  TextStyle(fontFamily = Mono, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em)

private val LinType =
  Typography(
    displayLarge = display(64, 64),
    displayMedium = display(48, 48),
    displaySmall = display(32, 40),
    headlineLarge = display(32, 40),
    // The greeting: the readable face at a size that does not wrap a name onto a second line.
    headlineMedium = sans(28f, 36f, FontWeight.SemiBold),
    headlineSmall = sans(24f, 32f, FontWeight.SemiBold),
    // The top bar's wordmark: the pixel face.
    titleLarge = display(16, 24, 0.08f),
    titleMedium = sans(17f, 24f, FontWeight.SemiBold),
    titleSmall = sans(15f, 22f, FontWeight.SemiBold),
    // 16 on 25: roomy enough that a long answer is comfortable, not a wall.
    bodyLarge = sans(16f, 25f),
    bodyMedium = sans(14f, 21f),
    bodySmall = sans(13f, 18f, spacing = 0.01f),
    labelLarge = sans(14f, 20f, FontWeight.Medium, 0.01f),
    labelMedium = mono(12f, 16f),
    labelSmall = mono(11f, 16f),
  )

/** Soft, rounded shapes: small controls 12, cards 20, sheets and the composer 28. */
private val LinShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun LinTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = if (darkTheme) LinDark else LinLight,
    typography = LinType,
    shapes = LinShapes,
    content = content,
  )
}
