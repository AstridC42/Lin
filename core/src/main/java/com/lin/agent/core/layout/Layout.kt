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

package com.lin.agent.core.layout

/**
 * The two ways the app can be laid out. Same palette, same features; what differs is what the
 * first screen is.
 *
 *  - [INSTRUMENT]: voice first. A brass dial is home and shows what Yoru is doing; the
 *    conversation is a transcript under a small copy of it. The default.
 *  - [FOUNDRY]: chat first. The conversation is home, with a status line and a brass mic.
 */
enum class AppLayout(val id: String) {
  INSTRUMENT("instrument"),
  FOUNDRY("foundry");

  companion object {
    /** The layout stored under [id]; anything missing or unknown is the default. */
    fun from(id: String?): AppLayout = entries.firstOrNull { it.id == id } ?: INSTRUMENT
  }
}

/** What the dial shows. One at a time, in this order of precedence. */
enum class DialState {
  /** Nothing in flight, nothing said yet. */
  READY,
  /** The microphone is open. */
  LISTENING,
  /** A model is working out an answer. */
  THINKING,
  /** A tool is running. */
  WORKING,
  /** An answer has landed. */
  DONE,
  /** The last turn failed. */
  PROBLEM,
}

/**
 * What the dial should show for the conversation as it stands.
 *
 * An open microphone wins over everything: it is the one state the person is acting in, and
 * showing "thinking" over a live microphone would hide that it is still recording. A failure
 * wins over the rest for the opposite reason - it is the thing that needs them to look.
 */
fun dialState(
  listening: Boolean,
  inProgress: Boolean,
  toolRunning: Boolean,
  failed: Boolean,
  answered: Boolean,
): DialState =
  when {
    listening -> DialState.LISTENING
    failed && !inProgress -> DialState.PROBLEM
    inProgress && toolRunning -> DialState.WORKING
    inProgress -> DialState.THINKING
    answered -> DialState.DONE
    else -> DialState.READY
  }
