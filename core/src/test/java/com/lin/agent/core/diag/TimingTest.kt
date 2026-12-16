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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimingTest {

  @Test
  fun `a whole turn reads as its three parts`() {
    val said = describeTiming(TurnTiming(loadMs = 48_000, firstTokenMs = 21_000, generateMs = 4_000, tokens = 30))
    assertEquals("load 48s · first word 21s · 7.5 tok/s", said)
  }

  @Test
  fun `a model already in memory has no load to report`() {
    val said = describeTiming(TurnTiming(loadMs = 0, firstTokenMs = 1_400, generateMs = 2_000, tokens = 20))
    assertEquals("first word 1.4s · 10.0 tok/s", said)
  }

  @Test
  fun `there is no rate until there is something to divide`() {
    assertNull(rateOf(TurnTiming(tokens = 1, generateMs = 500)))
    assertNull(rateOf(TurnTiming(tokens = 40, generateMs = 0)))
    assertEquals("20.0", rateOf(TurnTiming(tokens = 40, generateMs = 2_000)))
  }

  @Test
  fun `a turn with nothing measured says nothing`() {
    assertTrue(TurnTiming().isEmpty)
    assertEquals("", describeTiming(TurnTiming()))
  }
}
