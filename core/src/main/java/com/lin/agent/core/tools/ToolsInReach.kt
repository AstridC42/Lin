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

package com.lin.agent.core.tools

/**
 * Which tools are not worth describing to the model on this phone, right now.
 *
 * A tool nobody has set up costs twice. It costs the wait: every tool's name, description,
 * parameters and guidance is read by the model before it says the first word of a
 * conversation, and across the whole set that is thousands of tokens - the pause people
 * describe as "it thinks for ages before it starts". And it costs the answer: a small model
 * handed a tool called `write_note_to_self` reaches for it, gets back "no notes folder is
 * chosen", and either says something wrong or spends another exchange recovering.
 *
 * So a tool with nothing behind it is withheld rather than offered. Withheld, not removed -
 * the settings screen still lists it and can say what it needs, and the moment somebody picks
 * a notes folder all eight notes tools come back with no release in between.
 *
 * Nothing here is about preference. A tool the user switched off is a different list
 * ([disabledFrom]), and a tool that is merely slow or rarely used stays offered: guessing
 * which tools somebody needs is how an assistant quietly stops being able to do things.
 */

/** What this phone can actually reach. Each flag is something the app can answer cheaply. */
data class ToolsInReach(
  /** A notes folder has been chosen and is still readable. */
  val notes: Boolean = true,
  /** Somewhere to keep what Lin reads: the knowledge database. */
  val knowledge: Boolean = true,
  /** Something that can fetch a page properly: Firecrawl. */
  val fetching: Boolean = true,
  /** Cloudflare's browser, which is the only thing that can capture a page. */
  val browser: Boolean = true,
  /** An embedding model, without which anything that searches by meaning cannot work. */
  val embedder: Boolean = true,
  /** A server model to hand a long job to. */
  val delegate: Boolean = true,
  /** Screen access: seeing, and now acting in, the app in front. */
  val screen: Boolean = true,
)

/** The notes tools: all of them need the folder, and none of them works without it. */
private val NOTES =
  setOf(
    "list_notes", "search_notes", "read_note", "create_note", "append_to_note",
    "add_to_daily_note", "write_note_to_self", "read_my_notes",
  )

/** Searching and saving in the knowledge base. */
private val KNOWLEDGE = setOf("search_knowledge", "save_knowledge")

/** Reading pages into the knowledge base needs both halves: somewhere to put it, and a fetcher. */
private val LEARNING = setOf("learn_page", "learn_site")

/** Anything that searches by meaning rather than by word. */
private val BY_MEANING = setOf("remember", "recall", "find_photo")

/** Seeing and acting on the app in front. Both need the one permission. */
private val SCREEN = setOf("read_screen", "use_screen")

/**
 * The tools to withhold this turn.
 *
 * [delegateName] is passed in rather than written here because the engine owns that name; the
 * rest are this app's own and are listed above.
 */
fun outOfReach(reach: ToolsInReach, delegateName: String): Set<String> = buildSet {
  if (!reach.notes) addAll(NOTES)
  if (!reach.knowledge) addAll(KNOWLEDGE)
  if (!reach.knowledge || !reach.fetching) addAll(LEARNING)
  if (!reach.fetching) add("map_site")
  if (!reach.browser) add("screenshot_page")
  // Remember and recall explain themselves when there is no embedder, which was worth having
  // while that was the only behaviour. Now that the whole set is trimmed, saying nothing at
  // all is better than offering three tools whose every answer is "download a model first".
  if (!reach.embedder) addAll(BY_MEANING)
  if (!reach.delegate) add(delegateName)
  if (!reach.screen) addAll(SCREEN)
}

/**
 * Roughly how much of the prompt a set of withheld tools saves, in characters.
 *
 * Only for the debug report, where "28 tools offered, 13 withheld" is the line that makes a
 * slow first answer explicable. Counting is the caller's job; this just states the shape.
 */
fun describeReach(offered: Int, withheld: Int): String =
  if (withheld == 0) "$offered tools offered" else "$offered tools offered, $withheld withheld as not set up"
