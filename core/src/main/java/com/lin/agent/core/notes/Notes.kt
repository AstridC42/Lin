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

package com.lin.agent.core.notes

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One Markdown note in the folder the user gave Yoru, as an Obsidian vault holds them.
 *
 * [id] is whatever the store needs to find the file again; [path] is where it sits below the
 * chosen folder ("Trips/Lisbon.md"), which is what people and the model refer to.
 */
data class NoteInfo(val id: String, val path: String, val modified: Long = 0, val size: Long = 0) {
  val title: String
    get() = path.substringAfterLast('/').removeSuffix(".md").removeSuffix(".MD")
}

/** Where notes live. The app implements this over Android's folder access; tests use a fake. */
interface NoteStore {
  /** Why notes cannot be reached right now (no folder chosen, access lost), or null. */
  suspend fun problem(): String?

  /** Every Markdown note below the folder, or null if it could not be listed. */
  suspend fun list(): List<NoteInfo>?

  /** A note's text, or null if it could not be read. */
  suspend fun read(note: NoteInfo): String?

  /** The notes directly inside [folder] (a folder below the chosen one), none if it does not exist. */
  suspend fun listIn(folder: String): List<NoteInfo>?

  /**
   * Makes a new note in [folder] - a folder directly below the chosen one, made if it is not
   * there yet; empty for the chosen folder itself. Null if it could not be made.
   */
  suspend fun create(folder: String, fileName: String, text: String): NoteInfo?

  /** Adds [chunk] to the end of a note. False if it could not be written. */
  suspend fun append(note: NoteInfo, chunk: String): Boolean
}

/** A search hit: the note, and a few words from where it matched. */
data class NoteHit(val note: NoteInfo, val snippet: String)

sealed interface NoteResult<out T> {
  data class Ok<T>(val value: T) : NoteResult<T>

  /** [why] is written to be passed on to the user as it is. */
  data class Failed(val why: String) : NoteResult<Nothing>
}

/** The note-keeping, on top of any [NoteStore]. Everything here is additive: nothing is deleted. */
class Notes(private val store: NoteStore, private val clock: () -> LocalDateTime = { LocalDateTime.now() }) {

  private fun today(): LocalDate = clock().toLocalDate()

  /** The newest notes first. */
  suspend fun recent(limit: Int = RECENT): NoteResult<List<NoteInfo>> {
    val all = listed() ?: return unreachable()
    all.problem?.let { return NoteResult.Failed(it) }
    return NoteResult.Ok(all.notes.sortedByDescending { it.modified }.take(limit))
  }

  /**
   * Notes that match [query], best first: by name, then by what is written in them. Reads only
   * the newest [SEARCHED] notes' text, so a very large vault stays quick.
   */
  suspend fun search(query: String, limit: Int = HITS): NoteResult<List<NoteHit>> {
    val words = wordsOf(query)
    if (words.isEmpty()) return NoteResult.Failed("Say what to look for.")
    val all = listed() ?: return unreachable()
    all.problem?.let { return NoteResult.Failed(it) }

    val scored = mutableListOf<Triple<NoteInfo, Int, String>>()
    for ((index, note) in all.notes.sortedByDescending { it.modified }.withIndex()) {
      val inTitle = words.count { it in note.path.lowercase(Locale.ROOT) }
      val body = if (index < SEARCHED) store.read(note).orEmpty() else ""
      val lower = body.lowercase(Locale.ROOT)
      val inBody = words.count { it in lower }
      val score = inTitle * TITLE_WEIGHT + inBody
      if (score > 0) scored.add(Triple(note, score, if (inBody > 0) snippet(body, words) else ""))
    }
    val best = scored.sortedWith(compareByDescending<Triple<NoteInfo, Int, String>> { it.second }.thenByDescending { it.first.modified })
    return NoteResult.Ok(best.take(limit).map { NoteHit(it.first, it.third) })
  }

  /** One note's text, cut to a length that fits a conversation. */
  suspend fun read(name: String): NoteResult<Pair<NoteInfo, String>> {
    val note = named(name).let { if (it is NoteResult.Failed) return it else (it as NoteResult.Ok).value }
    val text = store.read(note) ?: return NoteResult.Failed("\"${note.title}\" could not be read.")
    return NoteResult.Ok(note to cutForReading(text))
  }

  /** A new note. Refuses to replace one that exists - adding to it is [append]. */
  suspend fun create(title: String, content: String): NoteResult<NoteInfo> {
    if (title.isBlank()) return NoteResult.Failed("Say what to call the note.")
    if (content.isBlank()) return NoteResult.Failed("Say what the note should contain.")
    val all = listed() ?: return unreachable()
    all.problem?.let { return NoteResult.Failed(it) }
    val fileName = fileNameForTitle(title)
    if (all.notes.any { it.path.equals(fileName, ignoreCase = true) }) {
      return NoteResult.Failed(
        "There is already a note called \"${fileName.removeSuffix(".md")}\". Add to it with " +
          "append_to_note, or choose another title."
      )
    }
    val made = store.create("", fileName, content.trimEnd() + "\n")
      ?: return NoteResult.Failed("The note could not be saved in the folder.")
    return NoteResult.Ok(made)
  }

