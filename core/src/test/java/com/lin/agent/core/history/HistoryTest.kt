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

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HistoryTest {

  private val zone = ZoneId.of("Asia/Jerusalem")
  private fun at(day: Int, hour: Int) = LocalDateTime.of(2026, 10, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

  @Test
  fun `a conversation is called by its first question`() {
    val lines = listOf(SavedLine(false, "Hello"), SavedLine(true, "What are the specs of the Orin Nano?"), SavedLine(true, "later"))
    assertEquals("What are the specs of the Orin Nano?", chatTitle(lines))
  }

  @Test
  fun `a long first question is cut at a word`() {
    val title = chatTitle(listOf(SavedLine(true, "search the web and tell me everything about the Jetson Orin Nano Super developer kit")))
    assertEquals("search the web and tell me everything about the…", title)
  }

  @Test
  fun `no question yet is a new conversation`() {
    assertEquals("New conversation", chatTitle(emptyList()))
  }

  @Test
  fun `saving again replaces, most recent first, capped`() {
    val a = SavedChat("a", "A", 1, listOf(SavedLine(true, "x")))
    val b = SavedChat("b", "B", 2, listOf(SavedLine(true, "y")))
    val list = withChat(withChat(emptyList(), a), b)
    assertEquals(listOf("b", "a"), list.map { it.id })
    val again = withChat(list, a.copy(updatedAt = 3))
    assertEquals(listOf("a", "b"), again.map { it.id })
    assertEquals(1, withChat(again, b.copy(updatedAt = 4), keep = 1).size)
  }

  @Test
  fun `search finds every word in title or text`() {
    val chats =
      listOf(
        SavedChat("a", "Orin Nano specs", 1, listOf(SavedLine(true, "specs please"), SavedLine(false, "67 TOPS"))),
        SavedChat("b", "Dinner ideas", 2, listOf(SavedLine(true, "pasta?"))),
      )
    assertEquals(listOf("a"), searchChats(chats, "orin TOPS").map { it.id })
    assertEquals(2, searchChats(chats, "  ").size)
    assertEquals(0, searchChats(chats, "orin pasta").size)
  }

  @Test
  fun `conversations are grouped by the day they were last touched`() {
    val now = at(19, 12)
    assertEquals(When.TODAY, whenHeading(at(19, 1), now, zone))
    assertEquals(When.YESTERDAY, whenHeading(at(18, 23), now, zone))
    assertEquals(When.THIS_WEEK, whenHeading(at(14, 9), now, zone))
    assertEquals(When.OLDER, whenHeading(at(10, 9), now, zone))
  }

  @Test
  fun `history survives a round trip, and a damaged row does not take the rest`() {
    val chats = listOf(SavedChat("a", "A", 5, listOf(SavedLine(true, "hi"), SavedLine(false, "hello"))))
    assertEquals(chats, chatsFrom(storedChats(chats)))
    val damaged = """[{"id":"","lines":[]},{"id":"b","title":"B","at":2,"lines":[{"u":true,"t":"q"}]},"junk"]"""
    assertEquals(listOf("b"), chatsFrom(damaged).map { it.id })
    assertEquals(emptyList<SavedChat>(), chatsFrom("{not json"))
  }

  @Test
  fun `the model is named the way a person would say it`() {
    assertEquals("gemma-4-12B · server", shortModelName("hf.co/unsloth/gemma-4-12B-it-qat-GGUF:UD-Q4_K_XL · server"))
    // An Ollama tag is the size, and stays.
    assertEquals("qwen3:32b · server", shortModelName("qwen3:32b · server"))
    assertEquals("Gemma 4 E2B", shortModelName("Gemma 4 E2B"))
  }

  @Test
  fun `a conversation without a channel is the main chat, and reads back as one`() {
    // Every conversation saved before channels existed. Absent has to mean the main chat.
    val old = """[{"id":"a","title":"A","at":5,"lines":[{"u":true,"t":"hi"}]}]"""
    assertEquals(listOf(""), chatsFrom(old).map { it.channel })
    val chats = listOf(SavedChat("a", "A", 5, listOf(SavedLine(true, "hi")), "Work"))
    assertEquals(chats, chatsFrom(storedChats(chats)))
    // And the main chat's rows stay as small as they were.
    assertFalse(storedChats(listOf(SavedChat("a", "A", 5, listOf()))).contains("channel"))
  }

  @Test
  fun `the channels are the ones talked in, most recent first`() {
    val chats =
      listOf(
        SavedChat("a", "A", 10, listOf(), "Work"),
        SavedChat("b", "B", 30, listOf(), "Car"),
        SavedChat("c", "C", 20, listOf(), "Work"),
        SavedChat("d", "D", 40, listOf()),
      )
    assertEquals(listOf("Car", "Work"), channelsOf(chats).map { it.name })
    assertEquals(listOf(30L, 20L), channelsOf(chats).map { it.updatedAt })
    assertEquals(listOf(1, 2), channelsOf(chats).map { it.conversations })
    assertEquals(listOf("d"), chatsIn(chats, "").map { it.id })
    assertEquals(listOf("c", "a"), chatsIn(chats, "Work").map { it.id })
  }

  @Test
  fun `one subject spelled two ways is one channel, kept as last written`() {
    val chats =
      listOf(SavedChat("a", "A", 10, listOf(), "work"), SavedChat("b", "B", 20, listOf(), " Work "))
    val channels = channelsOf(chats)
    assertEquals(1, channels.size)
    assertEquals("Work", channels[0].name)
    assertEquals(2, channels[0].conversations)
    assertEquals(listOf("b", "a"), chatsIn(chats, "WORK").map { it.id })
  }

  @Test
  fun `a channel name is one line, and nothing is not a channel`() {
    assertEquals("Work trips", channelName("  Work\n  trips  "))
    assertEquals("", channelName("   "))
    assertEquals("", channelName(" ... "))
    // Cut at a word, and never longer than the drawer can show.
    assertEquals("The one about the thing we talked about", channelName("The one about the thing we talked about last week"))
    assertEquals(10, channelName("abcdefghijklmnop", longest = 10).length)
  }
}
