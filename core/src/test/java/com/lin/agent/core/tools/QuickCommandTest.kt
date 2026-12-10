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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickCommandTest {

  private fun match(said: String) = quickCommand(said)

  private fun assertTool(said: String, tool: String, vararg args: Pair<String, Any?>) {
    val got = match(said) ?: error("\"$said\" matched nothing")
    assertEquals(said, tool, got.tool)
    for ((name, value) in args) assertEquals("$said / $name", value, got.arguments[name])
  }

  // ---- timers ----

  @Test
  fun `timers, however they are asked for`() {
    for (said in listOf(
      "set a timer for ten minutes",
      "set a timer for 10 minutes",
      "timer for 10 minutes",
      "start a timer for 10 mins",
      "Hey Lin, set a timer for ten minutes please",
    )) assertTool(said, "set_timer_or_alarm", "minutes" to 10)
  }

  @Test
  fun `an hour, and half of one`() {
    assertTool("set a timer for an hour", "set_timer_or_alarm", "minutes" to 60)
    assertTool("set a timer for 2 hours", "set_timer_or_alarm", "minutes" to 120)
    assertTool("set a timer for half an hour", "set_timer_or_alarm", "minutes" to 30)
  }

  @Test
  fun `seconds go to the model, because the tool counts in whole minutes`() {
    assertNull(match("set a timer for 30 seconds"))
    assertNull(match("timer for 45 secs"))
  }

  @Test
  fun `a timer with no length, or an absurd one, is not a timer`() {
    assertNull(match("set a timer"))
    assertNull(match("set a timer for a while"))
    assertNull(match("set a timer for 5000 minutes"))
  }

  // ---- alarms ----

  @Test
  fun `alarms when the time is not ambiguous`() {
    assertTool("set an alarm for 7am", "set_timer_or_alarm", "hour" to 7, "minute" to 0)
    assertTool("set an alarm for 7:30am", "set_timer_or_alarm", "hour" to 7, "minute" to 30)
    assertTool("set an alarm for 9pm", "set_timer_or_alarm", "hour" to 21, "minute" to 0)
    assertTool("alarm for 18:45", "set_timer_or_alarm", "hour" to 18, "minute" to 45)
  }

  @Test
  fun `midnight and noon are the two that catch everybody out`() {
    assertTool("set an alarm for 12am", "set_timer_or_alarm", "hour" to 0, "minute" to 0)
    assertTool("set an alarm for 12pm", "set_timer_or_alarm", "hour" to 12, "minute" to 0)
  }

  @Test
  fun `a bare hour is left to the model rather than guessed`() {
    // Seven in the morning or seven at night? Being wrong means nobody is woken up.
    assertNull(match("set an alarm for 7"))
    assertNull(match("alarm for 8"))
  }

  @Test
  fun `being woken is never in the evening, so that one is matched`() {
    assertTool("wake me at 7", "set_timer_or_alarm", "hour" to 7, "minute" to 0)
    assertTool("wake me up at 6:30", "set_timer_or_alarm", "hour" to 6, "minute" to 30)
  }

  @Test
  fun `nonsense times are refused`() {
    assertNull(match("set an alarm for 25:00"))
    assertNull(match("set an alarm for 7:99am"))
    assertNull(match("set an alarm for 15pm"))
  }

  // ---- calls ----

  @Test
  fun `calling somebody, by any of the words for it`() {
    assertTool("call Dana", "phone_action", "action" to "call", "who" to "dana")
    assertTool("ring mum", "phone_action", "who" to "mum")
    assertTool("phone Dr Patel", "phone_action", "who" to "dr patel")
    assertTool("call my sister", "phone_action", "who" to "sister")
  }

  @Test
  fun `the words that mean this is not a person`() {
    assertNull(match("call it off"))
    assertNull(match("ring the bell"))
    assertNull(match("call me"))
    assertNull(match("call the police"))
    assertNull(match("call"))
  }

  // ---- volume and media ----

  @Test
  fun `volume, up down mute max and by number - all of it owned by soundCommand`() {
    assertTool("louder", "volume", "level" to "up")
    assertTool("turn it down", "volume", "level" to "down")
    assertTool("mute", "volume", "level" to "mute")
    assertTool("max volume", "volume", "level" to "max")
    assertTool("volume 40%", "volume", "level" to "40%")
    assertTool("set the volume to 70", "volume", "level" to "70%")
    // Clamped rather than refused: Sound.kt's long-standing behaviour, and "volume 400" asking
    // for the loudest it goes is the only reading of it.
    assertTool("volume 400", "volume", "level" to "100%")
  }

  @Test
  fun `transport controls`() {
    assertTool("pause", "media", "action" to "pause")
    assertTool("stop the music", "media", "action" to "pause")
    assertTool("next track", "media", "action" to "next")
    assertTool("skip", "media", "action" to "next")
    assertTool("previous song", "media", "action" to "previous")
    assertTool("what's playing", "media", "action" to "what")
  }

  @Test
  fun `a bare stop is not a media control`() {
    // Mid-answer it means stop talking. Skipping a song instead is the wrong kind of wrong.
    assertNull(match("stop"))
    assertNull(match("stop it"))
  }

  // ---- what was already there, still working ----

  @Test
  fun `switches and apps still match`() {
    assertTool("flashlight on", "phone_setting", "setting" to "flashlight", "state" to "on")
    assertTool("turn off wi-fi", "phone_setting", "setting" to "wi-fi", "state" to "off")
    assertTool("open camera", "open_app", "app" to "camera")
  }

  @Test
  fun `a second clause always goes to the model`() {
    assertNull(match("turn on the flashlight in five minutes"))
    assertNull(match("open camera and take a photo"))
    assertNull(match("call Dana when I get home"))
    assertNull(match("is the flashlight on?"))
  }

  @Test
  fun `anything long enough to be a real request goes to the model`() {
    assertNull(match("could you have a look at what the weather is doing tomorrow afternoon"))
    assertNull(match(""))
  }

  // ---- when the layer is used at all ----

  @Test
  fun `a cold model means the command layer answers`() {
    assertTrue(answerWithoutModel(matched = true, modelReady = false, midConversation = false))
    assertTrue(answerWithoutModel(matched = true, modelReady = false, midConversation = true))
  }

  @Test
  fun `a one-shot request is answered without the model even when one is warm`() {
    assertTrue(answerWithoutModel(matched = true, modelReady = true, midConversation = false))
  }

  @Test
  fun `mid-conversation a warm model takes it, because it knows what was just said`() {
    assertFalse(answerWithoutModel(matched = true, modelReady = true, midConversation = true))
  }

  @Test
  fun `nothing matched is always the model's`() {
    assertFalse(answerWithoutModel(matched = false, modelReady = false, midConversation = false))
    assertFalse(answerWithoutModel(matched = false, modelReady = true, midConversation = true))
  }
}