  /** Adds text to the end of an existing note. */
  suspend fun append(name: String, text: String): NoteResult<NoteInfo> {
    if (text.isBlank()) return NoteResult.Failed("Say what to add.")
    val note = named(name).let { if (it is NoteResult.Failed) return it else (it as NoteResult.Ok).value }
    return added(note, text)
  }

  /** Adds text to today's note, "2026-11-29.md", making it first if there is none. */
  suspend fun addToDaily(text: String): NoteResult<NoteInfo> {
    if (text.isBlank()) return NoteResult.Failed("Say what to add.")
    val all = listed() ?: return unreachable()
    all.problem?.let { return NoteResult.Failed(it) }
    val fileName = dailyFileName(today())
    val existing = all.notes.firstOrNull { it.path.equals(fileName, ignoreCase = true) }
    if (existing != null) return added(existing, text)
    val made = store.create("", fileName, text.trimEnd() + "\n")
      ?: return NoteResult.Failed("Today's note could not be made.")
    return NoteResult.Ok(made)
  }

  /**
   * Yoru's own notebook: a note per topic, in the "Yoru notes" folder of the user's vault. Each
   * entry goes on the end with its date and time, so a topic reads as a log the user can follow
   * in Obsidian - and edit, which Yoru reads back: it is a way to leave Yoru a note, too.
   */
  suspend fun writeToSelf(topic: String, text: String): NoteResult<NoteInfo> {
    if (topic.isBlank()) return NoteResult.Failed("Say what the note is about.")
    if (text.isBlank()) return NoteResult.Failed("Say what to note.")
    store.problem()?.let { return NoteResult.Failed(it) }
    val own = store.listIn(OWN_FOLDER) ?: return unreachable()
    val fileName = fileNameForTitle(topic)
    val entry = selfEntry(clock(), text)
    val existing = own.firstOrNull { it.path.substringAfterLast('/').equals(fileName, ignoreCase = true) }
    if (existing != null) return added(existing, entry)
    val made = store.create(OWN_FOLDER, fileName, selfNoteStart(fileName.removeSuffix(".md"), entry))
      ?: return NoteResult.Failed("The note could not be saved in the folder.")
    return NoteResult.Ok(made)
  }

  /** Yoru's own notes, newest first. */
  suspend fun ownNotes(): NoteResult<List<NoteInfo>> {
    store.problem()?.let { return NoteResult.Failed(it) }
    val own = store.listIn(OWN_FOLDER) ?: return unreachable()
    return NoteResult.Ok(own.sortedByDescending { it.modified })
  }

  /** One of Yoru's own notes, by topic. */
  suspend fun readOwn(topic: String): NoteResult<Pair<NoteInfo, String>> {
    store.problem()?.let { return NoteResult.Failed(it) }
    val own = store.listIn(OWN_FOLDER) ?: return unreachable()
    val note =
      when (val found = findNote(own, topic)) {
        is Found.One -> found.note
        is Found.Several -> return NoteResult.Failed("More than one of Yoru's notes fits \"$topic\": " + found.notes.take(6).joinToString(", ") { "\"${it.title}\"" } + ".")
        Found.None -> return NoteResult.Failed("There is no note of Yoru's about \"$topic\". Read the list of topics first.")
      }
    val text = store.read(note) ?: return NoteResult.Failed("\"${note.title}\" could not be read.")
    return NoteResult.Ok(note to cutForReading(text))
  }

  private suspend fun added(note: NoteInfo, text: String): NoteResult<NoteInfo> {
    val existing = store.read(note) ?: return NoteResult.Failed("\"${note.title}\" could not be read, so nothing was added.")
    return if (store.append(note, appendChunk(existing, text))) NoteResult.Ok(note)
    else NoteResult.Failed("\"${note.title}\" could not be written to.")
  }

  private class Listing(val notes: List<NoteInfo>, val problem: String?)

  private suspend fun listed(): Listing? {
    store.problem()?.let { return Listing(emptyList(), it) }
    return store.list()?.let { Listing(it, null) }
  }

  private fun unreachable() = NoteResult.Failed("The notes folder could not be opened. It may have been moved; choose it again in Settings.")

  private suspend fun named(name: String): NoteResult<NoteInfo> {
    if (name.isBlank()) return NoteResult.Failed("Say which note.")
    val all = listed() ?: return unreachable()
    all.problem?.let { return NoteResult.Failed(it) }
    return when (val found = findNote(all.notes, name)) {
      is Found.One -> NoteResult.Ok(found.note)
      is Found.Several ->
        NoteResult.Failed(
          "More than one note fits \"$name\": " + found.notes.take(6).joinToString(", ") { "\"${it.path.removeSuffix(".md")}\"" } +
            ". Ask which one."
        )
      Found.None ->
        NoteResult.Failed("There is no note called \"$name\". Use search_notes or list_notes to see what there is.")
    }
  }

