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

package com.lin.agent.model

import android.content.Context
import com.lin.agent.core.apps.Immich
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.web.ImmichClient
import java.io.File

/**
 * The user's own photo library, which is not the one on the phone.
 *
 * `find_photo` searches what this phone took, with the embedder that is already on it. These
 * search everything they have ever uploaded to their own Immich, which on most phones is a
 * decade more than the camera roll, and let it answer "the boat in Greece" with the boat.
 */
class SearchLibraryTool(private val immich: ImmichClient, private val context: Context) : AgentTool {

  override val name = "search_photo_library"

  override val description =
    "Search the user's whole photo library - their Immich server, not just this phone - by what " +
      "is in the picture: \"boat in greece\", \"my passport\", \"the dog in the snow\"."

  override val parameters =
    listOf(
      ToolParameter("query", ParamType.STRING, "What to look for, in plain words.", required = true),
      ToolParameter("count", ParamType.INTEGER, "How many to find. Up to 30; 12 by default.", required = false),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "search_photo_library is for photographs the user has in their library, however old. " +
      "find_photo is only what this phone took. The pictures it finds are put on the screen " +
      "for the user, so say which one you mean rather than describing all of them."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val query = (arguments["query"] as? String).orEmpty().trim()
    if (query.isBlank()) return ToolResult.Failed("Say what to look for.")
    val count = (arguments["count"] as? Number)?.toInt() ?: Immich.DEFAULT_LIMIT
    val photos =
      when (val found = immich.search(query, count.coerceIn(1, 30))) {
        is ImmichClient.Result.Ok -> found.value
        ImmichClient.Result.NotSet -> return ToolResult.Failed(NOT_SET)
        is ImmichClient.Result.Failed -> return ToolResult.Failed(found.why)
      }
    if (photos.isEmpty()) return ToolResult.Ok("Nothing in the library matches \"$query\".")
    return ToolResult.Ok(
      text = "${photos.size} in the library, already on the user's screen:\n" + Immich.describePhotos(photos),
      shows = thumbnails(photos.take(SHOWN)),
    )
  }

  /**
   * The previews, written into the cache so the screen can show them.
   *
   * They cannot be shown straight from the server: every request needs the API key in a header,
   * and an image on screen is fetched by the image loader, which knows nothing about keys. So
   * they are fetched here, once, and shown from a file.
   *
   * Named after the photo rather than the moment, so asking the same thing twice costs one
   * fetch; the folder is pruned to [KEEP] so a year of searches cannot fill the phone.
   */
  private suspend fun thumbnails(photos: List<Immich.Photo>): List<String> {
    val folder = File(context.cacheDir, "library").apply { mkdirs() }
    prune(folder)
    return photos.mapNotNull { photo ->
      val file = File(folder, "${photo.id}.jpg")
      if (!file.exists()) {
        val bytes = immich.thumbnail(photo.id) ?: return@mapNotNull null
        if (runCatching { file.writeBytes(bytes) }.isFailure) return@mapNotNull null
      }
      "file://${file.absolutePath}"
    }
  }

  private fun prune(folder: File) {
    runCatching {
      val files = folder.listFiles()?.sortedByDescending { it.lastModified() } ?: return
      files.drop(KEEP).forEach { it.delete() }
    }
  }

  private companion object {
    /** How many to put on screen: enough to recognise one at a glance. */
    const val SHOWN = 6

    /** How many previews to keep in the cache between searches. */
    const val KEEP = 60

    const val NOT_SET =
      "The user's photo library is not connected. Tell them to add their Immich address and API " +
        "key in Settings, under Connections."
  }
}

/** Which albums there are, which is often the answer to "where are the photos from Greece". */
class PhotoAlbumsTool(private val immich: ImmichClient) : AgentTool {

  override val name = "photo_albums"

  override val description = "The albums in the user's photo library, with how many photos each holds."

  override val parameters = emptyList<ToolParameter>()

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance = "photo_albums lists albums. To find a particular picture use search_photo_library."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult =
    when (val albums = immich.albums()) {
      is ImmichClient.Result.Ok ->
        if (albums.value.isEmpty()) ToolResult.Ok("There are no albums in the library.")
        else ToolResult.Ok(Immich.describeAlbums(albums.value))
      ImmichClient.Result.NotSet ->
        ToolResult.Failed(
          "The user's photo library is not connected. Tell them to add their Immich address and " +
            "API key in Settings, under Connections."
        )
      is ImmichClient.Result.Failed -> ToolResult.Failed(albums.why)
    }
}
