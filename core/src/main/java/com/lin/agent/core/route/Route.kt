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

package com.lin.agent.core.route

/**
 * The one order every request goes through, named in one place.
 *
 * It was not written down before, and it was not the same everywhere. The conversation tried
 * the command layer and then a model; the car and the watch went straight to a model, so
 * "call Dana" said in a car loaded a language model to do what a pattern does instantly. That
 * is the kind of difference nobody designs - it accumulates, and then the app behaves
 * differently depending on which screen you are looking at.
 *
 * The order is:
 *
 *  1. **Commands.** A plain instruction with no judgement in it, answered with no model at
 *     all. See [com.lin.agent.core.tools.quickCommand].
 *  2. **A model**, which is the server's if the user chose it and it can be reached, and this
 *     phone's otherwise - including when the server was chosen and has gone. Which one is
 *     settled by the backends, not here, because that decision needs the network.
 *
 * Tools are not a step in this order, and saying so matters. Everything a model can do - the
 * app's own tools and whatever an MCP server offers - is one registry by the time a turn
 * starts, so a tool is something the chosen model reaches for rather than somewhere a request
 * is routed to. There is no separate MCP tier to get out of order with the rest, which is
 * exactly why it was built that way.
 */
enum class Answerer {
  /** Matched outright and run on the phone, with no model involved. */
  COMMANDS,

  /** A model on this phone. */
  PHONE,

  /** A model on the user's own server. */
  SERVER,
}

/**
 * Whether the command layer takes this one, or a model does.
 *
 * Null means a model: which one is the backends' decision, because it depends on whether the
 * server answers, and that cannot be known without asking it.
 *
 * [midConversation] is what keeps this from feeling mechanical. In the middle of a
 * conversation a loaded model costs nothing extra and knows what was just said, so it takes
 * the turn even when a pattern would have matched - "pause" after three turns about an album
 * is part of a conversation, not a vending machine button. Everywhere else - a summon, a
 * widget, a car tile, the watch, the first thing said in a chat - is a one-shot request with
 * no context to lose, and gets the instant answer.
 */
fun answererFor(matched: Boolean, modelReady: Boolean, midConversation: Boolean): Answerer? =
  if (matched && !(modelReady && midConversation)) Answerer.COMMANDS else null

/**
 * Who answered, from the id of the backend that did.
 *
 * Read from the backend rather than from the setting, because the setting can say "use the
 * server" on a turn the server could not take. The label has to say what happened.
 */
fun answererOf(backendId: String): Answerer =
  if (backendId.endsWith("server")) Answerer.SERVER else Answerer.PHONE
