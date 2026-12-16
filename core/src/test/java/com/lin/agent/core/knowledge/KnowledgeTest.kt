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

package com.lin.agent.core.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeTest {

  @Test
  fun `a short document is one passage`() {
    assertEquals(listOf("Short enough to keep whole."), chunk("  Short enough to keep whole.  "))
    assertEquals(emptyList<String>(), chunk("   \n  \n "))
  }

  @Test
  fun `paragraphs are packed together rather than stored one each`() {
    val document = (1..6).joinToString("\n\n") { "Paragraph $it. " + "word ".repeat(30).trim() }
    val passages = chunk(document, size = 500, overlap = 50)
    assertTrue("packed, not one per paragraph", passages.size in 2..4)
    // Nothing is lost: every paragraph's opening survives somewhere.
    for (n in 1..6) assertTrue("paragraph $n kept", passages.any { "Paragraph $n." in it })
  }

  @Test
  fun `a paragraph longer than a passage is cut, and the cuts overlap`() {
    val sentence = "This is a sentence that carries a little meaning. "
    val passages = chunk(sentence.repeat(40), size = 400, overlap = 100)
    assertTrue(passages.size > 2)
    assertTrue("each passage fits", passages.all { it.length <= 400 })
    // Overlap: the end of one passage reappears at the start of the next.
    val tail = passages[0].takeLast(40)
    assertTrue("the boundary is covered twice", passages[1].contains(tail.trim().take(20)))
  }

  @Test
  fun `no passage comes back empty or untrimmed`() {
    val passages = chunk("A.\n\n\n\n   \n\nB." + " long".repeat(500), size = 300)
    assertTrue(passages.all { it.isNotBlank() && it == it.trim() })
  }

  @Test
  fun `hits are numbered and carry where they came from`() {
    val said =
      describeHits(
        listOf(
          KnowledgeHit(Passage("The first thing.", source = "https://example.com/a", title = "A"), 0.9),
          KnowledgeHit(Passage("The second thing.", source = "https://example.com/b"), 0.7),
        )
      )
    assertTrue(said.startsWith("[1] A\nThe first thing."))
    assertTrue(said.contains("[2] https://example.com/b\nThe second thing."))
  }

  @Test
  fun `nothing found says so rather than inviting a guess`() {
    val said = describeHits(emptyList())
    assertTrue(said.contains("Nothing in the knowledge base matched"))
    assertTrue(said.contains("rather than answering from memory"))
  }
}
