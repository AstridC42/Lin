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

import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat

/**
 * Whether the car is standing still, asked of the car itself.
 *
 * Used for one thing: whether Yoru's shortcuts may be changed on the car's own screen. Reading a
 * list of settings at 70mph is exactly what a car screen must not let anybody do, so the answer
 * has to come from the vehicle rather than from a guess.
 *
 * **An unknown speed is a no.** Plenty of hosts will not report speed - the desktop head unit
 * does not, and a car that has not granted the permission does not - and there is no safe way
 * to read that silence as "parked". So the answer is null, the car screen says to use the
 * phone, and nothing is lost: the phone's editor is the full one anyway.
 *
 * The listener is removed as soon as it answers, and after [TIMEOUT] either way. A speed
 * listener left running would have the host waking this app for every change in speed for the
 * whole drive, to answer a question nobody is asking any more.
 */
object Parked {

  /** How long to wait for the car to answer before treating the speed as unknown. */
  private const val TIMEOUT = 1_200L

  /**
   * Asks, and calls [onAnswer] exactly once on the main thread: true for standing still, false
   * for moving, null for a car that will not say.
   */
  fun ask(carContext: CarContext, onAnswer: (Boolean?) -> Unit) {
    val handler = Handler(Looper.getMainLooper())
    var done = false
    // Everything below may be called twice - by the car and by the timeout - and must act once.
    val finish = { answer: Boolean? ->
      if (!done) {
        done = true
        onAnswer(answer)
      }
    }

    val info =
      runCatching { carContext.getCarService(CarHardwareManager::class.java).carInfo }.getOrNull()
    if (info == null) {
      finish(null)
      return
    }

    lateinit var listener: (Speed) -> Unit
    val remove = { runCatching { info.removeSpeedListener(listener) } }
    listener = { speed ->
      remove()
      finish(stoppedFrom(speed))
    }
    val asked =
      runCatching { info.addSpeedListener(ContextCompat.getMainExecutor(carContext), listener) }
    if (asked.isFailure) {
      finish(null)
      return
    }
    handler.postDelayed(
      {
        remove()
        finish(null)
      },
      TIMEOUT,
    )
  }

  /**
   * Standing still, from what the car said.
   *
   * The raw speed is preferred over the displayed one: the display is rounded for a dial and
   * can read zero for a car that is still rolling. A value the car marks as unavailable or
   * unknown is treated as no answer at all rather than as zero.
   */
  private fun stoppedFrom(speed: Speed): Boolean? {
    val raw = usable(speed.rawSpeedMetersPerSecond) ?: usable(speed.displaySpeedMetersPerSecond)
    return raw?.let { com.lin.agent.core.car.mayEditShortcutsInCar(it) }
  }

  private fun usable(value: CarValue<Float>): Float? =
    value.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
}
