/*
 * Copyright 2026 The Lin Authors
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

import com.lin.agent.core.knowledge.KnowledgeHit
import com.lin.agent.core.knowledge.Passage
import com.lin.agent.core.knowledge.Qdrant
import com.lin.agent.core.knowledge.chunk
import com.lin.agent.core.knowledge.describeHits
import com.lin.agent.core.web.Firecrawl
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.EmbedPart
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.web.FirecrawlClient
import com.lin.agent.web.QdrantClient

/**
 * Lin's knowledge base: read something once, and be able to use it for ever.
 *
 * This is the pair of things an assistant needs to stop being a chat window. A page, a manual
 * or a whole site is read, cut into passages, embedded on the phone and written to the user's
 * own Qdrant; later, a question finds the three passages that answer it. Neither half is much
 * use alone - storage with nothing to put in it, or a crawler with nowhere to put what it
 * finds - which is why they are one file and are set up together.
 *
 * Everything here is withheld unless it is set up (see `ConversationViewModel.withheldThisTurn`),
 * so a phone with no database described none of this to the model and pays nothing for it.
 */

/** Shared wording, so every tool says the same thing about a missing embedder. */
private const val NO_EMBEDDER =
  "The knowledge base needs the embedding model, which is not on this phone yet. Tell the user " +
    "they can download EmbeddingGemma 2 in settings, and carry on without it."

private const val NO_DATABASE =
  "No knowledge database is set up. Tell the user they can add their Qdrant address in " +
    "settings, under Tools, and carry on without it."

private const val NO_FIRECRAWL =
  "Firecrawl is not set up, so pages cannot be fetched for the knowledge base. Tell the user " +
    "they can add their own Firecrawl address in settings, under Tools."

/**
 * Looks something up in what Lin has read.
 *
 * The one tool here that gets used every day, and the reason for the rest.
 */
class SearchKnowledgeTool(
  private val qdrant: QdrantClient,
  private val embedders: Embedders,
) : AgentTool {

  override val name = "search_knowledge"

  override val description =
    "Search the knowledge base: documents, pages and sites the user has had Lin read and keep. " +
      "Use it for anything about their own material rather than general knowledge."

  override val parameters =
    listOf(
      ToolParameter(
        name = "query",
        type = ParamType.STRING,
        description = "What to look for, as a question or a phrase in the user's own words.",
      )
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Call search_knowledge for anything that might be in the user's own documents or the pages " +
      "they have had you read. Answer from the passages it gives back and say which one you " +
      "used; if it finds nothing, say so rather than answering from general knowledge as " +
      "though it had been found there."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val query = (arguments["query"] as? String)?.trim().orEmpty()
    if (query.isEmpty()) return ToolResult.Failed("There was nothing to look for.")

    val vector =
      embedders.withEmbedder { it.embed(listOf(EmbedPart.Text(query))) }
        ?: return ToolResult.Failed(NO_EMBEDDER)
    if (vector.isEmpty()) return ToolResult.Failed("The embedding model could not read that.")

    return when (val found = qdrant.search(vector)) {
      is QdrantClient.Result.NotSet -> ToolResult.Failed(NO_DATABASE)
      is QdrantClient.Result.Failed -> ToolResult.Failed(found.why)
      is QdrantClient.Result.Ok -> ToolResult.Ok(describeHits(found.value))
    }
  }
}

/**
 * Keeps a piece of text, given to Lin rather than fetched.
 *
 * For what somebody dictates or pastes: a procedure, a set of door codes, the notes from a
 * meeting. [RememberTool] is for one sentence about the user; this is for a page of something.
 */
