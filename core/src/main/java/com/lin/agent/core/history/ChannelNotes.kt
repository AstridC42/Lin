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

import java.util.Locale
import org.json.JSONObject

/**
 * What a channel is for, in the user's own words.
 *
 * A channel was a filter: the same Yoru, with the conversations about one subject kept
 * together. This is the part that makes it a place - a standing instruction that holds in that
 * channel and nowhere else, so "Work" can be short and plain while the main chat stays itself.
 *
 * Kept apart from the conversations deliberately. A channel is still derived from them (see
 * [channelsOf]) and still cannot disagree with them; a note is the one thing a channel has of
 * its own, and it is stored by name rather than on every conversation so that renaming a
 * channel does not mean rewriting its history.
 *
 * Notes are **not** removed when a channel empties. A channel with no conversations left does
 * not exist, but the person who emptied it has not necessarily finished with it, and a note is
 * a sentence - the cost of keeping it is nothing, and the cost of losing it is somebody's
 * instruction disappearing because they tidied up.
 */

/** The longest a note is kept. Long enough for a paragraph, short enough not to be the prompt. */
const val LONGEST_CHANNEL_NOTE = 500

/** The key a channel's note is filed under: the same folding [channelsOf] does. */
private fun key(channel: String): String = channel.trim().lowercase(Locale.ROOT)

/** The notes as stored. Anything unreadable comes back empty rather than throwing. */
fun channelNotesFrom(json: String?): Map<String, String> {
  if (json.isNullOrBlank()) return emptyMap()
  return runCatching {
      val row = JSONObject(json)
      buildMap {
        for (name in row.keys()) {
          val note = row.optString(name).trim()
          if (name.isNotBlank() && note.isNotEmpty()) put(key(name), note)
        }
      }
    }
    .getOrDefault(emptyMap())
}

/** The notes, ready to store. */
fun channelNotesTo(notes: Map<String, String>): String {
  val row = JSONObject()
  for ((name, note) in notes) if (note.isNotBlank()) row.put(key(name), note.trim())
  return row.toString()
}

/** What [channel] is for, or empty. Case and spacing are folded, as everywhere else. */
fun channelNote(notes: Map<String, String>, channel: String): String = notes[key(channel)].orEmpty()

/**
 * [notes] with [channel]'s note set to [note]. An empty note removes the entry rather than
 * storing a blank, so a note cleared out leaves nothing behind to read back.
 */
fun withChannelNote(notes: Map<String, String>, channel: String, note: String): Map<String, String> {
  val at = key(channel)
  if (at.isEmpty()) return notes
  val said = note.replace(Regex("\\s+"), " ").trim().take(LONGEST_CHANNEL_NOTE)
  return if (said.isEmpty()) notes - at else notes + (at to said)
}

/**
 * The part of the system prompt that says where this conversation is.
 *
 * Both halves are deliberate. The channel is named even with no note, because a model that
 * knows it is in "Doctors" answers the next question differently from one that does not, and
 * the name is the only thing the person has told it about the subject. And the note is quoted
 * as the user's own words rather than paraphrased into an instruction, because it *is* an
 * instruction and the model following it exactly is the point.
 *
 * The last sentence is the one that keeps a channel a channel: without it, a small model takes
 * "keep it short" as a new standing order and carries it into the main chat the moment the
 * conversation moves.
 */
fun channelPrompt(channel: String, note: String): String {
  val name = channel.trim()
  if (name.isEmpty()) return ""
  val said = note.trim()
  if (said.isEmpty()) return "This conversation is in the user's \"$name\" channel."
  return "This conversation is in the user's \"$name\" channel, and in it they have asked you " +
    "for this: $said That applies in this channel only, not to conversations elsewhere."
}
