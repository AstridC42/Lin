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

/**
 * Telling "you are not signed in" apart from "the server is down".
 *
 * A server behind Cloudflare Access, or any other login proxy, does not answer an MCP request
 * with an MCP error. It answers with a web page - the sign-in page - or redirects to one. Yoru
 * asked for JSON and got HTML, and every message it could honestly produce from that is some
 * version of "the server answered 403", which is exactly what a firewall, a wrong path and a
 * dead container all look like too.
 *
 * That matters more here than it sounds, because the fix for each of those is different and
 * the person reading the message has to pick one. A sign-in page is the only one of them they
 * can do something about in the next minute, and it is the only one that is invisible from the
 * outside: the URL is right, the server is up, and it still does not work.
 *
 * Yoru cannot complete an interactive sign-in. There is no browser behind this and no cookie
 * jar, so a login page is a dead end rather than a step - which is why the message says what
 * to do instead of asking the person to sign in.
 */

/**
 * A sentence to show when [body] is a sign-in page rather than an MCP answer, or null.
 *
 * [contentType] is the response's own, when there is one; the body is checked either way,
 * because a proxy serving an error page does not always label it.
 */
fun looksLikeSignIn(status: Int, contentType: String?, body: String): String? {
  val lower = body.take(LOOK_AT).lowercase()
  val isHtml =
    contentType?.contains("text/html", ignoreCase = true) == true ||
      lower.trimStart().startsWith("<!doctype html") ||
      lower.trimStart().startsWith("<html") ||
      lower.contains("<title")
  if (!isHtml && status !in REDIRECTS) return null

  val access = ACCESS_MARKERS.any { lower.contains(it) }
  return when {
    access ->
      "that address is behind Cloudflare Access, which sent a sign-in page instead of an " +
        "answer. Yoru has no browser to sign in with, so it needs a service token: add " +
        "CF-Access-Client-Id and CF-Access-Client-Secret as two header lines on this server."
    isHtml ->
      "that address answered with a web page rather than MCP, which usually means a login " +
        "sits in front of it or the path is wrong. Yoru cannot sign in through a page; it " +
        "needs an address that answers JSON, with any token as a header line."
    else ->
      "that address redirected somewhere else ($status), which usually means a login sits in " +
        "front of it. Yoru does not follow a sign-in; it needs a token as a header line."
  }
}

/**
 * How much of the body to look at.
 *
 * A sign-in page says so in its first few hundred bytes, and reading the whole of whatever a
 * misconfigured proxy returns - which could be megabytes - to produce one sentence is not a
 * trade worth making on a phone.
 */
private const val LOOK_AT = 4096

private val REDIRECTS = setOf(301, 302, 303, 307, 308)

private val ACCESS_MARKERS =
  listOf("cloudflareaccess.com", "/cdn-cgi/access/", "cf-access", "cloudflare access")
