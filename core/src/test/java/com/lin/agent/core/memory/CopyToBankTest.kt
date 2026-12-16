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
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyToBankTest {

  private fun memory(id: Long, text: String = "a thing", at: Long = id * 1000) =
    Memory(id = id, text = text, source = MemorySource.TOLD, createdAt = at)

  @Test
  fun `what was copied survives being written down and read back`() {
    val copied = mapOf("Hindsight lin" to setOf(1L, 2L, 7L), "Hindsight collective" to setOf(4L))
    assertEquals(copied, copiedFrom(storedCopied(copied)))
  }

  /**
   * A damaged value means "nothing copied", not "all done".
   *
   * Getting this backwards costs memories that never arrive and nobody finds out. Getting it
   * this way round costs a duplicate somebody can see.
   */
  @Test
  fun `an unreadable record reads as nothing copied`() {
    for (bad in listOf("", "   ", "not json", "[1,2,3]", """{"bank":"not a list"}""")) {
      assertEquals(bad, emptyMap<String, Set<Long>>(), copiedFrom(bad))
    }
  }

  @Test
  fun `only what has not gone yet is sent`() {
    val all = listOf(memory(3), memory(2), memory(1))
    val left = stillToCopy(all, mapOf("Hindsight lin" to setOf(2L)), "Hindsight lin")
    assertEquals(listOf(1L, 3L), left.map { it.id })
  }

  /** Each bank is counted separately, which is the whole point of having several. */
  @Test
  fun `a memory copied to one bank still has to go to another`() {
    val all = listOf(memory(1), memory(2))
    val copied = mapOf("Hindsight lin" to setOf(1L, 2L))
    assertTrue(stillToCopy(all, copied, "Hindsight lin").isEmpty())
    assertEquals(2, stillToCopy(all, copied, "Hindsight collective").size)
  }

  /** Oldest first, so the bank's own ordering means something. */
  @Test
  fun `what is sent goes oldest first`() {
    val all = listOf(memory(1, at = 300), memory(2, at = 100), memory(3, at = 200))
    assertEquals(listOf(2L, 3L, 1L), stillToCopy(all, emptyMap(), "b").map { it.id })
  }

  @Test
  fun `an empty memory is not sent`() {
    val all = listOf(memory(1, text = "  "), memory(2, text = "real"))
    assertEquals(listOf(2L), stillToCopy(all, emptyMap(), "b").map { it.id })
  }

  @Test
  fun `an outcome is only ok when everything landed`() {
    assertTrue(CopyOutcome(sent = 4, failed = 0).ok)
    assertTrue(!CopyOutcome(sent = 4, failed = 1).ok)
    assertTrue(!CopyOutcome(sent = 0, failed = 0, trouble = "no retain tool").ok)
  }
}