class SaveKnowledgeTool(
  private val qdrant: QdrantClient,
  private val embedders: Embedders,
) : AgentTool {

  override val name = "save_knowledge"

  override val description =
    "Keep a piece of text in the knowledge base so it can be searched later. For documents, " +
      "procedures and reference material - not for one-line facts about the user."

  override val parameters =
    listOf(
      ToolParameter(name = "text", type = ParamType.STRING, description = "The text to keep, in full."),
      ToolParameter(
        name = "title",
        type = ParamType.STRING,
        description = "A short name for it, so it can be recognised in a search result.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Call save_knowledge when the user gives you something they will want to look up again - a " +
      "procedure, notes, reference material. Use remember for a single lasting fact about them."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val text = (arguments["text"] as? String)?.trim().orEmpty()
    if (text.isEmpty()) return ToolResult.Failed("There was nothing to keep.")
    val title = (arguments["title"] as? String)?.trim().orEmpty()
    // Its own name is its source, so saving the same thing twice replaces it.
    val source = "note:" + title.ifBlank { text.take(60) }
    return store(qdrant, embedders, listOf(Firecrawl.Page(url = source, title = title, markdown = text)))
  }
}

/**
 * Reads one page and keeps it.
 *
 * Firecrawl rather than Lin's own reader, and on purpose: the pages worth keeping are
 * documentation and wikis, which are exactly the pages built in JavaScript that a plain fetch
 * comes back empty on.
 */
class LearnPageTool(
  private val firecrawl: FirecrawlClient,
  private val qdrant: QdrantClient,
  private val embedders: Embedders,
) : AgentTool {

  override val name = "learn_page"

  override val description =
    "Read one web page and keep it in the knowledge base, so questions about it can be " +
      "answered later without fetching it again."

  override val parameters =
    listOf(ToolParameter(name = "url", type = ParamType.STRING, description = "The address of the page."))

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Call learn_page when the user asks you to read and keep a page, or when a page you have " +
      "just used is clearly worth having again. Tell them how many passages were kept."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val url = (arguments["url"] as? String)?.trim().orEmpty()
    if (!url.startsWith("http")) return ToolResult.Failed("That is not a web address.")
    return when (val got = firecrawl.scrape(url)) {
      is FirecrawlClient.Result.NotSet -> ToolResult.Failed(NO_FIRECRAWL)
      is FirecrawlClient.Result.Failed -> ToolResult.Failed(got.why)
      is FirecrawlClient.Result.Ok -> store(qdrant, embedders, listOf(got.value))
    }
  }
}

/**
 * Walks a site and keeps what it finds.
 *
 * The capped one. Every page that comes back is embedded on the phone and written to the
 * user's database, so this is minutes of work and some of their storage - [Firecrawl]'s own
 * cap is the ceiling and the model is told to say what it did.
 */
