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

/**
 * Yoru's knowledge base: things worth keeping that are too big to remember.
 *
 * Separate from [com.lin.agent.core.memory], and the difference is the point. A memory is one
 * sentence about the user, written down because they said to, and there are tens of them. This
 * is for documents - a page crawled from a site, a manual, a wiki - where there are thousands
 * of passages and the question is which three are relevant. One lives in a table on the phone;
 * this lives in a vector database the user runs, because that is the shape of the problem.
 *
 * Nothing here talks to anything. It decides how a document is cut up and what a result looks
 * like, which are the two things that have to be right and the two things that can be tested
 * without a server.
 */

/** One passage, as it is stored and as it comes back. */
data class Passage(
  /** The text itself: what a model is given to answer from. */
  val text: String,
  /** Where it came from, shown to the user so an answer can be checked. */
  val source: String = "",
  /** A human title for the source, when there is one. */
  val title: String = "",
)

/** A passage that came back from a search, with how well it matched. */
data class KnowledgeHit(val passage: Passage, val score: Double)

/** Roughly how many characters go in one passage. About 200 words, which is a long paragraph. */
const val CHUNK_CHARS = 1_100

/** How much of the previous passage is repeated at the start of the next one. */
const val CHUNK_OVERLAP = 150

/**
 * Cuts a document into passages that each stand on their own.
 *
 * Split on blank lines first and only then on length, because a paragraph is the unit a human
 * wrote and a passage that ends mid-sentence answers nothing. Consecutive paragraphs are packed
 * together up to [size] rather than stored one per point: a two-line paragraph on its own is
 * a result with no context around it, which is how a search returns a heading and calls it an
 * answer.
 *
 * [overlap] characters of the previous passage start the next one, so a sentence that falls on
 * a boundary is whole in one of them.
 */
fun chunk(text: String, size: Int = CHUNK_CHARS, overlap: Int = CHUNK_OVERLAP): List<String> {
  val clean = text.replace("\r\n", "\n").trim()
  if (clean.isEmpty()) return emptyList()
  if (clean.length <= size) return listOf(clean)

  val paragraphs = clean.split(Regex("\n{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
  val passages = mutableListOf<String>()
  val current = StringBuilder()

  fun flush() {
    val said = current.toString().trim()
    if (said.isNotEmpty()) passages.add(said)
    current.setLength(0)
  }

  for (paragraph in paragraphs) {
    // A paragraph longer than a whole passage is cut on its own, on sentence ends where there
    // are any: a wall of text with no blank lines is a real document, not a malformed one.
    if (paragraph.length > size) {
      flush()
      passages.addAll(cutLong(paragraph, size, overlap))
      continue
    }
    if (current.isNotEmpty() && current.length + paragraph.length + 2 > size) flush()
    if (current.isNotEmpty()) current.append("\n\n")
    current.append(paragraph)
  }
  flush()
  return passages
}

/** One over-long paragraph, cut at sentence ends where it can and at words where it cannot. */
private fun cutLong(paragraph: String, size: Int, overlap: Int): List<String> {
  val out = mutableListOf<String>()
  var at = 0
  while (at < paragraph.length) {
    val end = minOf(at + size, paragraph.length)
    var cut = end
    if (end < paragraph.length) {
      val window = paragraph.substring(at, end)
      val sentence = window.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'))
      // Only a sentence end in the second half; one at character three is not a passage.
      cut = if (sentence > size / 2) at + sentence + 1 else at + (window.lastIndexOf(' ').takeIf { it > size / 2 } ?: window.length)
    }
    val piece = paragraph.substring(at, cut).trim()
    if (piece.isNotEmpty()) out.add(piece)
    if (cut >= paragraph.length) break
    at = (cut - overlap).coerceAtLeast(at + 1)
  }
  return out
}

/**
 * What the model is shown for a set of hits.
 *
 * Numbered and with their sources, so an answer can cite one and the user can check it. A model
 * handed three unlabelled paragraphs will blend them into a confident claim nobody can trace.
 */
fun describeHits(hits: List<KnowledgeHit>): String {
  if (hits.isEmpty()) {
    return "Nothing in the knowledge base matched. Say so rather than answering from memory as " +
      "though it had been found there."
  }
  return hits
    .mapIndexed { index, hit ->
      val where = listOf(hit.passage.title, hit.passage.source).firstOrNull { it.isNotBlank() }.orEmpty()
      val head = if (where.isBlank()) "[${index + 1}]" else "[${index + 1}] $where"
      "$head\n${hit.passage.text.trim()}"
    }
    .joinToString("\n\n")
}
