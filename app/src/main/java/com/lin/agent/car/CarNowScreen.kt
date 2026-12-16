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

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.lin.agent.R
import com.lin.agent.core.car.CarInfo
import com.lin.agent.core.car.CarLine
import com.lin.agent.core.car.carPane
import com.lin.agent.core.media.chooseSession
import com.lin.agent.core.remind.whenInWords
import com.lin.agent.model.activeControllers
import com.lin.agent.model.asSession
import com.lin.agent.voice.WakeService
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * What is worth knowing while driving: the next reminder, who is waiting for a reply, what is
 * playing.
 *
 * A screen of its own rather than part of the first one. The screen Yoru opens on is a
 * microphone and four tiles and nothing else - five things somebody can hit without reading -
 * and a list of today's facts does not belong beside them however useful it is. It is one tap
 * away, where somebody who wants it can go and look.
 */
class CarNowScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

  private var lines: Map<CarInfo, CarLine> = emptyMap()

  init {
    lifecycle.addObserver(this)
  }

  /**
   * Read when the screen appears rather than kept up to date.
   *
   * A car screen is looked at for a second at a time, and the host redraws it when it comes
   * back to the front. Watching three flows to keep a screen fresh that nobody is looking at
   * would cost battery in exchange for nothing.
   */
  override fun onStart(owner: LifecycleOwner) {
    lifecycleScope.launch {
      lines = runCatching { gather() }.getOrDefault(emptyMap())
      invalidate()
    }
  }

  override fun onGetTemplate(): Template {
    val rows = carPane(lines, roomForRows())

    // A pane with no rows is not a legal template - it throws - so with nothing to say this
    // falls back to a message. That is also the honest answer to a host that says there is room
    // for nothing: see carPane, where a limit of nothing is an answer rather than an error.
    if (rows.isEmpty()) {
      return MessageTemplate.Builder(carContext.getString(R.string.car_screen_idle))
        .setTitle(carContext.getString(R.string.car_now))
        .setHeaderAction(Action.BACK)
        .build()
    }

    val pane = Pane.Builder()
    rows.forEach { line ->
      val row = Row.Builder().setTitle(line.title)
      if (line.detail.isNotBlank()) row.addText(line.detail)
      pane.addRow(row.build())
    }

    return PaneTemplate.Builder(pane.build())
      .setTitle(carContext.getString(R.string.car_now))
      .setHeaderAction(Action.BACK)
      .build()
  }

  /** How many rows the host says it will show. Asked, never assumed. */
  private fun roomForRows(): Int =
    runCatching {
        carContext
          .getCarService(ConstraintManager::class.java)
          .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PANE)
      }
      .getOrDefault(2)

  /** What is worth knowing, in the words the car shows. The order is [CarInfo]'s. */
  private suspend fun gather(): Map<CarInfo, CarLine> {
    val found = mutableMapOf<CarInfo, CarLine>()
    val deps = carDeps(carContext)

    if (
      carContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      found[CarInfo.TROUBLE] =
        CarLine(
          carContext.getString(R.string.car_screen_trouble_mic),
          carContext.getString(R.string.car_screen_trouble_mic_detail),
        )
    }

    if (WakeService.isListening) {
      found[CarInfo.LISTENING] =
        CarLine(
          carContext.getString(R.string.car_screen_row_listening),
          carContext.getString(R.string.car_screen_row_listening_detail),
        )
    }

    val now = System.currentTimeMillis()
    deps.reminders().ahead(now).firstOrNull()?.let {
      found[CarInfo.REMINDER] = CarLine(it.text, whenInWords(it.atMillis, now, ZoneId.systemDefault()))
    }

    val waiting = deps.relay().repliable.value
    if (waiting.isNotEmpty()) {
      found[CarInfo.MESSAGES] =
        CarLine(
          carContext.resources.getQuantityString(
            R.plurals.car_screen_waiting,
            waiting.size,
            waiting.size,
          ),
          waiting.map { it.from }.distinct().take(3).joinToString(", "),
        )
    }

    // Best effort: seeing what is playing needs notification access, and a car screen is not
    // the place to ask for it. Without it this row is simply absent.
    runCatching {
        activeControllers(carContext)?.map { it.asSession(carContext) }?.let(::chooseSession)
      }
      .getOrNull()
      ?.let { session ->
        val what = listOf(session.title, session.artist).filter { it.isNotBlank() }
        if (what.isNotEmpty()) {
          found[CarInfo.PLAYING] = CarLine(what.first(), what.drop(1).joinToString(" - "))
        }
      }

    return found
  }
}
