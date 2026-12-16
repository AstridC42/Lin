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


package com.lin.agent.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BanksTest {

  // ---- telling a bank from any other server ----

  @Test
  fun `a labelled bank is a bank`() {
    assertTrue(Banks.isBank("Hindsight lin"))
    assertTrue(Banks.isBank("Hindsight collective"))
  }

  /**
   * The entry that is already on the phone.
   *
   * Before banks were plural there was one server called exactly "Hindsight". An upgrade that
   * stopped recognising it would not break anything loudly - the server would keep working -
   * it would just vanish from the screen that manages memory banks, which is worse.
   */
  @Test
  fun `the unlabelled bank from before is still a bank`() {
    assertTrue(Banks.isBank("Hindsight"))
    assertEquals("", Banks.labelOf("Hindsight"))
  }

  @Test
  fun `anything else is not a bank`() {
    for (name in listOf("Qdrant", "Home Assistant", "Hindsighted", "hind", "", "   ")) {
      assertFalse(name, Banks.isBank(name))
    }
  }

  /** "Hindsighted" must not match: a prefix test without the space would have let it. */
  @Test
  fun `a longer word starting with the prefix is not a bank`() {
    assertFalse(Banks.isBank("Hindsightful memories"))
  }

  @Test
  fun `the label is what is left after the prefix`() {
    assertEquals("lin", Banks.labelOf("Hindsight lin"))
    assertEquals("the collective", Banks.labelOf("Hindsight the collective"))
    assertEquals("", Banks.labelOf("Qdrant"))
  }

  // ---- naming a new one ----

  @Test
  fun `a bank is stored under its prefix and label`() {
    assertEquals("Hindsight collective", Banks.serverName("collective"))
    assertTrue(Banks.isBank(Banks.serverName("collective")))
    assertEquals("collective", Banks.labelOf(Banks.serverName("collective")))
  }

  /**
   * The label ends up inside every one of that bank's tool names.
   *
   * A newline or a quote in a tool name is a tool the model cannot call and nobody can see is
   * broken, so the label is squeezed to one ordinary line on the way in rather than checked
   * for later.
   */
  @Test
  fun `a label is squeezed to one line of ordinary characters`() {
    assertEquals("Hindsight my bank", Banks.serverName("  my\n\tbank  "))
    assertEquals("Hindsight a b", Banks.serverName("a\"b"))
    assertEquals("Hindsight", Banks.serverName("   "))
    assertEquals("Hindsight", Banks.serverName("\"\""))
  }

  // ---- finding the field the text goes in ----

  @Test
  fun `a required string is the field the text goes in`() {
    val schema =
      """{"type":"object","properties":{"thought":{"type":"string"},"tags":{"type":"array"}},
         "required":["thought"]}"""
    assertEquals("thought", textFieldOf(schema))
  }

  @Test
  fun `without a required field a familiar name is used`() {
    val schema = """{"type":"object","properties":{"content":{"type":"string"}}}"""
    assertEquals("content", textFieldOf(schema))
  }

  /**
   * The case this function exists for.
   *
   * Guessing "text" and sending several hundred memories to a server that ignores the field
   * looks exactly like success. Null means the caller stops and says so instead.
   */
  @Test
  fun `an unrecognisable schema gives nothing rather than a guess`() {
    assertNull(textFieldOf("""{"type":"object","properties":{"ref":{"type":"integer"}}}"""))
    assertNull(textFieldOf("""{"type":"object","properties":{}}"""))
    assertNull(textFieldOf("""{"type":"object"}"""))
    assertNull(textFieldOf("not json at all"))
    assertNull(textFieldOf(""))
  }

  @Test
  fun `a required field that is not a string is not taken`() {
    val schema =
      """{"type":"object","properties":{"id":{"type":"integer"},"note":{"type":"string"}},
         "required":["id"]}"""
    assertEquals("note", textFieldOf(schema))
  }
}
