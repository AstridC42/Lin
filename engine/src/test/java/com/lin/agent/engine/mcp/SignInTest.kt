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

package com.lin.agent.engine.mcp

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInTest {

  @Test
  fun `a Cloudflare Access page names the service token`() {
    val body =
      "<!DOCTYPE html><html><head><title>Sign in</title></head>" +
        "<body><script src=\"https://example.cloudflareaccess.com/cdn-cgi/access/login\"></script></body></html>"
    val said = looksLikeSignIn(403, "text/html; charset=utf-8", body)
    assertTrue(said.orEmpty(), said!!.contains("CF-Access-Client-Id"))
    assertTrue(said, said.contains("Cloudflare Access"))
  }

  @Test
  fun `any other login page is still called a page, not a dead server`() {
    val said = looksLikeSignIn(200, "text/html", "<html><body>Please log in</body></html>")
    assertTrue(said.orEmpty(), said!!.contains("web page"))
  }

  @Test
  fun `a redirect with no body is a redirect`() {
    val said = looksLikeSignIn(302, null, "")
    assertTrue(said.orEmpty(), said!!.contains("redirected"))
  }

  /** The whole point: a real MCP answer, and a real MCP error, must pass straight through. */
  @Test
  fun `json is left alone`() {
    assertNull(looksLikeSignIn(200, "application/json", """{"jsonrpc":"2.0","result":{}}"""))
    assertNull(
      looksLikeSignIn(400, "application/json", """{"jsonrpc":"2.0","error":{"message":"no"}}""")
    )
    assertNull(looksLikeSignIn(503, null, ""))
    assertNull(looksLikeSignIn(404, null, "not found"))
  }

  @Test
  fun `a page served without a content type is still recognised`() {
    val said = looksLikeSignIn(403, null, "   <!doctype html><title>Access</title>")
    assertTrue(said.orEmpty(), said != null)
  }

  @Test
  fun `only the start of a huge body is read`() {
    // A misconfigured proxy can return megabytes; producing one sentence must not walk it all.
    val huge = "<html><title>Sign in</title>" + "x".repeat(2_000_000)
    assertTrue(looksLikeSignIn(403, null, huge) != null)
  }
}
