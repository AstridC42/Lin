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

package com.lin.agent.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.lin.agent.R
import com.lin.agent.core.car.CAR_SHORTCUTS
import com.lin.agent.core.car.CarShortcut
import com.lin.agent.core.car.carShortcutLabel
import com.lin.agent.core.car.carShortcutsFrom
import com.lin.agent.core.car.carShortcutsToStore
import com.lin.agent.core.car.withCarShortcut
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The four tiles, listed so one can be chosen and changed. Reached only from a car that has
 * said it is standing still - see [Parked] - and never while moving.
 *
 * Nothing here types. A head unit has no keyboard, so a tile is set from a fixed list of things
 * Yoru can be asked, or cleared. Writing your own words is the phone's job, where there is a
 * keyboard and somebody is not behind a wheel.
 */
class CarEditScreen(carContext: CarContext) : Screen(carContext) {

  private var shortcuts: List<CarShortcut> = emptyList()

  init {
    read()
  }

  private fun read() {
    lifecycleScope.launch {
      val stored = runCatching { settingsOf(carContext).carShortcuts.first() }.getOrNull()
      shortcuts = carShortcutsFrom(stored, defaultCarShortcuts(carContext))
      invalidate()
    }
  }

  override fun onGetTemplate(): Template {
    val list = ItemList.Builder()
    val shown = shortcuts.ifEmpty { List(CAR_SHORTCUTS) { CarShortcut() } }
    shown.forEachIndexed { slot, shortcut ->
      list.addItem(
        Row.Builder()
          .setTitle(carContext.getString(R.string.car_edit_slot, (slot + 1).toString()))
          .addText(
            if (shortcut.isEmpty) carContext.getString(R.string.car_edit_empty)
            else carShortcutLabel(shortcut)
          )
          .setBrowsable(true)
          .setOnClickListener { screenManager.push(CarPickScreen(carContext, slot, ::save)) }
          .build()
      )
    }
    return ListTemplate.Builder()
      .setSingleList(list.build())
      .setTitle(carContext.getString(R.string.car_edit_title))
      .setHeaderAction(Action.BACK)
      .build()
  }

  /** Writes one slot and comes back to the list, which re-reads what was stored. */
  private fun save(slot: Int, shortcut: CarShortcut) {
    lifecycleScope.launch {
      val settings = settingsOf(carContext)
      val now = carShortcutsFrom(runCatching { settings.carShortcuts.first() }.getOrNull(), defaultCarShortcuts(carContext))
      runCatching { settings.setCarShortcuts(carShortcutsToStore(withCarShortcut(now, slot, shortcut))) }
      read()
    }
  }
}

/** What one tile asks: a list of sentences Yoru understands, and the way to empty the tile. */
class CarPickScreen(
  carContext: CarContext,
  private val slot: Int,
  private val onPick: (Int, CarShortcut) -> Unit,
) : Screen(carContext) {

  override fun onGetTemplate(): Template {
    val list = ItemList.Builder()
    for (suggestion in carSuggestions(carContext)) {
      list.addItem(
        Row.Builder()
          .setTitle(suggestion)
          .setOnClickListener {
            // The label is the first couple of words, which is all a tile has room for; the
            // whole sentence is what Yoru is asked.
            onPick(slot, CarShortcut(label = tileLabel(suggestion), say = suggestion))
            screenManager.pop()
          }
          .build()
      )
    }
    list.addItem(
      Row.Builder()
        .setTitle(carContext.getString(R.string.car_edit_clear))
        .setOnClickListener {
          onPick(slot, CarShortcut())
          screenManager.pop()
        }
        .build()
    )
    return ListTemplate.Builder()
      .setSingleList(list.build())
      .setTitle(carContext.getString(R.string.car_edit_pick))
      .setHeaderAction(Action.BACK)
      .build()
  }

  /** A sentence as a tile's word or two: the first two words, without their punctuation. */
  private fun tileLabel(suggestion: String): String =
    suggestion.trim().trimEnd('?', '.', '!').split(' ').take(2).joinToString(" ")
}
