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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hearing "Hey Yoru" in what a recogniser thought it heard.
 *
 * Two failures, pulling in opposite directions. Too strict and it never fires, because a
 * recogniser hands back "hey yoro" and "hey yuru" for the same two syllables. Too loose and it
 * fires in somebody's pocket, which opens a microphone they did not ask to open - the worse of
 * the two by a long way.
 *
 * The cases that earn their place here are "your" and "you're" - what a recogniser offers for
 * this name most often, and two of the commonest words in English - and the Hebrew spelling,
 * which the tokeniser used to throw away before the matcher ever saw it.
 */
class WakeWordTest {

  // ---- what must wake it ----

  @Test
  fun thePhraseItselfWakesIt() {
    assertTrue(WakeWord.saidIn("hey yoru"))
    assertTrue(WakeWord.saidIn("Hey Yoru"))
    assertTrue(WakeWord.saidIn("Hey, Yoru!"))
  }

  /** What a recogniser actually returns for a two-syllable name it does not know. */
  @Test
  fun theUsualMishearingsWakeIt() {
    for (heard in listOf("hey yoro", "hey yuru", "hey yor", "hey joru", "hey yooru")) {
      assertTrue(heard, WakeWord.saidIn(heard))
    }
  }

  /**
   * Hebrew, which never reached the matcher at all before.
   *
   * The tokeniser split on anything that was not an ASCII letter, so a Hebrew transcript came
   * apart into nothing and the phrase could not fire however clearly it had been said. The
   * user speaks both languages in one breath, so this is the ordinary case, not an edge one.
   */
  @Test
  fun theHebrewSpellingWakesIt() {
    assertTrue(WakeWord.saidIn("\u05d4\u05d9\u05d9 \u05d9\u05d5\u05e8\u05d5"))
    assertTrue(WakeWord.saidIn("\u05d4\u05d9 \u05d9\u05d5\u05e8\u05d5"))
    assertTrue(WakeWord.saidIn("\u05d4\u05d9\u05d9 \u05d9\u05d5\u05e8\u05d5, \u05de\u05d4 \u05d4\u05e9\u05e2\u05d4"))
  }

  @Test
  fun thePhraseInsideASentenceWakesIt() {
    assertTrue(WakeWord.saidIn("okay so hey Yoru are you there"))
  }

  /** A recogniser runs a half-known phrase together. */
  @Test
  fun thePhraseRunTogetherWakesIt() {
    assertTrue(WakeWord.saidIn("heyyoru"))
    assertTrue(WakeWord.saidIn("heyyoro"))
  }

  // ---- what must not ----

  /**
   * The worse failure of the two.
   *
   * A wake word that fires on ordinary speech opens a microphone nobody asked to open, in a
   * pocket, and the person finds out later or not at all.
   */
  @Test
  fun halfThePhraseDoesNotWakeIt() {
    assertFalse(WakeWord.saidIn("yoru"))
    assertFalse(WakeWord.saidIn("hey"))
    assertFalse(WakeWord.saidIn("hey there"))
    assertFalse(WakeWord.saidIn("tell Yoru I said hello"))
  }

  /**
   * The one that would have made the feature unusable.
   *
   * "Hey, you're early" is a sentence somebody says; "your" and "you're" are what a recogniser
   * most often writes for this name. Accepting them would have had the microphone opening in
   * the middle of ordinary conversation, so neither is accepted - and the cost, a wake that
   * has to be said again when the recogniser guessed "your", is the right way round.
   */
  @Test
  fun hearingYourOrYoureDoesNotWakeIt() {
    for (heard in
      listOf(
        "hey you're early",
        "hey your phone is ringing",
        "hey yours is the blue one",
        "hey York is a nice city",
        "hey euro is down again",
      )) {
      assertFalse(heard, WakeWord.saidIn(heard))
    }
  }

  @Test
  fun ordinarySpeechDoesNotWakeIt() {
    for (heard in
      listOf(
        "I was feeling fine",
        "the deadline is Friday",
        "hang on a minute",
        "they went online yesterday",
        "",
        "   ",
      )) {
      assertFalse(heard, WakeWord.saidIn(heard))
    }
  }

  /** Both halves have to be there, in order. */
  @Test
  fun thePhraseBackwardsDoesNotWakeIt() {
    assertFalse(WakeWord.saidIn("Yoru, hey"))
  }

  /** Two letters is one edit away from half the language. */
  @Test
  fun somethingTooShortDoesNotWakeIt() {
    assertFalse(WakeWord.saidIn("hey yo"))
    assertFalse(WakeWord.saidIn("he yo"))
  }

  // ---- carrying the question through ----

  /**
   * "Hey Yoru, what's the time" should ask the question.
   *
   * Otherwise the wake word only opens the microphone and the person says it all again, which
   * makes the feature slower than reaching for the phone.
   */
  @Test
  fun whatFollowsThePhraseIsTheQuestion() {
    assertEquals("what's the time", WakeWord.afterWake("hey Yoru what's the time"))
    assertEquals("turn the music down", WakeWord.afterWake("Hey, Yoru, turn the music down"))
  }

  @Test
  fun thePhraseOnItsOwnCarriesNoQuestion() {
    assertEquals("", WakeWord.afterWake("hey Yoru"))
    assertEquals("", WakeWord.afterWake("hey yoro"))
  }

  @Test
  fun nothingIsCarriedWhenThePhraseWasNotSaid() {
    assertEquals("", WakeWord.afterWake("what's the time"))
  }
}
