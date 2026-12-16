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
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.engine.mcp.RemoteTool
import com.lin.agent.core.mcp.askFirst
import com.lin.agent.engine.mcp.qualifiedName

/**
 * A tool on somebody else's server, offered to the model as one of Yoru's.
 *
 * Three things are worth noticing about how little this does.
 *
 * **The schema is the server's.** [parametersSchema] hands the server's own JSON Schema
 * through unchanged rather than flattening it into [ToolParameter] and building it back up,
 * which would lose nesting, enums and defaults the server meant the model to see. That
 * override is the reason `AgentTool` has one.
 *
 * **The name is prefixed.** Tool names are only unique within one server, and two servers each
 * offering `search` is the collision the specification itself gives as the example. Without a
 * prefix the second one loaded would simply disappear.
 *
 * **Anything that reaches another person waits.** Yoru's own tools stage: a message is drafted
 * and waits for Send, a call opens the dialer. A tool that arrived at runtime from somebody
 * else's server was not written here and cannot be made to follow that rule from the inside,
 * so [com.lin.agent.core.mcp.askFirst] applies it from the outside, on the only thing Yoru
 * reliably knows - the name. A tool it picks out is put on screen with its arguments in full
 * and does not run until the person taps Send. See [runNow] for the other half.
 *
 * **A tool execution error is a result, not a failure.** When the server runs the tool and it
 * does not work, that is something the model can act on - a date in the wrong format, a value
 * out of range - so it comes back as a failed [ToolResult] carrying the server's own words. A
 * connection problem is different and says so, because no amount of the model retrying will
 * fix a server that is not there.
 */
class McpTool(
  val serverName: String,
  private val remote: RemoteTool,
  private val client: McpClient,
  private val confirmations: McpConfirmations,
) : AgentTool {

  override val name = qualifiedName(serverName, remote.name)

  override val description =
    remote.description.ifBlank { "A tool on the $serverName server." }.let { said ->
      // Said in the description rather than left for the user to work out from the prefix:
      // the model is choosing between this and Yoru's own tools, and "this one goes over the
      // network to a server you added" is the difference that matters.
      if (said.endsWith(".")) "$said From $serverName." else "$said. From $serverName."
    }

  /**
   * Empty, and unused.
   *
   * Yoru's own tools describe their arguments as a list and the schema is generated from it.
   * This one has a schema already, so the list has nothing to say - see [parametersSchema].
   */
  override val parameters = emptyList<ToolParameter>()

  override val parametersSchema = remote.inputSchema

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  /**
   * Said before the call, not only after it.
   *
   * The failure this prevents is the model announcing "I've sent it" in the same breath as
   * asking for the tool. By the time [run] returns its staged result the sentence is often
   * already written, so the prompt has to carry it too. Only staged tools say anything, and
   * they say it in one line: guidance is charged to every turn that offers the tool.
   */
  override val guidance =
    askFirst(remote.name)?.let { ask ->
      "$name is not done when you call it: it ${ask.why}, so it goes on screen with its " +
        "arguments for the user to send. Say it is waiting for them, never that it is done."
    } ?: ""

  /**
   * Stages the call if it has a consequence, and otherwise makes it.
   *
   * The model is told plainly that nothing has happened yet, in the same words Yoru's own
   * staged tools use, because a model that believes the mail went out will say so.
   */
  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val ask = askFirst(remote.name) ?: return runNow(arguments)
    val call =
      PendingCall(
        server = serverName,
        tool = remote.name,
        why = ask.why,
        arguments = arguments.map { (key, value) -> key to value?.toString().orEmpty() },
      )
    if (!confirmations.stage(call, { runNow(arguments) })) {
      return ToolResult.Failed(
        "Something else is already waiting for the user to confirm it. Wait for that one " +
          "rather than asking again."
      )
    }
    return ToolResult.Ok(
      "Staged, not done: $name ${ask.why}, so it is on screen with its arguments for the user " +
        "to send. Tell the user it is waiting for them. Do not say it has been done."
    )
  }

  /** The call itself, once the person has agreed to it - or straight away, if it is harmless. */
  suspend fun runNow(arguments: Map<String, Any?>): ToolResult =
    try {
      // The server's own name for it, not the prefixed one Yoru shows the model.
      val outcome = client.call(remote.name, arguments)
      if (outcome.failed) ToolResult.Failed(outcome.text) else ToolResult.Ok(outcome.text)
    } catch (stopped: kotlinx.coroutines.CancellationException) {
      throw stopped
    } catch (failure: Throwable) {
      Log.w(TAG, "$name failed", failure)
      ToolResult.Failed(
        "The $serverName server could not be reached: ${failure.message ?: "no answer"}. " +
          "That is a connection problem rather than something to try differently, so say so " +
          "and carry on without it."
      )
    }

  private companion object {
    const val TAG = "LinMcpTool"
  }
}
