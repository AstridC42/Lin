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

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirecrawlTest {

  @Test
  fun `an address of one's own is used, and anything else falls back to the hosted service`() {
    assertEquals("http://unraid.local:3002", Firecrawl.baseOf(" http://unraid.local:3002/ "))
    assertEquals(Firecrawl.HOSTED, Firecrawl.baseOf(""))
    assertEquals(Firecrawl.HOSTED, Firecrawl.baseOf("unraid.local:3002"))
  }

  @Test
  fun `a self-hosted instance needs no key, the hosted one does`() {
    assertTrue(Firecrawl.configured(url = "http://unraid.local:3002", key = ""))
    assertTrue(Firecrawl.configured(url = "", key = "fc-123"))
    assertFalse(Firecrawl.configured(url = "", key = "  "))
  }

  @Test
  fun `the key is only sent when there is one`() {
    assertFalse(Firecrawl.headers("").containsKey("Authorization"))
    assertEquals("Bearer fc-123", Firecrawl.headers(" fc-123 ")["Authorization"])
  }

  @Test
  fun `markdown is asked for, and the page furniture is not`() {
    val body = JSONObject(Firecrawl.scrapeBody(" https://example.com "))
    assertEquals("https://example.com", body.getString("url"))
    assertEquals("markdown", body.getJSONArray("formats").getString(0))
    assertTrue(body.getBoolean("onlyMainContent"))
  }

  @Test
  fun `a crawl cannot be asked to pull a whole site onto a phone`() {
    assertEquals(Firecrawl.MAX_CRAWL_PAGES, JSONObject(Firecrawl.crawlBody("https://e.com", 10_000)).getInt("limit"))
    assertEquals(1, JSONObject(Firecrawl.crawlBody("https://e.com", 0)).getInt("limit"))
    assertEquals(5, JSONObject(Firecrawl.crawlBody("https://e.com", 5)).getInt("limit"))
  }

  @Test
  fun `a map may be asked only for what matches`() {
    assertFalse(JSONObject(Firecrawl.mapBody("https://e.com")).has("search"))
    assertEquals("pricing", JSONObject(Firecrawl.mapBody("https://e.com", " pricing ")).getString("search"))
  }

  @Test
  fun `a scraped page carries its markdown, title and real address`() {
    val page =
      Firecrawl.pageFrom(
        """{"success":true,"data":{"markdown":"# Hello","metadata":{"title":"Hi","sourceURL":"https://e.com/a"}}}"""
      )
    assertEquals("# Hello", page?.markdown)
    assertEquals("Hi", page?.title)
    assertEquals("https://e.com/a", page?.url)
  }

  @Test
  fun `a page with no markdown is not a page`() {
    assertNull(Firecrawl.pageFrom("""{"success":true,"data":{"metadata":{"title":"Hi"}}}"""))
    assertNull(Firecrawl.pageFrom("not json"))
  }

  @Test
  fun `links come back whether they are strings or objects, deduplicated`() {
    val links =
      Firecrawl.linksFrom(
        """{"links":["https://e.com/a",{"url":"https://e.com/b"},"https://e.com/a","/relative","mailto:x@y.z"]}"""
      )
    assertEquals(listOf("https://e.com/a", "https://e.com/b"), links)
  }

  @Test
  fun `a crawl is started, followed and collected`() {
    assertEquals("abc-123", Firecrawl.crawlIdFrom("""{"success":true,"id":"abc-123"}"""))
    assertEquals("completed", Firecrawl.crawlStatusFrom("""{"status":"completed"}"""))
    val pages =
      Firecrawl.crawlPagesFrom(
        """{"status":"completed","data":[
             {"markdown":"One","metadata":{"sourceURL":"https://e.com/1","title":"T1"}},
             {"metadata":{"sourceURL":"https://e.com/2"}},
             {"markdown":"Two","metadata":{"sourceURL":"https://e.com/3"}}]}"""
      )
    assertEquals(2, pages.size)
    assertEquals("One", pages[0].markdown)
    assertEquals("https://e.com/3", pages[1].url)
  }

  @Test
  fun `a refusal is reported in the service's own words`() {
    assertEquals("Payment required", Firecrawl.errorFrom("""{"success":false,"error":"Payment required"}"""))
    assertNull(Firecrawl.errorFrom("""{"success":true,"data":{}}"""))
  }
}
