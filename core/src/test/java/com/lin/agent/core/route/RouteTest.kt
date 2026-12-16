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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteTest {

  @Test
  fun `nothing matched is always a model's`() {
    assertNull(answererFor(matched = false, modelReady = false, midConversation = false))
    assertNull(answererFor(matched = false, modelReady = true, midConversation = true))
  }

  @Test
  fun `a cold model means the commands take it`() {
    assertEquals(Answerer.COMMANDS, answererFor(matched = true, modelReady = false, midConversation = false))
    assertEquals(Answerer.COMMANDS, answererFor(matched = true, modelReady = false, midConversation = true))
  }

  @Test
  fun `a one-shot request is instant even with a model already loaded`() {
    // A summon, a widget, a car tile, the watch, the first thing said in a chat.
    assertEquals(Answerer.COMMANDS, answererFor(matched = true, modelReady = true, midConversation = false))
  }

  @Test
  fun `mid-conversation a loaded model takes it, because it knows what was just said`() {
    assertNull(answererFor(matched = true, modelReady = true, midConversation = true))
  }

  @Test
  fun `who answered is read from the backend, not from the setting`() {
    assertEquals(Answerer.SERVER, answererOf("gemma-4-12B · server"))
    assertEquals(Answerer.PHONE, answererOf("Gemma 4 E4B · GPU"))
    assertEquals(Answerer.PHONE, answererOf(""))
  }
}
