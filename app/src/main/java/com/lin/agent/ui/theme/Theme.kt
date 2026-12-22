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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lin.agent.R
import com.lin.agent.SettingsEntryPoint
import com.lin.agent.core.look.AppTheme
import com.lin.agent.core.look.Look
import com.lin.agent.core.look.ThemeMode.Companion.dark
import dagger.hilt.android.EntryPointAccessors

/*
 * Yoru's look, in two halves: the colours are in Palettes.kt, which is where the four palettes
 * and the wallpaper option live, and the type and shapes are here. They are the half that does
 * not change with the palette - a different metal does not want a different alphabet.
 */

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

/**
 * The readable faces follow the text size somebody asked for; the pixel face does not. BigBlue
 * Terminal is a bitmap face drawn at multiples of 16, and at 18.4sp it does not get larger, it
 * gets furry - so the wordmark and the big numerals stay where they are while the body text,
 * which is what a text-size setting is actually for, moves.
 */
private fun TextStyle.at(scale: Float) = copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

private fun Typography.at(scale: Float): Typography =
  if (scale == 1f) this
  else
    copy(
      headlineMedium = headlineMedium.at(scale),
      headlineSmall = headlineSmall.at(scale),
      titleMedium = titleMedium.at(scale),
      titleSmall = titleSmall.at(scale),
      bodyLarge = bodyLarge.at(scale),
      bodyMedium = bodyMedium.at(scale),
      bodySmall = bodySmall.at(scale),
      labelLarge = labelLarge.at(scale),
      labelMedium = labelMedium.at(scale),
      labelSmall = labelSmall.at(scale),
    )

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

/**
 * The last look this process drew with, so the panel does not open in brass and then turn to ink
 * a frame later. It is only a cache: the stored setting is the truth, and the first panel after
 * the app is killed still gets one frame of the default.
 */
private var lastLook = Look()

/**
 * Everything the look is made of, read from the settings and kept current. A composable rather
 * than a parameter because there is nowhere sensible to thread it from: the panel, the app and
 * the car screen all theme themselves, and none of them has a view model in scope when the theme
 * goes on.
 */
@Composable
private fun look(): Look {
  val context = LocalContext.current
  val settings =
    remember(context) {
      EntryPointAccessors.fromApplication(context.applicationContext, SettingsEntryPoint::class.java).settings()
    }
  val look by settings.look.collectAsState(initial = lastLook)
  LaunchedEffect(look) { lastLook = look }
  return look
}

/**
 * @param darkTheme what the phone is set to. A light or dark choice in settings overrules it; the
 *   default, and the only value any caller passes, is to follow the phone.
 */
@Composable
fun LinTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  val look = look()
  val dark = look.mode.dark(darkTheme)
  MaterialTheme(
    colorScheme = schemeFor(look.theme, dark = dark, black = look.black, context = LocalContext.current),
    typography = LinType.at(look.textSize.scale),
    shapes = LinShapes,
    content = content,
  )
}
