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

package com.lin.agent.core.knowledge

import org.json.JSONArray
import org.json.JSONObject

/**
 * Qdrant: the vector database Yoru keeps its knowledge base in, running wherever the user runs
 * it - a box at home, a container on a server, Qdrant's own cloud.
 *
 * Theirs, not ours, and that is the reason to support it rather than build something. A phone
 * is the wrong place to keep thousands of passages and the wrong place to search them, but it
 * is exactly the right place to ask the question. So the embedding happens on the phone, with
 * the model already there, and the vectors go somewhere that can hold them.
 *
 * Everything about the wire format lives here, pure, so it is tested without a server. The
 * REST API is Qdrant's own: a collection is created with PUT, points go in with PUT, and a
 * search is a POST. Nothing here uses the newer `/points/query` endpoint - `/points/search`
 * is what every version in the wild answers, and a knowledge base that works only against the
 * latest container is a knowledge base that breaks on somebody's NAS.
 */
object Qdrant {

  /** The default collection, used when nobody has said otherwise. */
  const val DEFAULT_COLLECTION = "lin"

  /** How many passages a search asks for. Enough to answer from, few enough to read. */
  const val DEFAULT_LIMIT = 5

  /**
   * Whether there is enough to talk to a server: an address, and a collection name that Qdrant
   * will accept. The key is not required - a Qdrant on a home network often has none.
   */
  fun configured(url: String, collection: String): Boolean =
    baseOf(url) != null && validCollection(collection.ifBlank { DEFAULT_COLLECTION })

  /**
   * The address with its trailing slash removed, or null if it is not an http(s) address.
   *
   * Checked rather than trusted: the address is typed by hand into a settings field, and a
   * value that is not a URL would otherwise become a request to something unexpected.
   */
  fun baseOf(url: String): String? {
    val trimmed = url.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
    // Something after the scheme.
    val host = trimmed.substringAfter("://")
    if (host.isBlank() || host.startsWith("/")) return null
    return trimmed
  }

  /** Collection names are a path segment: letters, digits, dashes and underscores. */
  fun validCollection(name: String): Boolean = Regex("^[A-Za-z0-9_-]{1,64}$").matches(name.trim())

  /** The collection name to use, falling back to [DEFAULT_COLLECTION] for a blank one. */
  fun collectionOf(name: String): String = name.trim().ifBlank { DEFAULT_COLLECTION }

  fun headers(key: String): Map<String, String> =
    buildMap {
      put("Content-Type", "application/json")
      key.trim().takeIf { it.isNotEmpty() }?.let { put("api-key", it) }
    }

  fun collectionUrl(base: String, collection: String): String = "$base/collections/${collectionOf(collection)}"

  /** `?wait=true`, so a save that comes back has actually been written and can be searched. */
  fun upsertUrl(base: String, collection: String): String = "${collectionUrl(base, collection)}/points?wait=true"

  fun searchUrl(base: String, collection: String): String = "${collectionUrl(base, collection)}/points/search"

  /**
   * The body that creates the collection, sized for the embedder on this phone.
   *
   * Cosine, because that is what the embeddings are compared with everywhere else in Yoru - see
   * [com.lin.agent.core.memory]. A collection created with a different measure would return
   * results that are subtly in the wrong order rather than failing, which is the worst way for
   * this to be wrong.
   */
  fun createBody(dimensions: Int): String =
    JSONObject()
      .put("vectors", JSONObject().put("size", dimensions).put("distance", "Cosine"))
      .toString()

  /**
   * Points to write: one per passage, each carrying the text and where it came from.
   *
   * The id is given by the caller rather than left to Qdrant, so that saving the same page
   * twice replaces its passages instead of doubling them - see [pointId].
   */
  fun upsertBody(points: List<Point>): String {
    val array = JSONArray()
    for (point in points) {
      val vector = JSONArray()
      point.vector.forEach { vector.put(it.toDouble()) }
      array.put(
        JSONObject()
          .put("id", point.id)
          .put("vector", vector)
          .put(
            "payload",
            JSONObject()
              .put("text", point.passage.text)
              .put("source", point.passage.source)
              .put("title", point.passage.title)
              .put("at", point.at),
          )
      )
    }
    return JSONObject().put("points", array).toString()
  }

