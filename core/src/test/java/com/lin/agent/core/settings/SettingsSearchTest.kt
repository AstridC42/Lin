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

package com.lin.agent.core.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

  private val notes = listOf("Notes", "Data", "obsidian vault folder markdown")

  @Test
  fun `a prefix is enough, so nobody has to finish the word`() {
    assertTrue(settingMatches("obsid", notes))
    assertTrue(settingMatches("note", notes))
    assertTrue(settingMatches("Notes", notes))
  }

  @Test
  fun `every word typed has to match, because that is what typing a second word means`() {
    assertTrue(settingMatches("notes folder", notes))
    assertFalse(settingMatches("notes bluetooth", notes))
  }

  @Test
  fun `the middle of a word is not a match`() {
    // Otherwise "car" finds "scarcity" and the search teaches people to ignore it.
    assertFalse(settingMatches("ard", listOf("Qdrant")))
    assertTrue(settingMatches("qd", listOf("Qdrant")))
  }

  @Test
  fun `punctuation separates words on both sides`() {
    assertTrue(settingMatches("wi-fi", listOf("Wi-Fi and Bluetooth")))
    assertTrue(settingMatches("fi", listOf("Wi-Fi and Bluetooth")))
    assertTrue(settingMatches("do not disturb", listOf("Sound: do-not-disturb")))
  }

  @Test
  fun `case and surrounding space do not matter`() {
    assertTrue(settingMatches("  VOICE  ", listOf("Voice and speech")))
  }

  @Test
  fun `nothing to search for, or nothing to search in, matches nothing`() {
    assertFalse(settingMatches("", notes))
    assertFalse(settingMatches("   ", notes))
    assertFalse(settingMatches("notes", emptyList()))
    assertFalse(settingMatches("notes", listOf("   ")))
  }

  @Test
  fun `one character is not a search`() {
    assertFalse(isSearching("n"))
    assertFalse(isSearching(" "))
    assertTrue(isSearching("no"))
  }
}
