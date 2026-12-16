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

package com.lin.agent.web

import com.lin.agent.core.apps.Nextcloud
import com.lin.agent.core.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Yoru's side of the user's Nextcloud: their files and their notes.
 *
 * Thin, like the other two: the flow, the paths and the formats are [Nextcloud], tested without
 * a server. Three decisions live here rather than there, because they are about behaviour:
 *
 * Saving a file never replaces one. The PUT carries `If-None-Match: *`, so a server that
 * already has something at that path refuses it and says so, and the refusal is passed on
 * instead of being retried. Yoru writing over somebody's file because a model guessed a name
 * that was already taken is not a fault that can be apologised for afterwards.
 *
 * Adding to a note appends. The note is read, the new text is put on the end, and the result is
 * written back - the same rule as Yoru's own notes, where nothing it writes removes anything the
 * user wrote.
 *
 * A file is read as text or not at all, and only up to a point. The phone has no business
 * pulling a two-gigabyte video into memory because somebody asked what was in a folder.
 */
@Singleton
class NextcloudClient @Inject constructor(private val settings: SettingsRepository) {

  sealed interface Result<out T> {
    data class Ok<T>(val value: T) : Result<T>

    /** Nobody has signed in. The tools say so and carry on; this is not an error. */
    data object NotSet : Result<Nothing>

    data class Failed(val why: String) : Result<Nothing>
  }

  private data class Account(val base: String, val user: String, val password: String)

  private suspend fun account(): Account? {
    val url = runCatching { settings.nextcloudUrl.first() }.getOrDefault("")
    val user = runCatching { settings.nextcloudUser.first() }.getOrDefault("")
    val password = runCatching { settings.nextcloudPassword.first() }.getOrDefault("")
    if (!Nextcloud.configured(url, user, password)) return null
    return Account(Nextcloud.baseOf(url) ?: return null, user, password)
  }

  suspend fun configured(): Boolean = account() != null

  /** Who is signed in, for the settings screen. Empty when nobody is. */
  suspend fun signedInAs(): String = account()?.user.orEmpty()

  // --- Signing in ----------------------------------------------------------------------

  /** Starts Login Flow v2 against [url] as typed, before anything is saved. */
  suspend fun startLogin(url: String): Result<Nextcloud.Login> {
    val base = Nextcloud.baseOf(url) ?: return Result.Failed("That is not a web address.")
    val reply = request("POST", Nextcloud.startLoginUrl(base), mapOf("Accept" to "application/json"), "")
    if (!reply.ok) return Result.Failed(reason(reply))
    val login = Nextcloud.loginFrom(reply.body)
      ?: return Result.Failed("That address answered, but not as a Nextcloud does.")
    return Result.Ok(login)
  }

  /** What one poll found. [Waiting] is the ordinary answer until the person has finished. */
  sealed interface Polled {
    data object Waiting : Polled

    data class Signed(val account: Nextcloud.Account) : Polled

    data class Failed(val why: String) : Polled
  }

  suspend fun poll(login: Nextcloud.Login): Polled {
    val reply = request("POST", login.pollUrl, Nextcloud.POLL_HEADERS, Nextcloud.pollBody(login.token))
    // 404 for as long as nobody has granted it, which is most of the time this is called.
    if (reply.status == 404) return Polled.Waiting
    if (!reply.ok) return Polled.Failed(reason(reply))
    val account = Nextcloud.accountFrom(reply.body) ?: return Polled.Failed("The server sent no app password.")
    // The name somebody signs in with is not always the name their files live under.
    val real = whoami(account)
    return Polled.Signed(if (real.isBlank()) account else account.copy(user = real))
  }

  private suspend fun whoami(account: Nextcloud.Account): String {
    val base = Nextcloud.baseOf(account.server) ?: return ""
    val reply = request("GET", Nextcloud.whoamiUrl(base), Nextcloud.headers(account.user, account.password))
    return if (reply.ok) Nextcloud.userIdFrom(reply.body) else ""
  }

  /**
   * Gives this device's app password back to the server.
   *
   * The settings are cleared whatever the server says. An app password that could not be
   * destroyed is a thing for the user to revoke from the web; keeping it on the phone to try
   * again later would be keeping a credential nobody wants.
   */
  suspend fun signOut() {
    account()?.let { at ->
      runCatching { request("DELETE", Nextcloud.signOutUrl(at.base), Nextcloud.headers(at.user, at.password)) }
    }
    settings.setNextcloudPassword("")
    settings.setNextcloudUser("")
  }

  /** Whether the saved account still works, in a sentence for the settings screen. */
  suspend fun check(): Result<String> {
    val at = account() ?: return Result.NotSet
    val reply = request("GET", Nextcloud.whoamiUrl(at.base), Nextcloud.headers(at.user, at.password))
    if (!reply.ok) return Result.Failed(reason(reply))
    val who = Nextcloud.userIdFrom(reply.body)
    return Result.Ok(if (who.isBlank()) "Connected." else "Signed in as $who.")
  }

  // --- Files ---------------------------------------------------------------------------

