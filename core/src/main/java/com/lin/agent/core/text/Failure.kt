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

package com.lin.agent.core.text

/** What kind of trouble a failed turn was, so the screen can say it in a headline and offer the right button. */
enum class FailureKind {
  /** The server could not be reached at all. */
  SERVER_UNREACHABLE,

  /** It answered, but slowly or with a gateway error: usually still loading the model. */
  SERVER_BUSY,

  /** It answered and said no: a key or a header is wrong. */
  SERVER_REFUSED,

  /** The phone's model has no room for this. */
  MODEL_TOO_BIG,

  /** The phone's model went round in circles. */
  MODEL_STUCK,

  /** There is nothing to answer with. */
  NO_MODEL,

  OTHER,
}

/**
 * Reads the kind of failure out of the sentence the engine wrote for it.
 *
 * By keywords rather than by type because the sentences are the contract: they are written to be
 * shown, they cross a flow as text, and they are tested in the engine. A message that matches
 * nothing here is [FailureKind.OTHER], which is shown as it is.
 */
fun classifyFailure(message: String): FailureKind {
  val text = message.lowercase()
  fun has(vararg words: String) = words.any { it in text }
  return when {
    has("no model to answer", "model file is not on the device", "set the server address") -> FailureKind.NO_MODEL
    has("repeating itself", "got stuck") -> FailureKind.MODEL_STUCK
    has("too large for this phone", "no longer fits", "too long for what is left") -> FailureKind.MODEL_TOO_BIG
    has("refused the request", "did not accept the token") -> FailureKind.SERVER_REFUSED
    has("more than 100 seconds", "(524)", "worth trying again", "returned an error (5", "gateway", "still loading") ->
      FailureKind.SERVER_BUSY
    has(
      "could not find that address",
      "no answer within",
      "nothing accepted the connection",
      "secure connection failed",
      "nothing at that path",
      "something answered at that address",
      "something answered there",
      "unable to resolve",
      "failed to connect",
    ) -> FailureKind.SERVER_UNREACHABLE
    else -> FailureKind.OTHER
  }
}

/**
 * The message split for display: the first paragraph, which says what happened and what to do,
 * and whatever follows it, which is detail worth keeping but not worth leading with.
 */
fun splitFailure(message: String): Pair<String, String> {
  val parts = message.trim().split(Regex("\n\\s*\n"), limit = 2)
  return parts.first().trim() to parts.getOrNull(1)?.trim().orEmpty()
}

/**
 * Whether a failed turn is the server's fault rather than the model's.
 *
 * The one question every caller that can fall back to the phone has to answer, so it is asked
 * here rather than three times over. A server that cannot be reached, is busy, or refuses the
 * key is a turn the phone can still take; a model that went round in circles or ran out of room
 * is not, and retrying it somewhere smaller would only fail again more slowly.
 */
fun serverMayBeGone(message: String): Boolean =
  classifyFailure(message) in
    setOf(FailureKind.SERVER_UNREACHABLE, FailureKind.SERVER_BUSY, FailureKind.SERVER_REFUSED)
