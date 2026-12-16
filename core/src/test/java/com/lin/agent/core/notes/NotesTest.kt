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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesTest {

  /** A folder in memory. */
  private class Fake(
    val files: MutableMap<String, String> = mutableMapOf(),
    var broken: String? = null,
    var failWrites: Boolean = false,
  ) : NoteStore {
    val modified = mutableMapOf<String, Long>()

    override suspend fun problem() = broken

    override suspend fun list() = files.keys.map { NoteInfo(it, it, modified[it] ?: 0, files.getValue(it).length.toLong()) }

    override suspend fun read(note: NoteInfo) = files[note.id]

    override suspend fun listIn(folder: String): List<NoteInfo> =
      files.keys.filter { it.startsWith("$folder/") && !it.removePrefix("$folder/").contains('/') }
        .map { NoteInfo(it, it, modified[it] ?: 0, files.getValue(it).length.toLong()) }

    override suspend fun create(folder: String, fileName: String, text: String): NoteInfo? {
      if (failWrites) return null
      val path = if (folder.isEmpty()) fileName else "$folder/$fileName"
      files[path] = text
      return NoteInfo(path, path)
    }

    override suspend fun append(note: NoteInfo, chunk: String): Boolean {
      if (failWrites) return false
      files[note.id] = files.getValue(note.id) + chunk
      return true
    }
  }

  private fun notes(vararg pairs: Pair<String, String>, today: LocalDate = LocalDate.of(2026, 11, 29)): Pair<Notes, Fake> {
    val store = Fake(pairs.toMap().toMutableMap())
    pairs.forEachIndexed { i, p -> store.modified[p.first] = (i + 1) * 1000L }
    return Notes(store) { today.atTime(9, 30) } to store
  }

  private fun <T> NoteResult<T>.ok(): T = (this as NoteResult.Ok).value

  private fun <T> NoteResult<T>.why(): String = (this as NoteResult.Failed).why

  @Test
  fun namesAreCleanedForObsidianAndAndroid() {
    assertEquals("Shopping list.md", fileNameForTitle("Shopping list"))
    assertEquals("Trip Lisbon.md", fileNameForTitle("Trip: Lisbon?"))
    assertEquals("a b.md", fileNameForTitle("a/b"))
    assertEquals("Untitled.md", fileNameForTitle("  ??  "))
    assertEquals("Ideas.md", fileNameForTitle("Ideas.md"))
    assertEquals("רשימת קניות.md", fileNameForTitle("רשימת קניות"))
    assertTrue(fileNameForTitle("x".repeat(300)).length <= 103)
    assertEquals("2026-11-29.md", dailyFileName(LocalDate.of(2026, 11, 29)))
  }

  @Test
  fun appendingKeepsLinesApart() {
    assertEquals("- milk\n", appendChunk("", "- milk"))
    assertEquals("- eggs\n- milk\n", "- eggs\n" + appendChunk("- eggs\n", "- milk"))
    assertEquals("\n- milk\n", appendChunk("- eggs", "- milk  \n\n"))
  }

  @Test
  fun foldersReadAsPaths() {
    assertEquals("Documents/MyVault/Yoru", folderLabel("primary:Documents/MyVault/Yoru"))
    assertEquals("Internal storage", folderLabel("primary:"))
    assertEquals(listOf("trip", "lisbon"), wordsOf("Trip, Lisbon! a"))
  }

  @Test
  fun anExactNameWinsAndSeveralAreAsked() {
    val list = listOf(NoteInfo("1", "Trip.md"), NoteInfo("2", "Trips/Trip Lisbon.md"), NoteInfo("3", "Old/Trip.md"))
    assertEquals(Found.Several(list.filter { it.title == "Trip" }.sortedByDescending { it.modified }), findNote(list, "trip"))
    assertEquals(Found.One(list[1]), findNote(list, "Trip Lisbon"))
    assertEquals(Found.One(list[1]), findNote(list, "trips/trip lisbon.md"))
    assertEquals(Found.One(list[1]), findNote(list, "lisbon trip"))
    assertEquals(Found.None, findNote(list, "paris"))
  }

  @Test
  fun searchFindsByNameAndByContent() = runTest {
    val (notes, _) =
      notes(
        "Groceries.md" to "milk\neggs\nbread",
        "Ideas.md" to "An app that reads the bread machine's mind",
        "Trip.md" to "Flights to Lisbon in March",
      )
    val hits = notes.search("bread").ok()
    assertEquals(setOf("Groceries.md", "Ideas.md"), hits.map { it.note.path }.toSet())
    assertTrue(hits.first { it.note.path == "Ideas.md" }.snippet.contains("bread machine"))
    assertEquals("Trip.md", notes.search("lisbon").ok().single().note.path)
    assertEquals("Groceries.md", notes.search("groceries").ok().first().note.path)
    assertTrue(notes.search("zebra").ok().isEmpty())
    assertTrue(notes.search("  ").why().isNotEmpty())
  }

  @Test
  fun readingCutsLongNotes() = runTest {
    val (notes, _) = notes("Long.md" to "x".repeat(20_000), "Short.md" to "hi")
    assertTrue(notes.read("long").ok().second.contains("more characters"))
    assertEquals("hi", notes.read("Short").ok().second)
    assertTrue(notes.read("Nothing").why().contains("no note called"))
  }

  @Test
  fun creatingNeverReplaces() = runTest {
    val (notes, store) = notes("Ideas.md" to "one")
    assertEquals("Shopping list.md", notes.create("Shopping list", "- milk").ok().path)
    assertEquals("- milk\n", store.files["Shopping list.md"])
    assertTrue(notes.create("ideas", "two").why().contains("already a note"))
    assertEquals("one", store.files["Ideas.md"])
    assertTrue(notes.create("", "x").why().isNotEmpty())
    assertTrue(notes.create("Empty", " ").why().isNotEmpty())
    store.failWrites = true
    assertTrue(notes.create("New", "x").why().contains("could not be saved"))
  }

  @Test
  fun appendingAddsAtTheEnd() = runTest {
    val (notes, store) = notes("Groceries.md" to "- eggs", "Other.md" to "- x")
    notes.append("groceries", "- milk")
    assertEquals("- eggs\n- milk\n", store.files["Groceries.md"])
    assertEquals("- x", store.files["Other.md"])
    assertTrue(notes.append("missing", "x").why().contains("no note called"))
    store.failWrites = true
    assertTrue(notes.append("groceries", "x").why().contains("could not be written"))
  }

  @Test
  fun todaysNoteIsMadeOnceAndAddedTo() = runTest {
    val (notes, store) = notes()
    notes.addToDaily("Called the dentist")
    assertEquals("Called the dentist\n", store.files["2026-11-29.md"])
    notes.addToDaily("Bought milk")
    assertEquals("Called the dentist\nBought milk\n", store.files["2026-11-29.md"])
    assertEquals(1, store.files.size)
  }

  @Test
  fun aFolderThatCannotBeReachedSaysSo() = runTest {
    val (notes, store) = notes("A.md" to "x")
    store.broken = "No notes folder is chosen."
    assertEquals("No notes folder is chosen.", notes.recent().why())
    assertEquals("No notes folder is chosen.", notes.search("xyz").why())
    assertEquals("No notes folder is chosen.", notes.create("t", "c").why())
    assertEquals("No notes folder is chosen.", notes.read("A").why())
    assertEquals("No notes folder is chosen.", notes.addToDaily("x").why())
  }

  @Test
  fun recentComesNewestFirst() = runTest {
    val (notes, _) = notes("Old.md" to "a", "Mid.md" to "b", "New.md" to "c")
    assertEquals(listOf("New.md", "Mid.md", "Old.md"), notes.recent().ok().map { it.path })
    assertEquals(listOf("New.md"), notes.recent(1).ok().map { it.path })
  }

  @Test
  fun entriesAreDatedBullets() {
    val at = LocalDateTime.of(2026, 11, 29, 9, 30)
    assertEquals("- 2026-11-29 09:30 - Likes short answers", selfEntry(at, "  Likes short answers "))
    assertEquals("- 2026-11-29 09:30 - Plan:\n  one\n  two", selfEntry(at, "Plan:\none\ntwo"))
    assertEquals(
      "---\ntags: [lin]\n---\n# Trip\n\n- x\n",
      selfNoteStart("Trip", "- x"),
    )
  }

  @Test
  fun linWritesAnOwnNoteAndAddsToItLater() = runTest {
    val (notes, store) = notes("Groceries.md" to "milk")
    val made = notes.writeToSelf("Trip planning", "Flights booked for March").ok()
    assertEquals("Yoru notes/Trip planning.md", made.path)
    assertEquals(
      "---\ntags: [lin]\n---\n# Trip planning\n\n- 2026-11-29 09:30 - Flights booked for March\n",
      store.files["Yoru notes/Trip planning.md"],
    )
    // The same topic, any capitals: added to, not made again.
    notes.writeToSelf("trip PLANNING", "Hotel still to choose")
    assertEquals(1, store.files.keys.count { it.startsWith("Yoru notes/") })
    assertTrue(store.files.getValue("Yoru notes/Trip planning.md").endsWith("- 2026-11-29 09:30 - Hotel still to choose\n"))
    // The user's own notes are untouched, and a note of theirs with the same name is not Yoru's.
    assertEquals("milk", store.files["Groceries.md"])
    notes.writeToSelf("Groceries", "Out of oat milk")
    assertEquals("milk", store.files["Groceries.md"])
    assertTrue(store.files.containsKey("Yoru notes/Groceries.md"))
  }

  @Test
  fun linReadsHerOwnNotesBack() = runTest {
    val (notes, store) = notes("Mine.md" to "x", "Yoru notes/Old.md" to "old", "Yoru notes/Trip.md" to "trip")
    store.modified["Yoru notes/Trip.md"] = 9000
    assertEquals(listOf("Yoru notes/Trip.md", "Yoru notes/Old.md"), notes.ownNotes().ok().map { it.path })
    assertEquals("trip", notes.readOwn("trip").ok().second)
    assertTrue(notes.readOwn("Mine").why().contains("no note of Yoru's"))
    assertTrue(notes.writeToSelf("", "x").why().isNotEmpty())
    assertTrue(notes.writeToSelf("Topic", " ").why().isNotEmpty())
  }

  @Test
  fun anUnreachableFolderStopsSelfNotesToo() = runTest {
    val (notes, store) = notes()
    store.broken = "No notes folder is chosen."
    assertEquals("No notes folder is chosen.", notes.writeToSelf("a", "b").why())
    assertEquals("No notes folder is chosen.", notes.ownNotes().why())
    assertEquals("No notes folder is chosen.", notes.readOwn("a").why())
    store.broken = null
    store.failWrites = true
    assertTrue(notes.writeToSelf("a", "b").why().contains("could not be saved"))
  }
}