  suspend fun findFiles(term: String): Result<List<Nextcloud.Found>> {
    val at = account() ?: return Result.NotSet
    val reply =
      request("GET", Nextcloud.searchFilesUrl(at.base, term), Nextcloud.headers(at.user, at.password))
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Nextcloud.foundFrom(reply.body))
  }

  suspend fun readFile(path: String): Result<String> {
    val at = account() ?: return Result.NotSet
    val reply =
      request("GET", Nextcloud.filesUrl(at.base, at.user, path), Nextcloud.headers(at.user, at.password))
    if (reply.status == 404) return Result.Failed("There is no file at \"$path\".")
    if (!reply.ok) return Result.Failed(reason(reply))
    if (reply.body.length > MOST_TEXT) return Result.Ok(reply.body.take(MOST_TEXT) + "\n[...]")
    return Result.Ok(reply.body)
  }

  /** Writes a new file. Refuses rather than replaces when something is already there. */
  suspend fun saveFile(path: String, text: String): Result<String> {
    val at = account() ?: return Result.NotSet
    val reply =
      request(
        "PUT",
        Nextcloud.filesUrl(at.base, at.user, path),
        Nextcloud.headers(at.user, at.password) +
          mapOf("Content-Type" to "text/plain; charset=utf-8", "If-None-Match" to "*"),
        text,
      )
    if (reply.status == 412) return Result.Failed("There is already a file at \"$path\". Choose another name.")
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(path.trim().trim('/'))
  }

  // --- Notes -----------------------------------------------------------------------------

  /** Every note, titles only: the content of a few hundred notes is not worth a phone's memory. */
  suspend fun noteTitles(): Result<List<Nextcloud.Note>> {
    val at = account() ?: return Result.NotSet
    val reply = request("GET", Nextcloud.noteTitlesUrl(at.base), Nextcloud.headers(at.user, at.password))
    if (reply.status == 404) return Result.Failed(NO_NOTES_APP)
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Nextcloud.notesFrom(reply.body))
  }

  /** Every note with its content, for searching in it. */
  suspend fun notes(): Result<List<Nextcloud.Note>> {
    val at = account() ?: return Result.NotSet
    val reply = request("GET", Nextcloud.notesUrl(at.base), Nextcloud.headers(at.user, at.password))
    if (reply.status == 404) return Result.Failed(NO_NOTES_APP)
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Nextcloud.notesFrom(reply.body))
  }

  suspend fun note(id: Long): Result<Nextcloud.Note> {
    val at = account() ?: return Result.NotSet
    val reply = request("GET", Nextcloud.noteUrl(at.base, id), Nextcloud.headers(at.user, at.password))
    if (reply.status == 404) return Result.Failed("There is no note #$id.")
    if (!reply.ok) return Result.Failed(reason(reply))
    return Nextcloud.noteFrom(reply.body)?.let { Result.Ok(it) }
      ?: Result.Failed("The server sent back something that was not a note.")
  }

  suspend fun createNote(title: String, content: String, category: String): Result<Nextcloud.Note> {
    val at = account() ?: return Result.NotSet
    val reply =
      request(
        "POST",
        Nextcloud.notesUrl(at.base),
        Nextcloud.headers(at.user, at.password) + mapOf("Content-Type" to "application/json"),
        Nextcloud.noteBody(title, content, category),
      )
    if (reply.status == 404) return Result.Failed(NO_NOTES_APP)
    if (!reply.ok) return Result.Failed(reason(reply))
    return Nextcloud.noteFrom(reply.body)?.let { Result.Ok(it) }
      ?: Result.Failed("The note may not have been saved: the server sent back something else.")
  }

  /** Adds to the end of a note, leaving what is already in it alone. */
  suspend fun appendToNote(id: Long, text: String): Result<Nextcloud.Note> {
    val at = account() ?: return Result.NotSet
    val existing = when (val got = note(id)) {
      is Result.Ok -> got.value
      is Result.Failed -> return got
      Result.NotSet -> return Result.NotSet
    }
    val together = if (existing.content.isBlank()) text else existing.content.trimEnd() + "\n" + text
    val reply =
      request(
        "PUT",
        Nextcloud.noteUrl(at.base, id),
        Nextcloud.headers(at.user, at.password) + mapOf("Content-Type" to "application/json"),
        Nextcloud.noteBody(content = together),
      )
    if (!reply.ok) return Result.Failed(reason(reply))
    return Nextcloud.noteFrom(reply.body)?.let { Result.Ok(it) } ?: Result.Ok(existing.copy(content = together))
  }

  private fun reason(reply: Reply): String =
    when {
      reply.status == 0 -> "The cloud could not be reached: ${reply.body.take(120)}"
      reply.status == 401 -> "The cloud refused the sign-in. It may have been revoked; sign in again."
      reply.status == 403 -> "The cloud refused that (403)."
      reply.status == 423 -> "That file is locked on the server just now. Try again in a moment."
      reply.status == 507 -> "There is no room left in the cloud account."
      else -> "The cloud answered ${reply.status}."
    }

  private companion object {
    /** Enough of a file to answer from; a whole book is not an answer. */
    const val MOST_TEXT = 40_000

    const val NO_NOTES_APP =
      "The Notes app is not enabled on that Nextcloud. The user can turn it on in their apps list."
  }
}
