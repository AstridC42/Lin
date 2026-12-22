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

package com.lin.agent.core.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelNotesTest {
  @Test
  fun `a note comes back under any spelling of its channel`() {
    val notes = withChannelNote(emptyMap(), "Work", "Keep it short and skip the jokes.")
    assertEquals("Keep it short and skip the jokes.", channelNote(notes, "work"))
    assertEquals("Keep it short and skip the jokes.", channelNote(notes, "  WORK "))
    assertEquals("", channelNote(notes, "Home"))
  }

  @Test
  fun `storing and reading back gives the same notes`() {
    val notes =
      withChannelNote(withChannelNote(emptyMap(), "Work", "Short answers."), "בריאות", "ענה בעברית.")
    assertEquals(notes, channelNotesFrom(channelNotesTo(notes)))
  }

  @Test
  fun `rubbish in the settings file reads as no notes`() {
    assertEquals(emptyMap<String, String>(), channelNotesFrom(null))
    assertEquals(emptyMap<String, String>(), channelNotesFrom(""))
    assertEquals(emptyMap<String, String>(), channelNotesFrom("{{{"))
    assertEquals(emptyMap<String, String>(), channelNotesFrom("[1,2,3]"))
  }

  @Test
  fun `clearing a note leaves nothing behind`() {
    val notes = withChannelNote(emptyMap(), "Work", "Short answers.")
    val cleared = withChannelNote(notes, "Work", "   ")
    assertTrue(cleared.isEmpty())
    assertEquals("{}", channelNotesTo(cleared))
  }

  @Test
  fun `a note is one line and no longer than the cap`() {
    val notes = withChannelNote(emptyMap(), "Work", "Keep it\n\nshort.\t Please.")
    assertEquals("Keep it short. Please.", channelNote(notes, "Work"))
    val long = withChannelNote(emptyMap(), "Work", "x".repeat(LONGEST_CHANNEL_NOTE + 200))
    assertEquals(LONGEST_CHANNEL_NOTE, channelNote(long, "Work").length)
  }

  @Test
  fun `a channel with no name keeps no note`() {
    assertTrue(withChannelNote(emptyMap(), "", "Anything").isEmpty())
    assertTrue(withChannelNote(emptyMap(), "   ", "Anything").isEmpty())
  }

  @Test
  fun `the main chat gets no channel line at all`() {
    assertEquals("", channelPrompt("", ""))
    assertEquals("", channelPrompt("  ", "Short answers."))
  }

  @Test
  fun `a channel with no note still says where it is`() {
    assertEquals("This conversation is in the user's \"Work\" channel.", channelPrompt("Work", ""))
  }

  @Test
  fun `a note is quoted as an instruction and fenced to its channel`() {
    val prompt = channelPrompt("Work", "Keep it short.")
    assertTrue(prompt.contains("\"Work\" channel"))
    assertTrue(prompt.contains("Keep it short."))
    assertTrue(prompt.contains("this channel only"))
  }
}
