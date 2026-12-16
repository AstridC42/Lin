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

import android.content.Context
import com.lin.agent.R
import com.lin.agent.core.car.CAR_SHORTCUTS
import com.lin.agent.core.car.CarShortcut

/**
 * The words on Yoru's car tiles: the four a phone starts with, and what they can be changed to
 * from the car itself.
 *
 * Here rather than in the core module because they are sentences in the user's language, and
 * the core has no resources. The core decides what a shortcut *is* and how four of them behave;
 * this decides what they say on a phone nobody has set up yet.
 */

/** What the car screen shows before anybody has changed anything. */
fun defaultCarShortcuts(context: Context): List<CarShortcut> {
  val labels = context.resources.getStringArray(R.array.car_default_labels)
  val says = context.resources.getStringArray(R.array.car_default_says)
  return (0 until CAR_SHORTCUTS).map {
    CarShortcut(labels.getOrElse(it) { "" }, says.getOrElse(it) { "" })
  }
}

/**
 * What a tile may be set to from the car's own screen.
 *
 * A fixed list, because a car has no keyboard and typing is not something a head unit offers at
 * any speed. The phone's editor takes anything; this is the subset somebody can choose between
 * while sitting on a driveway.
 */
fun carSuggestions(context: Context): List<String> =
  context.resources.getStringArray(R.array.car_suggestions).toList()
