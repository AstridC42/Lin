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

import android.util.Log
import com.lin.agent.core.knowledge.KnowledgeHit
import com.lin.agent.core.knowledge.Passage
import com.lin.agent.core.knowledge.Qdrant
import com.lin.agent.core.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Yoru's side of the user's Qdrant.
 *
 * Deliberately thin: what to send and how to read the answer is [Qdrant], tested without a
 * server, and this is the socket. The one piece of judgement here is the collection - it is
 * created on first use, sized for whichever embedder is on the phone, because asking somebody
 * to go and create a collection with the right vector size before Yoru will remember anything
 * is a setup step that will be got wrong.
 */
@Singleton
class QdrantClient @Inject constructor(private val settings: SettingsRepository) {

  /** What happened, in the only three shapes a caller cares about. */
  sealed interface Result<out T> {
    data class Ok<T>(val value: T) : Result<T>

    /** Not set up. The tools say so and carry on; this is not an error. */
    data object NotSet : Result<Nothing>

    data class Failed(val why: String) : Result<Nothing>
  }

  private data class Where(val base: String, val key: String, val collection: String)

  suspend fun configured(): Boolean = where() != null

  private suspend fun where(): Where? {
    val url = runCatching { settings.qdrantUrl.first() }.getOrDefault("")
    val collection = runCatching { settings.qdrantCollection.first() }.getOrDefault("")
    if (!Qdrant.configured(url, collection)) return null
    val base = Qdrant.baseOf(url) ?: return null
    return Where(base, runCatching { settings.qdrantKey.first() }.getOrDefault(""), Qdrant.collectionOf(collection))
  }

  /** How many passages are stored, for the settings screen. Null when it cannot be read. */
  suspend fun count(): Result<Long?> {
    val at = where() ?: return Result.NotSet
    val reply = request("GET", Qdrant.collectionUrl(at.base, at.collection), Qdrant.headers(at.key))
    // A collection that is not there yet is not a failure: nothing has been saved into it.
    if (reply.status == 404) return Result.Ok(0)
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Qdrant.countFrom(reply.body))
  }

  /**
   * Writes passages, making the collection first if it is not there.
   *
   * The size of the vectors decides the collection, so the first save is what fixes it. A later
   * save with vectors of a different length - a different embedding model - is refused by
   * Qdrant itself, and that refusal is passed on rather than hidden: silently writing vectors
   * that cannot be compared would make the whole collection quietly useless.
   */
  suspend fun save(points: List<Qdrant.Point>): Result<Int> {
    if (points.isEmpty()) return Result.Ok(0)
    val at = where() ?: return Result.NotSet
    val dimensions = points.first().vector.size
    when (val made = ensureCollection(at, dimensions)) {
      is Result.Failed -> return made
      else -> Unit
    }
    val reply =
      request("PUT", Qdrant.upsertUrl(at.base, at.collection), Qdrant.headers(at.key), Qdrant.upsertBody(points))
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(points.size)
  }

  /** The passages closest to [vector], best first. */
  suspend fun search(vector: FloatArray, limit: Int = Qdrant.DEFAULT_LIMIT): Result<List<KnowledgeHit>> {
    val at = where() ?: return Result.NotSet
    val reply =
      request("POST", Qdrant.searchUrl(at.base, at.collection), Qdrant.headers(at.key), Qdrant.searchBody(vector, limit))
    // Nothing has ever been saved. An empty answer, not a failure to explain.
    if (reply.status == 404) return Result.Ok(emptyList())
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Qdrant.hitsFrom(reply.body))
  }

  /**
   * Makes the collection if it is missing, and says nothing if it is already there.
   *
   * A collection whose vectors are a different size from this phone's embedder is reported
   * rather than written into: the save would fail anyway, and the reason is worth more than
   * Qdrant's own.
   */
  private suspend fun ensureCollection(at: Where, dimensions: Int): Result<Unit> {
    val existing = request("GET", Qdrant.collectionUrl(at.base, at.collection), Qdrant.headers(at.key))
    if (existing.ok) {
      val made = Qdrant.dimensionsFrom(existing.body)
      if (made != null && made != dimensions) {
        return Result.Failed(
          "The collection '${at.collection}' holds vectors of $made numbers and this phone's " +
            "embedding model makes $dimensions. Use a different collection name, or delete that one."
        )
      }
      return Result.Ok(Unit)
    }
    if (existing.status != 404 && existing.status != 0) {
      // Something answered and it was not "no such collection": a key problem, usually.
      return Result.Failed(reason(existing))
    }
    val created =
      request("PUT", Qdrant.collectionUrl(at.base, at.collection), Qdrant.headers(at.key), Qdrant.createBody(dimensions))
    if (!created.ok) {
      Log.w(TAG, "Could not create the collection: ${created.status} ${created.body.take(200)}")
      return Result.Failed(reason(created))
    }
    return Result.Ok(Unit)
  }

  /** What to tell the model about a refusal: Qdrant's own words where it gave any. */
  private fun reason(reply: Reply): String {
    Qdrant.errorFrom(reply.body)?.let { return it }
    if (reply.status == 0) return "The database could not be reached: ${reply.body.take(120)}"
    if (reply.status == 401 || reply.status == 403) return "The database refused the key (${reply.status})."
    return "The database answered ${reply.status}."
  }

  private companion object {
    const val TAG = "QdrantClient"
  }
}
