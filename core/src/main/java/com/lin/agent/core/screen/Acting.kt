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

package com.lin.agent.core.screen

import java.util.Locale

/**
 * What Yoru may press on somebody else's screen, and what it must not.
 *
 * Reading a screen is one permission; pressing things on it is a different kind of power, and
 * the difference is that a mistake cannot be taken back. A model that misreads a list and taps
 * the wrong row has spent money, deleted something, or sent a stranger a message - and none of
 * those has an undo.
 *
 * So the rule lives here, pure and tested, rather than in a sentence of prompt asking a model
 * to be careful. A prompt is advice. This is not: whatever the model decides, a press that
 * matches one of these is refused by the code, and the user is told to do that bit themselves.
 *
 * The list is about **consequence, not category**. It is not trying to recognise banking apps,
 * which cannot be done from a package name - it recognises the words that appear on the one
 * button in any app that cannot be undone.
 */

/** Why a press was refused, in words the model can repeat to the user. */
data class Refusal(val why: String)

/**
 * Whether Yoru may press a control labelled [label], or why not.
 *
 * Null means yes. Matching is on whole words, so "Pay" is refused and "Payment history" -
 * which is a screen, not a transaction - is not caught by the word "payment" alone appearing
 * somewhere in it.
 */
fun refusePress(label: String): Refusal? {
  val words = words(label)
  if (words.isEmpty()) return null
  for (phrase in NEVER) {
    if (containsPhrase(words, phrase)) {
      return Refusal(
        "Yoru will not press \"${label.trim()}\" by itself: it spends money, deletes something, " +
          "or cannot be undone. Tell the user what you found and ask them to press it."
      )
    }
  }
  return null
}

/**
 * The same list in Hebrew, because an English-only list is no list at all on a Hebrew phone.
 *
 * This is the hole the English list left: every bank, shop and delivery app on a phone set to
 * Hebrew labels its one irreversible button in Hebrew, and `refusePress` waved all of them
 * through. The words are listed in the forms a button actually carries - the bare verb and the
 * infinitive both, since Hebrew buttons use either ("מחק" and "למחוק" are different words to a
 * tokeniser).
 *
 * Two words are deliberately **not** here. "אישור" and "אשר" on their own are Hebrew for OK:
 * they are on the dismiss button of every harmless dialog ever written, and refusing them
 * would leave Yoru unable to close a message box - the "refuses at random" failure this file's
 * header warns about. They appear here only in the phrases where the consequence is named as
 * well ("אשר תשלום"), which is how the dangerous ones are actually written.
 *
 * Two of these do catch an innocent button now and then - "הזמן" is both "order" and "the
 * time", "כניסה" is both "sign in" and "entrance" - and that is the direction to be wrong in.
 * A refusal costs one sentence asking the person to press it themselves; the other mistake
 * costs them money.
 */
private val HEBREW: List<List<String>> =
  listOf(
    // Spending.
    listOf("שלם"), listOf("לשלם"), listOf("תשלום"), listOf("לתשלום"),
    listOf("קנה"), listOf("לקנות"), listOf("רכוש"), listOf("רכישה"),
    listOf("הזמן"), listOf("להזמין"), listOf("הזמנה"),
    listOf("העבר"), listOf("להעביר"), listOf("העברה"),
    listOf("תרום"), listOf("לתרום"), listOf("תרומה"),
    listOf("הירשם"), listOf("מנוי"),
    listOf("שלח", "כסף"), listOf("אשר", "תשלום"),
    listOf("אישור", "תשלום"), listOf("בצע", "הזמנה"),
    // Destruction.
    listOf("מחק"), listOf("למחוק"), listOf("מחיקה"), listOf("מחק", "חשבון"),
    listOf("הסר"), listOf("להסיר"), listOf("הסר", "התקנה"),
    listOf("אפס"), listOf("איפוס"), listOf("לצמיתות"),
    listOf("השבת"), listOf("סגור", "חשבון"), listOf("אשר", "מחיקה"),
    // Identity and agreement.
    listOf("התחבר"), listOf("התחברות"), listOf("היכנס"), listOf("כניסה"),
    listOf("הרשמה"), listOf("מסכים"), listOf("אני", "מסכים"),
    listOf("אפשר"), listOf("לאשר"),
  )

/**
 * Phrases Yoru never presses, as word sequences.
 *
 * Money, destruction and identity. Deliberately short: a list long enough to cover everything
 * would start refusing ordinary buttons, and a tool that refuses at random is one the model
 * stops trusting and the user stops understanding. These are the ones where being wrong once
 * is worse than being useless a hundred times.
 */
private val NEVER: List<List<String>> =
  listOf(
    // Spending.
    listOf("pay"), listOf("pay", "now"), listOf("buy"), listOf("buy", "now"),
    listOf("purchase"), listOf("checkout"), listOf("check", "out"), listOf("place", "order"),
    listOf("order", "now"), listOf("subscribe"), listOf("donate"), listOf("transfer"),
    listOf("send", "money"), listOf("confirm", "payment"), listOf("confirm", "and", "pay"),
    // Destruction.
    listOf("delete"), listOf("delete", "account"), listOf("erase"), listOf("factory", "reset"),
    listOf("wipe"), listOf("remove", "account"), listOf("uninstall"), listOf("deactivate"),
    listOf("close", "account"), listOf("permanently"),
    // Identity and agreement.
    listOf("sign", "in"), listOf("log", "in"), listOf("accept"), listOf("agree"),
    listOf("i", "agree"), listOf("allow"), listOf("grant"), listOf("authorise"), listOf("authorize"),
  ) + HEBREW


/** Whether [words] contains [phrase] as consecutive whole words. */
private fun containsPhrase(words: List<String>, phrase: List<String>): Boolean {
  if (phrase.isEmpty() || phrase.size > words.size) return false
  for (start in 0..words.size - phrase.size) {
    if ((phrase.indices).all { words[start + it] == phrase[it] }) return true
  }
  return false
}

private fun words(text: String): List<String> =
  text.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }

/**
 * The control on the screen that [wanted] names, or null when it is not there or is ambiguous.
 *
 * Ambiguity is a refusal, not a guess. Two buttons both labelled "Open" means the model has
 * not said enough to identify one, and picking the first is how it presses the wrong thing in
 * a list - which is the single most likely way this feature does damage.
 */
fun controlNamed(wanted: String, nodes: List<ScreenNode>): Pick {
  val asked = words(wanted)
  if (asked.isEmpty()) return Pick.NotFound
  val usable = nodes.filter { it.enabled && labelOf(it).isNotBlank() }

  // Exactly as written first; only then a looser match, so "Send" prefers the button called
  // "Send" over one called "Send money later".
  val exact = usable.filter { words(labelOf(it)) == asked }
  val loose = if (exact.isNotEmpty()) exact else usable.filter { containsPhrase(words(labelOf(it)), asked) }

  return when {
    loose.isEmpty() -> Pick.NotFound
    loose.size > 1 -> Pick.Ambiguous(loose.map { labelOf(it) }.distinct())
    else -> Pick.Found(loose.single())
  }
}

/** What naming a control came to. */
sealed interface Pick {
  data class Found(val node: ScreenNode) : Pick

  data object NotFound : Pick

  /** More than one thing answers to that name; the model has to be more specific. */
  data class Ambiguous(val labels: List<String>) : Pick
}

/** What a node is called: its text, or what a screen reader would say. */
fun labelOf(node: ScreenNode): String = node.text.ifBlank { node.description }.trim()
