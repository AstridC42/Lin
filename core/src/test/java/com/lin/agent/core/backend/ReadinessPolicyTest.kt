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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessPolicyTest {
  @Test
  fun aStandInIsReconsideredSoon() {
    assertFalse(readinessExpired(standingIn = true, onServer = false, ageMs = STAND_IN_MS - 1))
    assertTrue(readinessExpired(standingIn = true, onServer = false, ageMs = STAND_IN_MS))
  }

  @Test
  fun aHealthyServerIsReconsideredNowAndThen() {
    assertFalse(readinessExpired(standingIn = false, onServer = true, ageMs = SERVER_MS - 1))
    assertTrue(readinessExpired(standingIn = false, onServer = true, ageMs = SERVER_MS))
  }

  @Test
  fun aChoiceOfThePhoneNeverExpires() {
    assertFalse(readinessExpired(standingIn = false, onServer = false, ageMs = Long.MAX_VALUE))
  }

  @Test
  fun aNetworkChangeForcesAFreshLookAtAServerOrAStandIn() {
    // The app marks the decision as infinitely old when the network changes.
    assertTrue(readinessExpired(standingIn = true, onServer = false, ageMs = Long.MAX_VALUE))
    assertTrue(readinessExpired(standingIn = false, onServer = true, ageMs = Long.MAX_VALUE))
  }

  @Test
  fun `looking for a server that keeps not being there backs off, but never stops`() {
    assertEquals(STAND_IN_MS, standInExpiry(0))
    assertEquals(STAND_IN_MS * 2, standInExpiry(1))
    assertEquals(STAND_IN_MS * 4, standInExpiry(2))
    // Held at the cap rather than growing until Yoru never looks again.
    assertEquals(STAND_IN_MAX_MS, standInExpiry(9))
    assertEquals(STAND_IN_MAX_MS, standInExpiry(500))
  }

  @Test
  fun `a stand-in waits longer after each miss`() {
    // A minute in, one miss is not yet reason to look again; no misses, it would have been.
    assertTrue(readinessExpired(standingIn = true, onServer = false, ageMs = 60_000, missedChecks = 0))
    assertFalse(readinessExpired(standingIn = true, onServer = false, ageMs = 60_000, missedChecks = 1))
    assertTrue(readinessExpired(standingIn = true, onServer = false, ageMs = 10 * 60_000, missedChecks = 99))
  }
}
