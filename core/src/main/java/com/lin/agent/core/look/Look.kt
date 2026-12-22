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

package com.lin.agent.core.look

/**
 * How Yoru is dressed. Four palettes, three ways of choosing between day and night, a true-black
 * option for the phones that save power by it, and four text sizes.
 *
 * These live in `core` because the widgets need them too: a widget is drawn by the launcher, in
 * another process, from the same stored ids.
 */

/** The palette. Soot and brass unless somebody says otherwise. */
enum class AppTheme(val id: String) {
  /** Soot black and aged brass: the one Yoru was drawn in. */
  ASTRID("astrid"),

  /** The same instrument left out in the rain: wet slate, oxidised copper. */
  VERDIGRIS("verdigris"),

  /** The inside of the furnace: char, and the orange of something still hot. */
  EMBER("ember"),

  /** No metal at all: graphite, bone, and one cold blue for anything live. */
  INK("ink"),

  /** Whatever Android takes from the wallpaper. */
  WALLPAPER("wallpaper");

  companion object {
    /** The theme stored under [id]; anything missing or unknown is the default. */
    fun from(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: ASTRID
  }
}

/** Day, night, or whatever the phone is doing. */
enum class ThemeMode(val id: String) {
  SYSTEM("system"),
  LIGHT("light"),
  DARK("dark");

  companion object {
    fun from(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM

    /**
     * Whether to draw dark, given what the phone is set to. [SYSTEM] follows the phone; the other
     * two do not, which is the whole point of them.
     */
    fun ThemeMode.dark(systemIsDark: Boolean): Boolean =
      when (this) {
        SYSTEM -> systemIsDark
        LIGHT -> false
        DARK -> true
      }
  }
}

/**
 * How big the text is, on top of whatever Android is already doing. The phone's own font scale
 * still applies: this multiplies it, so somebody who has already made everything large gets
 * larger again rather than being overruled.
 */
enum class TextSize(val id: String, val scale: Float) {
  SMALL("small", 0.9f),
  NORMAL("normal", 1f),
  LARGE("large", 1.15f),
  LARGER("larger", 1.3f);

  companion object {
    fun from(id: String?): TextSize = entries.firstOrNull { it.id == id } ?: NORMAL
  }
}

/**
 * Everything about the look in one value, so it can be read as one thing and handed to the
 * widgets as one thing.
 *
 * @param black true to sink the dark grounds to true black. Ignored in light.
 */
data class Look(
  val theme: AppTheme = AppTheme.ASTRID,
  val mode: ThemeMode = ThemeMode.SYSTEM,
  val textSize: TextSize = TextSize.NORMAL,
  val black: Boolean = false,
)
