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

import com.lin.agent.engine.ToolResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A call to somebody else's server, written by the model and waiting on the person.
 *
 * [arguments] is every argument the model filled in, in full and in order, because the whole
 * point of the card is that what goes out is what was read. A summary would defeat it.
 */
data class PendingCall(
  val server: String,
  val tool: String,
  val why: String,
  val arguments: List<Pair<String, String>>,
)

/**
 * The one MCP call waiting to be confirmed.
 *
 * Shaped after [com.lin.agent.notifications.NotificationRelay], and for the same reason: the
 * model writes, the person sends. Held in memory only - a call that outlived the app would be
 * a card offering to send something the person no longer has any context for.
 *
 * **One at a time.** A second call cannot quietly replace the first, because the first is on
 * screen with a Send button under it and swapping the contents from underneath is how somebody
 * sends the wrong thing. A model that asks for two gets told to wait for the first.
 */
@Singleton
class McpConfirmations @Inject constructor() {

  private val _pending = MutableStateFlow<PendingCall?>(null)

  /** The call on screen awaiting a tap, if any. */
  val pending: StateFlow<PendingCall?> = _pending.asStateFlow()

  private var held: (suspend () -> ToolResult)? = null

  /** True when it was taken; false when something is already waiting. */
  @Synchronized
  fun stage(call: PendingCall, run: suspend () -> ToolResult): Boolean {
    if (held != null) return false
    held = run
    _pending.value = call
    return true
  }

  @Synchronized
  fun discard() {
    held = null
    _pending.value = null
  }

  @Synchronized
  private fun take(): (suspend () -> ToolResult)? =
    held.also {
      held = null
      _pending.value = null
    }

  /**
   * Runs the held call, or returns null if there was none.
   *
   * The call is taken out from under the lock before it runs, so a server that takes ten
   * seconds to answer does not hold the relay shut while it does.
   */
  suspend fun send(): ToolResult? = take()?.invoke()
}
