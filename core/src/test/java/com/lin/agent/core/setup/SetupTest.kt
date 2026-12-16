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

package com.lin.agent.core.setup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupTest {
  @Test
  fun nextSkipsWhatIsAlreadyDone() {
    assertEquals(SetupStep.BRAIN, nextStep(SetupStep.WELCOME, emptySet()))
    assertEquals(SetupStep.VOICE, nextStep(SetupStep.WELCOME, setOf(SetupStep.BRAIN, SetupStep.NOTIFICATIONS)))
    assertEquals(SetupStep.DONE, nextStep(SetupStep.WELCOME, checkedSteps.toSet()))
    assertEquals(SetupStep.BROWSER, nextStep(SetupStep.TOKEN, emptySet()))
    assertEquals(SetupStep.DONE, nextStep(SetupStep.BROWSER, emptySet()))
    assertEquals(SetupStep.DONE, nextStep(SetupStep.DONE, emptySet()))
  }

  @Test
  fun countsProgressAndEssentials() {
    assertEquals(0 to checkedSteps.size, progress(emptySet()))
    assertEquals(listOf(SetupStep.BRAIN, SetupStep.NOTIFICATIONS), missingEssentials(emptySet()))
    assertEquals(emptyList<SetupStep>(), missingEssentials(setOf(SetupStep.BRAIN, SetupStep.NOTIFICATIONS)))
  }

  @Test
  fun `the guided run is the welcome, the essentials and the end`() {
    assertEquals(listOf(SetupStep.WELCOME, SetupStep.BRAIN, SetupStep.NOTIFICATIONS, SetupStep.DONE), guidedSteps)
    assertTrue(isGuided(SetupStep.BRAIN))
    assertFalse(isGuided(SetupStep.NOTES))
  }

  @Test
  fun `everything cut from the run is still offered at the end`() {
    val later = laterSteps(emptySet())
    // Every checked step is either walked through or offered afterwards; none is lost.
    assertEquals(checkedSteps.toSet(), later.toSet() + guidedSteps.filter { it in checkedSteps }.toSet())
    assertTrue(SetupStep.NOTES in later)
    assertTrue(SetupStep.VOICE in later)
  }

  @Test
  fun `what is already done is not offered again`() {
    assertFalse(SetupStep.VOICE in laterSteps(setOf(SetupStep.VOICE)))
  }

  @Test
  fun `next skips an essential the phone already allows`() {
    assertEquals(SetupStep.BRAIN, nextGuided(SetupStep.WELCOME, emptySet()))
    assertEquals(SetupStep.NOTIFICATIONS, nextGuided(SetupStep.WELCOME, setOf(SetupStep.BRAIN)))
    // Everything essential already allowed: welcome straight to the end.
    assertEquals(SetupStep.DONE, nextGuided(SetupStep.WELCOME, setOf(SetupStep.BRAIN, SetupStep.NOTIFICATIONS)))
  }

  @Test
  fun `an optional step opened from the end list returns to the end`() {
    // NOTES is not in the guided run, so there is nothing after it but the end.
    assertEquals(SetupStep.DONE, nextGuided(SetupStep.NOTES, emptySet()))
  }
}
