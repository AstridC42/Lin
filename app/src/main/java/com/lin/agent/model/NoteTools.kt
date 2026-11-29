/*
 * Copyright 2026 The Lin Authors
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

package com.lin.agent.model

import com.lin.agent.core.notes.NoteResult
import com.lin.agent.core.notes.Notes
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.notes.NotesFolder

/*
 * The user's notes: Markdown files in the one folder they gave Lin, usually inside an Obsidian
 * vault. Reading, searching, making new notes and adding to the end of one. Nothing here
 * deletes a note or rewrites what is already in one - see [Notes] - which is what makes it fine
 * to do without asking first: whatever Lin writes is new text the user can read and remove.
 */

private fun <T> NoteResult<T>.asTool(done: (T) -> String): ToolResult =
  when (this) {
    is NoteResult.Ok -> ToolResult.Ok(done(value))
    is NoteResult.Failed -> ToolResult.Failed(why)
  }

private const val LEAVE_MARKUP =
  " Notes use Obsidian's [[links]] and #tags: keep them exactly as they are."

class ListNotesTool(private val notes: NotesFolder) : AgentTool {
  override val name = "list_notes"
  override val description = "List the newest notes in the user's notes folder (their Obsidian vault)."
  override val parameters = emptyList<ToolParameter>()
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance =
    "Use list_notes to see what notes there are, or search_notes to find one by what it says." +
      " If no notes folder is chosen the result says so: tell the user to pick one in Settings."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).recent().asTool { found ->
      if (found.isEmpty()) "The notes folder has no notes yet."
      else "Newest notes:" + found.joinToString("") { "\n- ${it.path.removeSuffix(".md")}" }
    }
}

class SearchNotesTool(private val notes: NotesFolder) : AgentTool {
  override val name = "search_notes"
  override val description =
    "Find notes by name or by what is written in them, e.g. what the user wrote about a trip."
  override val parameters =
    listOf(ToolParameter("query", ParamType.STRING, "The words to look for, as the user would say them."))
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance =
    "Use search_notes for 'what did I write about...' and 'find my note on...', then read_note on the best match."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).search((arguments["query"] as? String).orEmpty()).asTool { hits ->
      if (hits.isEmpty()) "No note matches that. Say so; do not guess what the notes contain."
      else
        "Notes that match:" +
          hits.joinToString("") { hit ->
            "\n- ${hit.note.path.removeSuffix(".md")}" + if (hit.snippet.isEmpty()) "" else ": ${hit.snippet}"
          }
    }
}

class ReadNoteTool(private val notes: NotesFolder) : AgentTool {
  override val name = "read_note"
  override val description = "Read one of the user's notes, by its name."
  override val parameters =
    listOf(ToolParameter("name", ParamType.STRING, "The note's name, as the user says it."))
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance = "Use read_note to answer from a note. Answer only from what it says." + LEAVE_MARKUP

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).read((arguments["name"] as? String).orEmpty()).asTool { (note, text) ->
      "The note \"${note.path.removeSuffix(".md")}\" says:\n\n$text"
    }
}

class CreateNoteTool(private val notes: NotesFolder) : AgentTool {
  override val name = "create_note"
  override val description = "Make a new note in the user's notes folder. Never replaces an existing note."
  override val parameters =
    listOf(
      ToolParameter("title", ParamType.STRING, "The note's title; it becomes the file name."),
      ToolParameter("content", ParamType.STRING, "What the note says, in Markdown."),
    )
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance =
    "Use create_note to save something as a new note. Write the content the user asked for, in " +
      "their words, as Markdown. To add to a note that exists use append_to_note." + LEAVE_MARKUP

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).create((arguments["title"] as? String).orEmpty(), (arguments["content"] as? String).orEmpty()).asTool {
      "Done - saved the note \"${it.title}\" in the user's notes folder."
    }
}

class AppendToNoteTool(private val notes: NotesFolder) : AgentTool {
  override val name = "append_to_note"
  override val description = "Add text to the end of an existing note, e.g. a line on a shopping list."
  override val parameters =
    listOf(
      ToolParameter("name", ParamType.STRING, "The note to add to, as the user says it."),
      ToolParameter("text", ParamType.STRING, "What to add, as new lines at the end."),
    )
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance =
    "Use append_to_note to add to a note that already exists. It only ever adds to the end." + LEAVE_MARKUP

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).append((arguments["name"] as? String).orEmpty(), (arguments["text"] as? String).orEmpty()).asTool {
      "Done - added it to \"${it.title}\"."
    }
}

class AddToDailyNoteTool(private val notes: NotesFolder) : AgentTool {
  override val name = "add_to_daily_note"
  override val description = "Add text to today's daily note (named by the date), making it if there is none."
  override val parameters =
    listOf(ToolParameter("text", ParamType.STRING, "What to add, as new lines at the end."))
  override val roles = setOf(AgentRole.ORCHESTRATOR)
  override val guidance =
    "Use add_to_daily_note for 'note that...', 'remember in my journal...' and the like: one line " +
      "for today, in the user's own words." + LEAVE_MARKUP

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    Notes(notes).addToDaily((arguments["text"] as? String).orEmpty()).asTool {
      "Done - added it to today's note, \"${it.title}\"."
    }
}
