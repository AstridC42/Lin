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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {

  @Test
  fun `nothing stored means the provider that needs no setting up`() {
    // This used to expect NONE, and the expectation was the bug: a fresh phone could not look
    // anything up until its owner had found an API key. The keyless one is the default now.
    // Wikipedia was the keyless default before; DuckDuckGo from the phone replaced it, being
    // a real web search where Wikipedia is only an encyclopaedia.
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed(null))
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed(""))
    // A value written by a newer build and read by an older one still reads as something
    // usable rather than throwing on a screen somebody is trying to open.
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed("KAGI"))
  }

  @Test
  fun `a stored provider reads back`() {
    assertEquals(SearchProvider.SEARXNG, searchProviderNamed("searxng"))
    assertEquals(SearchProvider.BRAVE, searchProviderNamed(" BRAVE "))
  }

  @Test
  fun `searxng asks its own address for json`() {
    val (url, headers) = searchRequest(SearchProvider.SEARXNG, "kotlin flows", "https://s.example.com/", "")!!
    // Pinned in full on purpose: this URL is what gets copied somewhere else to compare against
    // another client when a search misbehaves, so a change to it should be a visible one.
    assertEquals(
      "https://s.example.com/search?q=kotlin%20flows&format=json&pageno=1&language=all&safesearch=0",
      url,
    )
    // Asks for JSON first. It also names text/html, which was added on purpose - see
    // SearxngRequestTest - so this is no longer an exact match.
    assertTrue(headers["Accept"].orEmpty().startsWith("application/json"))
  }

  @Test
  fun `brave carries its key in the documented header`() {
    val (url, headers) = searchRequest(SearchProvider.BRAVE, "kotlin", "", "secret-key", count = 4)!!
    assertTrue(url, url.startsWith("https://api.search.brave.com/res/v1/web/search?q=kotlin"))
    assertTrue(url, url.contains("count=4"))
    assertEquals("secret-key", headers["X-Subscription-Token"])
  }

  @Test
  fun `no request asks for an encoding it would have to undo itself`() {
    // HttpURLConnection asks for gzip and decompresses transparently, but only while the
    // caller has not set the header. Setting it hands back compressed bytes that the JSON
    // parser reads as nothing at all - a failure that looks like an empty result list.
    for (provider in listOf(SearchProvider.SEARXNG, SearchProvider.BRAVE)) {
      val headers = searchRequest(provider, "x", "https://s", "k")!!.second
      assertFalse("$provider", headers.keys.any { it.equals("Accept-Encoding", ignoreCase = true) })
    }
  }

  @Test
  fun `brave's count stays inside what it accepts`() {
    assertTrue(searchRequest(SearchProvider.BRAVE, "x", "", "k", count = 99)!!.first.contains("count=20"))
    assertTrue(searchRequest(SearchProvider.BRAVE, "x", "", "k", count = 0)!!.first.contains("count=1"))
  }

  @Test
  fun `a provider with nothing configured makes no request`() {
    assertNull(searchRequest(SearchProvider.NONE, "x", "https://s", "k"))
    assertNull(searchRequest(SearchProvider.SEARXNG, "x", "", "k"))
    assertNull(searchRequest(SearchProvider.BRAVE, "x", "https://s", ""))
  }

  @Test
  fun `an empty question is not asked`() {
    assertNull(searchRequest(SearchProvider.SEARXNG, "   ", "https://s", ""))
  }

  @Test
  fun `a space is never a plus sign`() {
    // Some engines take a literal + in the query, and the search then finds nothing for a
    // reason nobody can see.
    val url = searchRequest(SearchProvider.SEARXNG, "a b", "https://s", "")!!.first
    assertFalse(url, url.contains("a+b"))
    assertTrue(url, url.contains("a%20b"))
  }

  @Test
  fun `awkward characters in a query are escaped`() {
    val url = searchRequest(SearchProvider.SEARXNG, "c++ & \"rust\"", "https://s", "")!!.first
    assertFalse(url, url.contains("&q"))
    assertTrue(url, url.contains("%26"))
    assertTrue(url, url.contains("%22"))
  }

  @Test
  fun `searxng results are read`() {
    val body =
      """
      {"query":"kotlin","results":[
        {"title":"Kotlin","url":"https://kotlinlang.org","content":"A modern language."},
        {"title":"Docs","url":"https://kotlinlang.org/docs","content":"Reference."}]}
      """
        .trimIndent()
    val hits = hitsFrom(SearchProvider.SEARXNG, body)
    assertEquals(2, hits.size)
    assertEquals("Kotlin", hits.first().title)
    assertEquals("https://kotlinlang.org", hits.first().url)
    assertEquals("A modern language.", hits.first().snippet)
  }

  @Test
  fun `a searxng direct answer comes first and keeps no url`() {
    // For a conversion or a definition the answer is the point and the links are beside it.
    val body = """{"answers":["42 kg is 92.6 lb"],"results":[{"title":"t","url":"https://x","content":"c"}]}"""
    val hits = hitsFrom(SearchProvider.SEARXNG, body)
    assertEquals("42 kg is 92.6 lb", hits.first().snippet)
    assertEquals("", hits.first().url)
  }

  @Test
  fun `a searxng answer sent as an object is read too`() {
    // Older instances send strings here and newer ones send objects; both are in the wild.
    val body = """{"answers":[{"answer":"92.6 lb"}],"results":[]}"""
    assertEquals("92.6 lb", hitsFrom(SearchProvider.SEARXNG, body).first().snippet)
  }

  @Test
  fun `brave results are read`() {
    val body =
      """{"web":{"results":[{"title":"Kotlin","url":"https://kotlinlang.org","description":"A language."}]}}"""
    val hits = hitsFrom(SearchProvider.BRAVE, body)
    assertEquals(1, hits.size)
    assertEquals("A language.", hits.first().snippet)
  }

  @Test
  fun `the same page twice is one result`() {
    val body =
      """{"results":[{"title":"a","url":"https://x","content":"1"},{"title":"b","url":"https://x","content":"2"}]}"""
    assertEquals(1, hitsFrom(SearchProvider.SEARXNG, body).size)
  }

  @Test
  fun `only as many results as were asked for`() {
    val many = (1..20).joinToString(",") { """{"title":"t$it","url":"https://x/$it","content":"c"}""" }
    assertEquals(3, hitsFrom(SearchProvider.SEARXNG, """{"results":[$many]}""", limit = 3).size)
  }

  @Test
  fun `an unreadable body is no results rather than a crash`() {
    // A SearXNG with json not enabled answers 403 with an HTML page, and that body reaches
    // this function.
    assertTrue(hitsFrom(SearchProvider.SEARXNG, "<html>403 Forbidden</html>").isEmpty())
    assertTrue(hitsFrom(SearchProvider.BRAVE, "").isEmpty())
    assertTrue(hitsFrom(SearchProvider.SEARXNG, "{}").isEmpty())
  }

  @Test
  fun `results are written with the address on its own line`() {
    // The next thing a model does with a promising result is ask to read it, and a URL
    // buried in a sentence is one it copies out wrongly.
    val said =
      hitsInWords("kotlin", listOf(SearchHit("Kotlin", "https://kotlinlang.org", "A language.")))
    assertTrue(said, said.contains("\nhttps://kotlinlang.org\n"))
    assertTrue(said, said.contains("1. Kotlin"))
  }

  @Test
  fun `nothing found says so plainly`() {
    assertTrue(hitsInWords("zxqw", emptyList()).contains("Nothing came back"))
  }

  @Test
  fun `a result with no title falls back to its address`() {
    assertTrue(hitsInWords("q", listOf(SearchHit("", "https://x", ""))).contains("https://x"))
  }
}

