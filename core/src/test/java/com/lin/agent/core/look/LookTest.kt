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

package com.lin.agent.core.look

import com.lin.agent.core.look.ThemeMode.Companion.dark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
  @Test
  fun `a stored id comes back as itself`() {
    for (theme in AppTheme.entries) assertEquals(theme, AppTheme.from(theme.id))
    for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.from(mode.id))
    for (size in TextSize.entries) assertEquals(size, TextSize.from(size.id))
  }

  @Test
  fun `nothing stored is the default`() {
    assertEquals(AppTheme.ASTRID, AppTheme.from(null))
    assertEquals(AppTheme.ASTRID, AppTheme.from(""))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.from(null))
    assertEquals(TextSize.NORMAL, TextSize.from(null))
  }

  @Test
  fun `a theme that no longer exists is the default, not a crash`() {
    assertEquals(AppTheme.ASTRID, AppTheme.from("brasswork-2024"))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.from("amoled"))
    assertEquals(TextSize.NORMAL, TextSize.from("huge"))
  }

  @Test
  fun `only system follows the phone`() {
    assertTrue(ThemeMode.SYSTEM.dark(systemIsDark = true))
    assertFalse(ThemeMode.SYSTEM.dark(systemIsDark = false))
    assertTrue(ThemeMode.DARK.dark(systemIsDark = false))
    assertFalse(ThemeMode.LIGHT.dark(systemIsDark = true))
  }

  @Test
  fun `the sizes are in order and normal is one`() {
    assertEquals(1f, TextSize.NORMAL.scale, 0f)
    val scales = TextSize.entries.map { it.scale }
    assertEquals(scales.sorted(), scales)
  }

  @Test
  fun `the default look is the one Yoru was drawn in`() {
    val look = Look()
    assertEquals(AppTheme.ASTRID, look.theme)
    assertEquals(ThemeMode.SYSTEM, look.mode)
    assertFalse(look.black)
  }
}
