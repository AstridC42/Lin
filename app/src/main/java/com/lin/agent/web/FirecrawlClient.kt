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

import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.core.web.Firecrawl
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Yoru's side of Firecrawl, hosted or the user's own.
 *
 * Reading one page is a single request. A crawl is not: Firecrawl starts it, hands back an id
 * and is polled until it finishes, and that waiting is the only real logic here. It is bounded
 * in both directions - a number of tries and a deadline - because the thing being waited on is
 * somebody else's server and a turn that never ends is worse than one that gives up.
 */
@Singleton
class FirecrawlClient @Inject constructor(private val settings: SettingsRepository) {

  sealed interface Result<out T> {
    data class Ok<T>(val value: T) : Result<T>

    data object NotSet : Result<Nothing>

    data class Failed(val why: String) : Result<Nothing>
  }

  private data class Where(val base: String, val key: String)

  suspend fun configured(): Boolean = where() != null

  private suspend fun where(): Where? {
    val url = runCatching { settings.firecrawlUrl.first() }.getOrDefault("")
    val key = runCatching { settings.firecrawlKey.first() }.getOrDefault("")
    if (!Firecrawl.configured(url, key)) return null
    return Where(Firecrawl.baseOf(url), key)
  }

  /** One page, as the markdown a reader would see. */
  suspend fun scrape(url: String): Result<Firecrawl.Page> {
    val at = where() ?: return Result.NotSet
    val reply =
      request("POST", Firecrawl.scrapeUrl(at.base), Firecrawl.headers(at.key), Firecrawl.scrapeBody(url), readMs = SCRAPE_MS)
    if (!reply.ok) return Result.Failed(reason(reply))
    val page = Firecrawl.pageFrom(reply.body) ?: return Result.Failed("That page came back empty.")
    return Result.Ok(page.copy(url = page.url.ifBlank { url }))
  }

  /** What is on a site, as addresses. */
  suspend fun map(url: String, search: String = "", limit: Int = 100): Result<List<String>> {
    val at = where() ?: return Result.NotSet
    val reply =
      request("POST", Firecrawl.mapUrl(at.base), Firecrawl.headers(at.key), Firecrawl.mapBody(url, search, limit))
    if (!reply.ok) return Result.Failed(reason(reply))
    return Result.Ok(Firecrawl.linksFrom(reply.body))
  }

  /**
   * A crawl, started and waited for.
   *
   * Gives back whatever had been collected when it finished or when the deadline passed,
   * whichever came first - pages that arrived are worth keeping even if the crawl was still
   * going. A crawl that produced nothing at all is a failure; one that produced some of a site
   * is a result.
   */
  suspend fun crawl(url: String, limit: Int = Firecrawl.MAX_CRAWL_PAGES): Result<List<Firecrawl.Page>> {
    val at = where() ?: return Result.NotSet
    val started =
      request("POST", Firecrawl.crawlUrl(at.base), Firecrawl.headers(at.key), Firecrawl.crawlBody(url, limit))
    if (!started.ok) return Result.Failed(reason(started))
    val id = Firecrawl.crawlIdFrom(started.body) ?: return Result.Failed("The crawl did not start.")

    var pages = emptyList<Firecrawl.Page>()
    repeat(POLLS) {
      delay(POLL_MS)
      val status = request("GET", Firecrawl.crawlStatusUrl(at.base, id), Firecrawl.headers(at.key))
      if (!status.ok) return@repeat
      pages = Firecrawl.crawlPagesFrom(status.body)
      when (Firecrawl.crawlStatusFrom(status.body)) {
        "completed" -> return Result.Ok(pages)
        "failed", "cancelled" ->
          return if (pages.isEmpty()) Result.Failed("The crawl stopped before it read anything.") else Result.Ok(pages)
      }
    }
    if (pages.isEmpty()) return Result.Failed("The crawl was still running after ${POLLS * POLL_MS / 1000} seconds.")
    return Result.Ok(pages)
  }

  private fun reason(reply: Reply): String {
    Firecrawl.errorFrom(reply.body)?.let { return it }
    if (reply.status == 0) return "Firecrawl could not be reached: ${reply.body.take(120)}"
    if (reply.status == 401 || reply.status == 402 || reply.status == 403) {
      return "Firecrawl refused the request (${reply.status}). Check the key, or the plan."
    }
    return "Firecrawl answered ${reply.status}."
  }

  private companion object {
    /** A page behind a slow site can take a while; Firecrawl itself gives up before this. */
    const val SCRAPE_MS = 90_000

    /** Twenty tries, three seconds apart: a minute of waiting for a crawl, and no more. */
    const val POLLS = 20
    const val POLL_MS = 3_000L
  }
}
