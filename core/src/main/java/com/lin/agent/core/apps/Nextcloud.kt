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

package com.lin.agent.core.apps

import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * Nextcloud: the user's own cloud - their files, and the notes they keep in it.
 *
 * Signing in is the part worth reading. Nextcloud has a flow built for exactly this situation
 * and it asks nobody's permission to use it: the app POSTs to `/index.php/login/v2`, gets back
 * a URL and a polling token, opens that URL in the phone's own browser, and polls until the
 * user has signed in - two-factor, hardware key, single sign-on and all, because it is their
 * normal browser doing it. What comes back is an app password scoped to this one device, which
 * they can revoke from the web without touching their real password. There is no client to
 * register, no key to paste, no secret in the app, and nothing to maintain.
 *
 * After that every request is Basic authentication with the login name and that app password:
 * WebDAV for files, the Notes app's own JSON API for notes.
 *
 * Everything here is pure, so the flow, the paths and every response format are tested without
 * a server.
 */
object Nextcloud {

  /** The server address with its trailing slash gone, or null if it is not an http(s) address. */
  fun baseOf(url: String): String? {
    val trimmed = url.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
    if (trimmed.substringAfter("://").let { it.isBlank() || it.startsWith("/") }) return null
    return trimmed
  }

  /** Whether there is a signed-in account to use. The app password is what signing in gives. */
  fun configured(url: String, user: String, password: String): Boolean =
    baseOf(url) != null && user.isNotBlank() && password.isNotBlank()

  fun basic(user: String, password: String): String =
    "Basic " + Base64.getEncoder().encodeToString("${user.trim()}:$password".toByteArray(Charsets.UTF_8))

  /**
   * Headers for everything but the login flow.
   *
   * `OCS-APIRequest` is what tells Nextcloud this is a client rather than a browser: without
   * it the OCS endpoints answer with a redirect to the login page, which reads as a mysterious
   * HTML response instead of an error.
   */
  fun headers(user: String, password: String): Map<String, String> =
    mapOf(
      "Authorization" to basic(user, password),
      "OCS-APIRequest" to "true",
      "Accept" to "application/json",
    )

  // --- Signing in: Login Flow v2 -------------------------------------------------------

  fun startLoginUrl(base: String): String = "$base/index.php/login/v2"

  /** What the server hands back: a page for the person, and somewhere for the app to wait. */
  data class Login(val page: String, val pollUrl: String, val token: String)

  fun loginFrom(body: String): Login? =
    runCatching {
        val json = JSONObject(body)
        val poll = json.getJSONObject("poll")
        Login(json.getString("login"), poll.getString("endpoint"), poll.getString("token"))
          .takeIf { it.page.isNotBlank() && it.pollUrl.isNotBlank() && it.token.isNotBlank() }
      }
      .getOrNull()

  /** The poll is a form post, not JSON. Sent as often as the app likes for twenty minutes. */
  fun pollBody(token: String): String = "token=" + java.net.URLEncoder.encode(token, "UTF-8")

  val POLL_HEADERS = mapOf("Content-Type" to "application/x-www-form-urlencoded")

  /** An account, once the person has granted it. The password is this device's alone. */
  data class Account(val server: String, val user: String, val password: String)

  fun accountFrom(body: String): Account? =
    runCatching {
        val json = JSONObject(body)
        Account(json.getString("server").trimEnd('/'), json.getString("loginName"), json.getString("appPassword"))
          .takeIf { it.user.isNotBlank() && it.password.isNotBlank() }
      }
      .getOrNull()

  /**
   * Where to ask who this is.
   *
   * Needed because the name somebody signs in with is not always the name their files live
   * under - an address can be a login name, and the WebDAV path never is. Nextcloud's own
   * documentation says to ask, so this asks.
   */
  fun whoamiUrl(base: String): String = "$base/ocs/v2.php/cloud/user?format=json"

  fun userIdFrom(body: String): String =
    runCatching { JSONObject(body).getJSONObject("ocs").getJSONObject("data").optString("id") }
      .getOrDefault("")

  /** Signing out: the app password destroys itself, so nothing is left behind on the server. */
  fun signOutUrl(base: String): String = "$base/ocs/v2.php/core/apppassword"

  // --- Files ---------------------------------------------------------------------------

  /**
   * A path inside the user's files, percent-encoded one segment at a time.
   *
   * Segment at a time, because `/` has to survive and a space has to not: `URLEncoder` would
   * turn the whole path into one escaped lump with plus signs for spaces, which WebDAV reads
   * as a file whose name contains a plus.
   */
  fun encodePath(path: String): String =
    path.trim().trim('/').split('/').filter { it.isNotEmpty() }.joinToString("/") { segment ->
      segment.map { character ->
          when {
            character.isLetterOrDigit() && character.code < 128 -> character.toString()
            character in "-_.~" -> character.toString()
            else ->
              character.toString().toByteArray(Charsets.UTF_8).joinToString("") { byte ->
                "%%%02X".format(byte.toInt() and 0xFF)
              }
          }
        }
        .joinToString("")
    }

  fun filesUrl(base: String, user: String, path: String = ""): String {
    val encoded = encodePath(path)
    return "$base/remote.php/dav/files/${encodePath(user)}" + if (encoded.isEmpty()) "/" else "/$encoded"
  }