class SearchEmptyTest {

  @Test
  fun `an empty search never says the thing does not exist`() {
    // The bug this exists for: with no results Yoru said "it's possible there aren't any
    // official Doctor Who Lego sets" - a claim about the world built from a broken search.
    val said = nothingCameBack(SearchProvider.BRAVE, """{"web":{"results":[]}}""")
    assertTrue(said, said.contains("do not tell them"))
    assertTrue(said, said.contains("does not exist"))
    assertTrue(said, said.contains("brave"))
  }

  @Test
  fun `what came back is named, so the fault can be found`() {
    assertTrue(nothingCameBack(SearchProvider.SEARXNG, "").contains("an empty reply"))
    assertTrue(
      nothingCameBack(SearchProvider.SEARXNG, """{"results":[]}""").contains("no results in it")
    )
    // An array counts as data too. A service that answers `[]` has given an empty answer,
    // not a web page, and telling somebody to go and look at their JSON settings over it
    // would send them after the wrong fault.
    assertTrue(nothingCameBack(SearchProvider.BRAVE, "[]").contains("no results in it"))
    val page = nothingCameBack(SearchProvider.SEARXNG, "<!DOCTYPE html><html><head>")
    assertTrue(page, page.contains("a page rather than data"))
    assertTrue(page, page.contains("<!DOCTYPE html>"))
  }

