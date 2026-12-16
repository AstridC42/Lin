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

package com.lin.agent.core.persona

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinPromptTest {

  private val today = "Today is Thursday, 10 December 2026."
  private val persona = "Be warm. Answer in a short, complete paragraph."
  private val tools = "You have these tools: open_app."

  @Test
  fun `the same Yoru on every surface, differing only by the situation`() {
    val chat = linPrompt(today, persona, tools)
    val car = linPrompt(today, persona, tools, situation = "The person is driving.")
    assertEquals(chat, car.replace("The person is driving. ", ""))
  }

  @Test
  fun `who she is comes before what the user asked for, so preferences modify her`() {
    val prompt = linPrompt(today, persona, tools)
    assertTrue(prompt.indexOf(WHO_LIN_IS) < prompt.indexOf(persona))
    assertTrue(prompt.indexOf(persona) < prompt.indexOf(tools))
  }

  @Test
  fun `the date comes first and is not left to be remembered`() {
    assertTrue(linPrompt(today, persona, tools).startsWith(today))
    assertTrue(linPrompt(today, persona, tools).contains("never a date you remember"))
  }

  @Test
  fun `emoji are allowed, once, and never instead of the answer`() {
    val prompt = linPrompt(today, persona, tools)
    assertTrue(prompt.contains("emoji"))
    assertTrue(prompt.contains("at most one"))
    assertTrue(prompt.contains("never in place of saying the thing"))
  }

  @Test
  fun `an empty part leaves no double space behind it`() {
    val prompt = linPrompt(today, persona = "", capabilities = "", situation = "")
    assertFalse(prompt.contains("  "))
    assertTrue(prompt.endsWith("."))
  }

  @Test
  fun `she is short enough to be read before every first word`() {
    // Every sentence here is prefilled before the first token of every conversation. A
    // paragraph of character costs seconds on a phone, so this is a budget, not a style note.
    assertTrue("character is ${WHO_LIN_IS.length} chars", WHO_LIN_IS.length < 400)
    assertTrue("emoji rule is ${ABOUT_EMOJI.length} chars", ABOUT_EMOJI.length < 200)
  }
}
