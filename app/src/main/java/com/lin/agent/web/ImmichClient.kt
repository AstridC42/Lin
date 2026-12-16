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

import com.lin.agent.core.apps.Immich
import com.lin.agent.core.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Yoru's side of the user's Immich.
 *
 * Thin on purpose, like [QdrantClient]: what to send and how to read it back is [Immich],
 * tested without a server, and this is the socket.
 *
 * The one piece of judgement is the thumbnails. A list of filenames is not an answer to "find
 * the photo of the boat", so the pictures themselves are fetched and shown - but they are
 * fetched with the API key in a header, which nothing on the screen can do for itself, so they
 * are written into the cache and shown from there. Only the first few: the point is to let
 * somebody recognise one at a glance, and six thumbnails do that while sixty would cost a
 * second of waiting and a megabyte of cache for photographs nobody looked at.
 */
@Singleton
class ImmichClient @Inject constructor(private val settings: SettingsRepository) {

  sealed interface Result<out T> {
    data class Ok<T>(val value: T) : Result<T>

    /** No server or no key. The tools say so and carry on; this is not an error. */
    data object NotSet : Result<Nothing>

    data class Failed(val why: String) : Result<Nothing>
  }

  private data class Where(val base: String, val key: String)

  suspend fun configured(): Boolean = where() != null

  private suspend fun where(): Where? {
    val url = runCatching { settings.immichUrl.first() }.getOrDefault("")
    val key = runCatching { settings.immichKey.first() }.getOrDefault("")
    if (!Immich.configured(url, key)) return null
    return Where(Immich.baseOf(url) ?: return null, key.trim())
  }

  /** The server address, for building a link to a photo. Empty when nothing is set up. */
  suspend fun address(): String = where()?.base.orEmpty()

  /** Whether the server is there and the key is good, for the settings screen. */
  suspend fun check(): Result<String> {
    val at = where() ?: return Result.NotSet
    val ping = request("GET", Immich.pingUrl(at.base), Immich.headers(at.key))
    if (!ping.ok) return Result.Failed(reason(ping))
    if (!Immich.pinged(ping.body)) return Result.Failed("That address answered, but not as an Immich server does.")
    // The ping needs no key, so the key is checked with something that does.
    val albums = request("GET", Immich.albumsUrl(at.base), Immich.headers(at.key))
    if (!albums.ok) return Result.Failed(reason(albums))
    val count = Immich.albumsFrom(albums.body).size
    return Result.Ok(if (count == 1) "Connected: 1 album." else "Connected: $count albums.")
  }

  suspend fun search(query: String, limit: Int = Immich.DEFAULT_LIMIT): Result<List<Immich.Photo>> {
    val at = where() ?: return Result.NotSet
    val reply =
      request("POST", Immich.searchUrl(at.base), Immich.headers(at.key), Immich.searchBody(query, limit))
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Immich.photosFrom(reply.body))
  }

  suspend fun albums(): Result<List<Immich.Album>> {
    val at = where() ?: return Result.NotSet
    val reply = request("GET", Immich.albumsUrl(at.base), Immich.headers(at.key))
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Immich.albumsFrom(reply.body))
  }

  /** One photo's preview, as bytes. Null when it cannot be fetched; the answer survives that. */
  suspend fun thumbnail(id: String): ByteArray? {
    val at = where() ?: return null
    return bytes(Immich.thumbnailUrl(at.base, id), Immich.headers(at.key))
  }

  /** What to tell the model about a refusal, in words that say what to do about it. */
  private fun reason(reply: Reply): String =
    when {
      reply.status == 0 -> "The photo library could not be reached: ${reply.body.take(120)}"
      reply.status == 401 || reply.status == 403 -> "The photo library refused the API key (${reply.status})."
      reply.status == 404 -> "That address has no Immich API on it (404). Check the server address."
      else -> "The photo library answered ${reply.status}."
    }
}
