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

import java.util.Locale

/** A tool to run straight away, and what to call it with. */
data class QuickCommand(val tool: String, val arguments: Map<String, Any?>)

/**
 * The plain commands that need no model at all: "flashlight on", "timer for ten minutes",
 * "call Dana", "volume up", "next track", "open camera".
 *
 * Most of what anybody asks a phone assistant is one of a few dozen sentences, and none of
 * them needs judgement. Handing "turn on the flashlight" to a language model costs a round
 * trip to choose the tool and another to say it was done - and on a phone whose model is not
 * loaded yet, it costs minutes of reading weights off storage to answer something this file
 * answers in under a millisecond. So these are matched here and run at once.
 *
 * **Deliberately narrow, and it should stay that way.** A fast wrong action is worse than a
 * slow right one: the model can ask what somebody meant, and this cannot. So every matcher
 * here refuses anything it is not sure of - a second clause, an extra word it did not expect,
 * an ambiguous time - and lets the model have it. Each refusal costs a wait; each wrong match
 * costs a phone call to the wrong person. They are not the same price.
 *
 * Whether the result is used at all is a separate decision: see [answerWithoutModel].
 */
fun quickCommand(said: String): QuickCommand? {
  var text = said.lowercase(Locale.ROOT).trim().trimEnd('.', '!').trim()
  if (text.isEmpty() || text.length > 60) return null
  if (';' in text) return null
  text = text.replace(Regex("\\s+"), " ")
  // trimStart on the punctuation too: people say "Hey Lin, set a timer", and the comma left
  // behind by the wake phrase would otherwise fail every matcher below.
  for (filler in LEADING) text = text.removePrefix(filler).trimStart(',', ':', ' ').trim()
  for (filler in TRAILING) text = text.removeSuffix(filler).trim()
  if (text.isEmpty()) return null

  // These run before the clause guard below, because the sentences people actually use for
  // them contain the very words that guard rejects: "timer FOR ten minutes", "wake me AT
  // seven", "put the phone IN silent mode". Each one rejects whatever it does not recognise,
  // so "turn the flashlight on in five minutes" still reaches the model as a reminder.
  com.lin.agent.core.phone.soundCommand(text)?.let { (tool, args) -> return QuickCommand(tool, args) }
  timerCommand(text)?.let { return it }
  alarmCommand(text)?.let { return it }

  if ('?' in text || ',' in text) return null
  val words = text.split(' ')
  if (words.any { it in CLAUSES }) return null

  switchCommand(text)?.let { return it }
  mediaCommand(text)?.let { return it }
  callCommand(text)?.let { return it }

  // Last, because it is the loosest: anything shaped "open <something>" matches.
  val open = OPEN_WORDS.firstOrNull { text.startsWith("$it ") } ?: return null
  val app = text.removePrefix("$open ").removePrefix("the ").removePrefix("my ").trim()
  // "open the door", "start a timer for ten minutes": an app name is short, and the long
  // ones are requests for something else.
  if (app.isEmpty() || app.split(' ').size > 3) return null
  if (app in NOT_APPS || app.split(' ').any { it in NOT_APPS }) return null
  return QuickCommand("open_app", mapOf("app" to app.removeSuffix(" app").trim()))
}

/**
 * Whether to answer from the command layer at all, rather than waking a model.
 *
 * The rule in one line: run it without the model unless a model is already sitting there and
 * we are in the middle of talking to it.
 *
 * Both halves matter. When no model is loaded, matching here is the difference between a light
 * that comes on now and one that comes on after the weights have been read - which is the
 * whole reason this file exists. But in the middle of a conversation the model is already
 * warm, it costs nothing extra, and it knows things this file cannot: "do it again", "the
 * other one", what was just being discussed. Hijacking the fourth turn of a conversation with
 * a pattern match is how an assistant starts feeling like a toy.
 *
 * [modelReady] means a turn would not have to wait for a model to load - the phone's engine is
 * in memory, or a server is answering. [midConversation] means this is not the first thing
 * said: a summon, a widget tap, a car tile or the first message of a chat is a one-shot
 * request with no context to lose.
 */
fun answerWithoutModel(matched: Boolean, modelReady: Boolean, midConversation: Boolean): Boolean =
  matched && !(modelReady && midConversation)

