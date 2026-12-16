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

package com.lin.agent.core.text

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FailureTest {
  @Test
  fun serverTroubleIsToldApart() {
    assertEquals(FailureKind.SERVER_UNREACHABLE, classifyFailure("Could not find that address. Check the hostname."))
    assertEquals(FailureKind.SERVER_UNREACHABLE, classifyFailure("Nothing accepted the connection. If Ollama is running..."))
    assertEquals(FailureKind.SERVER_UNREACHABLE, classifyFailure("No answer within ten seconds. On the home network..."))
    assertEquals(FailureKind.SERVER_BUSY, classifyFailure("The server took more than 100 seconds to start answering (524)."))
    assertEquals(FailureKind.SERVER_BUSY, classifyFailure("Reached that address and it returned an error (502). If it is behind a tunnel"))
    assertEquals(FailureKind.SERVER_REFUSED, classifyFailure("The server refused the request (403). If it is behind Cloudflare Access"))
  }

  @Test
  fun phoneModelTroubleIsToldApart() {
    assertEquals(FailureKind.MODEL_TOO_BIG, classifyFailure("This model is too large for this phone's free memory. Try the smaller one."))
    assertEquals(FailureKind.MODEL_TOO_BIG, classifyFailure("This conversation no longer fits in the model's context."))
    assertEquals(FailureKind.MODEL_STUCK, classifyFailure("The model got stuck repeating itself and was stopped."))
    assertEquals(FailureKind.NO_MODEL, classifyFailure("There is no model to answer with yet."))
    assertEquals(FailureKind.NO_MODEL, classifyFailure("The model file is not on the device yet."))
  }

  @Test
  fun anythingElseIsShownAsItIs() {
    assertEquals(FailureKind.OTHER, classifyFailure("That could not be attached."))
    assertEquals(FailureKind.OTHER, classifyFailure(""))
  }

  @Test
  fun theFirstParagraphLeadsAndTheRestIsDetail() {
    assertEquals("What happened." to "error code: 524", splitFailure("What happened.\n\nerror code: 524"))
    assertEquals("Only this." to "", splitFailure("  Only this.  "))
    assertEquals("A" to "B\n\nC", splitFailure("A\n\nB\n\nC"))
  }

  @Test
  fun `a server that may be gone is one the phone can stand in for`() {
    assertTrue(serverMayBeGone("Could not find that address."))
    assertTrue(serverMayBeGone("The server took more than 100 seconds."))
    assertTrue(serverMayBeGone("The server refused the request."))
    // The phone's own troubles. Asking a smaller model the same question only fails again.
    assertFalse(serverMayBeGone("The model started repeating itself."))
    assertFalse(serverMayBeGone("That is too large for this phone."))
    assertFalse(serverMayBeGone("Something else went wrong."))
  }
}
