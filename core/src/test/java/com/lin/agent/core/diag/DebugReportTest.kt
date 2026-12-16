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

package com.lin.agent.core.diag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DebugReportTest {
  @Test
  fun addressesAreDescribedNotRevealed() {
    assertEquals("not set", describeServerAddress(""))
    assertEquals("http, on the home network", describeServerAddress("http://192.168.1.20:11434"))
    assertEquals("http, on the home network", describeServerAddress("10.0.0.5:11434"))
    assertEquals("http, on the home network", describeServerAddress("http://mini.local:11434"))
    assertEquals("http, on the home network", describeServerAddress("http://172.20.1.1"))
    assertEquals("https, on the internet", describeServerAddress("https://ollama.example.com"))
    assertEquals("http, on the internet", describeServerAddress("http://172.32.0.1"))
    val tunnel = describeServerAddress("https://secret-name.trycloudflare.com/v1")
    assertFalse(tunnel, tunnel.contains("secret"))
  }

  @Test
  fun aReportIsLabelledLines() {
    assertEquals("Yoru\nVersion: 1\nServer: -", debugReport("Yoru", listOf("Version" to "1", "Server" to " ")))
  }
}
