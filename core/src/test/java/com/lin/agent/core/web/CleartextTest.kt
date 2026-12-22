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

package com.lin.agent.core.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which addresses send their key where anybody can read it, and what a log line may say. */
class CleartextTest {

  @Test
  fun `https is never in the clear`() {
    assertFalse(inTheClear("https://immich.example.com"))
    assertFalse(inTheClear("HTTPS://immich.example.com"))
  }

  @Test
  fun `http to the internet is`() {
    assertTrue(inTheClear("http://immich.example.com"))
    assertTrue(inTheClear("http://203.0.113.9:2283/api"))
    assertTrue(inTheClear("HTTP://example.com/path?key=secret"))
  }

  @Test
  fun `http to the machine in the cupboard is not worth a warning`() {
    for (address in listOf(
      "http://localhost:11434",
      "http://127.0.0.1:11434",
      "http://10.0.0.5:8080",
      "http://192.168.1.40:11434",
      "http://172.16.3.1",
      "http://172.31.255.254",
      "http://169.254.1.1",
      "http://nas:8080",
      "http://ollama.local:11434",
      "http://truenas.lan/api",
      "http://box.home.arpa",
      "http://[::1]:11434",
      "http://[fd00::1]:8080",
      // Tailscale: a tunnel, whatever the scheme says.
      "http://phone.tail1234.ts.net",
      "http://100.101.102.103:2283",
    )) assertFalse("should be quiet about $address", inTheClear(address))
  }

  @Test
  fun `the ranges next to the private ones are not private`() {
    // 172.15 and 172.32 are outside 172.16-31; 11 and 193 are nobody's home network.
    for (address in listOf("http://172.15.0.1", "http://172.32.0.1", "http://11.0.0.1", "http://193.168.1.1")) {
      assertTrue("should warn about $address", inTheClear(address))
    }
  }

  @Test
  fun `a half-typed address is not a warning`() {
    for (address in listOf("", "   ", "http://", "https://", "ollama", "http:/example.com")) {
      assertFalse("should be quiet about \"$address\"", inTheClear(address))
    }
  }

  @Test
  fun `the host is read without its user or its port`() {
    assertEquals("example.com", hostOf("http://user:password@example.com:8080/x?y=z"))
    assertEquals("::1", hostOf("http://[::1]:11434/api"))
    assertEquals("example.com", hostOf("https://EXAMPLE.com"))
  }

  @Test
  fun `a log line keeps the address and loses the secret`() {
    assertEquals("https://example.com/api", withoutSecrets("https://example.com/api?key=abc123"))
    assertEquals("https://example.com:8443/api", withoutSecrets("https://user:pw@example.com:8443/api"))
    assertEquals("http://[::1]:11434", withoutSecrets("http://[::1]:11434"))
    assertEquals("https://example.com/sse", withoutSecrets("https://example.com/sse#token"))
  }

  @Test
  fun `a log line for something that is not an address says so`() {
    assertEquals("(an address)", withoutSecrets(""))
    assertEquals("http://(an address)", withoutSecrets("http://"))
  }
}
