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

package com.lin.agent.mcp

import android.util.Log
import com.lin.agent.core.mcp.Portal
import com.lin.agent.core.mcp.bareToolName
import com.lin.agent.core.mcp.onlyPortalTools
import com.lin.agent.core.mcp.portalServersIn
import com.lin.agent.core.mcp.portalToolNamed
import com.lin.agent.core.mcp.toggleArguments
import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.core.web.withoutSecrets
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.mcp.McpServer
import com.lin.agent.engine.mcp.RemoteTool
import com.lin.agent.engine.mcp.serversFrom
import com.lin.agent.engine.mcp.storedFrom
import com.lin.agent.model.Tools
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** What a server is doing, for the settings screen. */
data class ServerStatus(
  val server: McpServer,
  val toolCount: Int = 0,
  val trouble: String = "",
  val checking: Boolean = false,
  /**
   * Whether this address turned out to be an MCP portal that had to be opened first.
   *
   * Worth saying on the screen. A portal is the one case where the tools somebody sees are not
   * simply what the server offers - they are what the portal was persuaded to pass through -
   * and when that goes wrong the symptom is a server with three tools and no explanation.
   */
  val throughPortal: Boolean = false,
)

/**
 * The MCP servers the user has added, and the tools they provide.
 *
 * Kept apart from [Tools] so the dependency runs one way: this reads the servers, builds the
 * tools, and hands them over. [Tools] knows nothing about MCP beyond holding whatever it is
 * given, which is what lets the whole feature be absent without the tool list caring.
 *
 * Refreshed rather than subscribed. A server's tool list can change and the protocol has a
 * notification for it, but receiving that means holding a long-lived stream open to every
 * server for the life of the app - on a phone, on mobile data. Reading the list when the app
 * starts and when the user asks is the proportionate version.
 */
@Singleton
class McpConnections
@Inject
constructor(
  private val settings: SettingsRepository,
  private val tools: Tools,
  private val confirmations: McpConfirmations,
) {

  private val clients = mutableMapOf<String, McpClient>()

  private val _status = MutableStateFlow<List<ServerStatus>>(emptyList())
  val status: StateFlow<List<ServerStatus>> = _status.asStateFlow()

  /** The servers as stored, without talking to any of them. */
  suspend fun servers(): List<McpServer> =
    serversFrom(runCatching { settings.mcpServers.first() }.getOrNull())

  /**
   * Asks every server what it offers, and rebuilds the tool list.
   *
   * All of them, every time, rather than the one that changed: a server that has been removed
   * must take its tools with it, and the only way to know which those were is to rebuild from
   * what the servers currently say.
   *
   * One server being unreachable does not cost the others their tools. That is the whole
   * reason each is caught separately - a laptop that is asleep should not take a working
   * remote server's tools off the list with it.
   */
  suspend fun refresh() {
    val configured = servers()
    _status.value = configured.map { ServerStatus(it, checking = true) }

    val collected = mutableListOf<AgentTool>()
    val reported = mutableListOf<ServerStatus>()

    for (server in configured) {
      val client = clients.getOrPut(server.url) { McpClient(server) }
      var portal = false
      val outcome =
        runCatching { client.tools() }
          .mapCatching { listed ->
            portal = onlyPortalTools(listed.map { it.name })
            opened(client, listed)
          }
      outcome
        .onSuccess { remote ->
          remote.forEach { collected.add(McpTool(server.name, it, client, confirmations)) }
          reported.add(ServerStatus(server, toolCount = remote.size, throughPortal = portal))
        }
        .onFailure { failure ->
          Log.w(TAG, "${withoutSecrets(server.url)} would not list its tools", failure)
          reported.add(
            ServerStatus(server, trouble = failure.message ?: failure::class.simpleName.orEmpty())
          )
        }
    }

    // Clients for servers that are gone are dropped, so a removed server stops holding a
    // cached era and session for a URL nobody is using.
    clients.keys.retainAll(configured.map { it.url }.toSet())

    tools.setRemote(collected)
    _status.value = reported
  }

  /**
   * The tools behind a portal, switched on, or whatever was listed if it is not a portal.
   *
   * A portal with everything switched off lists its own three meta tools and nothing else -
   * see [Portal]. Left alone that is a memory bank with no memory tools, which is how a
   * working Hindsight server came to report "that bank has no retain tool". So the portal is
   * opened: ask it what is behind it, switch those on through its own toggle tool, and list
   * again.
   *
   * Done at refresh rather than offered to the model, and it needs no confirmation card for
   * the same reason nothing else here does: this is not a call somebody's model wrote, it is
   * the app finishing the connection the user asked for when they added the server. It is
   * also reversible from the portal itself.
   *
   * Every failure returns what was listed in the first place. A portal that will not open is a
   * server with three tools, which is what it already was.
   */
  private suspend fun opened(client: McpClient, listed: List<RemoteTool>): List<RemoteTool> {
    if (!onlyPortalTools(listed.map { it.name })) return listed

    val lister = portalToolNamed(listed.map { it.name }, Portal.LIST)
    val said =
      lister?.let { runCatching { client.call(it, emptyMap()) }.getOrNull()?.takeIf { r -> !r.failed } }
    val behind = portalServersIn(said?.text.orEmpty())
    // The ones it says are off, and failing that all of them: a portal that reports everything
    // as enabled while offering nothing but its own tools is not to be taken at its word.
    val wanted = behind.filterNot { it.enabled }.ifEmpty { behind }.map { it.name }

    val switched =
      switch(client, listed, Portal.TOGGLE_ALL, wanted) ||
        wanted.any { one -> switch(client, listed, Portal.TOGGLE_ONE, listOf(one)) }
    if (!switched) {
      Log.w(TAG, "A portal at ${withoutSecrets(client.server.url)} could not be opened")
      return listed
    }

    val reopened = runCatching { client.tools() }.getOrDefault(listed)
    // Keep the meta tools out of the model's list once they have done their job: three tools
    // for turning servers on and off are not something to hand a model that was asked about
    // the weather.
    return reopened.filterNot { onlyPortalTools(listOf(it.name)) }.ifEmpty { reopened }
  }

  /** One toggle call, or false if this portal does not have that tool or will not say how. */
  private suspend fun switch(
    client: McpClient,
    listed: List<RemoteTool>,
    bare: String,
    servers: List<String>,
  ): Boolean {
    val tool = listed.firstOrNull { bareToolName(it.name) == bare } ?: return false
    val arguments = toggleArguments(tool.inputSchema, servers) ?: return false
    return runCatching { client.call(tool.name, arguments) }.getOrNull()?.failed == false
  }

  suspend fun add(server: McpServer) {
    val next = servers().filterNot { it.url == server.url } + server
    settings.setMcpServers(storedFrom(next))
    refresh()
  }

  suspend fun remove(url: String) {
    settings.setMcpServers(storedFrom(servers().filterNot { it.url == url }))
    clients.remove(url)
    refresh()
  }

  private companion object {
    const val TAG = "LinMcpConnections"
  }
}
