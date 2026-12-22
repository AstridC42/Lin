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

package com.lin.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lin.agent.R
import com.lin.agent.core.look.AppTheme
import com.lin.agent.core.look.Look
import com.lin.agent.core.look.TextSize
import com.lin.agent.core.look.ThemeMode
import com.lin.agent.ui.theme.paletteFor

/**
 * How Yoru is dressed, on the settings home next to how it is laid out.
 *
 * The palettes are shown rather than named: three colours of the real thing on a tile, because
 * nobody knows what "verdigris" looks like until they see it, and a list of words would make
 * choosing a theme a matter of trying all four.
 *
 * Changing any of this changes the app under the finger that changed it - there is no apply
 * button and no restart, which is the whole reason this is worth having on the home.
 */
@Composable
internal fun LookChoice(look: Look, onLook: (Look) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      stringResource(R.string.look_title),
      style = MaterialTheme.typography.labelMedium,
      color = colors.onSurfaceVariant,
      modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
      for (theme in AppTheme.entries) {
        ThemeTile(theme = theme, chosen = theme == look.theme, onPick = { onLook(look.copy(theme = theme)) })
      }
    }

    // Day or night, then how big the text. Two rows of the same control, because they are the
    // same kind of choice and a switch for one and chips for the other would read as two.
    Picker(
      options = ThemeMode.entries.map { stringResource(modeName(it)) },
      chosen = ThemeMode.entries.indexOf(look.mode),
      onPick = { onLook(look.copy(mode = ThemeMode.entries[it])) },
    )
    Picker(
      options = TextSize.entries.map { stringResource(sizeName(it)) },
      chosen = TextSize.entries.indexOf(look.textSize),
      onPick = { onLook(look.copy(textSize = TextSize.entries[it])) },
    )

    // Nothing to offer somebody who has chosen daylight: there are no grounds to blacken.
    if (look.mode != ThemeMode.LIGHT) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        ) {
          Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(stringResource(R.string.look_black), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(
              stringResource(R.string.look_black_detail),
              style = MaterialTheme.typography.bodySmall,
              color = colors.onSurfaceVariant,
            )
          }
          Switch(checked = look.black, onCheckedChange = { onLook(look.copy(black = it)) })
        }
      }
    }
  }
}

/**
 * One palette as a tile: its ground, with its three metals on it, and its name underneath. The
 * wallpaper tile cannot show its colours here - they come from Android at draw time and are not
 * this app's to sample - so it shows Yoru's own and says what it is in the name.
 */
@Composable
private fun ThemeTile(theme: AppTheme, chosen: Boolean, onPick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  // The dark side of every palette: a theme is recognised by its night face, and showing the
  // parchment one would make four pale tiles that all look the same at this size.
  val palette = paletteFor(theme, dark = true)
  Surface(
    onClick = onPick,
    shape = RoundedCornerShape(18.dp),
    color = if (chosen) colors.surfaceContainerHigh else colors.surfaceContainerLow,
    border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.primary else colors.outlineVariant),
    modifier = Modifier.width(96.dp).semantics { selected = chosen },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.ground),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          for (metal in listOf(palette.primary, palette.secondary, palette.tertiary)) {
            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(metal))
          }
        }
      }
      Text(
        stringResource(themeName(theme)),
        style = MaterialTheme.typography.labelSmall,
        color = if (chosen) colors.primary else colors.onSurfaceVariant,
      )
    }
  }
}

/** A row of words, one of them chosen. Used for the two choices that are short enough to read. */
@Composable
private fun Picker(options: List<String>, chosen: Int, onPick: (Int) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    options.forEachIndexed { index, label ->
      val isChosen = index == chosen
      Surface(
        onClick = { onPick(index) },
        shape = RoundedCornerShape(14.dp),
        color = if (isChosen) colors.primary else colors.surfaceContainerLow,
        border = BorderStroke(1.dp, if (isChosen) colors.primary else colors.outlineVariant),
        modifier = Modifier.weight(1f).semantics { selected = isChosen },
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
          Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isChosen) colors.onPrimary else colors.onSurface,
          )
        }
      }
    }
  }
}

private fun themeName(theme: AppTheme) =
  when (theme) {
    AppTheme.ASTRID -> R.string.theme_astrid
    AppTheme.VERDIGRIS -> R.string.theme_verdigris
    AppTheme.EMBER -> R.string.theme_ember
    AppTheme.INK -> R.string.theme_ink
    AppTheme.WALLPAPER -> R.string.theme_wallpaper
  }

private fun modeName(mode: ThemeMode) =
  when (mode) {
    ThemeMode.SYSTEM -> R.string.look_mode_system
    ThemeMode.LIGHT -> R.string.look_mode_light
    ThemeMode.DARK -> R.string.look_mode_dark
  }

private fun sizeName(size: TextSize) =
  when (size) {
    TextSize.SMALL -> R.string.look_text_small
    TextSize.NORMAL -> R.string.look_text_normal
    TextSize.LARGE -> R.string.look_text_large
    TextSize.LARGER -> R.string.look_text_larger
  }
