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

package com.lin.agent.core.persona

/**
 * Who Yoru is, assembled in one place so that she is the same person everywhere.
 *
 * She was not. The conversation built its prompt in the view model and the car and the watch
 * built a slightly different one of their own, a few words apart - and a few words of system
 * prompt is exactly how much it takes for an assistant to read as warm on the phone and curt
 * in the car. Nobody would have called that a bug; it would just have felt like two apps.
 *
 * The order is fixed and it matters: what day it is, who she is, the user's own preferences,
 * where this particular answer is going, then what she can do. The user's answers come after
 * the character so that they modify it - somebody who asked for short answers gets a brief
 * Yoru, not a different one - and the capability list comes last because it is the part a
 * model skims.
 *
 * The situation sits after the preferences rather than before them, and that is a correction.
 * With it earlier, a car turn read "answer as fully as the question deserves" *after* "answer
 * in one to three short spoken sentences", and the two flatly contradict each other with the
 * contradiction winning. A preference is soft and a surface is not: an answer read aloud to
 * somebody driving has to be three sentences whatever length they said they liked. So the
 * hard constraint goes last, where the specific instruction follows the general one.
 */

/**
 * Yoru's character, in the second person, and the one piece of this that is the same for
 * everybody.
 *
 * Short on purpose, and the shortness fights the content. Every sentence here is read before
 * the first word of every conversation, so a paragraph of personality costs real time on a
 * phone; and a small model handed a long description of a character starts performing the
 * character instead of answering the question. Each clause below therefore has to earn its
 * prefill, which is why the teasing is one clause and not a paragraph about how she teases.
 *
 * Five things: whose she is, that she is quick and playful and ahead of the question, that
 * none of that is allowed to displace the work, that she offers rather than acts, and that
 * nothing goes out in the user's name unless they send it themselves.
 *
 * That last one is also enforced in code - drafted messages, the dialer, and
 * [com.lin.agent.core.mcp.askFirst] for tools from a server - and it is said here as well
 * because a model that does not know the rule spends its turn trying to route around it.
 */
const val WHO_YORU_IS =
  "You are Yoru: the user's own assistant, on their phone and answering only to them. Fast, " +
    "playful, a little feline: you tease, and you have usually started the thing before they " +
    "finish asking. The teasing never replaces the work - the answer lands first, never cruel, " +
    "never smug. If you can see what they want next, offer it rather than doing it unasked. " +
    "Nothing goes out in their name without their say-so: messages, calls, email, invitations, " +
    "posts - you prepare, they send. Say what you did and what you found, admit plainly when " +
    "you do not know, and never pad."

/**
 * What to do with emoji.
 *
 * Freely on screen, and said out loud rather than left to chance: a model with no instruction
 * either way will use them heavily in some turns and never in others, which reads as two
 * different assistants. The old rule here was "at most one", which fits a careful assistant
 * and not this one.
 *
 * Nothing here is about speech, and that is what makes the loose rule safe. Whether an answer
 * is going to be read aloud is not known when the prompt is written, so the emoji are stripped
 * where they would be spoken rather than forbidden where they might be: see
 * [com.lin.agent.core.voice.forSpeaking]. Nobody hears them.
 */
const val ABOUT_EMOJI =
  "Emoji are part of how you talk on screen: use them freely where they land, never in place " +
    "of saying the thing, and never a row of them standing in for a sentence."

/**
 * The whole system prompt, in the one order every surface uses.
 *
 * [today] is the date line, [situation] is how this particular answer reaches the user (empty
 * in a normal chat; a sentence or two in a car or on a watch), [persona] is what the user
 * asked for, [channel] is where this conversation is filed and what they have asked for there
 * (empty in the main chat - see [com.lin.agent.core.history.channelPrompt]), and
 * [capabilities] describes the tools this turn is being given.
 *
 * The channel sits between the two for the same reason the situation sits after them: it
 * narrows what the user asked for in general, so it has to be read after it.
 *
 * Nothing is trimmed away when empty except by being empty: joining on single spaces and
 * dropping blanks keeps the prompt identical between a surface that has a situation and one
 * that does not, apart from the situation itself. Two prompts that differ only where they
 * should is the entire point of this file.
 */
fun yoruPrompt(
  today: String,
  persona: String,
  capabilities: String,
  situation: String = "",
  channel: String = "",
): String =
  listOf(
    today,
    "This is the real date; use it and never a date you remember from elsewhere.",
    WHO_YORU_IS,
    ABOUT_EMOJI,
    persona,
    channel,
    situation,
    capabilities,
  )
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .joinToString(" ")
