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

package com.lin.agent.core.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarShortcutsTest {

  private val defaults =
    listOf(
      CarShortcut("Traffic", "What's the traffic like?"),
      CarShortcut("Music", "Play something"),
    )

  @Test
  fun `there are always four slots`() {
    assertEquals(CAR_SHORTCUTS, carShortcutsFrom(null).size)
    assertEquals(CAR_SHORTCUTS, carShortcutsFrom("", defaults).size)
    assertEquals(CAR_SHORTCUTS, carShortcutsFrom(carShortcutsToStore(defaults)).size)
  }

  @Test
  fun `nothing stored falls back to the defaults the app supplies`() {
    val read = carShortcutsFrom(null, defaults)
    assertEquals("Traffic", read[0].label)
    assertEquals("Play something", read[1].say)
    assertTrue(read[2].isEmpty)
  }

  @Test
  fun `stored shortcuts round-trip, empty slots and all`() {
    val set = withCarShortcut(carShortcutsFrom(null, defaults), 3, CarShortcut("Home", "Navigate home"))
    val read = carShortcutsFrom(carShortcutsToStore(set))
    assertEquals(set, read)
    assertTrue(read[2].isEmpty)
    assertEquals("Navigate home", read[3].say)
  }

  @Test
  fun `clearing a slot leaves the others where they were`() {
    val all = carShortcutsFrom(null, defaults)
    val cleared = withCarShortcut(all, 0, CarShortcut())
    assertTrue(cleared[0].isEmpty)
    assertEquals("Music", cleared[1].label)
  }

  @Test
  fun `a slot outside the grid changes nothing`() {
    val all = carShortcutsFrom(null, defaults)
    assertEquals(all, withCarShortcut(all, 4, CarShortcut("No", "Nowhere")))
    assertEquals(all, withCarShortcut(all, -1, CarShortcut("No", "Nowhere")))
  }

  @Test
  fun `rubbish that was stored falls back whole rather than partly`() {
    assertEquals(carShortcutsFrom(null, defaults), carShortcutsFrom("not json at all", defaults))
  }

  @Test
  fun `a tile is one line, trimmed and bounded`() {
    val long = CarShortcut("  A label far longer than any car would ever show  ", "Ask\nthis\tplease  ")
    val read = carShortcutsFrom(carShortcutsToStore(listOf(long)))
    // Cut to the limit and then trimmed again, so a label never ends in a half word's space.
    assertEquals("A label far longer than", read[0].label)
    assertEquals("Ask this please", read[0].say)
  }

  @Test
  fun `the label falls back to the question when none was given`() {
    assertEquals("Play something", carShortcutLabel(CarShortcut("", "Play something")))
    assertEquals("Music", carShortcutLabel(CarShortcut("Music", "Play something")))
  }

  @Test
  fun `only the filled slots are drawn`() {
    val all = withCarShortcut(carShortcutsFrom(null, defaults), 3, CarShortcut("Home", "Navigate home"))
    assertEquals(listOf("Traffic", "Music", "Home"), shownCarShortcuts(all).map { it.label })
  }

  @Test
  fun `editing in the car needs a car that is known to be standing still`() {
    assertTrue(mayEditShortcutsInCar(0f))
    assertTrue(mayEditShortcutsInCar(0.2f))
    assertFalse(mayEditShortcutsInCar(2f))
    // A speed the host will not give is not a stopped car.
    assertFalse(mayEditShortcutsInCar(null))
    assertFalse(mayEditShortcutsInCar(Float.NaN))
  }
}
