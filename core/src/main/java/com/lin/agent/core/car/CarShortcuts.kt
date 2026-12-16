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

package com.lin.agent.core.car

import org.json.JSONArray
import org.json.JSONObject

/**
 * The four things Yoru can be asked in a car without speaking.
 *
 * A car screen is read in the half second somebody is not looking at the road, so it holds one
 * microphone and four tiles and nothing else. Four is not a round number picked for looks: a
 * grid of five large touch targets is what fits a head unit at arm's length, and the fifth is
 * the microphone, which is always there.
 *
 * Each shortcut is a sentence Yoru is asked, and a short label for the tile. The sentence is
 * what makes this safe to build on: a tile does not call a special car-only code path that
 * could work when the real one does not - it asks exactly what a person would have said.
 */

/** How many shortcuts the car screen holds. The grid is built around it; see [carShortcutsFrom]. */
const val CAR_SHORTCUTS = 4

/**
 * Under this, in metres per second, the car is treated as standing still: about 1.8 km/h, which
 * is slower than walking and faster than the noise in a stationary car's speed reading.
 */
const val CAR_STOPPED_SPEED = 0.5f

/** The longest a tile's label may be before the car truncates it in its own way. */
private const val LABEL_LIMIT = 24

/** The longest question a tile may carry. Far more than anybody would set, and bounded. */
private const val SAY_LIMIT = 200

/**
 * One tile: the word on it, and what Yoru is asked when it is pressed.
 *
 * A shortcut with a blank [say] is an empty slot. It is kept rather than dropped so that the
 * four slots keep their positions while being edited - clearing the second one must not slide
 * the third into its place, because the whole value of these is that they are always where
 * they were.
 */
data class CarShortcut(val label: String = "", val say: String = "") {
  /** Empty slots are not shown on the car screen. */
  val isEmpty: Boolean
    get() = say.isBlank()
}

/** The word on the tile: the label, or the question itself when no label was given. */
fun carShortcutLabel(shortcut: CarShortcut): String =
  shortcut.label.ifBlank { shortcut.say }.trim().take(LABEL_LIMIT)

/**
 * Exactly [CAR_SHORTCUTS] shortcuts, always.
 *
 * [defaults] is what a phone that has never been in a car shows - supplied by the app, because
 * the labels are words in the user's language and this module has no resources. Anything
 * stored that cannot be read falls back to them whole rather than partly: a half-read grid
 * would be worse than the one somebody started with.
 */
fun carShortcutsFrom(stored: String?, defaults: List<CarShortcut> = emptyList()): List<CarShortcut> {
  val fallback = pad(defaults.map(::clean))
  val text = stored?.trim().orEmpty()
  if (text.isEmpty()) return fallback
  val array = runCatching { JSONArray(text) }.getOrNull() ?: return fallback
  val read =
    (0 until array.length()).map { index ->
      val row = array.optJSONObject(index)
      if (row == null) CarShortcut()
      else clean(CarShortcut(row.optString("label"), row.optString("say")))
    }
  return pad(read)
}

/** The four slots as they are stored. Empty slots are kept, so positions survive a restart. */
fun carShortcutsToStore(shortcuts: List<CarShortcut>): String {
  val array = JSONArray()
  for (shortcut in pad(shortcuts.map(::clean))) {
    array.put(JSONObject().put("label", shortcut.label).put("say", shortcut.say))
  }
  return array.toString()
}

/**
 * The four slots with one of them changed. A slot outside the grid changes nothing, which is
 * what a stale screen pressing an old position should do.
 */
fun withCarShortcut(shortcuts: List<CarShortcut>, slot: Int, shortcut: CarShortcut): List<CarShortcut> {
  val all = pad(shortcuts.map(::clean)).toMutableList()
  if (slot !in all.indices) return all
  all[slot] = clean(shortcut)
  return all
}

/** The tiles the car screen actually draws: the slots somebody has filled in, in order. */
fun shownCarShortcuts(shortcuts: List<CarShortcut>): List<CarShortcut> = shortcuts.filterNot { it.isEmpty }

/**
 * Whether the shortcuts may be edited on the car's own screen right now.
 *
 * Only when the car is known to be standing still. A speed the host will not tell us is not a
 * reason to assume a stopped car - it is the one case where being wrong means somebody is
 * reading a list of settings at 70mph - so an unknown speed is a no, and the screen says to
 * use the phone instead. The phone's editor is never gated: a phone in a pocket is not being
 * driven, and Android Auto has the screen anyway while it projects.
 */
fun mayEditShortcutsInCar(speedMetersPerSecond: Float?): Boolean =
  speedMetersPerSecond != null && !speedMetersPerSecond.isNaN() &&
    kotlin.math.abs(speedMetersPerSecond) < CAR_STOPPED_SPEED

/** Trimmed, bounded, and stripped of the line breaks that would turn a tile into a paragraph. */
private fun clean(shortcut: CarShortcut): CarShortcut =
  CarShortcut(
    label = oneLine(shortcut.label).take(LABEL_LIMIT),
    say = oneLine(shortcut.say).take(SAY_LIMIT),
  )

private fun oneLine(text: String): String =
  text.map { if (it.isISOControl()) ' ' else it }.joinToString("").replace(SPACES, " ").trim()

private fun pad(shortcuts: List<CarShortcut>): List<CarShortcut> =
  (0 until CAR_SHORTCUTS).map { shortcuts.getOrElse(it) { CarShortcut() } }

private val SPACES = Regex("\\s+")
