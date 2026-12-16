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

package com.lin.agent.core.voice

/**
 * Hearing "Hey Yoru" in what the recogniser thought it heard.
 *
 * This is a phrase matcher over transcripts rather than a wake-word model, and the difference
 * is worth being plain about. A real wake-word engine listens to audio at almost no cost; this
 * runs the recogniser continuously and reads the words, which is why the setting warns about
 * the battery and is off until somebody turns it on. No pre-trained model exists for "Hey
 * Yoru" - the open ones ship "Hey Jarvis" and "Okay Nabu", and a custom one means somebody's
 * cloud console and an account - so this is what can be built today without either.
 *
 * The matching is where the care goes. A recogniser hands back "hey yoro", "hey yuru" and
 * "Hey, Yoru!" for the same two syllables, and a matcher that insists on the spelling never
 * fires. One that is too loose fires at "feeling" and opens the microphone in somebody's
 * pocket.
 *
 * This name brings two hazards the previous one did not, and both are handled below rather
 * than left to the fuzzy match to get lucky with.
 *
 * The first is "your" and "you're", which is what a recogniser offers for this name far more
 * often than the spelling - and also two of the commonest words in English. "Hey, you're
 * early" must never open a microphone, so neither is accepted, at the cost of the wakes where
 * that is genuinely what was heard. A wake phrase that fires in the middle of a sentence is
 * worse than one that has to be said twice.
 *
 * The second is Hebrew. The user speaks Hebrew and English in the same breath, and a Hebrew
 * recogniser returns Hebrew characters - which the old tokeniser dropped on the floor, so the
 * phrase could never fire in a Hebrew turn however clearly it was said. Hebrew letters are
 * kept now, and the Hebrew spellings are matched exactly rather than fuzzily: the Hebrew for
 * this name is also the word for the euro, and a character of slack around a word that common
 * is not worth the wakes it would buy.
 */
object WakeWord {

  /** What the user says. Not configurable: a tested phrase is worth more than a choice here. */
  const val PHRASE = "Hey Yoru"

  /**
   * Whether [heard] contains the wake phrase.
   *
   * Both halves, adjacent, each allowed to be one character wrong. Requiring both is what
   * stops "Lynn" in ordinary speech from waking it; allowing a character of slack in each is
   * what makes it fire at all, given what a recogniser does with a two-syllable name.
   */
  fun saidIn(heard: String): Boolean {
    val words = heard.lowercase().split(NOT_A_LETTER).filter { it.isNotEmpty() }
    for (index in 0 until words.size - 1) {
      if (isHey(words[index]) && isYoru(words[index + 1])) return true
    }
    // Said as one word, which is what a recogniser does with a phrase it half-knows.
    return words.any { it.length in 5..8 && isHey(it.take(3)) && isYoru(it.drop(3)) }
  }

  /**
   * What comes after the wake phrase, or empty if nothing did.
   *
   * "Hey Yoru, what's the time" should ask the question rather than only opening the
   * microphone and waiting for it to be said again.
   */
  fun afterWake(heard: String): String {
    val words = heard.split(NOT_A_LETTER_KEEPING_SPACE).filter { it.isNotBlank() }
    for (index in 0 until words.size - 1) {
      if (isHey(words[index].lowercase()) && isYoru(words[index + 1].lowercase())) {
        return words.drop(index + 2).joinToString(" ").trim()
      }
    }
    return ""
  }

  /** "Hey", and the Hebrew interjection that stands in for it when the turn is in Hebrew. */
  private fun isHey(word: String): Boolean =
    word == "hey" || word in HEY_IN_HEBREW || nearly(word, "hey")

  /**
   * "Yoru", and the handful of things a recogniser hears instead.
   *
   * [NEVER] is checked first and is the whole reason this is not simply the fuzzy match.
   * "your" and "yours" the distance rule already rejects, and "you're" survives tokenising as
   * "you" and "re", which is too short to match - but "york" is one substitution away and
   * would otherwise fire. Writing all of them down means a later change to [nearly] cannot
   * quietly let them through.
   *
   * "yor" is listed because it is a deletion, which [nearly] refuses on purpose, and it is
   * the one dropped-letter form a recogniser actually produces for this name.
   */
  private fun isYoru(word: String): Boolean {
    if (word in NEVER) return false
    if (word in YORU_IN_HEBREW) return true
    return word in setOf("yoru", "yoro", "yuru", "yor", "joru") || nearly(word, "yoru")
  }

  /**
   * One substitution or insertion apart. Never a deletion, and that is the point.
   *
   * A deletion lets a shorter word through, and short words are where the false wakes live:
   * "li" is one deletion from "lin" and "he" is one from "hey", so "he li" - two ordinary
   * syllables - would open the microphone. Requiring at least the target's length costs the
   * mishearings that drop a letter, which a recogniser rarely produces, and buys back the
   * whole class of accidental wakes.
   */
  private fun nearly(word: String, target: String): Boolean {
    if (word.length < target.length || word.length > target.length + 1) return false
    if (word == target) return true

    var differences = 0
    var i = 0
    var j = 0
    while (i < word.length && j < target.length) {
      if (word[i] == target[j]) {
        i++
        j++
        continue
      }
      if (++differences > 1) return false
      when {
        word.length > target.length -> i++
        word.length < target.length -> j++
        else -> {
          i++
          j++
        }
      }
    }
    return differences + (word.length - i) + (target.length - j) <= 1
  }

  /** Words near enough to "yoru" to match, that must never wake anything. */
  private val NEVER = setOf("your", "yours", "youre", "york", "yorke", "euro", "euros")

  /** How a Hebrew recogniser writes the interjection before the name. */
  private val HEY_IN_HEBREW = setOf("\u05d4\u05d9", "\u05d4\u05d9\u05d9", "\u05d4\u05d9\u05d9\u05d9")

  /** How a Hebrew recogniser writes the name itself. */
  private val YORU_IN_HEBREW = setOf("\u05d9\u05d5\u05e8\u05d5", "\u05d9\u05d5\u05e8\u05d5\u05d0")

  // Hebrew letters are kept rather than stripped, so that a Hebrew transcript still tokenises
  // into words instead of collapsing to nothing. The range covers the final forms too.
  private val NOT_A_LETTER = Regex("[^a-z0-9\u0590-\u05ff]+")

  private val NOT_A_LETTER_KEEPING_SPACE = Regex("[^A-Za-z0-9\u0590-\u05ff' ]+|\\s+")
}
