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

import org.json.JSONArray
import org.json.JSONObject

/** What one piece of a streamed reply turned out to be: words for the user, calls for the loop. */
data class Written(val text: String = "", val calls: List<ToolInvocation> = emptyList())

/**
 * Tool calls a model wrote into its own reply, taken back out of it.
 *
 * This exists because of the failure it fixes, which is the worst kind an assistant can have:
 * the model asked for a tool, nothing ran, and it then *described the result it never got*.
 * On screen that is an assistant confidently reporting the weather it never looked up.
 *
 * Why a model does this at all is worth saying, because it is not a broken model. A server
 * renders tools into the prompt from its chat template and parses calls back out with the same
 * template. A GGUF pulled from Hugging Face, or a custom Modelfile built on a tool-trained base,
 * very often has the half that *shows* the model its tools and not the half that *reads the
 * calls back*. The model does exactly what it was trained to do - writes
 * `<tool_call>{"name": …}</tool_call>` - and the server hands that straight through as text,
 * in `content`, where this app used to show it to the user as prose.
 *
 * So the parsing lives here, on the client, where it can be made to work whatever the server's
 * template does. Every format below is one a widely used family actually emits.
 *
 * Streamed, which is the whole difficulty, exactly as in [InlineThinking]: a tag arrives split
 * across chunks - "<tool" then "_call>" - so text that could still become a tag is held back
 * until the next chunk settles it. A call is never half-run.
 *
 * [known] is the names the turn actually offered. It gates the ambiguous formats only: a fenced
 * JSON block is a tool call when it names a tool that exists, and a code example the user asked
 * for when it does not. An explicit `<tool_call>` tag needs no such guess and is always taken.
 */
class WrittenToolCalls(private val known: Set<String> = emptySet()) {

  private val pending = StringBuilder()
  private var inside: Marker? = null
  private var justCalled = false
  /** Whether a word of the reply has reached the user yet. See the bare-object case in [feed]. */
  private var nothingSaidYet = true

  /** Whether anything in this reply turned out to be a written call. See [ServerBackend]. */
  var found: Boolean = false
    private set

  /** One chunk in; whatever is now certain to be words or calls, out. */
  fun feed(chunk: String): Written {
    pending.append(chunk)
    val text = StringBuilder()
    val calls = mutableListOf<ToolInvocation>()

    while (true) {
      val open = inside
      if (open == null) {
        // A reply that is nothing but the call object, which is what a model whose template
        // showed it no tags at all emits. Held back rather than streamed, because the only way
        // to tell it from an answer that happens to begin with a brace is to read to the end of
        // the value - and streaming it first would put the call on screen as the reply.
        val marker = earliestOpen()
        // A marker that comes first wins: Mistral's `[TOOL_CALLS]` opens with a bracket of its
        // own, and reading that as a JSON value would swallow the marker and leave the call.
        if (nothingSaidYet && startsLikeJson() && (marker == null || marker.index > firstWord())) {
          val end = jsonEnds(pending, 0)
          if (end == null) break
          val payload = pending.substring(0, end)
          val read = callsIn(payload, known, forced = false)
          pending.delete(0, end)
          if (read.isEmpty()) {
            nothingSaidYet = false
            emit(payload, text)
          } else {
            calls.addAll(read)
            found = true
            justCalled = true
          }
          continue
        }
        val at = marker
        if (at == null) {
          // Keep back the longest ending that could still become one of the markers.
          val keep = heldBack()
          emit(pending.substring(0, pending.length - keep), text)
          pending.delete(0, pending.length - keep)
          break
        }
        emit(pending.substring(0, at.index), text)
        pending.delete(0, at.index + at.marker.open.length)
        inside = at.marker
        continue
      }

      val ends = endOfPayload(open)
      if (ends == null) break // The rest of the call has not arrived yet.
      val payload = pending.substring(0, ends.payloadEnd)
      pending.delete(0, ends.consumed)
      inside = null
      val read = callsIn(payload, known, open.forced)
      if (read.isEmpty()) {
        // It looked like a call and was not one. Nothing is thrown away: the user gets the
        // words the model actually wrote, tag and all, rather than a silent gap in the reply.
        emit(open.open + payload + (ends.closing), text)
      } else {
        calls.addAll(read)
        found = true
        justCalled = true
      }
    }

    return Written(text.toString(), calls)
  }

  /** The end of the reply: anything still held back was never a tag, or never finished. */
  fun finish(): Written {
    val text = StringBuilder()
    val calls = mutableListOf<ToolInvocation>()
    val rest = pending.toString()
    pending.clear()
    val open = inside
    inside = null

    if (open != null) {
      // A call whose closing tag never came. Models truncate; the payload itself is usually
      // whole, so it is worth one parse before giving up on it.
      val read = callsIn(rest, known, open.forced)
      if (read.isNotEmpty()) {
        found = true
        return Written("", read)
      }
      return Written(open.open + rest, emptyList())
    }

    // A reply that is nothing but the call object, which is what a model with no tool tags at
    // all in its template emits. Only ever at the end, and only for a tool that exists: in the
    // middle of a stream this would fire on the first `{` of any JSON the user asked for.
    val whole = rest.trim()
    if (whole.startsWith("{") || whole.startsWith("[")) {
      val read = callsIn(whole, known, forced = false)
      if (read.isNotEmpty()) {
        found = true
        return Written("", read)
      }
    }
    emit(rest, text)
    return Written(text.toString(), calls.toList())
  }

