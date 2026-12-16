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

package com.lin.agent.core.diag

/**
 * How long a turn actually took, in the three parts that are worth telling apart.
 *
 * Written because three rounds of guessing did not settle where the time goes on a phone, and
 * the one observation that mattered - that a 2.6 GB model and a 4.4 GB one load and answer in
 * the same time - cannot be explained by anything that scales with the model. Something fixed
 * dominates, and the only way to find out which fixed thing is to measure the parts separately
 * on the phone that is slow.
 *
 * - [loadMs]: reading the weights and preparing them for the accelerator. Zero when the model
 *   was already in memory, which is the number that says whether the prepared-model cache is
 *   being kept.
 * - [firstTokenMs]: from the question going in to the first word coming out, after any load.
 *   This is the prompt being read: the system prompt and every tool's description, which are
 *   the same size whichever model is loaded.
 * - [tokens] over [generateMs]: the speed people mean by "how fast is it". A smaller model
 *   should be faster here and nowhere else.
 */
data class TurnTiming(
  val loadMs: Long = 0,
  val firstTokenMs: Long = 0,
  val generateMs: Long = 0,
  val tokens: Int = 0,
) {
  /** Nothing worth showing: a turn that was answered without a model, or stopped at once. */
  val isEmpty: Boolean
    get() = loadMs <= 0 && firstTokenMs <= 0 && tokens <= 0
}

/**
 * The line shown under an answer, e.g. `load 48s · first word 21s · 7.4 tok/s`.
 *
 * Each part only when there is something to say about it: a model already in memory has no load
 * to report, and a turn that was stopped before a second word has no rate worth printing.
 */
fun describeTiming(timing: TurnTiming): String {
  val parts = buildList {
    if (timing.loadMs > 0) add("load ${seconds(timing.loadMs)}")
    if (timing.firstTokenMs > 0) add("first word ${seconds(timing.firstTokenMs)}")
    val rate = rateOf(timing)
    if (rate != null) add("$rate tok/s")
  }
  return parts.joinToString(" · ")
}

/** Tokens per second to one decimal place, or null when there is not enough to divide. */
fun rateOf(timing: TurnTiming): String? {
  if (timing.tokens < 2 || timing.generateMs <= 0) return null
  val rate = timing.tokens * 1000.0 / timing.generateMs
  return ((rate * 10).toLong() / 10.0).toString()
}

/** Seconds to one decimal below ten, whole seconds above: `1.4s`, `48s`. */
private fun seconds(ms: Long): String {
  val value = ms / 1000.0
  return if (value < 10) "${(value * 10).toLong() / 10.0}s" else "${value.toLong()}s"
}
