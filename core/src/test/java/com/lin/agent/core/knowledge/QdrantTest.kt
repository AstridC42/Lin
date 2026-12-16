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

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QdrantTest {

  @Test
  fun `an address has to be an address`() {
    assertEquals("http://nas.local:6333", Qdrant.baseOf(" http://nas.local:6333/ "))
    assertEquals("https://x.cloud.qdrant.io", Qdrant.baseOf("https://x.cloud.qdrant.io"))
    assertNull(Qdrant.baseOf("nas.local:6333"))
    assertNull(Qdrant.baseOf(""))
    assertNull(Qdrant.baseOf("http://"))
  }

  @Test
  fun `a collection name is a path segment and nothing else`() {
    assertTrue(Qdrant.validCollection("lin"))
    assertTrue(Qdrant.validCollection("my_notes-2"))
    assertFalse(Qdrant.validCollection("my notes"))
    assertFalse(Qdrant.validCollection("../etc"))
    assertFalse(Qdrant.validCollection(""))
  }

  @Test
  fun `a blank collection falls back to the default, and that is what is configured`() {
    assertEquals(Qdrant.DEFAULT_COLLECTION, Qdrant.collectionOf("  "))
    assertTrue(Qdrant.configured("http://nas.local:6333", ""))
    assertFalse(Qdrant.configured("nas.local", "lin"))
    assertFalse(Qdrant.configured("http://nas.local:6333", "bad name"))
  }

  @Test
  fun `the key is only sent when there is one`() {
    assertEquals(mapOf("Content-Type" to "application/json"), Qdrant.headers("  "))
    assertEquals("secret", Qdrant.headers(" secret ")["api-key"])
  }

  @Test
  fun `a save that comes back has been written`() {
    assertTrue(Qdrant.upsertUrl("http://h:6333", "lin").endsWith("/collections/lin/points?wait=true"))
    assertEquals("http://h:6333/collections/lin/points/search", Qdrant.searchUrl("http://h:6333", "lin"))
  }

  @Test
  fun `a collection is made for this phone's embedder, measured the way Yoru measures elsewhere`() {
    val body = JSONObject(Qdrant.createBody(768))
    assertEquals(768, body.getJSONObject("vectors").getInt("size"))
    assertEquals("Cosine", body.getJSONObject("vectors").getString("distance"))
  }

  @Test
  fun `saving the same page twice replaces its passages rather than doubling them`() {
    assertEquals(Qdrant.pointId("https://example.com/a", 3), Qdrant.pointId("https://example.com/a", 3))
    assertFalse(Qdrant.pointId("https://example.com/a", 3) == Qdrant.pointId("https://example.com/a", 4))
    assertFalse(Qdrant.pointId("https://example.com/a", 3) == Qdrant.pointId("https://example.com/b", 3))
  }

  @Test
  fun `a point carries its text and where it came from`() {
    val point =
      Qdrant.Point(
        id = "id-1",
        vector = floatArrayOf(0.5f, -0.25f),
        passage = Passage("The text.", source = "https://example.com", title = "Example"),
        at = 1700,
      )
    val written = JSONObject(Qdrant.upsertBody(listOf(point))).getJSONArray("points").getJSONObject(0)
    assertEquals("id-1", written.getString("id"))
    assertEquals(2, written.getJSONArray("vector").length())
    assertEquals(0.5, written.getJSONArray("vector").getDouble(0), 1e-6)
    assertEquals("The text.", written.getJSONObject("payload").getString("text"))
    assertEquals("https://example.com", written.getJSONObject("payload").getString("source"))
    assertEquals(1700L, written.getJSONObject("payload").getLong("at"))
  }

  @Test
  fun `a search asks for a sane number of passages`() {
    assertEquals(5, JSONObject(Qdrant.searchBody(floatArrayOf(1f))).getInt("limit"))
    assertEquals(1, JSONObject(Qdrant.searchBody(floatArrayOf(1f), limit = 0)).getInt("limit"))
    assertEquals(50, JSONObject(Qdrant.searchBody(floatArrayOf(1f), limit = 900)).getInt("limit"))
    assertTrue(JSONObject(Qdrant.searchBody(floatArrayOf(1f))).getBoolean("with_payload"))
  }

  @Test
  fun `results come back best first, and a point somebody else wrote is skipped`() {
    val body =
      """
      {"result":[
        {"score":0.82,"payload":{"text":"Best.","source":"a","title":"A"}},
        {"score":0.40,"payload":{"nothing":"here"}},
        {"score":0.31,"payload":{"text":"Also.","source":"b"}}
      ]}
      """
    val hits = Qdrant.hitsFrom(body)
    assertEquals(2, hits.size)
    assertEquals("Best.", hits[0].passage.text)
    assertEquals(0.82, hits[0].score, 1e-6)
    assertEquals("b", hits[1].passage.source)
  }

  @Test
  fun `rubbish and refusals do not become results`() {
    assertEquals(emptyList<KnowledgeHit>(), Qdrant.hitsFrom("not json"))
    assertEquals(emptyList<KnowledgeHit>(), Qdrant.hitsFrom("""{"status":{"error":"Not found"}}"""))
    assertEquals("Not found", Qdrant.errorFrom("""{"status":{"error":"Not found"}}"""))
    assertNull(Qdrant.errorFrom("""{"status":"ok"}"""))
  }

  @Test
  fun `an unreadable count is not reported as an empty collection`() {
    assertEquals(1234L, Qdrant.countFrom("""{"result":{"points_count":1234}}"""))
    assertEquals(0L, Qdrant.countFrom("""{"result":{"points_count":0}}"""))
    assertNull(Qdrant.countFrom("""{"result":{}}"""))
    assertNull(Qdrant.countFrom("nonsense"))
  }

  @Test
  fun `the collection says what size of vector it was made for`() {
    val body = """{"result":{"config":{"params":{"vectors":{"size":768,"distance":"Cosine"}}}}}"""
    assertEquals(768, Qdrant.dimensionsFrom(body))
    assertNull(Qdrant.dimensionsFrom("""{"result":{"config":{"params":{}}}}"""))
  }
}
