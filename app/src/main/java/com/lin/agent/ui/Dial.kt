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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lin.agent.R
import com.lin.agent.core.layout.DialState

/**
 * The brass dial: a bezel, a ring of ticks and one arc that says what Yoru is doing.
 *
 * Drawn in code rather than from an image so it takes the theme's colours (a light parchment
 * dial is the same drawing) and every number in it is the same fraction of its size at any size
 * - the large one on the home screen and the small one over a transcript are one composable.
 *
 * What the arc does, by state:
 *  - ready: a steady verdigris arc;
 *  - listening: a brass arc that breathes;
 *  - thinking: a verdigris stub that turns;
 *  - working: a copper stub that turns, faster;
 *  - done: the arc closed;
 *  - problem: a short red arc, still.
 *
 * Nothing here is the only signal: the same state is also written as a word wherever the dial
 * is shown, and described to a screen reader on the dial itself.
 */
@Composable
internal fun Dial(
  state: DialState,
  modifier: Modifier = Modifier,
  size: Dp = 280.dp,
  centre: @Composable BoxScope.() -> Unit = {},
) {
  val colors = MaterialTheme.colorScheme
  val rim = colors.outline
  val tick = colors.outline.copy(alpha = 0.55f)
  val track = colors.surfaceContainerHigh
  val face = colors.surfaceContainer
  val body = colors.surfaceContainerLow
  val line = colors.outlineVariant
  val live = colors.tertiary
  val brass = colors.primary
  val copper = colors.secondary
  val problem = colors.error

  // A turn each, so a tool that is running reads as busier than a model that is thinking.
  val turn = phase(active = state == DialState.THINKING, millis = 1600) +
    phase(active = state == DialState.WORKING, millis = 900)
  val breath = breathing(active = state == DialState.LISTENING)

  val described = stateWord(state)
  Box(
    modifier = modifier.size(size).semantics { contentDescription = described },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size)) {
      // Everything below is in units of a 280-wide dial.
      val u = this.size.minDimension / 280f
      val c = Offset(this.size.width / 2f, this.size.height / 2f)

      drawCircle(body, radius = 136f * u, center = c)
      drawCircle(rim, radius = 136f * u, center = c, style = Stroke(width = 3f * u))
      drawCircle(line, radius = 129f * u, center = c, style = Stroke(width = 1f * u))

      // The ticks: 72 short strokes, every sixth one longer.
      for (i in 0 until 72) {
        val angle = Math.toRadians(i * 5.0)
        val long = i % 6 == 0
        val inner = (if (long) 104f else 108f) * u
        val outer = 119f * u
        val dx = Math.sin(angle).toFloat()
        val dy = -Math.cos(angle).toFloat()
        drawLine(
          color = if (long) rim else tick,
          start = Offset(c.x + dx * inner, c.y + dy * inner),
          end = Offset(c.x + dx * outer, c.y + dy * outer),
          strokeWidth = (if (long) 2.5f else 1.8f) * u,
        )
      }

      val arcRadius = 94f * u
      val arcTopLeft = Offset(c.x - arcRadius, c.y - arcRadius)
      val arcSize = Size(arcRadius * 2, arcRadius * 2)
      val stroke = Stroke(width = 5f * u, cap = StrokeCap.Round)
      drawCircle(track, radius = arcRadius, center = c, style = Stroke(width = 5f * u))

      fun arc(colour: Color, start: Float, sweep: Float) =
        drawArc(colour, start, sweep, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke)

      when (state) {
        DialState.READY -> arc(live, -90f, 290f)
        DialState.DONE -> arc(live, -90f, 358f)
        DialState.LISTENING -> arc(brass, -90f, 120f + 230f * breath)
        DialState.THINKING -> arc(live, -90f + 360f * turn, 90f)
        DialState.WORKING -> arc(copper, -90f + 360f * turn, 110f)
        DialState.PROBLEM -> arc(problem, -90f, 70f)
      }

      drawCircle(face, radius = 72f * u, center = c)
      drawCircle(line, radius = 72f * u, center = c, style = Stroke(width = 1.5f * u))
      // The index mark at twelve o'clock, where the arc starts.
      drawCircle(brass, radius = 3.5f * u, center = Offset(c.x, c.y - 129f * u + 7f * u))
    }
    centre()
  }
}

/** The word for each state, shown beside the dial and read out for it. */
@Composable
internal fun stateWord(state: DialState): String =
  stringResource(
    when (state) {
      DialState.READY -> R.string.dial_ready
      DialState.LISTENING -> R.string.dial_listening
      DialState.THINKING -> R.string.dial_thinking
      DialState.WORKING -> R.string.dial_working
      DialState.DONE -> R.string.dial_done
      DialState.PROBLEM -> R.string.dial_problem
    }
  )

/** 0 to 1, over and over, only while [active]: an idle dial costs no frames. */
@Composable
private fun phase(active: Boolean, millis: Int): Float {
  if (!active) return 0f
  val transition = rememberInfiniteTransition(label = "dial")
  return transition
    .animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing)),
      label = "turn",
    )
    .value
}

/** 0 to 1 and back, slowly, like a held breath: for the open microphone. */
@Composable
private fun breathing(active: Boolean): Float {
  if (!active) return 0f
  val transition = rememberInfiniteTransition(label = "dial")
  return transition
    .animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
      label = "breath",
    )
    .value
}
