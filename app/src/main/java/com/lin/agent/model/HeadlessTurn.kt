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

import com.lin.agent.core.calendar.todayLine
import com.lin.agent.core.history.SavedLine
import com.lin.agent.core.persona.personaFrom
import com.lin.agent.core.persona.personaOrDefault
import com.lin.agent.core.persona.personaPrompt
import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.core.tools.disabledFrom
import com.lin.agent.engine.AgentRole
import com.lin.agent.core.text.serverMayBeGone
import com.lin.agent.core.route.Answerer
import com.lin.agent.core.route.answererFor
import com.lin.agent.core.tools.QuickCommand
import com.lin.agent.core.tools.quickCommand
import com.lin.agent.core.tools.quickReply
import com.lin.agent.engine.ToolResult
import com.lin.agent.engine.LoopEvent
import com.lin.agent.engine.Message
import com.lin.agent.engine.TurnLoop
import com.lin.agent.engine.capabilityPrompt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList

/**
 * One answer from Lin with nobody looking at the phone: for a reply from the car, or a question
 * from the watch. The same tools, persona and date as the app, plus a sentence about where the
 * answer will be read or heard.
 */
class HeadlessTurn(
  private val backends: ChatBackends,
  private val tools: Tools,
  private val settings: SettingsRepository,
) {

  sealed interface Reply {
    data class Answered(val text: String) : Reply

    /** No model to answer with, on the phone or the server. */
    data object NoModel : Reply

    /** The model ran and said nothing usable. */
    data object Empty : Reply
  }

  /** [situation] is a sentence or two of prompt: where the person is and how they will get it. */
  suspend fun answer(lines: List<SavedLine>, situation: String): Reply {
    // The same first step as everywhere else, and it was missing here. A car tile or a watch
    // saying "call Dana" went straight to a language model - loading one, away from home, to
    // do what a pattern does instantly. This is the one place the difference hurt most: there
    // is nobody free to wait, and often no screen to wait at. See [answererFor].
    //
    // Always one-shot: a question asked from a car or a watch has no conversation open in
    // front of it, whatever is in the transcript behind it.
    lines.lastOrNull()?.takeIf { it.fromUser }?.let { last ->
      val command = quickCommand(last.text)
      if (command != null && answererFor(matched = true, modelReady = false, midConversation = false) == Answerer.COMMANDS) {
        runCommand(command)?.let { return Reply.Answered(it) }
      }
    }

    var backend = (backends.readiness() as? ChatReadiness.Ready)?.backend ?: return Reply.NoModel
    val registry = tools.registry.value
    // No delegation: a server round trip on top of the answer is too long to wait through away
    // from the phone, and the backend chosen is already the best one reachable.
    val withheld = disabledFrom(settings.disabledTools.first()) + DelegateTool.NAME
    val offered = registry.forRole(AgentRole.ORCHESTRATOR).filterNot { it.name in withheld }
    val who = personaPrompt(personaOrDefault(personaFrom(settings.persona.first())))
    val prompt = buildString {
      append(todayLine(System.currentTimeMillis()))
      append(" This is the real date; use it and never a date you remember from elsewhere. ")
      append("You are Lin, an assistant running on this phone. ")
      append(situation)
      if (who.isNotBlank()) append(who).append(' ')
      append(capabilityPrompt(offered))
    }
    val messages =
      lines.takeLast(CONTEXT_LINES).map {
        Message(if (it.fromUser) Message.Role.USER else Message.Role.ASSISTANT, it.text)
      }
    // Twice at most: once on whoever was chosen, and once on the phone if that was the server
    // and the server has gone. This path matters more than the conversation's, not less - it is
    // what answers in the car and on the watch, where the server is at home and the person is
    // not, and where an error has nowhere to be shown and nobody free to tap Try again.
    var canFallBack = true
    while (true) {
      val events =
        TurnLoop(backend = backend, registry = registry, role = AgentRole.ORCHESTRATOR, systemPrompt = prompt, withhold = withheld)
          .run(messages)
          .toList()
      val text = events.filterIsInstance<LoopEvent.Done>().lastOrNull()?.text?.takeIf { it.isNotBlank() }
      if (text != null) return Reply.Answered(text)

      val failure = events.filterIsInstance<LoopEvent.Failed>().lastOrNull()
      if (!canFallBack || failure == null || !serverMayBeGone(failure.message)) return Reply.Empty
      runCatching { backends.refresh() }
      val phone =
        (runCatching { backends.readiness() }.getOrNull() as? ChatReadiness.Ready)
          ?.backend
          ?.takeIf { !backends.serverIsAnswering() } ?: return Reply.Empty
      backend = phone
      canFallBack = false
    }
  }

  /**
   * Runs a matched command, or gives back null to let a model have the turn.
   *
   * Null for anything that is not a plain success: a tool that failed, or one that is switched
   * off. Away from a screen a half-done action is worse than a slower one, and the model can
   * at least say what went wrong.
   */
  private suspend fun runCommand(command: QuickCommand): String? {
    val withheld = disabledFrom(settings.disabledTools.first())
    if (command.tool in withheld) return null
    val tool = tools.registry.value.find(AgentRole.ORCHESTRATOR, command.tool) ?: return null
    val result = runCatching { tool.run(command.arguments) }.getOrNull()
    return (result as? ToolResult.Ok)?.let { quickReply(it.text) }
  }

  private companion object {
    /** How much of the conversation goes back to the model with each question. */
    const val CONTEXT_LINES = 12
  }
}