  /**
   * Finding a file: the unified search, not a WebDAV listing.
   *
   * There is a reason, and it is not preference. Walking folders needs `PROPFIND`, and Android's
   * `HttpURLConnection` - which is what every request in this app goes through - refuses any
   * method outside its own list, PROPFIND included. Getting one sent would mean shipping a
   * second HTTP stack for one call.
   *
   * It also happens to be the better question. Somebody asking their assistant for the tax
   * return wants the tax return, not to be read the contents of four folders on the way to it.
   * Nextcloud's own search does that in one request, over every file the user has, and reading
   * the file afterwards is a plain GET, which Android is perfectly willing to send.
   *
   * Needs Nextcloud 20 or newer, which is every version still receiving security fixes.
   */
  fun searchFilesUrl(base: String, term: String): String =
    "$base/ocs/v2.php/search/providers/files/search?format=json&term=" +
      java.net.URLEncoder.encode(term.trim(), "UTF-8")

  /** A file the search found: what it is called, and where it is. */
  data class Found(val name: String, val path: String)

  fun foundFrom(body: String): List<Found> =
    runCatching {
        val entries =
          JSONObject(body).getJSONObject("ocs").getJSONObject("data").optJSONArray("entries") ?: JSONArray()
        (0 until entries.length()).mapNotNull { i ->
          val entry = entries.optJSONObject(i) ?: return@mapNotNull null
          val name = entry.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
          // `subline` is the path, which is what everything afterwards needs; a result without
          // one cannot be read or linked to, so it is no use pretending it was found.
          val path = entry.optString("subline").trim().trim('/').takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
          Found(name, path)
        }
      }
      .getOrDefault(emptyList())

  /** The results as lines: the name, and the folder it is in where that is not the top. */
  fun describeFound(found: List<Found>): String =
    found.joinToString("\n") { file ->
      val folder = file.path.substringBeforeLast('/', "")
      if (folder.isEmpty() || folder == file.name) file.name else "${file.name}  (in $folder)"
    }

  fun size(bytes: Long): String =
    when {
      bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
      bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
      bytes >= 1_000 -> "${bytes / 1_000} kB"
      else -> "$bytes bytes"
    }

  /** Whether this is worth reading as text at all, from the name and what the server called it. */
  fun readableAsText(name: String, type: String): Boolean =
    type.startsWith("text/") ||
      type in setOf("application/json", "application/xml", "application/x-yaml", "application/yaml") ||
      name.substringAfterLast('.', "").lowercase() in
        setOf("txt", "md", "markdown", "json", "csv", "log", "yml", "yaml", "xml", "ini", "conf", "kt", "py", "js", "ts", "html", "css", "sh")

  // --- Notes ---------------------------------------------------------------------------

  fun notesUrl(base: String): String = "$base/index.php/apps/notes/api/v1/notes"

  fun noteUrl(base: String, id: Long): String = "${notesUrl(base)}/$id"

  /** Titles and categories only, for the list: the content of every note is megabytes. */
  fun noteTitlesUrl(base: String): String = "${notesUrl(base)}?exclude=content"

  data class Note(
    val id: Long,
    val title: String,
    val category: String,
    /** Unix seconds, as the Notes API gives it. */
    val modified: Long,
    val content: String,
  )

  fun notesFrom(body: String): List<Note> =
    runCatching {
        val array = JSONArray(body)
        (0 until array.length()).mapNotNull { i ->
          val note = array.optJSONObject(i) ?: return@mapNotNull null
          val id = note.optLong("id", -1L)
          if (id < 0) return@mapNotNull null
          Note(
            id = id,
            title = note.optString("title"),
            category = note.optString("category"),
            modified = note.optLong("modified"),
            content = note.optString("content"),
          )
        }
      }
      .getOrDefault(emptyList())

  fun noteFrom(body: String): Note? =
    runCatching {
        val note = JSONObject(body)
        Note(
          id = note.optLong("id", -1L),
          title = note.optString("title"),
          category = note.optString("category"),
          modified = note.optLong("modified"),
          content = note.optString("content"),
        )
      }
      .getOrNull()
      ?.takeIf { it.id >= 0 }

  /** A new note, or a changed one. Only the fields being set, so nothing else is overwritten. */
  fun noteBody(title: String = "", content: String = "", category: String = ""): String =
    JSONObject()
      .apply {
        if (title.isNotBlank()) put("title", title.trim())
        if (content.isNotEmpty()) put("content", content)
        if (category.isNotBlank()) put("category", category.trim())
      }
      .toString()

  /** Notes whose title, category or content holds every word of [query]. */
  fun matching(notes: List<Note>, query: String): List<Note> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return notes
    return notes.filter { note ->
      val haystack = "${note.title} ${note.category} ${note.content}".lowercase()
      words.all { haystack.contains(it) }
    }
  }

  /** The notes as lines: the title, where it is kept, and nothing else until one is asked for. */
  fun describeNotes(notes: List<Note>): String =
    notes.joinToString("\n") { note ->
      buildString {
        append(note.title.ifBlank { "(untitled)" })
        if (note.category.isNotBlank()) append("  [").append(note.category).append("]")
        append("  #").append(note.id)
      }
    }
}