  private fun emit(part: String, text: StringBuilder) {
    if (part.isEmpty()) return
    if (part.isNotBlank()) nothingSaidYet = false
    // The blank line a model leaves after a call block is not the start of its next sentence.
    val said = if (justCalled) part.trimStart() else part
    if (said.isEmpty()) return
    justCalled = false
    text.append(said)
  }

  /** Where the buffered text really starts, past any whitespace. */
  private fun firstWord(): Int = pending.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

  /** Whether what is buffered could be a bare JSON value: a brace, after any whitespace. */
  private fun startsLikeJson(): Boolean {
    val first = pending.indexOfFirst { !it.isWhitespace() }
    if (first < 0) return true
    return pending[first] == '{' || pending[first] == '['
  }

  private data class Found(val index: Int, val marker: Marker)

  private fun earliestOpen(): Found? {
    var best: Found? = null
    for (marker in MARKERS) {
      val at = pending.indexOf(marker.open)
      if (at >= 0 && (best == null || at < best.index)) best = Found(at, marker)
    }
    return best
  }

  private fun heldBack(): Int {
    val longest = MARKERS.maxOf { it.open.length } - 1
    for (length in minOf(longest, pending.length) downTo 1) {
      val tail = pending.substring(pending.length - length)
      if (MARKERS.any { it.open.startsWith(tail) }) return length
    }
    return 0
  }

  private data class Ends(val payloadEnd: Int, val consumed: Int, val closing: String)

  /** Where this marker's payload ends in [pending], or null while it is still arriving. */
  private fun endOfPayload(marker: Marker): Ends? {
    val close = marker.close
    if (close != null) {
      val at = pending.indexOf(close)
      return if (at < 0) null else Ends(at, at + close.length, close)
    }
    // No closing tag: the payload is one JSON value, and its own brackets say where it ends.
    val end = jsonEnds(pending, 0) ?: return null
    return Ends(end, end, "")
  }

  private companion object {

    /**
     * Every written form this app reads, and what closes it.
     *
     * Each is a format some widely used family actually emits:
     *  - `<tool_call>` is Hermes, Qwen, and most GGUFs built on them
     *  - `<function_call>` and `<function=name>` are the Llama 3.2 shapes
     *  - `[TOOL_CALLS]` is Mistral's, and `<|python_tag|>` is Llama 3.1's
     *  - a fenced block is what a model falls back to when its template showed it no tags
     *
     * [forced] marks the ones that are unambiguous. A `<tool_call>` tag means a call and
     * nothing else; a fenced JSON block is a call only when it names a tool that exists.
     */
    private val MARKERS =
      listOf(
        Marker("<tool_call>", "</tool_call>", forced = true),
        Marker("<tool_calls>", "</tool_calls>", forced = true),
        Marker("<function_call>", "</function_call>", forced = true),
        Marker("<function=", "</function>", forced = true),
        Marker("[TOOL_CALLS]", null, forced = true),
        Marker("<|python_tag|>", null, forced = true),
        Marker("```json", "```", forced = false),
        Marker("```tool_call", "```", forced = false),
      )
  }
}

internal data class Marker(val open: String, val close: String?, val forced: Boolean)

/**
 * The index just past the JSON value starting at [from], or null if it has not all arrived.
 *
 * Needed for the two formats that have no closing tag: Mistral's `[TOOL_CALLS]` and Llama's
 * `<|python_tag|>` are followed by a JSON value and nothing else, so the value's own brackets
 * are what says where the call ends and the next sentence begins.
 */
internal fun jsonEnds(text: CharSequence, from: Int): Int? {
  var index = from
  while (index < text.length && text[index].isWhitespace()) index++
  if (index >= text.length) return null
  if (text[index] != '{' && text[index] != '[') return null

  var depth = 0
  var inString = false
  var escaped = false
  while (index < text.length) {
    val character = text[index]
    when {
      escaped -> escaped = false
      inString && character == '\\' -> escaped = true
      character == '"' -> inString = !inString
      inString -> {}
      character == '{' || character == '[' -> depth++
      character == '}' || character == ']' -> {
        depth--
        if (depth == 0) return index + 1
      }
    }
    index++
  }
  return null
}

/**
 * The calls in one written payload, or none if it is not a call after all.
 *
 * [forced] comes from the marker: an explicit tag is taken at its word, while an ambiguous one
 * has to name a tool that exists before it is treated as a call rather than as prose.
 */
