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

package com.lin.agent.core.web

import org.json.JSONArray
import org.json.JSONObject

/**
 * Firecrawl: a service that fetches a page and gives back the markdown a reader would see,
 * hosted by Firecrawl or self-hosted by the user.
 *
 * Yoru already reads pages itself, and that is still what it tries first - a plain fetch costs
 * nothing and works for most of the web. This is for the rest: a page built entirely in
 * JavaScript, a site that refuses anything that is not a browser, and the two things plain
 * fetching cannot do at all - listing what is on a site, and walking it.
 *
 * Firecrawl's search already lives in [SearchProvider]; this is the other half of its API.
 * Everything about the wire format is here, pure, so a self-hosted instance that answers in
 * the older shape can be handled without a server to test against.
 */
object Firecrawl {

  /** Firecrawl's own hosted service, used when the user has not given an address. */
  const val HOSTED = "https://api.firecrawl.dev"

  /** How many pages a crawl may take. A phone is not the place to pull a whole site down. */
  const val MAX_CRAWL_PAGES = 25

  /**
   * The address of the instance to use: the user's own, or Firecrawl's.
   *
   * A self-hosted Firecrawl usually needs no key, so an address alone is enough to be set up.
   * The hosted one always needs one.
   */
  fun baseOf(url: String): String {
    val trimmed = url.trim().trimEnd('/')
    if (trimmed.isEmpty()) return HOSTED
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return HOSTED
    return trimmed
  }

  /** Whether there is enough to use it at all: a key, or an address of one's own. */
  fun configured(url: String, key: String): Boolean =
    key.trim().isNotEmpty() || baseOf(url) != HOSTED

  fun headers(key: String): Map<String, String> =
    buildMap {
      put("Content-Type", "application/json")
      key.trim().takeIf { it.isNotEmpty() }?.let { put("Authorization", "Bearer $it") }
    }

  fun scrapeUrl(base: String): String = "${baseOf(base)}/v2/scrape"

  fun mapUrl(base: String): String = "${baseOf(base)}/v2/map"

  fun crawlUrl(base: String): String = "${baseOf(base)}/v2/crawl"

  /** Where a started crawl is collected from. */
  fun crawlStatusUrl(base: String, id: String): String = "${baseOf(base)}/v2/crawl/${id.trim()}"

  /** Markdown only: Yoru feeds this to a model, and HTML would be most of the tokens and none of the meaning. */
  fun scrapeBody(url: String): String =
    JSONObject()
      .put("url", url.trim())
      .put("formats", JSONArray().put("markdown"))
      .put("onlyMainContent", true)
      .toString()

  /** The addresses on a site, optionally the ones matching a search term. */
  fun mapBody(url: String, search: String = "", limit: Int = 100): String =
    JSONObject()
      .put("url", url.trim())
      .put("limit", limit.coerceIn(1, 500))
      .apply { search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) } }
      .toString()

  /**
   * A crawl, capped.
   *
   * [MAX_CRAWL_PAGES] is not a guess at what Firecrawl will stand - it is what a phone should
   * ask for. Every page that comes back is embedded on the phone and written to the user's
   * database, so a crawl of a thousand pages is an hour of work somebody started by accident.
   */
  fun crawlBody(url: String, limit: Int = MAX_CRAWL_PAGES): String =
    JSONObject()
      .put("url", url.trim())
      .put("limit", limit.coerceIn(1, MAX_CRAWL_PAGES))
      .put("scrapeOptions", JSONObject().put("formats", JSONArray().put("markdown")).put("onlyMainContent", true))
      .toString()

  /** One page that came back: its address, its title and its markdown. */
  data class Page(val url: String, val title: String, val markdown: String)

  /**
   * The page out of a scrape reply.
   *
   * `{"success": true, "data": {"markdown": …, "metadata": {…}}}` in v2. A self-hosted instance
   * on the older API answers with `data` holding the same keys, so both read the same way.
   */
  fun pageFrom(body: String): Page? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val data = json.optJSONObject("data") ?: return null
    return pageOf(data)
  }

  /** The addresses from a map reply: `{"links": [...]}`, each a string or an object with `url`. */
  fun linksFrom(body: String): List<String> {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
    val links = json.optJSONArray("links") ?: json.optJSONObject("data")?.optJSONArray("links") ?: return emptyList()
    return (0 until links.length())
      .mapNotNull { index ->
        when (val entry = links.opt(index)) {
          is String -> entry
          is JSONObject -> entry.optString("url")
          else -> null
        }
      }
      .map { it.trim() }
      .filter { it.startsWith("http") }
      .distinct()
  }

  /** The id of a crawl that has been started: `{"id": "..."}`. */
  fun crawlIdFrom(body: String): String? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    return json.optString("id").takeIf { it.isNotBlank() }
  }

  /** Where a crawl has got to: `completed`, `scraping`, `failed`, or whatever it says. */
  fun crawlStatusFrom(body: String): String =
    runCatching { JSONObject(body) }.getOrNull()?.optString("status").orEmpty()

  /** The pages collected so far: `{"data": [ … ]}`. */
  fun crawlPagesFrom(body: String): List<Page> {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
    val data = json.optJSONArray("data") ?: return emptyList()
    return (0 until data.length()).mapNotNull { index ->
      data.optJSONObject(index)?.let { pageOf(it) }
    }
  }

  /** Firecrawl's reason for refusing, or null. */
  fun errorFrom(body: String): String? {
    val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
    return json.optString("error").takeIf { it.isNotBlank() }
      ?: json.optString("message").takeIf { it.isNotBlank() && !json.optBoolean("success", false) }
  }

  private fun pageOf(data: JSONObject): Page? {
    val markdown = data.optString("markdown").takeIf { it.isNotBlank() } ?: return null
    val metadata = data.optJSONObject("metadata")
    return Page(
      url = metadata?.optString("sourceURL").orEmpty().ifBlank { metadata?.optString("url").orEmpty() },
      title = metadata?.optString("title").orEmpty(),
      markdown = markdown,
    )
  }
}
