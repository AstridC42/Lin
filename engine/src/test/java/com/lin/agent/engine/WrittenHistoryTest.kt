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

package com.lin.agent.engine

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a server is sent, and what comes back, for a model that speaks its tool calls.
 *
 * The two halves have to match or tools silently do not work: the model has to be told the
 * tools exist and how to ask, and the turn that asked - with the result that answers it - has
 * to go back in a form the same template renders. A template that drops the `tool` role puts
 * the model in front of a result it never sees, and it asks again until the budget stops it.
 */
class WrittenHistoryTest {

  private val tools =
    listOf(ToolSpec("flashlight", "Turn the torch on or off.", """{"type":"object"}"""))

  private fun ask(messages: List<Message>, withTools: Boolean = true) =
    TurnRequest(
      messages = messages,
      systemPrompt = "You are Yoru.",
      tools = if (withTools) tools else emptyList(),
    )

  private fun user(text: String) = Message(Message.Role.USER, text)

  private fun systemOf(body: String) =
    JSONObject(body).getJSONArray("messages").getJSONObject(0).getString("content")

  // ---- the tools, written into the prompt ----

  @Test
  fun theToolsAreWrittenIntoTheSystemPromptForBothDialects() {
    // Sent whatever the server's template does with the `tools` field, because there is no way
    // to know from here whether it renders it - and a model told nothing asks for nothing.
    val ollama = systemOf(chatRequestBody("m", ask(listOf(user("hi")))))
    val openAi = systemOf(openAiRequestBody("m", ask(listOf(user("hi")))))
    listOf(ollama, openAi).forEach { prompt ->
      assertTrue(prompt.startsWith("You are Yoru."))
      assertTrue(prompt.contains("flashlight"))
      assertTrue(prompt.contains("<tool_call>"))
      assertTrue("the invented-result failure is what this sentence is for",
        prompt.contains("Never write a tool result"))
    }
  }

  @Test
  fun aTurnWithNoToolsSaysNothingAboutThem() {
    val prompt = systemOf(chatRequestBody("m", ask(listOf(user("hi")), withTools = false)))
    assertEquals("You are Yoru.", prompt)
  }

  // ---- the history, written back out ----

  @Test
  fun aToolResultGoesBackAsSomethingEveryTemplateRenders() {
    val asked =
      Message(
        Message.Role.ASSISTANT,
        "On it.",
        toolCalls = listOf(ToolInvocation("flashlight", mapOf("on" to true), id = "call_1")),
      )
    val result =
      Message(Message.Role.TOOL, "The torch is on.", toolName = "flashlight", toolCallId = "call_1")

    val body = JSONObject(chatRequestBody("m", ask(listOf(user("torch"))), writesText = true))
    assertEquals(2, body.getJSONArray("messages").length())

    val withHistory =
      JSONObject(chatRequestBody("m", ask(listOf(user("torch"), asked, result)), writesText = true))
    val messages = withHistory.getJSONArray("messages")
    val assistant = messages.getJSONObject(2)
    assertEquals("assistant", assistant.getString("role"))
    assertTrue(assistant.getString("content").contains("<tool_call>"))
    assertFalse("the field the template drops is not relied on", assistant.has("tool_calls"))
    val answer = messages.getJSONObject(3)
    // A user turn, because `user` and `assistant` are the two roles every template renders.
    assertEquals("user", answer.getString("role"))
    assertTrue(answer.getString("content").contains("The torch is on."))
  }

  @Test
  fun anOrdinaryTurnStillSendsTheProperFields() {
    val asked =
      Message(
        Message.Role.ASSISTANT,
        "On it.",
        toolCalls = listOf(ToolInvocation("flashlight", mapOf("on" to true), id = "call_1")),
      )
    val messages =
      JSONObject(openAiRequestBody("m", ask(listOf(user("torch"), asked))))
        .getJSONArray("messages")
    assertTrue("a server that reads tool_calls must keep getting them",
      messages.getJSONObject(2).has("tool_calls"))
  }

  // ---- end to end ----

  @Test
  fun aCallWrittenIntoTheReplyIsRunLikeAnyOther() = runTest {
    val lines =
      listOf(
        """{"message":{"role":"assistant","content":"On it. "},"done":false}""",
        """{"message":{"role":"assistant","content":"<tool_call>{\"name\": \"flashlight\", "},"done":false}""",
        """{"message":{"role":"assistant","content":"\"arguments\": {\"on\": true}}</tool_call>"},"done":false}""",
        """{"message":{"role":"assistant","content":""},"done":true}""",
      )
    val events = backend(lines).converse(ask(listOf(user("torch")))).toList()

    val calls = events.filterIsInstance<TurnEvent.ToolCalls>().flatMap { it.calls }
    assertEquals(listOf("flashlight"), calls.map { it.name })
    assertEquals(true, calls.single().arguments["on"])
    // And the tag never reaches the screen as words.
    assertEquals("On it. ", (events.last() as TurnEvent.Done).fullText)
  }

  @Test
  fun aServerThatReportsCallsProperlyIsUnaffected() = runTest {
    val lines =
      listOf(
        """{"message":{"role":"assistant","content":"","tool_calls":[{"function":{"name":"flashlight","arguments":{"on":true}}}]},"done":false}""",
        """{"message":{"role":"assistant","content":""},"done":true}""",
      )
    val events = backend(lines).converse(ask(listOf(user("torch")))).toList()
    assertEquals(
      listOf("flashlight"),
      events.filterIsInstance<TurnEvent.ToolCalls>().flatMap { it.calls }.map { it.name },
    )
  }

  @Test
  fun aCallIsNotRunTwiceWhenItArrivesBothWays() = runTest {
    // A model handed the written syntax as well as the `tools` field sometimes answers in both.
    val lines =
      listOf(
        """{"message":{"role":"assistant","content":"<tool_call>{\"name\": \"flashlight\", \"arguments\": {\"on\": true}}</tool_call>","tool_calls":[{"function":{"name":"flashlight","arguments":{"on":true}}}]},"done":false}""",
        """{"message":{"role":"assistant","content":""},"done":true}""",
      )
    val events = backend(lines).converse(ask(listOf(user("torch")))).toList()
    assertEquals(1, events.filterIsInstance<TurnEvent.ToolCalls>().flatMap { it.calls }.size)
  }

  private fun backend(lines: List<String>) =
    ServerBackend(
      "host",
      "",
      "bolt:latest",
      openStream = { _, _, _ ->
        object : ServerBackend.Stream {
          override val status = 200
          override val lines = lines.asSequence()
          override val errorBody = ""

          override fun close() {}
        }
      },
    )
}
