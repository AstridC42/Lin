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
import com.lin.agent.core.memory.CopyOutcome
import com.lin.agent.core.memory.MemoryStore
import com.lin.agent.core.memory.copiedFrom
import com.lin.agent.core.memory.stillToCopy
import com.lin.agent.core.memory.storedCopied
import com.lin.agent.core.memory.textFieldOf
import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.ToolResult
import com.lin.agent.core.mcp.bareToolName
import com.lin.agent.engine.mcp.serverPrefix
import com.lin.agent.model.Tools
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Copies what Yoru remembers on the phone into a Hindsight bank.
 *
 * The phone's own memory is not touched, and that is the requirement rather than an
 * implementation detail: the bank becomes a second home for the same memories, not their new
 * one. Nothing here deletes, and the local store is never opened for writing.
 *
 * Re-runnable on purpose. Yoru keeps remembering after the first copy, and the obvious way to
 * catch a bank up is to press the button again - so the row ids that have gone over are kept
 * per bank and only the rest are sent. A memory deleted from the phone in between is simply
 * not in the list any more, which is why ids are kept rather than a count or a high-water
 * mark: both of those go quietly wrong the first time something is deleted.
 *
 * It is driven from the settings screen rather than offered to the model. Several hundred
 * tool calls is not something to start because a sentence could be read as asking for it.
 */
@Singleton
class BankCopier
@Inject
constructor(
  private val settings: SettingsRepository,
  private val memories: MemoryStore,
  private val tools: Tools,
) {

  /**
   * Sends everything not yet sent to the bank stored under [bankServerName].
   *
   * Stops before sending anything if the bank has no `retain` or if its schema does not say
   * which argument the text goes in. Guessing a field name and posting several hundred
   * memories into a server that ignores it looks exactly like success from here, and the
   * person would find out months later when a recall came back empty.
   */
  suspend fun copyInto(bankServerName: String): CopyOutcome {
    val tool =
      retainIn(bankServerName)
        ?: return CopyOutcome(
          0,
          0,
          "That bank offered no $RETAIN tool. Refresh it in Memory settings and try again - if " +
            "it sits behind an MCP portal, refreshing is what opens it.",
        )

    val field =
      textFieldOf(tool.parametersSchema)
        ?: return CopyOutcome(0, 0, "Cannot tell which part of $RETAIN holds the text.")

    val copied = copiedFrom(settings.memoriesCopied.first()).toMutableMap()
    val todo = stillToCopy(memories.all(limit = ALL_OF_THEM), copied, bankServerName)
    if (todo.isEmpty()) return CopyOutcome(0, 0)

    val done = copied[bankServerName].orEmpty().toMutableSet()
    var sent = 0
    var failed = 0
    for (memory in todo) {
      val result =
        runCatching { tool.run(mapOf(field to memory.text)) }
          .onFailure { Log.w(TAG, "A memory could not be copied to $bankServerName", it) }
          .getOrElse { ToolResult.Failed(it.message.orEmpty()) }
      if (result is ToolResult.Ok) {
        sent++
        done.add(memory.id)
      } else {
        failed++
      }
    }

    // Written whatever happened, so a run that sends four hundred and fails on the four
    // hundred and first does not send those four hundred again on the next press.
    if (done.isNotEmpty()) {
      copied[bankServerName] = done
      settings.setMemoriesCopied(storedCopied(copied))
    }
    return CopyOutcome(sent, failed)
  }

  /**
   * The bank's own `retain`, by what it does rather than by what it is called.
   *
   * Searched for rather than rebuilt, because the name is not predictable. A bank reached
   * through an MCP portal passes its tools through under the upstream server's name as well as
   * Yoru's, so `retain` arrives as `yoru.hindsight-yoru.retain`; rebuilding `yoru.retain` and
   * looking that up is how a working bank came to report that it had no retain tool at all.
   */
  private fun retainIn(bankServerName: String): com.lin.agent.engine.AgentTool? {
    val prefix = serverPrefix(bankServerName)
    val offered = tools.registry.value.forRole(AgentRole.ORCHESTRATOR)
    return offered.firstOrNull { tool ->
      bareToolName(tool.name) == RETAIN &&
        (prefix.isEmpty() || tool.name == RETAIN || tool.name.startsWith("$prefix."))
    }
  }

  /** How many are still waiting to go, for a screen that offers the copy. */
  suspend fun waitingFor(bankServerName: String): Int =
    stillToCopy(
        memories.all(limit = ALL_OF_THEM),
        copiedFrom(settings.memoriesCopied.first()),
        bankServerName,
      )
      .size

  private companion object {
    const val RETAIN = "retain"

    /**
     * Everything, rather than the screen's page of two hundred.
     *
     * A bound is still here because this builds a list in memory, and a phone that somehow
     * holds a hundred thousand memories should fail at a number rather than at the heap.
     */
    const val ALL_OF_THEM = 100_000

    const val TAG = "BankCopier"
  }
}