  @Test
  fun `the trial report is a fact rather than a verdict`() {
    // What somebody can read out, or screenshot, and have it mean something.
    val page = "<!DOCTYPE html><html><head>"
    assertEquals(
      "HTTP 200 · 0 results · ${page.length} bytes starting \"$page\"",
      searchTrialReport(200, 0, page),
    )
    assertEquals("HTTP 403 · 0 results · 0 bytes", searchTrialReport(403, 0, ""))
    assertEquals("HTTP 200 · 1 result · 2 bytes starting \"{}\"", searchTrialReport(200, 1, "{}"))
  }

  @Test
  fun `a long first line is cut rather than filling the screen`() {
    val report = searchTrialReport(200, 0, "x".repeat(500))
    assertTrue(report, report.contains("500 bytes"))
    assertTrue(report, report.contains("x".repeat(40)))
    assertTrue(report, !report.contains("x".repeat(41)))
  }
}

class WikipediaSearchTest {

  // The shape the API documents: query.search[] with title, pageid and an HTML snippet.
  private val body =
    """
    {"batchcomplete":"","continue":{"sroffset":6,"continue":"-||"},
     "query":{"searchinfo":{"totalhits":812},
      "search":[
       {"ns":0,"title":"Nvidia Jetson","pageid":41160772,"size":12044,"wordcount":1100,
        "snippet":"The <span class=\"searchmatch\">Orin</span> <span class=\"searchmatch\">Nano</span> Super is a developer kit &amp; module",
        "timestamp":"2026-09-01T10:00:00Z"},
       {"ns":0,"title":"Tegra","pageid":12345,"size":900,"wordcount":120,
        "snippet":"Tegra &quot;Orin&quot; is a system on a chip","timestamp":"2026-08-01T10:00:00Z"}
      ]}}
    """

  @Test
  fun `a wikipedia search needs nothing filled in`() {
    // The point of it being here: no key, no address, nothing to get wrong on a fresh phone.
    val request = searchRequest(SearchProvider.WIKIPEDIA, "orin nano super", baseUrl = "", apiKey = "")
    assertNotNull(request)
    val (url, headers) = request!!
    assertTrue(url, url.startsWith("https://en.wikipedia.org/w/api.php?action=query&list=search"))
    assertTrue(url, url.contains("srsearch=orin%20nano%20super"))
    assertTrue(url, url.contains("format=json"))
    assertEquals("application/json", headers["Accept"])
  }

  @Test
  fun `results come back as title, link and text`() {
    val hits = hitsFrom(SearchProvider.WIKIPEDIA, body)
    assertEquals(2, hits.size)
    assertEquals("Nvidia Jetson", hits.first().title)
    // By page id, because a title has to be percent-encoded and gets it wrong for exactly
    // the pages whose names have the interesting characters in them.
    assertEquals("https://en.wikipedia.org/?curid=41160772", hits.first().url)
  }

  @Test
  fun `the highlighting markup never reaches the model`() {
    // The API wraps every matched word in a span, because it is written for a web page. Left
    // in, a model reads the tags as part of the sentence and repeats them.
    val said = hitsFrom(SearchProvider.WIKIPEDIA, body).first().snippet
    assertEquals("The Orin Nano Super is a developer kit & module", said)
  }

  @Test
  fun `entities are decoded, and the ampersand last of all`() {
    assertEquals("a & b", withoutMarkup("a &amp; b"))
    assertEquals("say \"this\"", withoutMarkup("say &quot;this&quot;"))
    // "&amp;lt;" is the four characters "&lt;", not a less-than sign. Decoding the ampersand
    // first would turn it into one.
    assertEquals("&lt;", withoutMarkup("&amp;lt;"))
    assertEquals("one two", withoutMarkup("one\n\n   two"))
  }

