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

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.lin.agent.core.look.AppTheme

/**
 * Yoru's palettes.
 *
 * One system, four dressings. Every palette names the same twenty colours and they are mapped to
 * Material's scheme in one place below, so a palette is a choice of metal and ground rather than
 * a second theme to keep in step with the first: a card is a card in all four, and nothing has to
 * be re-tuned in three files when one of them changes.
 *
 * The rule they all keep, from the first one onwards: a state that matters is never signalled by
 * hue alone. That is why there is a monochrome palette at all - if the colour can be taken away
 * entirely and the app still reads, the colour was never carrying the meaning.
 */
internal class Palette(
  /** The ground everything sits on. */
  val ground: Color,
  /** One step under the ground, for a well. */
  val lowest: Color,
  /** A raised sheet: the composer, a variant surface. */
  val raised: Color,
  /** A card. */
  val card: Color,
  /** A card on a card. */
  val high: Color,
  /** The highest a surface goes. */
  val highest: Color,
  /** The metal hairline a card or the dial is drawn with. */
  val rim: Color,
  /** A quieter line: dividers, a disabled edge. */
  val line: Color,
  /** Body text. */
  val text: Color,
  /** Text that is deliberately quieter: captions, hints, a settings subtitle. */
  val muted: Color,
  /** What sits on a metal: the label inside a filled button. */
  val onMetal: Color,
  /** What sits in a container: a bubble's text. */
  val onContainer: Color,
  /** The one primary action. */
  val primary: Color,
  /** The person's own bubble. */
  val primaryContainer: Color,
  /** The second metal. */
  val secondary: Color,
  /** Where a staged action lives: written, not sent. */
  val secondaryContainer: Color,
  /** Anything live: a server answering, a step that worked. */
  val tertiary: Color,
  val tertiaryContainer: Color,
  /** Something went wrong, or is about to. */
  val error: Color,
  val errorContainer: Color,
) {
  /**
   * The palette as Material sees it. The light and dark constructors differ only in the handful
   * of colours this app never sets (scrim, the inverse pair), so the mapping below is the same
   * for both: a palette carries its own light or dark values.
   */
  fun scheme(dark: Boolean): ColorScheme =
    if (dark) {
      darkColorScheme(
        primary = primary,
        onPrimary = onMetal,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = onMetal,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onContainer,
        tertiary = tertiary,
        onTertiary = onMetal,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onContainer,
        background = ground,
        onBackground = text,
        surface = ground,
        onSurface = text,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = raised,
        surfaceContainer = card,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        surfaceVariant = raised,
        onSurfaceVariant = muted,
        outline = rim,
        outlineVariant = line,
        error = error,
        onError = onMetal,
        errorContainer = errorContainer,
        onErrorContainer = onContainer,
      )
    } else {
      lightColorScheme(
        primary = primary,
        onPrimary = onMetal,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = onMetal,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onContainer,
        tertiary = tertiary,
        onTertiary = onMetal,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onContainer,
        background = ground,
        onBackground = text,
        surface = ground,
        onSurface = text,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = raised,
        surfaceContainer = card,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        surfaceVariant = raised,
        onSurfaceVariant = muted,
        outline = rim,
        outlineVariant = line,
        error = error,
        onError = onMetal,
        errorContainer = errorContainer,
        onErrorContainer = onContainer,
      )
    }
}

/*
 * Soot black and aged brass: the one Yoru was drawn in, and the measure the other three were
 * drawn against. Brass for the one primary action, copper as the second metal, verdigris for
 * anything that is live. Light swaps the ground to parchment and darkens the metals until they
 * read as text rather than as decoration.
 */
private val AstridDark =
  Palette(
    ground = Color(0xFF14110D),
    lowest = Color(0xFF0E0C09),
    raised = Color(0xFF1B150E),
    card = Color(0xFF211A12),
    high = Color(0xFF2C2318),
    highest = Color(0xFF3A2E1E),
    rim = Color(0xFF8C6A2A),
    line = Color(0xFF4A3A20),
    text = Color(0xFFEDE3CC),
    muted = Color(0xFFB3A382),
    onMetal = Color(0xFF14110D),
    onContainer = Color(0xFFEDE3CC),
    primary = Color(0xFFE3A63A),
    primaryContainer = Color(0xFF2C2318),
    secondary = Color(0xFFD98A3D),
    secondaryContainer = Color(0xFF33200F),
    tertiary = Color(0xFF58C4AA),
    tertiaryContainer = Color(0xFF14302B),
    error = Color(0xFFFF8A70),
    errorContainer = Color(0xFF4A1A12),
  )

