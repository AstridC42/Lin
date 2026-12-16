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

package com.lin.agent.core.apps

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImmichTest {

  @Test
  fun `an address is checked, and the one copied off the API key page works too`() {
    assertEquals("https://photos.example.com", Immich.baseOf("https://photos.example.com/"))
    assertEquals("https://photos.example.com", Immich.baseOf(" https://photos.example.com/api "))
    assertEquals("http://192.168.1.4:2283", Immich.baseOf("http://192.168.1.4:2283/api/"))
    assertNull(Immich.baseOf("photos.example.com"))
    assertNull(Immich.baseOf("https://"))
    assertNull(Immich.baseOf(""))
    assertFalse(Immich.configured("https://photos.example.com", " "))
    assertTrue(Immich.configured("https://photos.example.com", "abc"))
  }

  @Test
  fun `the search asks for a query and a count and nothing a server might not know`() {
    val body = JSONObject(Immich.searchBody("boat in greece", 5))
    assertEquals(setOf("query", "size"), body.keys().asSequence().toSet())
    assertEquals("boat in greece", body.getString("query"))
    assertEquals(5, body.getInt("size"))
    // Out of range is brought back in rather than sent and refused.
    assertEquals(100, JSONObject(Immich.searchBody("x", 9999)).getInt("size"))
    assertEquals(1, JSONObject(Immich.searchBody("x", 0)).getInt("size"))
  }

  @Test
  fun `a photo is read out of an answer, and what is missing from it costs nothing`() {
    val body =
      """
      {"assets":{"count":2,"items":[
        {"id":"a1","originalFileName":"Boat.jpg","type":"IMAGE","localDateTime":"2019-08-03T17:04:00.000Z",
         "exifInfo":{"city":"Naxos","country":"Greece","description":"the blue one"},
         "people":[{"name":"Dana"},{"name":""}]},
        {"id":"b2","originalFileName":"Clip.mp4","type":"VIDEO","fileCreatedAt":"2024-01-09T08:00:00.000Z"}
      ]}}
      """
    val photos = Immich.photosFrom(body)
    assertEquals(2, photos.size)
    assertEquals("2019-08-03", photos[0].day)
    assertEquals("Naxos, Greece", photos[0].place)
    assertEquals(listOf("Dana"), photos[0].people)
    assertFalse(photos[0].video)
    // No exif, no people, a date from the other field: still a photo, not a dropped row.
    assertEquals("2024-01-09", photos[1].day)
    assertEquals("", photos[1].place)
    assertTrue(photos[1].video)
    assertEquals(
      "Photo: Boat.jpg, 2019-08-03, Naxos, Greece, with Dana - the blue one\n" +
        "Video: Clip.mp4, 2024-01-09",
      Immich.describePhotos(photos),
    )
  }

  @Test
  fun `nonsense from the far end is not a crash`() {
    assertEquals(emptyList<Immich.Photo>(), Immich.photosFrom("<html>not found</html>"))
    assertEquals(emptyList<Immich.Photo>(), Immich.photosFrom("""{"assets":{}}"""))
    assertEquals(emptyList<Immich.Album>(), Immich.albumsFrom("{}"))
    assertFalse(Immich.pinged("<html>"))
    assertTrue(Immich.pinged("""{"res":"pong"}"""))
  }

  @Test
  fun `albums are listed with the biggest first`() {
    val body =
      """[{"id":"1","albumName":"Greece","assetCount":412,"startDate":"2019-07-28T00:00:00.000Z",
            "endDate":"2019-08-11T00:00:00.000Z"},
          {"id":"2","albumName":"Kitchen","assetCount":3,"startDate":"2024-01-01T00:00:00.000Z",
            "endDate":"2024-01-01T00:00:00.000Z"}]"""
    assertEquals(
      "Greece: 412 photos, 2019-07-28 to 2019-08-11\nKitchen: 3 photos, 2024-01-01",
      Immich.describeAlbums(Immich.albumsFrom(body)),
    )
  }

  @Test
  fun `the addresses are the ones Immich answers on`() {
    val base = "https://photos.example.com"
    assertEquals("$base/api/server/ping", Immich.pingUrl(base))
    assertEquals("$base/api/search/smart", Immich.searchUrl(base))
    assertEquals("$base/api/albums", Immich.albumsUrl(base))
    assertEquals("$base/api/assets/a1/thumbnail?size=preview", Immich.thumbnailUrl(base, "a1"))
    assertEquals("x-api-key", Immich.headers("k")["x-api-key"]?.let { "x-api-key" })
    assertEquals("k", Immich.headers(" k ")["x-api-key"])
  }
}
