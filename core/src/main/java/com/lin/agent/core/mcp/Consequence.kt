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

package com.lin.agent.core.mcp

/**
 * Which tools on somebody else's server Yoru must not run until the person has seen them.
 *
 * Every tool Yoru defines itself follows the staged-action rule: a message is drafted and waits
 * for Send, a call opens the dialer, a calendar event opens the calendar filled in. The rule
 * is in each tool, because each tool was written here.
 *
 * An MCP tool was not. It arrives at runtime from a server the user added, Yoru learns its name
 * and schema and nothing else, and `run()` posts straight to it. The moment that server is a
 * mail server, the rule has a hole in it exactly where it matters most: `send_message` reaches
 * another person, instantly, with no undo and no record on this phone of what went out.
 *
 * So the rule is applied from the outside, by the only thing Yoru reliably knows: the name.
 *
 * **The leading word decides, and a harmless one settles it.** By near-universal convention an
 * MCP tool is named verb-first - `get_message`, `list_drafts`, `send_message`, `trash_thread`.
 * That matters more than it sounds: `get_sent_messages` and `search_deleted_items` both carry
 * an alarming word, and both only read. Taking the first word first is what stops Yoru putting
 * a confirmation card in front of a search.
 *
 * **Being wrong costs one tap.** This is not [com.lin.agent.core.screen.refusePress], which
 * refuses outright and had to be kept short because a wrong refusal makes a tool useless. This
 * one asks, and the person says yes. So it can afford to be broad, and it is.
 */

/** Why a tool has to wait for the person. Null from [askFirst] means run it. */
data class AskFirst(val why: String)

/**
 * Whether [toolName] - the server's own name for it, not the prefixed one Yoru shows the model -
 * has to be confirmed before it runs.
 */
fun askFirst(toolName: String): AskFirst? {
  val words = words(toolName)
  if (words.isEmpty()) return null
  if (words.first() in HARMLESS_LEAD) return null
  val found = words.firstOrNull { it in ASKS } ?: return null
  return AskFirst(REASONS.getValue(found))
}

/**
 * The name split into lowercase words.
 *
 * Servers name tools in whatever case their language favours, and the same tool is
 * `send_message`, `sendMessage` or `send-message` depending on who wrote it. A split that
 * handled only underscores would pass `sendMessage` straight through as one unknown word.
 */
internal fun words(name: String): List<String> =
  buildList {
    val word = StringBuilder()
    fun flush() {
      if (word.isNotEmpty()) {
        add(word.toString().lowercase())
        word.clear()
      }
    }
    for (c in name) {
      when {
        c == '_' || c == '-' || c == '.' || c == ' ' || c == '/' -> flush()
        c.isUpperCase() -> {
          flush()
          word.append(c)
        }
        else -> word.append(c)
      }
    }
    flush()
  }

/**
 * Verbs that change nothing out in the world.
 *
 * Checked first and only in the leading position, because that is where the verb is. A tool
 * named for one of these does not reach anybody, whatever nouns follow it.
 *
 * Mostly reading verbs, plus `draft`: `draft_reply` carries "reply" and is still safe, because
 * the leading word says a draft is what comes out - and a draft written but not sent is the
 * outcome this whole file exists to produce.
 */
private val HARMLESS_LEAD =
  setOf(
    "draft",
    "get",
    "list",
    "search",
    "read",
    "find",
    "fetch",
    "show",
    "describe",
    "count",
    "check",
    "query",
    "lookup",
    "view",
    "download",
    "export",
    "summarize",
    "summarise",
  )

/**
 * Words that mean somebody else is about to be affected, or something is about to stop existing.
 *
 * Deliberately not a list of categories - there is no way to recognise a mail server from a
 * tool name, and no need to. These are the verbs that carry the consequence.
 *
 * `draft` and `create` are absent on purpose. A draft that is written and not sent is the
 * outcome this whole file is trying to produce; asking about it would train the person to tap
 * through the card without reading it, which is worse than not having the card.
 */
private val REASONS =
  mapOf(
    "send" to "sends it",
    "email" to "sends mail",
    "mail" to "sends mail",
    "reply" to "replies to somebody",
    "respond" to "replies to somebody",
    "forward" to "forwards it on",
    "post" to "posts it where other people will see it",
    "publish" to "publishes it",
    "share" to "shares it with somebody",
    "invite" to "invites somebody",
    "notify" to "notifies somebody",
    "delete" to "deletes something, and that cannot be undone",
    "trash" to "throws something away",
    "remove" to "removes something",
    "destroy" to "destroys something, and that cannot be undone",
    "purge" to "purges something, and that cannot be undone",
    "erase" to "erases something, and that cannot be undone",
    "drop" to "drops something, and that cannot be undone",
    "pay" to "spends money",
    "purchase" to "spends money",
    "buy" to "spends money",
    "charge" to "spends money",
    "refund" to "moves money",
    "transfer" to "moves money",
    "cancel" to "cancels something",
    "unsubscribe" to "unsubscribes from something",
    "revoke" to "takes an access away",
    "deploy" to "puts something live",
    "merge" to "merges something",
  )

private val ASKS = REASONS.keys