internal fun callsIn(payload: String, known: Set<String>, forced: Boolean): List<ToolInvocation> {
  var text = payload.trim()
  if (text.isEmpty()) return emptyList()

  // `<function=name>` carries the name outside the JSON, in front of it.
  var namedOutside = ""
  if (!text.startsWith("{") && !text.startsWith("[")) {
    val brace = text.indexOf('{')
    if (brace <= 0) return emptyList()
    namedOutside = text.substring(0, brace).trim().trimEnd('>').trim()
    text = text.substring(brace)
  }

  val objects: List<JSONObject> =
    when {
      text.startsWith("[") -> {
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
      }
      else -> {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        // Some templates wrap the list in an object of its own.
        val nested = json.optJSONArray("tool_calls")
        if (nested != null) (0 until nested.length()).mapNotNull { nested.optJSONObject(it) }
        else listOf(json)
      }
    }

  return objects.mapNotNull { one -> callFrom(one, namedOutside, known, forced) }
}

private fun callFrom(
  json: JSONObject,
  namedOutside: String,
  known: Set<String>,
  forced: Boolean,
): ToolInvocation? {
  // OpenAI's own nesting, which a model that has seen the API writes back verbatim.
  val function = json.optJSONObject("function") ?: json
  val name =
    function.optString("name").ifEmpty { function.optString("tool") }.ifEmpty { namedOutside }
  if (name.isEmpty()) return null
  // The guess, and the only place one is made: an ambiguous block naming nothing this turn
  // offered is a code example, not a call. An explicit tag skips this - a model that writes
  // the tag has asked for a tool, and a name that does not exist is better answered by the
  // loop's "there is no tool called …" than by being shown to the user as prose.
  if (!forced && known.isNotEmpty() && name !in known) return null

  // `<function=name>{…}` puts the arguments *as* the object, with no wrapper key at all.
  var arguments: JSONObject? = if (namedOutside.isNotEmpty() && json === function) json else null
  for (key in listOf("arguments", "parameters", "args", "input")) {
    if (arguments != null && arguments !== json) break
    val direct = function.optJSONObject(key)
    if (direct != null) {
      arguments = direct
      break
    }
    if (arguments === json) continue
    // Arguments as a JSON *string*, which is OpenAI's wire shape and what a model copying it
    // produces. Parsed rather than passed on: a string where an object belongs reaches the
    // tool as no arguments at all.
    val asText = function.optString(key)
    if (asText.isNotEmpty()) {
      val parsed = runCatching { JSONObject(asText) }.getOrNull()
      if (parsed != null) {
        arguments = parsed
        break
      }
    }
  }

  return ToolInvocation(
    name = name,
    arguments = arguments?.keys()?.asSequence()?.associateWith { arguments.get(it) }.orEmpty(),
  )
}

/**
 * The tools, written into the prompt, with the syntax for asking.
 *
 * Sent to a server whatever its template does, and that is deliberate. The `tools` field of the
 * request only reaches the model if the server's chat template renders it; a custom Modelfile
 * very often does not, and then the model is told it has no tools at all while this app believes
 * it has forty. Writing them into the system prompt as well costs a fixed prefix the server
 * caches and removes the dependency on somebody else's template entirely.
 *
 * Sorted by name, and built from nothing but the tools themselves, so the text is byte-identical
 * between two turns that offer the same tools - which is what lets a server reuse its cache of
 * the prefix instead of re-reading it every question.
 */
fun writtenToolManifest(tools: List<ToolSpec>): String {
  if (tools.isEmpty()) return ""
  return buildString {
    append(
      "To use a tool, write the call on its own, exactly like this, and then stop: " +
        "<tool_call>{\"name\": \"the_tool\", \"arguments\": {\"a\": \"b\"}}</tool_call>. " +
        "Wait for the result to come back before you answer. Never write a tool result " +
        "yourself and never say what a tool returned unless you have been given it. These " +
        "are the tools, with the arguments each one takes:"
    )
    tools
      .sortedBy { it.name }
      .forEach { tool ->
        append("\n- ").append(tool.name).append(": ").append(tool.description.trim().trimEnd('.'))
        append(". Arguments: ").append(tool.parametersSchema.trim())
      }
  }
}

/**
 * One call in the form a model that writes its calls also reads them back in.
 *
 * Used for the assistant turn that asked, when the history is being rendered as text - see
 * [ServerBackend]. A template that never rendered the call cannot render the result either, and
 * a result the model does not recognise as answering anything is a result it asks for again.
 */
fun writtenCall(call: ToolInvocation): String =
  "<tool_call>" +
    JSONObject().put("name", call.name).put("arguments", JSONObject(call.arguments)).toString() +
    "</tool_call>"

/** One tool result, in the form that goes with [writtenCall]. */
fun writtenResult(name: String, text: String): String =
  "<tool_response>" +
    JSONObject().put("name", name).put("content", text).toString() +
    "</tool_response>"
