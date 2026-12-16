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

package com.lin.agent.core.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recognising an MCP portal, and opening it.
 *
 * The failure this is for: a Hindsight bank behind Cloudflare's MCP Portal lists the portal's
 * own three meta tools and nothing else, because the server behind it is switched off for this
 * client. Nothing says so, and the bank reads as a memory bank with no memory tools.
 */
class PortalTest {

  private val meta =
    listOf(
      "hindsight-yoru.portal_list_servers",
      "hindsight-yoru.portal_toggle_servers",
      "hindsight-yoru.portal_toggle_single_server",
    )

  @Test
  fun aToolIsFoundByWhatItDoesNotByItsWholeName() {
    // The bug in one line: a bank's retain arrives prefixed twice over.
    assertEquals("retain", bareToolName("yoru.hindsight-yoru.retain"))
    assertEquals("retain", bareToolName("retain"))
  }

  @Test
  fun aServerOfferingNothingButMetaToolsIsAPortal() {
    assertTrue(onlyPortalTools(meta))
    assertFalse("a bank with real tools needs no opening", onlyPortalTools(meta + "hindsight-yoru.retain"))
    assertFalse("nothing at all is not a portal", onlyPortalTools(emptyList()))
  }

  @Test
  fun theMetaToolsAreFoundUnderWhateverTheyArePrefixedWith() {
    assertEquals("hindsight-yoru.portal_list_servers", portalToolNamed(meta, Portal.LIST))
    assertEquals(
      "hindsight-yoru.portal_toggle_single_server",
      portalToolNamed(meta, Portal.TOGGLE_ONE),
    )
    assertNull(portalToolNamed(listOf("yoru.retain"), Portal.LIST))
  }

  // ---- what is behind it ----

  @Test
  fun serversAreReadFromJsonObjects() {
    val said =
      """[{"name": "hindsight", "enabled": false}, {"name": "other", "enabled": true}]"""
    assertEquals(
      listOf(PortalServer("hindsight", false), PortalServer("other", true)),
      portalServersIn(said),
    )
  }

  @Test
  fun serversAreReadWhenTheListIsWrappedOrBare() {
    assertEquals(
      listOf(PortalServer("hindsight", true)),
      portalServersIn("""{"servers": [{"server_name": "hindsight", "status": "active"}]}"""),
    )
    assertEquals(
      listOf(PortalServer("hindsight", false)),
      portalServersIn("""["hindsight"]"""),
    )
  }

  @Test
  fun serversAreReadFromAListMeantForAPerson() {
    // An MCP result is text, and a portal may answer in prose. Reading it loosely beats
    // reporting a bank with no tools.
    val said = "Servers:\n- hindsight (disabled)\n- calendar: enabled"
    assertEquals(
      listOf(PortalServer("hindsight", false), PortalServer("calendar", true)),
      portalServersIn(said),
    )
  }

  @Test
  fun nothingIsAFineAnswer() {
    assertTrue(portalServersIn("").isEmpty())
    assertTrue(portalServersIn("   ").isEmpty())
  }

  // ---- turning them on ----

  @Test
  fun theToggleIsFilledFromTheSchemaThePortalPublished() {
    val schema =
      """{"type":"object","properties":{"servers":{"type":"array"},"enabled":{"type":"boolean"}},"required":["servers","enabled"]}"""
    val arguments = toggleArguments(schema, listOf("hindsight"))
    assertEquals(listOf("hindsight"), arguments?.get("servers"))
    assertEquals(true, arguments?.get("enabled"))
  }

  @Test
  fun aSingleServerToggleTakesOneName() {
    val schema =
      """{"type":"object","properties":{"server_name":{"type":"string"},"enable":{"type":"boolean"}},"required":["server_name"]}"""
    val arguments = toggleArguments(schema, listOf("hindsight", "other"))
    assertEquals("hindsight", arguments?.get("server_name"))
    assertEquals(true, arguments?.get("enable"))
  }

  @Test
  fun aSchemaAskingForSomethingUnknownIsNotGuessedAt() {
    // A wrong guess is a call that is accepted and does nothing, which from the phone looks
    // exactly like a portal that cannot be opened and takes months to notice.
    val schema =
      """{"type":"object","properties":{"scope":{"type":"string"}},"required":["scope"]}"""
    assertNull(toggleArguments(schema, listOf("hindsight")))
  }

  @Test
  fun aToggleThatNeedsNothingIsCalledWithNothing() {
    val schema = """{"type":"object","properties":{"enabled":{"type":"boolean"}}}"""
    assertEquals(mapOf("enabled" to true), toggleArguments(schema, emptyList()))
  }
}
