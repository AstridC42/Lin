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

package com.lin.agent.core.mcp

import org.json.JSONArray
import org.json.JSONObject

/**
 * An MCP portal: one address that stands in front of several servers.
 *
 * Cloudflare's MCP Portal is the one this was written for, and the failure it caused is worth
 * stating because it looks nothing like a connection problem. A bank pointed at a portal lists
 * perfectly well - and what it lists is the portal's own three meta tools and nothing else:
 *
 *     hindsight-yoru.portal_list_servers
 *     hindsight-yoru.portal_toggle_servers
 *     hindsight-yoru.portal_toggle_single_server
 *
 * The server behind it is simply switched off for this client until somebody switches it on,
 * and nothing says so. From the phone it reads as a memory bank with no memory tools: "that
 * bank has no retain tool", on a bank that has one.
 *
 * So a portal is something to recognise and open, not an error to report. Everything here is
 * the deciding; the calling is [com.lin.agent.mcp.McpConnections], which has the client.
 */
object Portal {

  /** The portal's own tools, by the bare name each ends with. */
  const val LIST = "portal_list_servers"
  const val TOGGLE_ALL = "portal_toggle_servers"
  const val TOGGLE_ONE = "portal_toggle_single_server"

  val META = setOf(LIST, TOGGLE_ALL, TOGGLE_ONE)
}

/**
 * A tool's own name, without any prefix in front of it.
 *
 * Needed in both directions. A portal prefixes what it passes through with the upstream
 * server's name, and Yoru prefixes everything again with the name the user gave the server, so
 * a bank's `retain` can arrive as `hindsight-yoru.retain` and be stored as
 * `yoru.hindsight-yoru.retain`. Anything that looked for a tool *called* `retain` would never
 * find it, which is exactly what happened.
 */
fun bareToolName(name: String): String = name.substringAfterLast('.')

/** Whether this is one of the portal's own meta tools, whatever it is prefixed with. */
fun isPortalTool(name: String): Boolean = bareToolName(name) in Portal.META

/**
 * Whether a server offered nothing but portal meta tools.
 *
 * That is the signature of a portal with everything behind it switched off: there is something
 * there, it answered, and none of what it offers does any work.
 */
fun onlyPortalTools(names: List<String>): Boolean =
  names.isNotEmpty() && names.all { isPortalTool(it) }

/** One of the portal's meta tools, by the name it is really called here. */
fun portalToolNamed(names: List<String>, bare: String): String? =
  names.firstOrNull { bareToolName(it) == bare }

/** A server behind the portal. */
data class PortalServer(val name: String, val enabled: Boolean)

/**
 * The servers in a `portal_list_servers` result.
 *
 * Read leniently, and on purpose. An MCP result is a block of text, not a typed value, and the
 * portal is free to word it however it likes - so this reads the shapes it might arrive in
 * rather than insisting on one. Finding nothing is a fine answer: the caller then toggles by
 * the only name it knows rather than giving up.
 */
fun portalServersIn(text: String): List<PortalServer> {
  val trimmed = text.trim()
  if (trimmed.isEmpty()) return emptyList()

  val array =
    runCatching { JSONArray(trimmed) }.getOrNull()
      ?: runCatching { JSONObject(trimmed) }
        .getOrNull()
        ?.let { it.optJSONArray("servers") ?: it.optJSONArray("results") ?: it.optJSONArray("data") }

  if (array != null) {
    val found = mutableListOf<PortalServer>()
    for (index in 0 until array.length()) {
      val each = array.optJSONObject(index)
      if (each == null) {
        // A bare list of names, which is the simplest thing a portal could answer with.
        array.optString(index).takeIf { it.isNotBlank() }?.let { found.add(PortalServer(it, false)) }
        continue
      }
      val name =
        listOf("name", "server", "server_name", "id", "slug")
          .firstNotNullOfOrNull { each.optString(it).takeIf(String::isNotBlank) } ?: continue
      found.add(PortalServer(name, enabledIn(each)))
    }
    if (found.isNotEmpty()) return found
  }

  // Not JSON at all: a list a person was meant to read. The name is the first word of a line,
  // which is how every such list this has been seen to produce is written.
  return trimmed
    .lines()
    .mapNotNull { line ->
      val cleaned = line.trim().trimStart('-', '*', '•').trim()
      if (cleaned.isEmpty() || cleaned.endsWith(":")) return@mapNotNull null
      val name = cleaned.substringBefore(' ').trim().trim(':', ',')
      if (name.isEmpty()) null
      else PortalServer(name, ENABLED_WORDS.any { cleaned.contains(it, ignoreCase = true) })
    }
    .distinctBy { it.name }
}

private fun enabledIn(json: JSONObject): Boolean {
  for (key in listOf("enabled", "active", "on", "connected")) {
    if (json.has(key)) return json.optBoolean(key, false)
  }
  val state = json.optString("state").ifEmpty { json.optString("status") }
  return ENABLED_WORDS.any { state.equals(it, ignoreCase = true) }
}

private val ENABLED_WORDS = listOf("enabled", "active", "on", "connected")

/**
 * The arguments for a toggle tool, built from the schema the portal published, or null if the
 * schema asks for something this cannot fill.
 *
 * Driven by the schema rather than by a remembered shape, because the shape is not documented
 * anywhere this app can see and a wrong guess would be a call that silently does nothing.
 * Null rather than a guess: the caller then says the portal could not be opened, which is a
 * sentence somebody can act on, instead of reporting a bank with no tools for ever.
 */
fun toggleArguments(schema: String, servers: List<String>): Map<String, Any?>? {
  val json = runCatching { JSONObject(schema) }.getOrNull() ?: return null
  val properties = json.optJSONObject("properties") ?: return if (servers.isEmpty()) emptyMap() else null
  val arguments = mutableMapOf<String, Any?>()

  for (key in properties.keys()) {
    val property = properties.optJSONObject(key) ?: continue
    val type = property.optString("type")
    val plain = key.lowercase()
    when {
      type == "boolean" && plain in SWITCH_KEYS -> arguments[key] = true
      type == "array" && plain in NAME_KEYS -> arguments[key] = servers
      type == "string" && plain in NAME_KEYS -> servers.firstOrNull()?.let { arguments[key] = it }
      type == "string" && plain in SWITCH_KEYS -> arguments[key] = "enabled"
    }
  }

  // Anything the portal says it needs and this could not work out means the call would be
  // rejected, or worse, accepted and ignored.
  val required =
    json.optJSONArray("required")?.let { array ->
      (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }.orEmpty()
  if (required.any { it !in arguments.keys }) return null
  return arguments
}

/** What a portal calls the servers it is being asked about. */
private val NAME_KEYS =
  setOf("servers", "server", "server_name", "server_names", "names", "name", "ids", "id", "slugs")

/** What a portal calls the on switch. */
private val SWITCH_KEYS = setOf("enabled", "enable", "on", "active", "state", "status")
