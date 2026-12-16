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

package com.lin.agent.ui

import androidx.annotation.StringRes
import com.lin.agent.R

/**
 * Servers worth offering by name, so nobody has to find the address themselves.
 *
 * The hard part of adding an MCP server is knowing its exact URL, and getting it wrong looks
 * exactly like the server being down: Yoru posts, nothing useful comes back, and there is no
 * way from the outside to tell a typo from a firewall.
 *
 * Home Assistant is the case that makes this worth shipping rather than a convenience. Its own
 * documentation points at `/mcp_server/sse`, which its source calls the older transport. Yoru
 * speaks the newer one - it POSTs JSON-RPC - and that lives at `/api/mcp`. Somebody following
 * the official instructions would have added a server that never answers, and concluded that
 * Yoru does not support Home Assistant.
 *
 * A preset only fills the boxes in. Everything stays editable, because the host is theirs and
 * the token is theirs, and neither can be guessed from here.
 */
internal data class McpPreset(
  @param:StringRes val name: Int,
  val url: String,
  /** The header with its value left off, for a token to be pasted after. */
  val header: String,
)

internal val mcpPresets: List<McpPreset> =
  listOf(
    McpPreset(
      name = R.string.settings_mcp_preset_home_assistant,
      // The host is a guess that is right surprisingly often and trivial to correct. The path
      // is the part nobody would guess, and the part that has to be exact.
      url = "http://homeassistant.local:8123/api/mcp",
      // Every view in Home Assistant's MCP component extends HomeAssistantView without
      // setting requires_auth, which leaves it at its default of true - so Home Assistant's
      // ordinary auth applies and a long-lived access token works here.
      header = "Authorization: Bearer ",
    )
  )
