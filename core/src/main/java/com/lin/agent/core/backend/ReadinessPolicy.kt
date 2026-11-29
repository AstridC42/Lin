/*
 * Copyright 2026 The Lin Authors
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
 *   again soon, so Lin goes back to the server as soon as it is back.
 * - On the server: look again now and then, and at once when the network changes.
 * - On the phone because that was the choice: never expires.
 */
fun readinessExpired(standingIn: Boolean, onServer: Boolean, ageMs: Long): Boolean =
  when {
    standingIn -> ageMs >= STAND_IN_MS
    onServer -> ageMs >= SERVER_MS
    else -> false
  }

/** Forty-five seconds: soon enough to feel like it noticed, rare enough not to nag a dead server. */
const val STAND_IN_MS = 45_000L

/** Ten minutes. */
const val SERVER_MS = 10 * 60_000L
