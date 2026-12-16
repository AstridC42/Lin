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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tool calls a model wrote into its reply instead of reporting properly.
 *
 * This is the bug these tests exist for: against a server whose template shows the model its
 * tools and does not read the calls back, the call arrived as *words*, nothing ran, and the
 * model then described a result it had never been given. Every format below is one some widely
 * used family really emits, and each is pinned here because none of it can be checked without
 * that server.
 */
class WrittenToolCallsTest {

  private val known = setOf("flashlight", "search_web", "photo_albums")

  /** The whole reply at once, as a stream of one chunk, the way the backend feeds it. */
  private fun read(vararg chunks: String, tools: Set<String> = known): Written {
    val splitter = WrittenToolCalls(tools)
    val text = StringBuilder()
    val calls = mutableListOf<ToolInvocation>()
    chunks.forEach { chunk ->
      val part = splitter.feed(chunk)
      text.append(part.text)
      calls.addAll(part.calls)
    }
    val rest = splitter.finish()
    text.append(rest.text)
    calls.addAll(rest.calls)
    return Written(text.toString(), calls)
  }

  // ---- the formats ----

  @Test
  fun hermesTagsAreACall() {
    val read = read("""<tool_call>{"name": "flashlight", "arguments": {"on": true}}</tool_call>""")
    assertEquals("", read.text)
    assertEquals(1, read.calls.size)
    assertEquals("flashlight", read.calls[0].name)
    assertEquals(true, read.calls[0].arguments["on"])
  }

  @Test
  fun aTagSplitAcrossChunksIsStillACall() {
    // The reason this class buffers at all: a tag arrives in pieces, and a splitter that only
    // looked for whole tags would show the user the half that came first.
    val read =
      read("<tool", "_call>{\"name\": \"flash", "light\", \"arguments\": {}}</tool", "_call>")
    assertEquals("", read.text)
    assertEquals(listOf("flashlight"), read.calls.map { it.name })
  }

  @Test
  fun whatTheModelSaidBeforeTheCallIsKept() {
    val read = read("""Let me look. <tool_call>{"name": "search_web", "arguments": {"q": "x"}}</tool_call>""")
    assertEquals("Let me look. ", read.text)
    assertEquals(listOf("search_web"), read.calls.map { it.name })
  }

  @Test
  fun mistralWritesAnArrayAfterAMarker() {
    val read = read("""[TOOL_CALLS] [{"name": "flashlight", "arguments": {"on": false}}]""")
    assertEquals("", read.text)
    assertEquals(false, read.calls.single().arguments["on"])
  }

  @Test
  fun llamaWritesParametersAfterATag() {
    val read = read("""<|python_tag|>{"name": "search_web", "parameters": {"q": "rain"}}""")
    assertEquals("rain", read.calls.single().arguments["q"])
  }

  @Test
  fun theNameCanSitOutsideTheJson() {
    val read = read("""<function=flashlight>{"on": true}</function>""")
    assertEquals("flashlight", read.calls.single().name)
    assertEquals(true, read.calls.single().arguments["on"])
  }

  @Test
  fun openAiNestingAndStringArgumentsAreRead() {
    // What a model that has seen the API writes back: the call nested under `function`, and the
    // arguments as a *string* of JSON rather than an object. Unparsed, that reaches the tool as
    // no arguments at all.
    val read =
      read("""<tool_call>{"function": {"name": "search_web", "arguments": "{\"q\": \"pie\"}"}}</tool_call>""")
    assertEquals("pie", read.calls.single().arguments["q"])
  }

  @Test
  fun severalCallsInOneTagAllRun() {
    val read =
      read("""<tool_calls>[{"name": "flashlight", "arguments": {}}, {"name": "photo_albums", "arguments": {}}]</tool_calls>""")
    assertEquals(listOf("flashlight", "photo_albums"), read.calls.map { it.name })
  }

  // ---- the guess, and where it is not made ----

  @Test
  fun aFencedBlockNamingARealToolIsACall() {
    val read = read("Here goes.\n```json\n{\"name\": \"flashlight\", \"arguments\": {\"on\": true}}\n```")
    assertEquals(listOf("flashlight"), read.calls.map { it.name })
    assertEquals("Here goes.\n", read.text)
  }

