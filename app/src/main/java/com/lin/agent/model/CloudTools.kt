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

package com.lin.agent.model

import com.lin.agent.core.apps.Nextcloud
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.web.NextcloudClient

/**
 * The user's own cloud: the files in it, and the notes they keep in it.
 *
 * Everything here goes to a server they run, with an app password granted to this phone alone.
 * Reading is free; writing is additive by construction - a new file is refused rather than
 * written over an old one, and adding to a note puts text on the end of it. Neither needs
 * confirming before it happens, because neither can take anything away.
 */
private const val NOT_SET =
  "The user's cloud is not connected. Tell them to sign in to their Nextcloud in Settings, " +
    "under Connections."

/** Everything the cloud tools do with a refusal, in one place. */
private fun <T> whenNotOk(result: NextcloudClient.Result<T>): ToolResult? =
  when (result) {
    is NextcloudClient.Result.Ok -> null
    NextcloudClient.Result.NotSet -> ToolResult.Failed(NOT_SET)
    is NextcloudClient.Result.Failed -> ToolResult.Failed(result.why)
  }

class FindCloudFileTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "find_cloud_file"

  override val description = "Find a file in the user's cloud by name: \"tax return\", \"lease\", \"invoice\"."

  override val parameters =
    listOf(ToolParameter("name", ParamType.STRING, "Part of the file's name.", required = true))

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "find_cloud_file searches the user's Nextcloud. It gives back the path of each file, which " +
      "is what read_cloud_file needs - never guess a path."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val name = (arguments["name"] as? String).orEmpty().trim()
    if (name.isBlank()) return ToolResult.Failed("Say part of the name to look for.")
    val found = cloud.findFiles(name)
    whenNotOk(found)?.let { return it }
    val files = (found as NextcloudClient.Result.Ok).value
    if (files.isEmpty()) return ToolResult.Ok("Nothing in the cloud is called anything like \"$name\".")
    return ToolResult.Ok(Nextcloud.describeFound(files.take(20)))
  }
}

class ReadCloudFileTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "read_cloud_file"

  override val description = "Read a text file from the user's cloud, by its path."

  override val parameters =
    listOf(
      ToolParameter(
        "path",
        ParamType.STRING,
        "The path as find_cloud_file gave it, like Documents/notes.md.",
        required = true,
      )
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "read_cloud_file reads text - notes, markdown, csv, code. It cannot read a PDF, a photo or " +
      "a spreadsheet; for one of those, say what it is and offer to open it on the phone."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val path = (arguments["path"] as? String).orEmpty().trim()
    if (path.isBlank()) return ToolResult.Failed("Say which file, by its path.")
    if (!Nextcloud.readableAsText(path, "")) {
      return ToolResult.Failed(
        "\"$path\" is not a text file, so there is nothing to read out of it here. Tell the user " +
          "what it is and offer to open it."
      )
    }
    val read = cloud.readFile(path)
    whenNotOk(read)?.let { return it }
    val text = (read as NextcloudClient.Result.Ok).value
    return if (text.isBlank()) ToolResult.Ok("\"$path\" is empty.") else ToolResult.Ok(text)
  }
}

class SaveCloudFileTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "save_cloud_file"

  override val description = "Save a new text file into the user's cloud. Never replaces a file that is already there."

  override val parameters =
    listOf(
      ToolParameter("path", ParamType.STRING, "Where to put it, like Documents/shopping.md.", required = true),
      ToolParameter("text", ParamType.STRING, "What to write in it.", required = true),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "save_cloud_file writes a new file and refuses if one is already at that path - say so and " +
      "ask for another name rather than trying again with the same one."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val path = (arguments["path"] as? String).orEmpty().trim()
    val text = (arguments["text"] as? String).orEmpty()
    if (path.isBlank()) return ToolResult.Failed("Say where to save it.")
    if (text.isBlank()) return ToolResult.Failed("There is nothing to save.")
    val saved = cloud.saveFile(path, text)
    whenNotOk(saved)?.let { return it }
    return ToolResult.Ok("Saved to ${(saved as NextcloudClient.Result.Ok).value} in the cloud.")
  }
}

class CloudNotesTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "cloud_notes"

  override val description =
    "The user's notes in their cloud (the Nextcloud Notes app), by title - or the ones holding " +
      "a word, when one is given."

  override val parameters =
    listOf(ToolParameter("about", ParamType.STRING, "A word to look for in them.", required = false))

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "cloud_notes gives each note's title and its number. read_cloud_note takes that number. " +
      "These are the notes in the user's cloud; list_notes is the folder on the phone."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val about = (arguments["about"] as? String).orEmpty().trim()
    // Titles alone when there is nothing to search for; the content only when there is.
    val got = if (about.isBlank()) cloud.noteTitles() else cloud.notes()
    whenNotOk(got)?.let { return it }
    val notes = (got as NextcloudClient.Result.Ok).value
    val wanted = if (about.isBlank()) notes else Nextcloud.matching(notes, about)
    if (wanted.isEmpty()) {
      return ToolResult.Ok(
        if (about.isBlank()) "There are no notes in the cloud." else "No note in the cloud mentions \"$about\"."
      )
    }
    return ToolResult.Ok(Nextcloud.describeNotes(wanted.sortedByDescending { it.modified }.take(40)))
  }
}

class ReadCloudNoteTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "read_cloud_note"

  override val description = "Read one of the user's cloud notes, by the number cloud_notes gave."

  override val parameters =
    listOf(ToolParameter("note", ParamType.INTEGER, "The note's number.", required = true))

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance = "read_cloud_note needs the number from cloud_notes. Never invent one."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val id = (arguments["note"] as? Number)?.toLong() ?: return ToolResult.Failed("Say which note, by its number.")
    val got = cloud.note(id)
    whenNotOk(got)?.let { return it }
    val note = (got as NextcloudClient.Result.Ok).value
    return ToolResult.Ok(buildString {
      append(note.title.ifBlank { "Note #$id" })
      if (note.category.isNotBlank()) append(" [").append(note.category).append("]")
      append("\n\n")
      append(note.content.ifBlank { "(empty)" })
    })
  }
}

class CreateCloudNoteTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "create_cloud_note"

  override val description = "Write a new note into the user's cloud notes."

  override val parameters =
    listOf(
      ToolParameter("title", ParamType.STRING, "What to call it.", required = true),
      ToolParameter("text", ParamType.STRING, "What it says. Markdown is fine.", required = true),
      ToolParameter("folder", ParamType.STRING, "Which category to file it under.", required = false),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "create_cloud_note makes a new note. To add to one that exists, use add_to_cloud_note, " +
      "which keeps what is already in it."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val title = (arguments["title"] as? String).orEmpty().trim()
    val text = (arguments["text"] as? String).orEmpty()
    if (title.isBlank()) return ToolResult.Failed("Say what to call the note.")
    if (text.isBlank()) return ToolResult.Failed("There is nothing to write in it.")
    val made = cloud.createNote(title, text, (arguments["folder"] as? String).orEmpty())
    whenNotOk(made)?.let { return it }
    val note = (made as NextcloudClient.Result.Ok).value
    return ToolResult.Ok("Saved \"${note.title}\" in the cloud notes (#${note.id}).")
  }
}

class AddToCloudNoteTool(private val cloud: NextcloudClient) : AgentTool {

  override val name = "add_to_cloud_note"

  override val description = "Add a line to the end of one of the user's cloud notes. Nothing already in it is changed."

  override val parameters =
    listOf(
      ToolParameter("note", ParamType.INTEGER, "The note's number, from cloud_notes.", required = true),
      ToolParameter("text", ParamType.STRING, "What to add.", required = true),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "add_to_cloud_note only ever adds to the end. It cannot remove or change what is in a note - " +
      "if the user wants something taken out, say so and let them do it."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val id = (arguments["note"] as? Number)?.toLong() ?: return ToolResult.Failed("Say which note, by its number.")
    val text = (arguments["text"] as? String).orEmpty().trim()
    if (text.isBlank()) return ToolResult.Failed("There is nothing to add.")
    val added = cloud.appendToNote(id, text)
    whenNotOk(added)?.let { return it }
    return ToolResult.Ok("Added it to \"${(added as NextcloudClient.Result.Ok).value.title}\".")
  }
}
