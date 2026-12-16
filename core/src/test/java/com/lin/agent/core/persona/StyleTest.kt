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
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleTest {

  @Test
  fun `the newest usable messages come first`() {
    val said = listOf("running abt 10 late sorry!!", "cant make it tonight, sorry", "ok see you then mate")
    assertEquals(listOf("ok see you then mate", "cant make it tonight, sorry"), styleSamples(said, want = 2))
  }

  @Test
  fun `one-word replies say nothing about how somebody writes`() {
    assertEquals(emptyList<String>(), styleSamples(listOf("yes", "thanks", "ok", "do it")))
  }

  @Test
  fun `a dictated paragraph is not how somebody writes a text`() {
    val essay = "I would like you to prepare a detailed summary of ".repeat(5)
    assertEquals(emptyList<String>(), styleSamples(listOf(essay)))
  }

  @Test
  fun `instructions to Yoru are not examples of writing to a person`() {
    // A model shown three of these writes messages to people in the imperative, which is
    // exactly the failure this is meant to prevent.
    val said = listOf("turn the flashlight on please", "what is the weather like today", "set a timer for ten mins")
    assertEquals(emptyList<String>(), styleSamples(said))
  }

  @Test
  fun `the same sentence twice is one example`() {
    val said = listOf("cant make it tonight, sorry", "cant make it tonight, sorry", "running abt 10 late!!")
    assertEquals(2, styleSamples(said).size)
  }

  @Test
  fun `one example is not a style, so nothing is said`() {
    assertEquals("", styleNote(listOf("cant make it tonight, sorry")))
    assertEquals("", styleNote(emptyList()))
  }

  @Test
  fun `with enough examples the note shows them and says what it is for`() {
    val note = styleNote(listOf("cant make it tonight, sorry", "running abt 10 late!!"))
    assertTrue(note.contains("\"cant make it tonight, sorry\""))
    assertTrue(note.contains("\"running abt 10 late!!\""))
    // The distinction that stops Yoru answering the user in their own voice.
    assertTrue(note.contains("answer the user in your own voice as usual"))
  }

  @Test
  fun `asking for none gets none`() {
    assertEquals(emptyList<String>(), styleSamples(listOf("cant make it tonight, sorry"), want = 0))
  }
}