  @Test
  fun `a reply with no search in it is no results rather than a crash`() {
    assertEquals(emptyList<SearchHit>(), hitsFrom(SearchProvider.WIKIPEDIA, """{"query":{}}"""))
    assertEquals(emptyList<SearchHit>(), hitsFrom(SearchProvider.WIKIPEDIA, "not json"))
  }

  @Test
  fun `the model is told it is holding an encyclopaedia`() {
    // Six Wikipedia articles and a question about this week's prices is a wrong answer
    // waiting to happen, and the model cannot see which search it was unless told.
    val note = sourceNote(SearchProvider.WIKIPEDIA)
    assertTrue(note, note.contains("not the whole web"))
    assertEquals("", sourceNote(SearchProvider.BRAVE))
    val said = hitsInWords("orin", hitsFrom(SearchProvider.WIKIPEDIA, body), note)
    assertTrue(said, said.contains("Wikipedia only"))
    assertTrue(said, said.contains("Nvidia Jetson"))
  }

  @Test
  fun `a phone with nothing chosen can still look something up`() {
    // The default used to be "nothing", and what that produced was an assistant that could
    // not look anything up until its owner had found an API key.
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed(null))
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed(""))
    assertEquals(SearchProvider.DUCKDUCKGO, searchProviderNamed("something from a newer build"))
    // But a choice that was made is still honoured, including the choice of nothing.
    assertEquals(SearchProvider.NONE, searchProviderNamed("none"))
    assertEquals(SearchProvider.BRAVE, searchProviderNamed("BRAVE"))
  }
}

class SearxngEnginesTest {

  // What a SearXNG whose engines are all being blocked actually answers: 200, an empty result
  // list, and a full list of excuses. webutils.get_json_response builds unresponsive_engines
  // as (engine, message) pairs.
  private val blocked =
    """
    {"query":"orin nano super","results":[],"answers":[],"corrections":[],"infoboxes":[],
     "suggestions":[],
     "unresponsive_engines":[["google","CAPTCHA"],["startpage","Suspended: CAPTCHA"],
                             ["duckduckgo","timeout"]]}
    """

  @Test
  fun `the engines that refused are named`() {
    assertEquals(
      "google (CAPTCHA), startpage (Suspended: CAPTCHA), duckduckgo (timeout)",
      enginesThatFailed(blocked),
    )
  }

  @Test
  fun `an engine named without a reason is still named`() {
    // The field is in no specification, and other clients have met both shapes. An engine
    // name with no reason attached is still worth saying.
    assertEquals(
      "google, startpage (CAPTCHA)",
      enginesThatFailed("""{"unresponsive_engines":["google",["startpage","CAPTCHA"],[""]]}"""),
    )
  }

  @Test
  fun `a long list is cut rather than filling the screen`() {
    val many = (1..9).joinToString(",") { """["engine$it","CAPTCHA"]""" }
    val said = enginesThatFailed("""{"unresponsive_engines":[$many]}""")
    assertTrue(said, said.endsWith("and 3 more"))
    assertTrue(said, said.startsWith("engine1 (CAPTCHA)"))
    assertTrue(said, !said.contains("engine7"))
  }

  @Test
  fun `a healthy reply names nothing`() {
    assertEquals("", enginesThatFailed("""{"results":[],"unresponsive_engines":[]}"""))
    assertEquals("", enginesThatFailed("""{"results":[]}"""))
    assertEquals("", enginesThatFailed("not json"))
  }

  @Test
  fun `an empty search says the engines failed rather than that nothing exists`() {
    // The case this is all for: a search that had worked for weeks, nothing changed at
    // either end, and the real fault - the instance's address being blocked by the engines -
    // invisible behind "nothing came back".
    val said = nothingCameBack(SearchProvider.SEARXNG, blocked)
    assertTrue(said, said.contains("google (CAPTCHA)"))
    assertTrue(said, said.contains("server's problem"))
    assertTrue(said, said.contains("do not say the thing they asked about does not exist"))
  }