  @Test
  fun aFencedBlockNamingNothingRealIsLeftAlone() {
    // A code example the user asked for. Treated as a call it would vanish off the screen.
    val sample = "```json\n{\"name\": \"something_else\", \"arguments\": {}}\n```"
    val read = read("Like this: $sample")
    assertTrue(read.calls.isEmpty())
    assertTrue(read.text.contains("something_else"))
  }

  @Test
  fun aReplyThatIsNothingButTheCallObjectStillRuns() {
    val read = read("""{"name": "flashlight", "arguments": {"on": true}}""")
    assertEquals(listOf("flashlight"), read.calls.map { it.name })
    assertEquals("", read.text)
  }

  @Test
  fun ordinaryProseIsUntouched() {
    val splitter = WrittenToolCalls(known)
    val part = splitter.feed("I turned the flashlight on for you.")
    assertEquals("I turned the flashlight on for you.", part.text)
    assertTrue(part.calls.isEmpty())
    assertFalse(splitter.found)
  }

  @Test
  fun aTagIsReportedSoTheBackendCanRememberIt() {
    val splitter = WrittenToolCalls(known)
    splitter.feed("""<tool_call>{"name": "flashlight", "arguments": {}}</tool_call>""")
    assertTrue(splitter.found)
  }

  // ---- what goes wrong, and losing nothing when it does ----

  @Test
  fun aCallThatWasCutOffIsStillParsed() {
    // Models truncate the closing tag. The payload is usually whole, and throwing away a call
    // because its last eleven characters never arrived would be the worst of both worlds.
    val read = read("""<tool_call>{"name": "flashlight", "arguments": {"on": true}}""")
    assertEquals(listOf("flashlight"), read.calls.map { it.name })
  }

  @Test
  fun somethingThatLookedLikeACallAndWasNotIsShownAsWritten() {
    val read = read("<tool_call>not json at all</tool_call>")
    assertTrue(read.calls.isEmpty())
    assertTrue(read.text.contains("not json at all"))
  }

  @Test
  fun theBlankLineAfterACallIsNotTheStartOfTheAnswer() {
    val read = read("""<tool_call>{"name": "flashlight", "arguments": {}}</tool_call>

Done.""")
    assertEquals("Done.", read.text)
  }

  // ---- finding the end of a value with no closing tag ----

  @Test
  fun aJsonValueEndsAtItsOwnBracket() {
    assertEquals(15, jsonEnds("""{"a": {"b": 1}} and more""", 0))
    assertEquals(2, jsonEnds("{}", 0))
  }

  @Test
  fun bracesInsideAStringDoNotEndTheValue() {
    val text = """{"a": "} not the end"}"""
    assertEquals(text.length, jsonEnds(text, 0))
  }

  @Test
  fun anUnfinishedValueHasNoEndYet() {
    assertNull(jsonEnds("""{"a": 1""", 0))
    assertNull(jsonEnds("not json", 0))
  }

  // ---- what is sent back ----

  @Test
  fun theManifestNamesEveryToolAndIsStableBetweenTurns() {
    val tools =
      listOf(
        ToolSpec("search_web", "Search the web.", """{"type":"object"}"""),
        ToolSpec("flashlight", "Turn the torch on or off.", """{"type":"object"}"""),
      )
    val manifest = writtenToolManifest(tools)
    assertTrue(manifest.contains("flashlight"))
    assertTrue(manifest.contains("search_web"))
    // Sorted, so a server can reuse its cache of the prefix instead of re-reading it.
    assertTrue(manifest.indexOf("flashlight") < manifest.indexOf("search_web"))
    assertEquals(manifest, writtenToolManifest(tools.reversed()))
    assertEquals("", writtenToolManifest(emptyList()))
  }

  @Test
  fun aCallGoesBackInTheFormItCameIn() {
    val written = writtenCall(ToolInvocation("flashlight", mapOf("on" to true)))
    assertTrue(written.startsWith("<tool_call>"))
    assertTrue(written.endsWith("</tool_call>"))
    // And reads back as the same call, which is the only property that matters.
    val back = read(written)
    assertEquals("flashlight", back.calls.single().name)
    assertEquals(true, back.calls.single().arguments["on"])
  }

  @Test
  fun aResultNamesTheToolItAnswers() {
    val said = writtenResult("flashlight", "The torch is on.")
    assertTrue(said.contains("flashlight"))
    assertTrue(said.contains("The torch is on."))
  }
}
