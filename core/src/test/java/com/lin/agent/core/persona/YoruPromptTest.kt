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

class YoruPromptTest {

  private val today = "Today is Thursday, 10 December 2026."
  private val persona = "Be warm. Answer in a short, complete paragraph."
  private val tools = "You have these tools: open_app."

  @Test
  fun `the same Yoru on every surface, differing only by the situation`() {
    val chat = yoruPrompt(today, persona, tools)
    val car = yoruPrompt(today, persona, tools, situation = "The person is driving.")
    assertEquals(chat, car.replace("The person is driving. ", ""))
  }

  /**
   * A surface outranks a preference, and the order is how it does it.
   *
   * The failing case was real: with the situation before the preferences, a car turn said
   * "answer in one to three short spoken sentences" and then "answer as fully as the question
   * deserves", in that order. Two contradictory length rules, the looser one last. Somebody
   * driving gets three sentences whatever length they said they liked, so the situation has
   * to come after.
   */
  @Test
  fun `where the answer is going is said after what the user prefers`() {
    val car = yoruPrompt(today, persona, tools, situation = "The person is driving.")
    assertTrue(car.indexOf(persona) < car.indexOf("The person is driving."))
    assertTrue(car.indexOf("The person is driving.") < car.indexOf(tools))
  }

  @Test
  fun `who she is comes before what the user asked for, so preferences modify her`() {
    val prompt = yoruPrompt(today, persona, tools)
    assertTrue(prompt.indexOf(WHO_YORU_IS) < prompt.indexOf(persona))
    assertTrue(prompt.indexOf(persona) < prompt.indexOf(tools))
  }

  @Test
  fun `the date comes first and is not left to be remembered`() {
    assertTrue(yoruPrompt(today, persona, tools).startsWith(today))
    assertTrue(yoruPrompt(today, persona, tools).contains("never a date you remember"))
  }

  @Test
  fun `emoji are free on screen and never instead of the answer`() {
    val prompt = yoruPrompt(today, persona, tools)
    assertTrue(prompt.contains("Emoji"))
    assertTrue(prompt.contains("freely"))
    assertTrue(prompt.contains("never in place of saying the thing"))
  }

  /**
   * The one line in the character that constrains an action rather than a manner.
   *
   * It is also enforced in code, which is the reason it is worth a test of its own: if the
   * sentence is ever edited away, the staging still happens and the model spends its turns
   * arguing with a rule nobody told it about.
   */
  @Test
  fun `nothing goes out in the user's name without them sending it`() {
    val prompt = yoruPrompt(today, persona, tools)
    assertTrue(prompt.contains("Nothing goes out in their name without their say-so"))
    for (kind in listOf("messages", "calls", "email", "invitations", "posts")) {
      assertTrue(kind, prompt.contains(kind))
    }
  }

  /** Quick and teasing, but never at the expense of the answer. */
  @Test
  fun `she teases, and the teasing is subordinate to the work`() {
    assertTrue(WHO_YORU_IS.contains("tease"))
    assertTrue(WHO_YORU_IS.contains("The teasing never replaces the work"))
  }

  /** Offers the next thing; does not take it. */
  @Test
  fun `she offers what comes next rather than doing it unasked`() {
    assertTrue(WHO_YORU_IS.contains("offer it rather than doing it unasked"))
  }

  @Test
  fun `an empty part leaves no double space behind it`() {
    val prompt = yoruPrompt(today, persona = "", capabilities = "", situation = "")
    assertFalse(prompt.contains("  "))
    assertTrue(prompt.endsWith("."))
  }

  @Test
  fun `she is short enough to be read before every first word`() {
    // Every sentence here is prefilled before the first token of every conversation. A
    // paragraph of character costs seconds on a phone, so this is a budget, not a style note.
    // Raised from 400 when she got a character rather than a disposition. The extra ~190
    // characters are roughly fifty tokens of prefill, paid once per conversation shape and
    // then held in the cache - not per turn. Worth it for the character; still a ceiling,
    // because the next person to add "just one more sentence" should have to move a number.
    assertTrue("character is ${WHO_YORU_IS.length} chars", WHO_YORU_IS.length < 600)
    assertTrue("emoji rule is ${ABOUT_EMOJI.length} chars", ABOUT_EMOJI.length < 200)
  }
}
