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

import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutTest {
  @Test
  fun `the instrument layout is the default for nothing stored and for nonsense`() {
    assertEquals(AppLayout.INSTRUMENT, AppLayout.from(null))
    assertEquals(AppLayout.INSTRUMENT, AppLayout.from(""))
    assertEquals(AppLayout.INSTRUMENT, AppLayout.from("sparkles"))
  }

  @Test
  fun `a stored id round-trips`() {
    for (layout in AppLayout.entries) assertEquals(layout, AppLayout.from(layout.id))
  }

  @Test
  fun `an open microphone wins over a turn in flight`() {
    assertEquals(DialState.LISTENING, dialState(listening = true, inProgress = true, toolRunning = true, failed = true, answered = true))
  }

  @Test
  fun `a failed turn shows as a problem, but not while another is running`() {
    assertEquals(DialState.PROBLEM, dialState(listening = false, inProgress = false, toolRunning = false, failed = true, answered = true))
    assertEquals(DialState.THINKING, dialState(listening = false, inProgress = true, toolRunning = false, failed = true, answered = false))
  }

  @Test
  fun `a running tool is working and a quiet model is thinking`() {
    assertEquals(DialState.WORKING, dialState(listening = false, inProgress = true, toolRunning = true, failed = false, answered = false))
    assertEquals(DialState.THINKING, dialState(listening = false, inProgress = true, toolRunning = false, failed = false, answered = false))
  }

  @Test
  fun `done after an answer and ready before anything`() {
    assertEquals(DialState.DONE, dialState(listening = false, inProgress = false, toolRunning = false, failed = false, answered = true))
    assertEquals(DialState.READY, dialState(listening = false, inProgress = false, toolRunning = false, failed = false, answered = false))
  }
}
