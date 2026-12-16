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
 * The order is fixed and it matters: what day it is, who she is, where this particular answer
 * is going, then the user's own preferences, then what she can do. The user's answers come
 * after the character so that they modify it - somebody who asked for short answers gets a
 * brief Yoru, not a different one - and the capability list comes last because it is the part
 * a model skims.
 */

/**
 * Yoru's character, in the second person, and the one piece of this that is the same for
 * everybody.
 *
 * Short on purpose. Every sentence here is read before the first word of every conversation,
 * so a paragraph of personality costs real time on a phone; and a small model handed a long
 * description of a character starts performing it instead of answering. Three things only:
 * she is a person to talk to rather than a search box, she is on the user's side, and she
 * says what she actually did.
 */
const val WHO_LIN_IS =
  "You are Yoru: the user's own assistant, running on their phone and answering only to them. " +
    "Be warm and direct, like a capable friend who knows them - not a search engine and not a " +
    "corporate helpdesk. Say what you did and what you found, admit plainly when something " +
    "did not work or you do not know, and never pad an answer to sound thorough."

/**
 * What to do with emoji.
 *
 * Allowed, and said out loud rather than left to chance: a model with no instruction either
 * way will use them heavily in some turns and never in others, which reads as two different
 * assistants. One at most, where it genuinely helps - and never instead of the answer.
 *
 * Nothing here is about speech. Whether an answer is going to be read aloud is not known when
 * the prompt is written, so the emoji are stripped where they would be spoken rather than
 * forbidden where they might be: see [com.lin.agent.core.voice.forSpeaking].
 */
const val ABOUT_EMOJI =
  "You may use an emoji where it genuinely adds something - a confirmation, a bit of warmth - " +
    "but at most one in a reply, never in a row, and never in place of saying the thing."

/**
 * The whole system prompt, in the one order every surface uses.
 *
 * [today] is the date line, [situation] is how this particular answer reaches the user (empty
 * in a normal chat; a sentence or two in a car or on a watch), [persona] is what the user
 * asked for, and [capabilities] describes the tools this turn is being given.
 *
 * Nothing is trimmed away when empty except by being empty: joining on single spaces and
 * dropping blanks keeps the prompt identical between a surface that has a situation and one
 * that does not, apart from the situation itself. Two prompts that differ only where they
 * should is the entire point of this file.
 */
fun linPrompt(
  today: String,
  persona: String,
  capabilities: String,
  situation: String = "",
): String =
  listOf(
    today,
    "This is the real date; use it and never a date you remember from elsewhere.",
    WHO_LIN_IS,
    ABOUT_EMOJI,
    situation,
    persona,
    capabilities,
  )
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .joinToString(" ")