/** "set a timer for ten minutes", "timer 5 minutes", "set a timer for an hour". */
private fun timerCommand(text: String): QuickCommand? {
  val body = TIMER.find(text)?.groupValues?.get(1)?.trim() ?: return null
  // Seconds are deliberately not matched: the tool counts in whole minutes, so a thirty second
  // timer would become either nothing or a minute, and both are wrong in a way somebody only
  // finds out when it does not go off.
  if (Regex("\\bsec(ond)?s?\\b").containsMatchIn(body)) return null
  val minutes = minutesIn(body) ?: return null
  if (minutes !in 1..24 * 60) return null
  return QuickCommand("set_timer_or_alarm", mapOf("minutes" to minutes))
}

/** How long, in whole minutes, out of "ten minutes", "an hour", "half an hour", "1 hour 30". */
private fun minutesIn(body: String): Int? {
  val half = Regex("^(half an hour|half hour)$").containsMatchIn(body)
  if (half) return 30
  val match = Regex("^(\\d+|[a-z-]+)\\s*(minutes?|mins?|hours?|hrs?)$").find(body) ?: return null
  val count = numberOf(match.groupValues[1]) ?: return null
  val hours = match.groupValues[2].startsWith("h")
  return if (hours) count * 60 else count
}

/**
 * "set an alarm for 7am", "wake me at 6:30".
 *
 * A bare hour with no am or pm is left to the model on purpose. "An alarm for 7" is almost
 * always seven in the morning and occasionally seven at night, and the cost of guessing wrong
 * is somebody not being woken up. "Wake me at 7" is not ambiguous - nobody is woken in the
 * evening - so that one is matched.
 */
private fun alarmCommand(text: String): QuickCommand? {
  val waking = WAKE.containsMatchIn(text)
  val body = (ALARM.find(text) ?: WAKE_AT.find(text))?.groupValues?.get(1)?.trim() ?: return null
  val at = Regex("^(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?$").find(body) ?: return null
  var hour = at.groupValues[1].toIntOrNull() ?: return null
  val minute = at.groupValues[2].toIntOrNull() ?: 0
  val meridiem = at.groupValues[3].take(1)
  if (minute !in 0..59) return null
  when {
    meridiem == "a" -> { if (hour !in 1..12) return null; if (hour == 12) hour = 0 }
    meridiem == "p" -> { if (hour !in 1..12) return null; if (hour != 12) hour += 12 }
    // No am or pm. Only a 24-hour time, or being woken, says which half of the day it is.
    hour in 13..23 -> Unit
    waking && hour in 1..11 -> Unit
    else -> return null
  }
  if (hour !in 0..23) return null
  return QuickCommand("set_timer_or_alarm", mapOf("hour" to hour, "minute" to minute))
}

/**
 * "pause", "next track", "skip", "what's playing".
 *
 * A bare "stop" is not here. In the middle of an answer being read aloud it means stop talking,
 * and silently skipping a song instead is the kind of wrong that makes people stop trusting
 * the thing. "Stop the music" is unambiguous and is matched.
 */
private fun mediaCommand(text: String): QuickCommand? {
  val action =
    when (text) {
      "play", "resume", "unpause", "carry on playing", "keep playing" -> "play"
      "pause", "pause it", "pause the music", "stop the music", "stop playing", "stop the song" -> "pause"
      "next", "next track", "next song", "skip", "skip this", "skip the song", "skip this song" -> "next"
      "previous", "previous track", "previous song", "go back a track", "last song" -> "previous"
      "what's playing", "whats playing", "what is playing", "what song is this" -> "what"
      else -> return null
    }
  return QuickCommand("media", mapOf("action" to action))
}

/**
 * "call Dana", "ring mum".
 *
 * The name is passed on exactly as it was said. Who that is, whether they are in the contacts
 * and whether the call goes out or waits in the dialer are all decided by the tool, which
 * already asks those questions properly - this only recognises the sentence.
 */
