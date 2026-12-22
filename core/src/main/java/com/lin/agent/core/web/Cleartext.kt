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

import java.util.Locale

/**
 * Whether an address sends what it carries in the clear, to somewhere outside the house.
 *
 * Yoru talks to addresses the user types in: a model server, a Qdrant, an Immich, a Nextcloud,
 * an MCP server. Several of those are given a key or a token to carry with every request, and
 * `http://` carries it as text that anybody on the way can read.
 *
 * The app does not refuse these addresses, and should not: a model server on a home network is
 * `http://192.168.1.40:11434` and always will be, because nobody issues a certificate to a
 * machine in a cupboard. What it should do is say which of the two is happening, on the screen
 * where the address is typed, rather than leaving somebody to notice that the Immich they
 * reached over mobile data has been handing their password to the network since March.
 *
 * So: cleartext to the machine in the cupboard is ordinary and silent. Cleartext to the
 * internet is worth a line of warning.
 */
fun inTheClear(url: String): Boolean {
  val address = url.trim()
  if (!address.startsWith("http://", ignoreCase = true)) return false
  val host = hostOf(address) ?: return false
  return !onThisNetwork(host)
}

/**
 * The host part of an address, lowercased, or null if there is not one.
 *
 * Written by hand rather than with `URI`, which throws on the half-typed addresses a settings
 * field is full of and would have every caller wrap it. Takes the userinfo off, because
 * `http://user:password@host` is a host called `host`, and the port, because `:11434` is not
 * part of a name. IPv6 keeps its brackets' contents and loses the brackets.
 */
fun hostOf(url: String): String? {
  val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
  if (afterScheme.isEmpty()) return null
  val authority = afterScheme.takeWhile { it != '/' && it != '?' && it != '#' }
  val withoutUser = authority.substringAfterLast('@')
  if (withoutUser.isBlank()) return null
  val host =
    if (withoutUser.startsWith("[")) withoutUser.substring(1).substringBefore(']')
    else withoutUser.substringBefore(':')
  return host.lowercase(Locale.ROOT).takeIf { it.isNotBlank() }
}

/**
 * Whether a host is somewhere on the user's own network rather than out on the internet.
 *
 * The private address ranges, loopback, link-local, the suffixes a home router hands out, and
 * a name with no dot in it at all - which can only be a machine on the same network, because
 * the internet has no single-label names. Tailscale's own names and its address range count
 * as well: the traffic there is inside a tunnel whatever the scheme says.
 */
fun onThisNetwork(host: String): Boolean {
  val name = host.lowercase(Locale.ROOT).trimEnd('.')
  if (name.isEmpty()) return false
  if (name == "localhost" || name == "::1" || name == "0.0.0.0") return true
  if (LOCAL_SUFFIXES.any { name == it.trimStart('.') || name.endsWith(it) }) return true
  // A name, not an address: no dots means no internet.
  if (!name.contains('.') && !name.contains(':')) return true
  // IPv6 unique-local and link-local.
  if (name.contains(':')) return name.startsWith("fc") || name.startsWith("fd") || name.startsWith("fe80")
  val parts = name.split('.')
  if (parts.size != 4 || parts.any { part -> part.isEmpty() || part.any { !it.isDigit() } }) return false
  val octets = parts.map { it.toIntOrNull() ?: return false }
  if (octets.any { it !in 0..255 }) return false
  val (first, second) = octets
  return when {
    first == 10 -> true
    first == 127 -> true
    first == 192 && second == 168 -> true
    first == 172 && second in 16..31 -> true
    first == 169 && second == 254 -> true
    // The range Tailscale and carrier NAT share. Encrypted either way for the first.
    first == 100 && second in 64..127 -> true
    else -> false
  }
}

/**
 * An address with everything secret taken out of it, for a log line.
 *
 * Scheme, host, port, path. Not the query, because a server that wants its key in the query
 * string is a server whose address is a key, and not the userinfo for the same reason. Logcat
 * is not readable by other apps, but it is readable over a cable, and a token in it outlives
 * the failure it was logged for.
 */
fun withoutSecrets(url: String): String {
  val address = url.trim()
  val scheme = address.substringBefore("://", missingDelimiterValue = "")
  val host = hostOf(address)
  if (host == null) return if (scheme.isEmpty()) "(an address)" else "$scheme://(an address)"
  val authority =
    address.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
      .substringAfterLast('@')
  val port = authority.substringAfterLast(']', missingDelimiterValue = authority).substringAfter(':', "")
  val path = address.substringAfter("://").dropWhile { it != '/' }.takeWhile { it != '?' && it != '#' }
  return buildString {
    if (scheme.isNotEmpty()) append(scheme).append("://")
    // Back in its brackets: an IPv6 address without them is an address with a port in it.
    if (host.contains(':')) append('[').append(host).append(']') else append(host)
    if (port.isNotEmpty() && port.all { it.isDigit() }) append(':').append(port)
    append(path)
  }
}

/** The suffixes a home network hands out, and Tailscale's. */
private val LOCAL_SUFFIXES =
  listOf(".local", ".lan", ".home", ".home.arpa", ".internal", ".localdomain", ".ts.net")
