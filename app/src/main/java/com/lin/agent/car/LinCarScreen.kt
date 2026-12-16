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
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.lin.agent.R
import com.lin.agent.core.car.CarShortcut
import com.lin.agent.core.car.carShortcutLabel
import com.lin.agent.core.car.carShortcutsFrom
import com.lin.agent.core.car.shownCarShortcuts
import com.lin.agent.voice.WakeService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the car screens need from the app, reached without an injected constructor. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CarDeps {
  fun reminders(): com.lin.agent.remind.ReminderBook

  fun relay(): com.lin.agent.notifications.NotificationRelay

  fun settings(): com.lin.agent.core.settings.SettingsRepository
}

internal fun carDeps(carContext: CarContext): CarDeps =
  EntryPointAccessors.fromApplication(carContext.applicationContext, CarDeps::class.java)

internal fun settingsOf(carContext: CarContext): com.lin.agent.core.settings.SettingsRepository =
  carDeps(carContext).settings()

/**
 * The screen Yoru opens on in a car: a microphone and four tiles.
 *
 * Five large targets and nothing else, because a car screen is read in the half second somebody
 * is not looking at the road. Everything that was ever on this screen and is not one of those
 * five has moved to [CarNowScreen], one tap away.
 *
 * **The microphone** is the whole point. In a car there is no keyboard and no reason to look at
 * a screen, so the first thing on it is a button that starts listening, and then "Hey Yoru,
 * what's the traffic like" is answered out loud.
 *
 * **The four tiles** are for the questions somebody asks every drive. Each one carries a
 * sentence and asks Yoru exactly that, through the same car conversation a spoken question goes
 * through - so the answer is read out by the car, and a tile is never a code path that could
 * work when the real one does not. What they say is the driver's choice, set on the phone or,
 * standing still, here: see [CarEditScreen].
 */
class LinCarScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

  private var shortcuts: List<CarShortcut> = emptyList()

  init {
    lifecycle.addObserver(this)
  }

  override fun onStart(owner: LifecycleOwner) {
    lifecycleScope.launch {
      val settings = settingsOf(carContext)
      shortcuts =
        carShortcutsFrom(
          runCatching { settings.carShortcuts.first() }.getOrNull(),
          defaultCarShortcuts(carContext),
        )
      invalidate()
      // Opening Yoru in the car puts the conversation back if it is switched on and was
      // dismissed, so there is always a message to reply to.
      val wanted = runCatching { settings.carChat.first() }.getOrDefault(false)
      if (wanted && !CarChat.isShowing(carContext)) CarChat.greet(carContext)
    }
  }

  override fun onGetTemplate(): Template {
    val list = ItemList.Builder()
    list.addItem(micTile())
    // The microphone has one of the places, so the tiles fill what is left. A host that says it
    // shows four leaves room for three, and the three that are shown are the first three: the
    // order on this screen is the order they were set in, which is the only order a driver can
    // learn by heart.
    val room = (roomForTiles() - 1).coerceAtLeast(0)
    for (shortcut in shownCarShortcuts(shortcuts).take(room)) {
      list.addItem(
        GridItem.Builder()
          .setTitle(carShortcutLabel(shortcut))
          .setImage(icon(R.drawable.ic_car_tile))
          .setOnClickListener { ask(shortcut) }
          .build()
      )
    }

    return GridTemplate.Builder()
      .setSingleList(list.build())
      .setTitle(carContext.getString(R.string.app_name))
      .setHeaderAction(Action.APP_ICON)
      .setActionStrip(
        ActionStrip.Builder()
          .addAction(
            Action.Builder()
              .setTitle(carContext.getString(R.string.car_now))
              .setOnClickListener { screenManager.push(CarNowScreen(carContext)) }
              .build()
          )
          .addAction(
            Action.Builder()
              .setTitle(carContext.getString(R.string.car_edit))
              .setOnClickListener { editPressed() }
              .build()
          )
          .build()
      )
      .build()
  }

  /** How many tiles the host says it will show. Asked, never assumed. */
  private fun roomForTiles(): Int =
    runCatching {
        carContext
          .getCarService(ConstraintManager::class.java)
          .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_GRID)
      }
      .getOrDefault(5)
      .coerceAtLeast(1)

  private fun micTile(): GridItem =
    GridItem.Builder()
      .setTitle(
        carContext.getString(if (WakeService.isListening) R.string.car_speak_stop else R.string.car_speak)
      )
      .setImage(icon(if (WakeService.isListening) R.drawable.ic_stop else R.drawable.ic_mic))
      .setOnClickListener { micPressed() }
      .build()

  private fun icon(drawable: Int): CarIcon =
    CarIcon.Builder(IconCompat.createWithResource(carContext, drawable)).build()

  /**
   * Asks Yoru the tile's question, through the car conversation.
   *
   * The answer arrives as a message the car announces and reads out, which is the one hands-free
   * loop Android Auto leaves open to an app like this one. Without notifications there is
   * nowhere for the answer to go, and saying so is better than a tile that appears to work.
   */
  private fun ask(shortcut: CarShortcut) {
    if (
      carContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      say(R.string.car_needs_notifications)
      return
    }
    val sent = runCatching { CarChatWorker.enqueue(carContext, shortcut.say) }
    if (sent.isFailure) {
      Log.w(TAG, "The car could not ask Yoru", sent.exceptionOrNull())
      say(R.string.car_shortcut_failed)
    } else {
      say(R.string.car_asked)
    }
  }

  /**
   * Changing the tiles is only offered to a car that has said it is standing still.
   *
   * Asked of the car each time rather than drawn into the screen, so the answer is the one that
   * was true when the button was pressed rather than when the screen was built. A car that will
   * not say its speed counts as moving - see [Parked] - and the message sends them to the
   * phone, where the editor takes anything they can type.
   */
  private fun editPressed() {
    Parked.ask(carContext) { parked ->
      if (parked == true) screenManager.push(CarEditScreen(carContext))
      else say(R.string.car_edit_parked)
    }
  }

  private fun micPressed() {
    if (
      carContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      // The host asks on the phone and tells the driver to look at it, which is the only way
      // this can go: a permission dialog is not something a car screen may draw.
      runCatching {
        carContext.requestPermissions(listOf(Manifest.permission.RECORD_AUDIO)) { granted, _ ->
          if (Manifest.permission.RECORD_AUDIO in granted) startListening() else say(R.string.car_screen_no_mic)
        }
      }
        .onFailure { say(R.string.car_screen_no_mic) }
      return
    }

    if (WakeService.isListening) {
      WakeService.stop(carContext)
      say(R.string.car_screen_stopped)
    } else {
      startListening()
    }
    invalidate()
  }

  /**
   * Opens the microphone, and says so if it cannot.
   *
   * The failure is a real one rather than defensive habit: a microphone foreground service may
   * not be started from the background, and whether the car host binding this app counts as
   * the foreground is the host's business, not ours. If Android refuses, the driver is told to
   * use the notification on the phone - which is the path that is always allowed - instead of
   * pressing a button that silently does nothing.
   */
  private fun startListening() {
    val started =
      runCatching { carContext.startForegroundService(Intent(carContext, WakeService::class.java)) }
    if (started.isFailure) {
      Log.w(TAG, "The car could not open the microphone", started.exceptionOrNull())
      CarNotification.show(carContext, true)
      say(R.string.car_screen_use_notification)
    } else {
      say(R.string.car_screen_listening)
    }
    invalidate()
  }

  private fun say(text: Int) {
    runCatching { CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show() }
  }

  private companion object {
    const val TAG = "LinCarScreen"
  }
}
