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

package com.lin.agent.core.backend

/**
 * How long a decision about which model answers stays good.
 *
 * Deciding costs a round trip to the server, so it is remembered. But what was decided goes stale
 * in both directions: a server that was asleep when the app opened may be up a minute later, and
 * one that was up may not be. Without an expiry the app kept using the phone's model until a
 * setting was changed, and kept sending turns at a server that had gone.
 *
 * - Standing in for the server (the phone is answering because the server was not there): look
 *   again soon, so Yoru goes back to the server as soon as it is back.
 * - On the server: look again now and then, and at once when the network changes.
 * - On the phone because that was the choice: never expires.
 */
fun readinessExpired(
  standingIn: Boolean,
  onServer: Boolean,
  ageMs: Long,
  /** How many times in a row the server has been looked for and not found. */
  missedChecks: Int = 0,
): Boolean =
  when {
    standingIn -> ageMs >= standInExpiry(missedChecks)
    onServer -> ageMs >= SERVER_MS
    else -> false
  }

/**
 * How long to wait before looking for a server that was not there, after [missedChecks] goes in
 * a row.
 *
 * Looking is not free. A server that has gone is found to have gone by waiting out a connection
 * timeout, and that wait happens before the question is sent - so a driver whose server is at
 * home pays it on every question for the whole drive. Checking every forty-five seconds for an
 * hour is sixty of those waits to learn the same thing sixty times.
 *
 * So the gap grows: soon at first, because a server that was asleep is often up a minute later,
 * then backing off to [STAND_IN_MAX_MS]. It never stops looking, and it is reset the moment the
 * phone joins a network - which is the event that actually changes the answer, and the reason
 * coming home does not leave Yoru standing in for a server that is three feet away.
 */
fun standInExpiry(missedChecks: Int): Long {
  if (missedChecks <= 0) return STAND_IN_MS
  // 45s, 90s, 3m, 6m, then held.
  val doubled = STAND_IN_MS shl missedChecks.coerceAtMost(8)
  return doubled.coerceAtMost(STAND_IN_MAX_MS)
}

/** Forty-five seconds: soon enough to feel like it noticed, rare enough to nag a dead server. */
const val STAND_IN_MS = 45_000L

/** Six minutes: the longest Yoru goes without looking for a server that keeps not being there. */
const val STAND_IN_MAX_MS = 6 * 60_000L

/** Ten minutes. */
const val SERVER_MS = 10 * 60_000L
