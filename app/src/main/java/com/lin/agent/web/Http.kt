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

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One request to a service Yoru talks to, off the main thread.
 *
 * Small on purpose. The clients that use it - Qdrant, Firecrawl - differ in what they send and
 * how they read the answer, not in how a request is made, and those two things are tested in
 * the core module without a network. This is the part that cannot be tested that way, so it is
 * the part that should be smallest.
 *
 * A failure is a [Reply] with status zero carrying the reason, never an exception: every caller
 * here has something better to do with a refusal than let it unwind a turn.
 */
internal class Reply(val status: Int, val body: String) {
  val ok: Boolean
    get() = status in 200..299
}

internal suspend fun request(
  method: String,
  url: String,
  headers: Map<String, String>,
  body: String? = null,
  connectMs: Int = 10_000,
  readMs: Int = 60_000,
): Reply =
  withContext(Dispatchers.IO) {
    runCatching {
        val connection =
          (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectMs
            readTimeout = readMs
            doOutput = body != null
            headers.forEach { (name, value) -> setRequestProperty(name, value) }
          }
        try {
          body?.let { payload -> connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) } }
          val status = connection.responseCode
          val stream = if (status in 200..299) connection.inputStream else connection.errorStream
          Reply(status, stream?.use { it.readBytes() }?.toString(Charsets.UTF_8).orEmpty())
        } finally {
          connection.disconnect()
        }
      }
      .getOrElse { Reply(0, it.message ?: it::class.java.simpleName) }
  }

/**
 * The same request, answered as bytes: a picture rather than a document.
 *
 * Separate from [request] rather than a flag on it, because the two have different failure
 * modes worth keeping apart - a caller fetching a thumbnail has nothing to say about a 404
 * except to carry on without the picture, and null says that where a Reply with an empty body
 * would read as an empty image.
 *
 * Capped, so one enormous file cannot take the phone's memory with it.
 */
internal suspend fun bytes(
  url: String,
  headers: Map<String, String>,
  most: Int = 4 * 1024 * 1024,
  connectMs: Int = 10_000,
  readMs: Int = 60_000,
): ByteArray? =
  withContext(Dispatchers.IO) {
    runCatching {
        val connection =
          (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectMs
            readTimeout = readMs
            headers.forEach { (name, value) -> setRequestProperty(name, value) }
          }
        try {
          if (connection.responseCode !in 200..299) return@runCatching null
          connection.inputStream.use { stream ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            while (true) {
              val read = stream.read(chunk)
              if (read <= 0) break
              buffer.write(chunk, 0, read)
              if (buffer.size() > most) return@runCatching null
            }
            buffer.toByteArray()
          }
        } finally {
          connection.disconnect()
        }
      }
      .getOrNull()
  }
