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

package com.lin.agent.core.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsInReachTest {

  private val all = ToolsInReach()

  @Test
  fun `a phone with everything set up withholds nothing`() {
    assertEquals(emptySet<String>(), outOfReach(all, delegateName = "delegate"))
  }

  @Test
  fun `no notes folder withholds all eight notes tools and nothing else`() {
    val withheld = outOfReach(all.copy(notes = false), "delegate")
    assertEquals(8, withheld.size)
    assertTrue("write_note_to_self" in withheld)
    assertTrue("read_my_notes" in withheld)
    assertFalse("search_web" in withheld)
  }

  @Test
  fun `reading into the knowledge base needs somewhere to put it and something to fetch it`() {
    val noDatabase = outOfReach(all.copy(knowledge = false), "delegate")
    assertTrue("learn_page" in noDatabase)
    assertTrue("search_knowledge" in noDatabase)
    // The fetcher is still there, so finding pages still is.
    assertFalse("map_site" in noDatabase)

    val noFetcher = outOfReach(all.copy(fetching = false), "delegate")
    assertTrue("learn_page" in noFetcher)
    assertTrue("map_site" in noFetcher)
    // The database is there, so what is already in it can still be searched.
    assertFalse("search_knowledge" in noFetcher)
  }

  @Test
  fun `without an embedder, nothing that searches by meaning is offered`() {
    val withheld = outOfReach(all.copy(embedder = false), "delegate")
    assertEquals(setOf("remember", "recall", "find_photo"), withheld)
  }

  @Test
  fun `an unconnected photo library and cloud cost nothing and take nothing else with them`() {
    val noLibrary = outOfReach(all.copy(photos = false), "delegate")
    assertEquals(setOf("search_photo_library", "photo_albums"), noLibrary)
    // The phone's own photo search is not the library's, and keeps working without it.
    assertFalse("find_photo" in noLibrary)

    val noCloud = outOfReach(all.copy(cloud = false), "delegate")
    assertEquals(7, noCloud.size)
    assertTrue("read_cloud_file" in noCloud)
    assertTrue("add_to_cloud_note" in noCloud)
    // The notes folder on the phone is a different thing and is still offered.
    assertFalse("read_note" in noCloud)
    assertFalse("search_photo_library" in noCloud)
  }

  @Test
  fun `the engine owns the delegate name, so it is passed in`() {
    assertTrue("delegate" in outOfReach(all.copy(delegate = false), "delegate"))
    assertTrue("hand_off" in outOfReach(all.copy(delegate = false), "hand_off"))
  }

  @Test
  fun `a bare phone withholds a lot, and the lists do not overlap into nonsense`() {
    val withheld =
      outOfReach(
        ToolsInReach(notes = false, knowledge = false, fetching = false, browser = false, embedder = false, delegate = false),
        "delegate",
      )
    assertEquals(8 + 2 + 2 + 1 + 1 + 3 + 1, withheld.size)
    assertTrue("screenshot_page" in withheld)
  }

  @Test
  fun `without screen access, neither seeing nor acting on the screen is offered`() {
    assertEquals(setOf("read_screen", "use_screen"), outOfReach(all.copy(screen = false), "delegate"))
  }
}