  /** One passage ready to be written: its id, its vector and what it says. */
  data class Point(val id: String, val vector: FloatArray, val passage: Passage, val at: Long) {
    // FloatArray is an array: the generated equals would compare by identity, which would make
    // two equal points unequal and is the kind of thing that only shows up in a test later.
    override fun equals(other: Any?): Boolean =
      other is Point &&
        id == other.id &&
        passage == other.passage &&
        at == other.at &&
        vector.contentEquals(other.vector)

    override fun hashCode(): Int =
      ((id.hashCode() * 31 + passage.hashCode()) * 31 + at.hashCode()) * 31 + vector.contentHashCode()
  }

  /**
   * A stable id for passage [index] of [source].
   *
   * A UUID derived from the source and the position rather than a random one, because saving a
   * page again should replace what was there. A crawl run twice against a site that has not
   * changed must leave the collection the same size, and with random ids it would leave it
   * twice the size with every passage duplicated.
   */
  fun pointId(source: String, index: Int): String =
    java.util.UUID.nameUUIDFromBytes("$source#$index".toByteArray(Charsets.UTF_8)).toString()

  /** The body of a search: the question as a vector, and how many passages to bring back. */
  fun searchBody(vector: FloatArray, limit: Int = DEFAULT_LIMIT): String {
    val array = JSONArray()
    vector.forEach { array.put(it.toDouble()) }
    return JSONObject()
      .put("vector", array)
      .put("limit", limit.coerceIn(1, 50))
      .put("with_payload", true)
      .toString()
  }

  /**
   * The passages out of a search reply, best first.
   *
   * `{"result": [{"score": 0.8, "payload": {"text": …}}]}`. A point with no text in its payload
   * is skipped rather than returned empty: something else wrote it, and a blank passage handed
   * to a model is worse than one fewer result.
   */
  fun hitsFrom(body: String): List<KnowledgeHit> {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
    val result = json.optJSONArray("result") ?: return emptyList()
    return (0 until result.length()).mapNotNull { index ->
      val row = result.optJSONObject(index) ?: return@mapNotNull null
      val payload = row.optJSONObject("payload") ?: return@mapNotNull null
      val text = payload.optString("text").takeIf { it.isNotBlank() } ?: return@mapNotNull null
      KnowledgeHit(
        passage = Passage(text = text, source = payload.optString("source"), title = payload.optString("title")),
        score = row.optDouble("score", 0.0),
      )
    }
  }

  /**
   * How many points the collection holds, from a GET on the collection, or null.
   *
   * `{"result": {"points_count": 1234}}`. Null rather than zero when it cannot be read: "the
   * collection is empty" and "the reply was not what we expected" are different answers and
   * only one of them should be shown to somebody as a count.
   */
  fun countFrom(body: String): Long? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val result = json.optJSONObject("result") ?: return null
    if (!result.has("points_count")) return null
    return result.optLong("points_count", 0)
  }

  /** The size of vector the collection was made for, or null. Used to catch a mismatched model. */
  fun dimensionsFrom(body: String): Int? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val params = json.optJSONObject("result")?.optJSONObject("config")?.optJSONObject("params") ?: return null
    val vectors = params.opt("vectors")
    return when (vectors) {
      is JSONObject -> vectors.optInt("size").takeIf { it > 0 }
      else -> null
    }
  }

  /** Qdrant's own message for a refused request (`status.error`), or null. */
  fun errorFrom(body: String): String? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val status = json.opt("status")
    return when (status) {
      is JSONObject -> status.optString("error").takeIf { it.isNotBlank() }
      is String -> status.takeIf { it.isNotBlank() && it != "ok" }
      else -> null
    }
  }
}
