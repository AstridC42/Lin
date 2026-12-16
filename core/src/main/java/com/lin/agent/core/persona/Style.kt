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

/**
 * Writing a message that sounds like the person it is from.
 *
 * A model drafting a text writes like a model: complete sentences, no contractions where the
 * person would use them, a politeness nobody uses with their own brother. The draft then has
 * to be rewritten, which is most of the work it was meant to save.
 *
 * The fix is not a description of a style - nobody can describe their own - but examples. A
 * few of the person's own messages, put in front of the model, do more than a paragraph about
 * tone ever would.
 *
 * Choosing which examples is the whole job, and it is here, pure and tested, because getting
 * it wrong is subtle: pick badly and the model imitates something that was not a style at all.
 */

/** The shortest a message can be and still show anything about how somebody writes. */
private const val SHORTEST = 15

/** The longest that is still a message rather than a document being dictated. */
private const val LONGEST = 160

/**
 * The messages worth showing, newest first.
 *
 * [lines] is what the person has said to Yoru, oldest first.
 *
 * What is thrown away, and why each would mislead:
 *
 *  - **Too short.** "yes", "thanks", "do it" say nothing about how somebody writes.
 *  - **Too long.** A dictated paragraph is not how they write a text, and it would dominate
 *    the examples by sheer length.
 *  - **Commands.** "turn the flashlight on" is addressed to a machine. A model shown three of
 *    those writes messages to people in the imperative, which is the exact failure this is
 *    meant to prevent.
 *  - **Repeats.** The same sentence twice is one example and one wasted slot.
 */
fun styleSamples(lines: List<String>, want: Int = 3): List<String> {
  if (want <= 0) return emptyList()
  val seen = mutableSetOf<String>()
  val picked = mutableListOf<String>()
  for (line in lines.asReversed()) {
    val text = line.trim().replace(WHITESPACE, " ")
    if (text.length !in SHORTEST..LONGEST) continue
    if (looksLikeACommand(text)) continue
    if (!seen.add(text.lowercase())) continue
    picked.add(text)
    if (picked.size == want) break
  }
  return picked
}

/**
 * The note that goes in the prompt, or empty when there is nothing worth saying.
 *
 * Empty matters: with one usable sample the model is being shown a single sentence and told
 * it is a style, which is how it ends up mimicking one message rather than a way of writing.
 * Below two examples, saying nothing is better.
 */
fun styleNote(samples: List<String>): String {
  if (samples.size < 2) return ""
  val shown = samples.joinToString(" ") { "\"${it.trim('"')}\"" }
  return "When you draft a message, an email or a note for the user to send as themselves, " +
    "write it the way they write. Here is how they put things: $shown Match their length, " +
    "their punctuation and how formal they are. This is for things sent as them - answer " +
    "the user in your own voice as usual."
}

/**
 * Whether this reads as an instruction to Yoru rather than something somebody wrote.
 *
 * A first word that is a bare verb aimed at a machine. Deliberately crude: the cost of
 * dropping a real message by mistake is one fewer example, and there are others.
 */
private fun looksLikeACommand(text: String): Boolean {
  val first = text.substringBefore(' ').lowercase().trim('.', ',', '!', '?')
  return first in ORDERS
}

private val ORDERS =
  setOf(
    "turn", "open", "play", "set", "send", "call", "ring", "remind", "add", "delete", "stop",
    "pause", "skip", "search", "find", "read", "write", "make", "show", "tell", "give", "put",
    "start", "run", "check", "look", "what", "when", "where", "who", "why", "how", "is", "are",
    "can", "could", "do", "does", "did", "will", "would",
  )

private val WHITESPACE = Regex("\\s+")
