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

import org.json.JSONArray
import org.json.JSONObject

/**
 * Immich: the photo library the user runs themselves, and everything about how to talk to it.
 *
 * Yoru can already find a photo on the phone - `find_photo` searches what the camera took, by
 * meaning, with the embedder that is already there. What it cannot do is reach the other
 * fifteen years. A self-hosted Immich holds the lot, has already indexed it with CLIP, and
 * answers a question like "the boat in Greece" in milliseconds on a machine that can afford
 * to. The phone's job is to ask.
 *
 * Authentication is an API key in a header, which the user makes in Immich itself (Account
 * Settings, API Keys). No OAuth, no client registration, no account with anybody: their server,
 * their key. It is also the reason this can work at all on a home network, where no redirect
 * from a cloud sign-in page could ever reach.
 *
 * The wire format lives here, pure, so it is tested without a server. Two decisions worth
 * stating:
 *
 * The search body carries the query and a count and nothing else. Immich's own API has grown
 * a dozen filters, several of them marked deprecated in the current spec, and some versions
 * reject a body with a field they do not know. A minimal body is the one that works against
 * the version somebody actually has on their NAS.
 *
 * What comes back is turned into a few lines of plain text rather than handed over as JSON. A
 * small model given a list of UUIDs, checksums and EXIF blocks will quote one of them at the
 * user; given "Boat at sunset.jpg, 3 August 2019, Naxos" it will say where the boat was.
 */
object Immich {

  /** How many results a search asks for: enough to choose from, few enough to read out. */
  const val DEFAULT_LIMIT = 12

  /** The header Immich reads an API key from. */
  const val KEY_HEADER = "x-api-key"

  /**
   * The server address with its trailing slash gone, or null if it is not an http(s) address.
   *
   * A URL that already ends in `/api` is accepted and trimmed, because that is what the user
   * is looking at when they copy the address out of Immich's own API key page, and
   * `/api/api/search/smart` is a 404 nobody should have to work out for themselves.
   */
  fun baseOf(url: String): String? {
    var trimmed = url.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
    if (trimmed.substringAfter("://").let { it.isBlank() || it.startsWith("/") }) return null
    if (trimmed.endsWith("/api")) trimmed = trimmed.dropLast(4).trimEnd('/')
    return trimmed.ifEmpty { null }
  }

  /** Whether there is enough to ask anything: an address and a key. Immich requires both. */
  fun configured(url: String, key: String): Boolean = baseOf(url) != null && key.isNotBlank()

  fun headers(key: String): Map<String, String> =
    mapOf("Content-Type" to "application/json", "Accept" to "application/json", KEY_HEADER to key.trim())

  fun pingUrl(base: String): String = "$base/api/server/ping"

  fun searchUrl(base: String): String = "$base/api/search/smart"

  fun albumsUrl(base: String): String = "$base/api/albums"

  /** A picture small enough to show in an answer. `preview` is the middle size Immich keeps. */
  fun thumbnailUrl(base: String, id: String): String = "$base/api/assets/$id/thumbnail?size=preview"

  /** Where the photo is in Immich's own web app, so an answer can offer to open it. */
  fun pageUrl(base: String, id: String): String = "$base/photos/$id"

  fun searchBody(query: String, size: Int = DEFAULT_LIMIT): String =
    JSONObject().put("query", query.trim()).put("size", size.coerceIn(1, 100)).toString()

  /** Whether the server answered the ping as Immich does. Anything else is not an Immich. */
  fun pinged(body: String): Boolean =
    runCatching { JSONObject(body).optString("res") == "pong" }.getOrDefault(false)

  /** One photo, as much of it as is worth saying out loud. */
  data class Photo(
    val id: String,
    val name: String,
    /** The local date it was taken, as `2019-08-03`, or empty. */
    val day: String,
    /** Where, if the server knows and was asked: `Naxos, Greece`. */
    val place: String,
    /** Who is in it, if Immich has recognised anybody. */
    val people: List<String>,
    val video: Boolean,
    val description: String,
  )

  /**
   * The photos in a search answer.
   *
   * Every field but the id is optional on purpose: `exifInfo` and `people` are not returned by
   * every version or every query, and a reader that insisted on them would return nothing at
   * all against a server that is working perfectly well.
   */
  fun photosFrom(body: String): List<Photo> =
    runCatching {
        val items = JSONObject(body).optJSONObject("assets")?.optJSONArray("items") ?: JSONArray()
        (0 until items.length()).mapNotNull { i ->
          val asset = items.optJSONObject(i) ?: return@mapNotNull null
          val id = asset.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val exif = asset.optJSONObject("exifInfo")
          val at = asset.optString("localDateTime").ifBlank { asset.optString("fileCreatedAt") }
          val faces = asset.optJSONArray("people")
          Photo(
            id = id,
            name = asset.optString("originalFileName"),
            day = at.take(10),
            place =
              listOfNotNull(
                  exif?.optString("city")?.takeIf { it.isNotBlank() && it != "null" },
                  exif?.optString("country")?.takeIf { it.isNotBlank() && it != "null" },
                )
                .joinToString(", "),
            people =
              (0 until (faces?.length() ?: 0)).mapNotNull {
                faces?.optJSONObject(it)?.optString("name")?.takeIf { name -> name.isNotBlank() }
              },
            video = asset.optString("type").equals("VIDEO", ignoreCase = true),
            description = exif?.optString("description")?.takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
          )
        }
      }
      .getOrDefault(emptyList())

  /** One album, as the list of them needs it. */
  data class Album(val name: String, val photos: Int, val from: String, val to: String)

  fun albumsFrom(body: String): List<Album> =
    runCatching {
        val array = JSONArray(body)
        (0 until array.length()).mapNotNull { i ->
          val album = array.optJSONObject(i) ?: return@mapNotNull null
          val name = album.optString("albumName").takeIf { it.isNotBlank() } ?: return@mapNotNull null
          Album(
            name = name,
            photos = album.optInt("assetCount"),
            from = album.optString("startDate").take(10),
            to = album.optString("endDate").take(10),
          )
        }
      }
      .getOrDefault(emptyList())

  /** The photos as a few lines a model can answer from, newest first as Immich returns them. */
  fun describePhotos(photos: List<Photo>): String =
    photos.joinToString("\n") { photo ->
      buildString {
        append(if (photo.video) "Video" else "Photo")
        append(": ")
        append(photo.name.ifBlank { photo.id })
        if (photo.day.isNotBlank()) append(", ").append(photo.day)
        if (photo.place.isNotBlank()) append(", ").append(photo.place)
        if (photo.people.isNotEmpty()) append(", with ").append(photo.people.joinToString(", "))
        if (photo.description.isNotBlank()) append(" - ").append(photo.description)
      }
    }

  /** The albums as lines, largest first: which album something is in is usually the question. */
  fun describeAlbums(albums: List<Album>): String =
    albums
      .sortedByDescending { it.photos }
      .joinToString("\n") { album ->
        buildString {
          append(album.name)
          append(": ")
          append(album.photos)
          append(if (album.photos == 1) " photo" else " photos")
          if (album.from.isNotBlank()) {
            append(", ").append(album.from)
            if (album.to.isNotBlank() && album.to != album.from) append(" to ").append(album.to)
          }
        }
      }
}