private val AstridLight =
  Palette(
    ground = Color(0xFFEFE4C8),
    lowest = Color(0xFFE6DABB),
    raised = Color(0xFFF7EFD9),
    card = Color(0xFFF7EFD9),
    high = Color(0xFFE9DDBE),
    highest = Color(0xFFDDCFA8),
    rim = Color(0xFF8A6A2A),
    line = Color(0xFFCDBE97),
    text = Color(0xFF1E1710),
    muted = Color(0xFF5E4F34),
    onMetal = Color(0xFFF7EFD9),
    onContainer = Color(0xFF1E1710),
    primary = Color(0xFF7A4D06),
    primaryContainer = Color(0xFFE4D6B0),
    secondary = Color(0xFF9A4A1E),
    secondaryContainer = Color(0xFFF0DCC0),
    tertiary = Color(0xFF1F6F63),
    tertiaryContainer = Color(0xFFCDE6DD),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
  )

/*
 * The same instrument left out in the rain. Wet slate for the ground, oxidised copper for the
 * action, and the brass demoted to the second metal - the one palette where the live colour and
 * the primary are the same family, so "working" shows as the dial filling rather than as a
 * colour change.
 */
private val VerdigrisDark =
  Palette(
    ground = Color(0xFF0C1413),
    lowest = Color(0xFF070E0D),
    raised = Color(0xFF111B19),
    card = Color(0xFF16221F),
    high = Color(0xFF1E2E2A),
    highest = Color(0xFF2A3E39),
    rim = Color(0xFF3F7268),
    line = Color(0xFF2B4641),
    text = Color(0xFFDDE9E4),
    muted = Color(0xFF96AAA4),
    onMetal = Color(0xFF06100E),
    onContainer = Color(0xFFDDE9E4),
    primary = Color(0xFF5FD0B4),
    primaryContainer = Color(0xFF1E2E2A),
    secondary = Color(0xFFCB8F5E),
    secondaryContainer = Color(0xFF2E2014),
    tertiary = Color(0xFFE0B64A),
    tertiaryContainer = Color(0xFF2F2912),
    error = Color(0xFFFF8A70),
    errorContainer = Color(0xFF45180F),
  )

private val VerdigrisLight =
  Palette(
    ground = Color(0xFFDFE9E4),
    lowest = Color(0xFFD3E0DA),
    raised = Color(0xFFEDF4F1),
    card = Color(0xFFEDF4F1),
    high = Color(0xFFD9E6E1),
    highest = Color(0xFFC6D8D2),
    rim = Color(0xFF2F6558),
    line = Color(0xFFA9C3BA),
    text = Color(0xFF0F1C19),
    muted = Color(0xFF41564F),
    onMetal = Color(0xFFEDF4F1),
    onContainer = Color(0xFF0F1C19),
    primary = Color(0xFF0E6B59),
    primaryContainer = Color(0xFFBFDED4),
    secondary = Color(0xFF8A4A20),
    secondaryContainer = Color(0xFFEDDCC9),
    tertiary = Color(0xFF6B5410),
    tertiaryContainer = Color(0xFFE6DDBB),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
  )

/*
 * The inside of the furnace. Char for the ground and the orange of something still hot for the
 * action - the loudest of the four, and the only one where the primary is a warning colour by
 * nature, so the error red is pushed further towards blood to keep them apart.
 */
private val EmberDark =
  Palette(
    ground = Color(0xFF140C0A),
    lowest = Color(0xFF0D0706),
    raised = Color(0xFF1C110D),
    card = Color(0xFF241610),
    high = Color(0xFF311D14),
    highest = Color(0xFF42291C),
    rim = Color(0xFF8E4B2A),
    line = Color(0xFF4E2D1E),
    text = Color(0xFFF1DFD4),
    muted = Color(0xFFB79A8B),
    onMetal = Color(0xFF1A0A05),
    onContainer = Color(0xFFF1DFD4),
    primary = Color(0xFFFF7A45),
    primaryContainer = Color(0xFF311D14),
    secondary = Color(0xFFE0A33C),
    secondaryContainer = Color(0xFF33240F),
    tertiary = Color(0xFF5FC9A8),
    tertiaryContainer = Color(0xFF123029),
    error = Color(0xFFFF6B6B),
    errorContainer = Color(0xFF53121A),
  )

