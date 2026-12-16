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

import java.net.URI

/**
 * What kind of address the server is at, without saying which. A debug report is something a
 * person pastes into a message to a stranger, and a tunnel's hostname or a home IP address is
 * theirs to keep: "https, on the internet" and "http, on the home network" are what a person
 * helping needs.
 */
fun describeServerAddress(typed: String): String {
  val text = typed.trim()
  if (text.isEmpty()) return "not set"
  val uri = runCatching { URI(if ("://" in text) text else "http://$text") }.getOrNull() ?: return "set, unreadable"
  val host = uri.host?.lowercase() ?: return "set, unreadable"
  val local =
    host == "localhost" ||
      host.endsWith(".local") ||
      Regex("^(10\\.|192\\.168\\.|127\\.|169\\.254\\.|172\\.(1[6-9]|2\\d|3[01])\\.)").containsMatchIn(host) ||
      !host.contains('.')
  return "${uri.scheme ?: "http"}, " + if (local) "on the home network" else "on the internet"
}

/** A report as "Label: value" lines under a heading. Blank values are written as "-". */
fun debugReport(title: String, lines: List<Pair<String, String>>): String =
  buildString {
    append(title).append('\n')
    lines.forEach { (label, value) -> append(label).append(": ").append(value.ifBlank { "-" }).append('\n') }
  }.trimEnd()
