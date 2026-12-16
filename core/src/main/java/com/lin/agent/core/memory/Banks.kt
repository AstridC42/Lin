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

import org.json.JSONObject

/**
 * Hindsight memory banks, and how one is told apart from any other MCP server.
 *
 * A bank is an MCP server - that is all it is on the wire - so supporting several of them
 * needs no new transport, no new storage and no new connection code. What it needs is a way
 * to look at the list of servers somebody has added and say which of them are memory banks,
 * so the Memory tab can show them together and the rest can stay in the MCP list.
 *
 * The marker is the stored name, because the stored name is the one field the user controls
 * that is already carried everywhere. A bank is named "Hindsight <label>"; the bare name
 * "Hindsight" is a bank too, and that is not tidiness - it is the entry that already exists
 * on the phone from when there could only be one, and an upgrade that stopped recognising it
 * would silently drop somebody's memory bank out of the screen that manages it.
 *
 * The label matters beyond the screen. Tool names are qualified by server name - see
 * [com.lin.agent.engine.mcp.qualifiedName] - so two banks give `hindsight-lin.recall` and
 * `hindsight-collective.recall` rather than one shadowing the other, and the model can be
 * told which is which by a name it can read.
 */
object Banks {

  /** The prefix every bank's stored name begins with. */
  const val PREFIX = "Hindsight"

  /** Whether an MCP server stored under [name] is a memory bank. */
  fun isBank(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.equals(PREFIX, ignoreCase = true) ||
      trimmed.startsWith("$PREFIX ", ignoreCase = true)
  }

  /**
   * The bank's own name, without the prefix.
   *
   * Empty for the bare "Hindsight", which is the one bank that never had a label. Callers
   * show something of their own for that rather than an empty string.
   */
  fun labelOf(name: String): String =
    if (!isBank(name)) "" else name.trim().drop(PREFIX.length).trim()

  /**
   * What to store a bank called [label] under.
   *
   * The label is squeezed to one line of ordinary characters first. It becomes part of every
   * one of that bank's tool names, and a tool name with a newline or a quote in it is a tool
   * the model cannot call and nobody can see is broken.
   */
  fun serverName(label: String): String {
    val clean =
      label
        .map { if (it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ') it else ' ' }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
    return if (clean.isEmpty()) PREFIX else "$PREFIX $clean"
  }
}

/**
 * Which argument of a remote tool the text goes in.
 *
 * Copying what Yoru remembers into a bank means calling that bank's own `retain`, and nothing
 * here knows what `retain` takes. Guessing a field name and sending a few hundred memories
 * into a server that ignores them would look exactly like success, so the schema the server
 * published is read instead and the field is found in it.
 *
 * Two rules, in order. A required string property wins, because a tool with one required
 * string is a tool whose required string is the content. Failing that, the first string
 * property whose name is one this kind of tool actually uses. If neither finds anything the
 * answer is null, and the caller stops and says so rather than sending anything.
 */
fun textFieldOf(schema: String): String? {
  val json = runCatching { JSONObject(schema) }.getOrNull() ?: return null
  val properties = json.optJSONObject("properties") ?: return null
  val strings =
    properties
      .keys()
      .asSequence()
      .filter { key -> properties.optJSONObject(key)?.optString("type") == "string" }
      .toList()
  if (strings.isEmpty()) return null

  val required =
    json.optJSONArray("required")?.let { array ->
      (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }.orEmpty()
  required.firstOrNull { it in strings }?.let { return it }

  return strings.firstOrNull { it.lowercase() in LIKELY_TEXT_FIELDS }
}

/** Names a memory-keeping tool gives the field that holds what is being kept. */
private val LIKELY_TEXT_FIELDS =
  setOf("text", "content", "memory", "fact", "body", "value", "note", "message", "observation")