private val EmberLight =
  Palette(
    ground = Color(0xFFF3E3D8),
    lowest = Color(0xFFE9D6C8),
    raised = Color(0xFFFBEFE6),
    card = Color(0xFFFBEFE6),
    high = Color(0xFFEEDCCE),
    highest = Color(0xFFDEC7B5),
    rim = Color(0xFF9A5330),
    line = Color(0xFFD3B49F),
    text = Color(0xFF241410),
    muted = Color(0xFF6B4A3B),
    onMetal = Color(0xFFFFF3EA),
    onContainer = Color(0xFF241410),
    primary = Color(0xFFA33A12),
    primaryContainer = Color(0xFFF5CDB8),
    secondary = Color(0xFF7A5410),
    secondaryContainer = Color(0xFFF0DEBE),
    tertiary = Color(0xFF1F6F63),
    tertiaryContainer = Color(0xFFCDE6DD),
    error = Color(0xFF9C1C2B),
    errorContainer = Color(0xFFF9DADE),
  )

/*
 * No metal at all. Graphite and bone, and one cold blue for anything live - for the days when an
 * assistant that looks like a brass instrument is the last thing anybody wants on a screen. This
 * is the palette that proves the rule: nothing here is signalled by hue, because there is barely
 * any hue to signal with.
 */
private val InkDark =
  Palette(
    ground = Color(0xFF0F1113),
    lowest = Color(0xFF090A0C),
    raised = Color(0xFF15181B),
    card = Color(0xFF1A1E22),
    high = Color(0xFF23282D),
    highest = Color(0xFF2F353B),
    rim = Color(0xFF5A646D),
    line = Color(0xFF353C43),
    text = Color(0xFFE3E7EA),
    muted = Color(0xFF9BA4AD),
    onMetal = Color(0xFF0B1218),
    onContainer = Color(0xFFE3E7EA),
    primary = Color(0xFF8FB8D8),
    primaryContainer = Color(0xFF23282D),
    secondary = Color(0xFFB9C1C9),
    secondaryContainer = Color(0xFF262B30),
    tertiary = Color(0xFF7FC4B0),
    tertiaryContainer = Color(0xFF16302B),
    error = Color(0xFFFF8A70),
    errorContainer = Color(0xFF45181A),
  )

private val InkLight =
  Palette(
    ground = Color(0xFFE7E9EC),
    lowest = Color(0xFFDBDEE2),
    raised = Color(0xFFF4F6F8),
    card = Color(0xFFF4F6F8),
    high = Color(0xFFDDE1E5),
    highest = Color(0xFFCBD1D7),
    rim = Color(0xFF4C5A66),
    line = Color(0xFFB6BEC6),
    text = Color(0xFF14181C),
    muted = Color(0xFF4C545C),
    onMetal = Color(0xFFF2F6FA),
    onContainer = Color(0xFF14181C),
    primary = Color(0xFF2A5F86),
    primaryContainer = Color(0xFFCBDDEB),
    secondary = Color(0xFF4A545C),
    secondaryContainer = Color(0xFFDDE1E5),
    tertiary = Color(0xFF1F6F63),
    tertiaryContainer = Color(0xFFCDE6DD),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
  )

/** The palette for [theme], in the frame asked for. Wallpaper has none of its own: see below. */
internal fun paletteFor(theme: AppTheme, dark: Boolean): Palette =
  when (theme) {
    AppTheme.ASTRID,
    // Wallpaper is handled by Android, not here; this is what it falls back to.
    AppTheme.WALLPAPER -> if (dark) AstridDark else AstridLight
    AppTheme.VERDIGRIS -> if (dark) VerdigrisDark else VerdigrisLight
    AppTheme.EMBER -> if (dark) EmberDark else EmberLight
    AppTheme.INK -> if (dark) InkDark else InkLight
  }

/**
 * Sink the grounds to true black, for the phones where a black pixel is an unlit pixel. The
 * surfaces are not flattened with them: each one moves down a step so a card still separates
 * from the ground it sits on, which is the difference between a dark theme and a theme nobody
 * can find the edges in.
 */
internal fun ColorScheme.onBlack(): ColorScheme =
  copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = surfaceContainerLowest,
    surfaceContainer = surfaceContainerLow,
    surfaceContainerHigh = surfaceContainer,
    surfaceContainerHighest = surfaceContainerHigh,
    surfaceVariant = surfaceContainerLow,
  )

/**
 * The colours to draw with: the chosen palette, or whatever Android took from the wallpaper. The
 * wallpaper scheme is Android's own and keeps none of Yoru's tuning, which is the point of it -
 * it is the one choice here that is not a Yoru palette at all.
 */
internal fun schemeFor(theme: AppTheme, dark: Boolean, black: Boolean, context: Context): ColorScheme {
  val scheme =
    if (theme == AppTheme.WALLPAPER) {
      if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      paletteFor(theme, dark).scheme(dark)
    }
  return if (dark && black) scheme.onBlack() else scheme
}