  companion object {
    /** The folder, inside the one the user chose, where Yoru keeps the notes she writes herself. */
    const val OWN_FOLDER = "Yoru notes"

    private const val RECENT = 25
    private const val HITS = 8
    private const val SEARCHED = 300
    private const val TITLE_WEIGHT = 3
  }
}

sealed interface Found {
  data class One(val note: NoteInfo) : Found

  data class Several(val notes: List<NoteInfo>) : Found

  data object None : Found
}

/**
 * The note [query] names. Tried in order: the exact name, the exact path, a name that starts with
 * it, then names containing every word of it. A tier with exactly one note settles it; a tier
 * with several is ambiguous, because opening the wrong note is worse than asking.
 */
fun findNote(notes: List<NoteInfo>, query: String): Found {
  val asked = query.trim().removeSuffix(".md").lowercase(Locale.ROOT)
  if (asked.isEmpty()) return Found.None
  val words = wordsOf(asked)
  val tiers =
    listOf<(NoteInfo) -> Boolean>(
      { it.title.lowercase(Locale.ROOT) == asked },
      { it.path.removeSuffix(".md").lowercase(Locale.ROOT) == asked },
      { it.title.lowercase(Locale.ROOT).startsWith(asked) },
      { note -> words.isNotEmpty() && words.all { it in note.path.lowercase(Locale.ROOT) } },
    )
  for (tier in tiers) {
    val matches = notes.filter(tier)
    if (matches.size == 1) return Found.One(matches.single())
    if (matches.size > 1) return Found.Several(matches.sortedByDescending { it.modified })
  }
  return Found.None
}

/** Lower-case words of letters and digits, in any script, two characters or more. */
fun wordsOf(text: String): List<String> =
  Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase(Locale.ROOT)).map { it.value }.filter { it.length >= 2 }.distinct().toList()

/**
 * A file name for a note title. Characters Windows, Android or Obsidian's links cannot take are
 * dropped, spaces are kept, and ".md" is added.
 */
fun fileNameForTitle(title: String): String {
  val clean =
    title
      .removeSuffix(".md")
      .replace(Regex("[\\\\/:*?\"<>|#^\\[\\]]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
      .trim('.')
      .take(MOST_NAME)
      .trim()
  return (clean.ifEmpty { "Untitled" }) + ".md"
}

private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/**
 * One entry in one of Yoru's notes: a dated bullet. A multi-line entry keeps its later lines
 * under the bullet, so it stays one item in Obsidian.
 */
fun selfEntry(now: LocalDateTime, text: String): String {
  val lines = text.trim().lines()
  return "- ${now.format(STAMP)} - ${lines.first().trim()}" +
    lines.drop(1).joinToString("") { "\n  ${it.trimEnd()}" }
}

/** The start of a new note of Yoru's: Obsidian properties (a tag to filter them by), a title, the first entry. */
fun selfNoteStart(topic: String, firstEntry: String): String =
  "---\ntags: [lin]\n---\n# $topic\n\n$firstEntry\n"

/** Obsidian's default daily-note name: the date, "2026-11-29.md". */
fun dailyFileName(date: LocalDate): String = "$date.md"

/**
 * What to write after [existing] to add [addition] as new lines: a line break first if the note
 * does not end with one, and one after, so the next addition starts on its own line too.
 */
fun appendChunk(existing: String, addition: String): String {
  val lead = if (existing.isEmpty() || existing.endsWith("\n")) "" else "\n"
  return lead + addition.trimEnd() + "\n"
}

/** About [width] characters around the first word that matches, on one line. */
fun snippet(text: String, words: List<String>, width: Int = 160): String {
  val lower = text.lowercase(Locale.ROOT)
  val at = words.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: return ""
  val from = (at - width / 4).coerceAtLeast(0)
  val to = (from + width).coerceAtMost(text.length)
  val piece = text.substring(from, to).replace(Regex("\\s+"), " ").trim()
  return (if (from > 0) "…" else "") + piece + (if (to < text.length) "…" else "")
}

/** A note cut to what fits in a conversation, saying so when it was cut. */
fun cutForReading(text: String, limit: Int = READ_LIMIT): String =
  if (text.length <= limit) text else text.take(limit) + "\n\n[Cut here: ${text.length - limit} more characters in the note.]"

/**
 * The folder as a person reads it, from the document id of a chosen folder:
 * "primary:Documents/MyVault/Yoru" is "Documents/MyVault/Yoru".
 */
fun folderLabel(treeDocumentId: String): String =
  treeDocumentId.substringAfter(':', treeDocumentId).ifEmpty { "Internal storage" }

private const val MOST_NAME = 100
private const val READ_LIMIT = 12_000