private fun callCommand(text: String): QuickCommand? {
  val verb = CALL_WORDS.firstOrNull { text.startsWith("$it ") } ?: return null
  val who = text.removePrefix("$verb ").removePrefix("my ").trim()
  if (who.isEmpty()) return null
  val parts = who.split(' ')
  if (parts.size > 3) return null
  // "call it off", "ring the bell", "phone settings": words that mean this is not a person.
  if (parts.any { it in NOT_PEOPLE }) return null
  return QuickCommand("phone_action", mapOf("action" to "call", "who" to who))
}

private fun switchCommand(text: String): QuickCommand? {
  val setting = SWITCHES.entries.firstOrNull { (_, names) -> names.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(text) } }?.key
    ?: return null
  val words = text.split(' ').toSet()
  val on = words.contains("on") || text.startsWith("enable ") || text.startsWith("activate ")
  val off = words.contains("off") || text.startsWith("disable ") || text.startsWith("deactivate ")
  if (on == off) return null
  // Only the switch and the words for switching it - "turn on the flashlight in five minutes"
  // is a reminder, not a switch.
  val names = SWITCHES.getValue(setting)
  var rest = text
  names.sortedByDescending { it.length }.forEach { rest = rest.replace(it, " ") }
  val leftover = rest.split(' ').filter { it.isNotBlank() && it !in SWITCH_WORDS }
  if (leftover.isNotEmpty()) return null
  return QuickCommand("phone_setting", mapOf("setting" to setting, "state" to if (on) "on" else "off"))
}

/** A count written as digits or as a word. Only the ones people say out loud. */
private fun numberOf(word: String): Int? {
  word.toIntOrNull()?.let { return it }
  return NUMBERS[word]
}

private val NUMBERS =
  mapOf(
    "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
    "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11,
    "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "twenty" to 20,
    "twenty-five" to 25, "thirty" to 30, "forty" to 40, "forty-five" to 45, "fifty" to 50,
    "sixty" to 60, "ninety" to 90,
  )

private val TIMER = Regex("^(?:set|start|put on)?\\s*(?:a|an)?\\s*timer\\s*(?:for|of)?\\s*(.+)$")
private val ALARM = Regex("^(?:set|put on)?\\s*(?:an|a)?\\s*alarm\\s*(?:for|at)\\s*(.+)$")
private val WAKE_AT = Regex("^wake me(?: up)?\\s*(?:at|for)\\s*(.+)$")
private val WAKE = Regex("^wake me\\b")

private val LEADING = listOf("hey lin", "ok lin", "lin", "please", "can you", "could you", "would you")
private val TRAILING = listOf("please", "for me", "now")
private val CLAUSES = setOf("and", "then", "also", "after", "before", "if", "when", "in", "at", "until")
private val OPEN_WORDS = listOf("open", "launch", "start", "run", "go to")
private val CALL_WORDS = listOf("call", "ring", "phone", "dial")
private val NOT_APPS =
  setOf("door", "window", "timer", "alarm", "a", "an", "it", "that", "this", "up", "conversation", "chat", "new")
private val NOT_PEOPLE =
  setOf(
    "it", "off", "back", "again", "the", "a", "an", "this", "that", "them", "someone", "somebody",
    "bell", "police", "ambulance", "settings", "emergency", "number", "home", "me",
  )

private val SWITCHES =
  linkedMapOf(
    "flashlight" to listOf("flashlight", "torch", "flash light", "flash"),
    "wi-fi" to listOf("wi-fi", "wifi", "wi fi"),
    "bluetooth" to listOf("bluetooth"),
    "nfc" to listOf("nfc"),
    "do not disturb" to listOf("do not disturb", "dnd"),
    "airplane mode" to listOf("airplane mode", "aeroplane mode", "flight mode", "airplane"),
  )

private val SWITCH_WORDS =
  setOf("turn", "switch", "put", "on", "off", "the", "my", "enable", "disable", "activate", "deactivate", "mode")

/**
 * What to say after a quick command, from what the tool reported.
 *
 * A tool's report is written for a model - "Done - wi-fi is on. Lin set it directly." - so the
 * first sentence is the part for a person, and the rest is advice to a model that is not there.
 */
fun quickReply(report: String): String {
  val first = report.trim().removePrefix("Done - ").removePrefix("Done. ").trim()
  val sentence = Regex("^.*?[.!](?=\\s|$)").find(first)?.value ?: first
  return sentence.replaceFirstChar { it.uppercase() }
}