  @Test
  fun `the settings report leads with the engines when there are any`() {
    val said = searchTrialReport(200, 0, blocked)
    assertTrue(said, said.startsWith("HTTP 200 · 0 results"))
    assertTrue(said, said.contains("engines down: google (CAPTCHA)"))
    // The first bytes of JSON tell nobody anything once the engines have been named.
    assertTrue(said, !said.contains("starting"))
  }

  @Test
  fun `and still shows the first bytes when there are none`() {
    val said = searchTrialReport(200, 0, "<!DOCTYPE html>")
    assertTrue(said, said.contains("starting \"<!DOCTYPE html>\""))
  }
}

class SearxngRequestTest {

  private fun searx() =
    searchRequest(SearchProvider.SEARXNG, "orin nano super", "https://searx.example.com/", "")!!

  @Test
  fun `the request asks for what the widely used clients ask for`() {
    // The point of the change: when somebody's own instance answers one client and not
    // another, the first thing to rule out is the two requests being different.
    val (url, _) = searx()
    assertTrue(url, url.startsWith("https://searx.example.com/search?q=orin%20nano%20super"))
    for (part in listOf("format=json", "pageno=1", "language=all", "safesearch=0")) {
      assertTrue("$part missing from $url", url.contains(part))
    }
  }

  @Test
  fun `a strict safesearch default cannot empty the results`() {
    // The instance's own default decides when nothing is sent, and a strict one quietly
    // filters a result list to nothing - which looks exactly like the engines refusing.
    assertTrue(searx().first.contains("safesearch=0"))
  }

  @Test
  fun `the accept header includes html so the bot filter lets it through`() {
    // searx/botdetection/http_accept.py rejects a request whose Accept has no text/html.
    val accept = searx().second["Accept"].orEmpty()
    assertTrue(accept, accept.contains("text/html"))
    assertTrue(accept, accept.contains("application/json"))
  }

  @Test
  fun `the user agent is shaped like a browser but says it is Yoru`() {
    // The limiter matches a list of bot agents, and Android's default is the shape it
    // looks for. Not a pretence of being a browser - it names itself - just the right shape.
    val agent = searx().second["User-Agent"].orEmpty()
    assertTrue(agent, agent.startsWith("Mozilla/5.0"))
    assertTrue(agent, agent.contains("Yoru/"))
    assertTrue(agent, !agent.contains("Dalvik"))
  }

  @Test
  fun `no address means no request rather than one to nowhere`() {
    assertNull(searchRequest(SearchProvider.SEARXNG, "x", "  ", ""))
  }
}

class PlainerQueryTest {

  @Test
  fun `the over-worded question the model wrote becomes the one a person would type`() {
    // Straight from a screenshot. Four extra constraints, and on a few engines it returns
    // nothing at all.
    assertEquals(
      "NVIDIA Jetson Orin Nano",
      plainerQuery("NVIDIA Jetson Orin Nano specs performance 2024 2026"),
    )
  }

  @Test
  fun `years the model added come out and other numbers stay`() {
    assertEquals("iPhone 15 Pro", plainerQuery("iPhone 15 Pro 2024"))
    // A model number is not a year, and neither is a four-digit number outside 1900-2099.
    assertEquals("RTX 4090 review", plainerQuery("RTX 4090 review 2025"))
    // 3000 is outside the range, so nothing is stripped and nothing changes - which is null,
    // the "do not search twice for the same thing" answer, rather than the same text back.
    assertNull(plainerQuery("Boeing 3000"))
  }

  @Test
  fun `a question that is already plain is left alone`() {
    // Null, so the caller never pays for a second identical search.
    assertNull(plainerQuery("orin nano super"))
    assertNull(plainerQuery("jetson orin nano"))
  }

  @Test
  fun `only the first few real words are kept`() {
    assertEquals(
      "one two three four five",
      plainerQuery("one two three four five six seven eight", keep = 5),
    )
  }

  @Test
  fun `filler that says what sort of answer is wanted comes out`() {
    assertEquals("Orin Nano Super", plainerQuery("tell me about Orin Nano Super specs"))
  }

  @Test
  fun `nothing left means no retry`() {
    assertNull(plainerQuery(""))
    assertNull(plainerQuery("   "))
    assertNull(plainerQuery("2024 2025 about the"))
  }

