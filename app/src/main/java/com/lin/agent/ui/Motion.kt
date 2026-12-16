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

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/**
 * How things move in Yoru, in one place.
 *
 * There were seven different durations across two screens, none of them chosen in relation to
 * any other - 140, 200, 220, 260, 320. Individually each looked fine. Together they are why
 * an app can feel assembled rather than designed: the same gesture takes a different length of
 * time depending on which screen it happens on, and nobody can say why, including whoever
 * wrote it.
 *
 * Three durations, and a rule for picking between them: how far did the thing travel, and how
 * much of the screen changed. Anything that needs a fourth is a sign the thing being animated
 * is doing something unusual, which is worth noticing rather than papering over.
 */
internal object Motion {

  /** A chevron turning, a switch, a label swapping. Short enough not to be waited on. */
  const val QUICK = 160

  /** A section opening, a card appearing, content changing inside a screen. */
  const val STANDARD = 240

  /** A whole page sliding in or out. The only one long enough to read as a journey. */
  const val PAGE = 300

  /**
   * Slowing into place, which is what almost everything here does.
   *
   * Things that arrive decelerate: they come in fast and settle. Things that leave need no
   * such care - nobody watches an exit - so they use [leaving], which is quicker and does not
   * linger in front of what is arriving.
   */
  val arriving: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

  val leaving: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

  fun <T> arrive(duration: Int = STANDARD, delay: Int = 0): FiniteAnimationSpec<T> =
    tween(duration, delayMillis = delay, easing = arriving)

  fun <T> leave(duration: Int = QUICK): FiniteAnimationSpec<T> = tween(duration, easing = leaving)
}