class LearnSiteTool(
  private val firecrawl: FirecrawlClient,
  private val qdrant: QdrantClient,
  private val embedders: Embedders,
) : AgentTool {

  override val name = "learn_site"

  override val description =
    "Read several pages of a site and keep them in the knowledge base. Slow: it fetches, reads " +
      "and stores up to ${Firecrawl.MAX_CRAWL_PAGES} pages."

  override val parameters =
    listOf(
      ToolParameter(name = "url", type = ParamType.STRING, description = "The address to start from."),
      ToolParameter(
        name = "pages",
        type = ParamType.INTEGER,
        description = "How many pages at most, up to ${Firecrawl.MAX_CRAWL_PAGES}.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Call learn_site only when the user asks for a whole site or section to be read and kept - " +
      "it takes minutes. Say how many pages were read and that it is stored."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val url = (arguments["url"] as? String)?.trim().orEmpty()
    if (!url.startsWith("http")) return ToolResult.Failed("That is not a web address.")
    val pages = (arguments["pages"] as? Number)?.toInt() ?: Firecrawl.MAX_CRAWL_PAGES
    return when (val got = firecrawl.crawl(url, pages)) {
      is FirecrawlClient.Result.NotSet -> ToolResult.Failed(NO_FIRECRAWL)
      is FirecrawlClient.Result.Failed -> ToolResult.Failed(got.why)
      is FirecrawlClient.Result.Ok ->
        if (got.value.isEmpty()) ToolResult.Failed("Nothing on that site could be read.")
        else store(qdrant, embedders, got.value)
    }
  }
}

/** What is on a site, without reading any of it. Cheap, and often all that is needed. */
class MapSiteTool(private val firecrawl: FirecrawlClient) : AgentTool {

  override val name = "map_site"

  override val description =
    "List the addresses on a site, optionally only those matching a word. Use it to find the " +
      "right page before reading one."

  override val parameters =
    listOf(
      ToolParameter(name = "url", type = ParamType.STRING, description = "The site's address."),
      ToolParameter(
        name = "about",
        type = ParamType.STRING,
        description = "Only addresses matching this word or phrase.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Call map_site to find which page of a site to read, then read_page or learn_page on the " +
      "one you want, rather than guessing an address."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val url = (arguments["url"] as? String)?.trim().orEmpty()
    if (!url.startsWith("http")) return ToolResult.Failed("That is not a web address.")
    val about = (arguments["about"] as? String)?.trim().orEmpty()
    return when (val got = firecrawl.map(url, about, limit = 60)) {
      is FirecrawlClient.Result.NotSet -> ToolResult.Failed(NO_FIRECRAWL)
      is FirecrawlClient.Result.Failed -> ToolResult.Failed(got.why)
      is FirecrawlClient.Result.Ok ->
        if (got.value.isEmpty()) ToolResult.Ok("That site listed no addresses.")
        else ToolResult.Ok(got.value.take(40).joinToString("\n"))
    }
  }
}

/**
 * Cuts pages into passages, embeds them and writes them.
 *
 * Shared by everything that puts something in, so that a saved note and a crawled site are
 * stored identically - the same chunking, the same ids, the same payload. A search cannot tell
 * them apart and should not have to.
 */
private suspend fun store(
  qdrant: QdrantClient,
  embedders: Embedders,
  pages: List<Firecrawl.Page>,
): ToolResult {
  val now = System.currentTimeMillis()
  val points: List<Qdrant.Point> =
    embedders.withEmbedder<List<Qdrant.Point>> { embedder ->
      buildList<Qdrant.Point> {
        for (page in pages) {
          val passages: List<String> = chunk(page.markdown)
          passages.forEachIndexed { index, text ->
            val vector: FloatArray = embedder.embed(listOf(EmbedPart.Text(text)))
            if (vector.isNotEmpty()) {
              add(
                Qdrant.Point(
                  id = Qdrant.pointId(page.url, index),
                  vector = vector,
                  passage = Passage(text = text, source = page.url, title = page.title),
                  at = now,
                )
              )
            }
          }
        }
      }
    } ?: return ToolResult.Failed(NO_EMBEDDER)

  if (points.isEmpty()) return ToolResult.Failed("There was nothing readable to keep.")

  return when (val saved = qdrant.save(points)) {
    is QdrantClient.Result.NotSet -> ToolResult.Failed(NO_DATABASE)
    is QdrantClient.Result.Failed -> ToolResult.Failed(saved.why)
    is QdrantClient.Result.Ok -> {
      val what = if (pages.size == 1) "\"${pages.first().title.ifBlank { pages.first().url }}\"" else "${pages.size} pages"
      ToolResult.Ok("Kept $what as ${saved.value} passages in the knowledge base.")
    }
  }
}

/** Only for the settings screen: what is in there, as a sentence. */
internal fun describeCount(count: Long?): String =
  when {
    count == null -> ""
    count == 0L -> "Nothing stored yet"
    count == 1L -> "1 passage stored"
    else -> "$count passages stored"
  }

/** Not used by the tools; kept beside them so the shape of a hit has one owner. */
internal fun firstSource(hits: List<KnowledgeHit>): String = hits.firstOrNull()?.passage?.source.orEmpty()