  @Test
  fun `the diagnosis carries the exact request so it can be replayed`() {
    val url = "https://searx.example.com/search?q=orin&format=json&pageno=1"
    val said = nothingCameBack(SearchProvider.SEARXNG, """{"results":[]}""", url)
    assertTrue(said, said.contains("The request was: $url"))
    val withEngines =
      nothingCameBack(
        SearchProvider.SEARXNG,
        """{"results":[],"unresponsive_engines":[["google","CAPTCHA"]]}""",
        url,
      )
    assertTrue(withEngines, withEngines.contains("The request was: $url"))
    // And nothing extra when no request is known.
    assertTrue(!nothingCameBack(SearchProvider.BRAVE, "{}").contains("The request was"))
  }

  @Test
  fun `the settings report ends with the request on its own line`() {
    val said = searchTrialReport(200, 0, "{}", "https://x/search?q=a")
    assertTrue(said, said.endsWith("\nasked: https://x/search?q=a"))
    assertTrue(!searchTrialReport(200, 0, "{}").contains("asked:"))
  }
}

class DuckDuckGoTest {

  // The real lite page, as fetched for "orin nano super specs" while this was written. Kept
  // so the parser is pinned to markup that exists rather than markup somebody remembered.
  private val real =
    javaClass.getResource("/web/ddg_lite_orin_nano_super.html")!!.readText()

  @Test
  fun `the real page gives real results, the official page first`() {
    val hits = duckDuckGoHits(real)
    assertTrue("${hits.size}", hits.size >= 3)
    assertEquals(
      "https://www.nvidia.com/en-us/autonomous-machines/embedded-systems/jetson-orin/nano-super-developer-kit/",
      hits[0].url,
    )
    assertEquals("Jetson Orin Nano Super Developer Kit - NVIDIA", hits[0].title)
    assertEquals("https://www.techpowerup.com/gpu-specs/jetson-orin-nano-super.c4377", hits[1].url)
  }

  @Test
  fun `snippets come out as text, entities decoded and bold gone`() {
    val snippet = duckDuckGoHits(real)[0].snippet
    assertTrue(snippet, snippet.startsWith("Jetson Orin Nano Developer Kit Gets a \"Super\" Boost"))
    assertFalse(snippet, snippet.contains("<b>"))
    assertFalse(snippet, snippet.contains("&quot;"))
  }

  @Test
  fun `links back to duckduckgo are skipped`() {
    // Adverts and the site's own furniture link to duckduckgo.com, never to the result.
    val html =
      """<a rel="nofollow" href="https://duckduckgo.com/y.js?ad=1" class='result-link'>Ad</a>
         <td class='result-snippet'>buy</td>
         <a rel="nofollow" href="https://example.com/real" class='result-link'>Real</a>
         <td class='result-snippet'>the page</td>"""
    assertEquals(listOf(SearchHit("Real", "https://example.com/real", "the page")), duckDuckGoHits(html))
  }

  @Test
  fun `a challenge page is nothing rather than a wrong answer`() {
    // What a GET gets: a 202 bot challenge with no results in it.
    assertEquals(emptyList<SearchHit>(), duckDuckGoHits("<html><body>Unfortunately, bots use DuckDuckGo too. anomaly</body></html>"))
  }

  @Test
  fun `each snippet belongs to its own result`() {
    val html =
      """<a href="https://a.example" class='result-link'>A</a>
         <a href="https://b.example" class='result-link'>B</a>
         <td class='result-snippet'>about B</td>"""
    // A has no snippet of its own; it must not borrow B's.
    assertEquals(listOf(SearchHit("A", "https://a.example", ""), SearchHit("B", "https://b.example", "about B")), duckDuckGoHits(html))
  }

  @Test
  fun `the search is a post to the lite page with the question escaped`() {
    assertEquals("https://lite.duckduckgo.com/lite/" to "q=orin%20nano%20super", duckDuckGoForm(" orin nano super "))
    assertNull(duckDuckGoForm("  "))
  }
}


class MoreProvidersTest {

  @Test
  fun `firecrawl posts json to v2 search and asks for each page as markdown`() {
    val call = searchCall(SearchProvider.FIRECRAWL, "orin nano", baseUrl = "", apiKey = "fc-123")!!
    assertEquals("https://api.firecrawl.dev/v2/search", call.url)
    assertEquals("Bearer fc-123", call.headers["Authorization"])
    assertEquals("application/json", call.contentType)
    val body = org.json.JSONObject(call.body!!)
    assertEquals("orin nano", body.getString("query"))
    assertEquals(
      "markdown",
      body.getJSONObject("scrapeOptions").getJSONArray("formats").getJSONObject(0).getString("type"),
    )
  }

  @Test
  fun `hosted firecrawl needs a key and a self-hosted one does not`() {
    assertNull(searchCall(SearchProvider.FIRECRAWL, "q", baseUrl = "", apiKey = ""))
    val own = searchCall(SearchProvider.FIRECRAWL, "q", baseUrl = "http://192.168.1.5:3002/", apiKey = "")!!
    assertEquals("http://192.168.1.5:3002/v2/search", own.url)
    // No key, so no Authorization header at all - not an empty "Bearer ".
    assertFalse(own.headers.containsKey("Authorization"))
  }

  @Test
  fun `tavily posts json with its key and asks for page text`() {
    val call = searchCall(SearchProvider.TAVILY, "orin nano", baseUrl = "", apiKey = "tvly-9")!!
    assertEquals("https://api.tavily.com/search", call.url)
    assertEquals("Bearer tvly-9", call.headers["Authorization"])
    assertEquals("text", org.json.JSONObject(call.body!!).getString("include_raw_content"))
    assertNull(searchCall(SearchProvider.TAVILY, "q", baseUrl = "", apiKey = " "))
  }

  @Test
  fun `duckduckgo is a form post and the get-only builder declines it`() {
    val call = searchCall(SearchProvider.DUCKDUCKGO, "orin nano", "", "")!!
    assertEquals("https://lite.duckduckgo.com/lite/", call.url)
    assertEquals("q=orin%20nano", call.body)
    assertEquals("application/x-www-form-urlencoded", call.contentType)
    // The old GET builder must not hand back a GET for a POST-only service.
    assertNull(searchRequest(SearchProvider.DUCKDUCKGO, "orin nano", "", ""))
  }

  @Test
  fun `the older services are still plain gets`() {
    val call = searchCall(SearchProvider.SEARXNG, "q", "https://s.example", "")!!
    assertNull(call.body)
    assertTrue(call.url.startsWith("https://s.example/search?q=q"))
  }

  @Test
  fun `firecrawl results carry the page they scraped`() {
    val body =
      """{"success":true,"data":{"web":[
           {"url":"https://www.nvidia.com/orin","title":"Jetson Orin Nano Super","description":"Buy","markdown":"| AI Performance | 67 TOPS |"},
           {"url":"https://b.example","title":"B","description":"no page","markdown":null}]}}"""
    val hits = hitsFrom(SearchProvider.FIRECRAWL, body)
    assertEquals(2, hits.size)
    assertEquals("| AI Performance | 67 TOPS |", hits[0].page)
    // A null markdown is no page, not the text "null".
    assertEquals("", hits[1].page)
    assertEquals("no page", hits[1].snippet)
  }

  @Test
  fun `a self-hosted firecrawl on the older api is still read`() {
    // v1 answered with data as a plain array. A self-hosted instance is whatever version its
    // owner last pulled.
    val v1 = """{"success":true,"data":[{"url":"https://a.example","title":"A","description":"d","markdown":"page"}]}"""
    assertEquals(listOf(SearchHit("A", "https://a.example", "d", "page")), hitsFrom(SearchProvider.FIRECRAWL, v1))
  }

  @Test
  fun `tavily results carry their raw content`() {
    val body =
      """{"query":"q","results":[
           {"title":"T","url":"https://t.example","content":"short","score":0.8,"raw_content":"the whole page"},
           {"title":"U","url":"https://u.example","content":"only this","raw_content":null}]}"""
    val hits = hitsFrom(SearchProvider.TAVILY, body)
    assertEquals("the whole page", hits[0].page)
    assertEquals("", hits[1].page)
    assertEquals("only this", hits[1].snippet)
  }

  @Test
  fun `duckduckgo results come through the same door as the rest`() {
    val html = """<a rel="nofollow" href="https://example.com/p" class='result-link'>Title</a><td class='result-snippet'>Snip</td>"""
    assertEquals(listOf(SearchHit("Title", "https://example.com/p", "Snip")), hitsFrom(SearchProvider.DUCKDUCKGO, html))
  }
}
