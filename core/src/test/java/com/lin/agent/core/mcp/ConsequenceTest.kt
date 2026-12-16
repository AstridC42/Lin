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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ConsequenceTest {

  @Test
  fun `the tools that reach another person wait`() {
    for (name in listOf("send_message", "sendEmail", "send-mail", "reply", "forward")) {
      assertNotNull(name, askFirst(name))
    }
  }

  @Test
  fun `the tools that only look do not`() {
    for (name in
      listOf("get_message", "list_drafts", "search_threads", "read_note", "download_attachment")) {
      assertNull(name, askFirst(name))
    }
  }

  /**
   * The case the leading-word rule exists for.
   *
   * Both of these carry a word from the ask list, and neither changes anything. A rule that
   * looked for the word anywhere would put a confirmation card in front of a search, which is
   * how people learn to tap the card without reading it.
   */
  @Test
  fun `a reading verb settles it, whatever follows`() {
    assertNull(askFirst("get_sent_messages"))
    assertNull(askFirst("search_deleted_items"))
    assertNull(askFirst("list_cancelled_orders"))
    assertNull(askFirst("find_shared_files"))
  }

  /** Noun first, verb second, which plenty of servers do. */
  @Test
  fun `the verb is found when it is not leading`() {
    assertNotNull(askFirst("email_send"))
    assertNotNull(askFirst("message_delete"))
  }

  /**
   * `draft_reply` carries "reply" and is still safe, because the leading word says a draft is
   * what comes out. If that ever stops being true, this is where it will be noticed.
   */
  @Test
  fun `a draft is the outcome, not the risk`() {
    assertNull(askFirst("create_draft"))
    assertNull(askFirst("draft_reply"))
  }

  @Test
  fun `the reason is in words the person can read`() {
    assertEquals("sends it", askFirst("send_message")?.why)
    assertEquals("spends money", askFirst("purchase_item")?.why)
    assertEquals("deletes something, and that cannot be undone", askFirst("delete_draft")?.why)
  }

  @Test
  fun `names are split however the server wrote them`() {
    assertEquals(listOf("send", "message"), words("send_message"))
    assertEquals(listOf("send", "message"), words("sendMessage"))
    assertEquals(listOf("send", "message"), words("send-message"))
    assertEquals(listOf("gmail", "send", "message"), words("gmail.sendMessage"))
  }

  /**
   * A memory server's tools must not be staged.
   *
   * Yoru's memory is about to live on an MCP server, and recall runs on ordinary turns -
   * several times a conversation, with nobody looking at the screen during a voice exchange.
   * A confirmation card in front of it would stop Yoru remembering anything at all.
   */
  @Test
  fun `remembering is not an action that needs confirming`() {
    for (name in listOf("retain", "recall", "reflect", "remember", "search_memory")) {
      assertNull(name, askFirst(name))
    }
  }

  @Test
  fun `a name with nothing in it is not a trap`() {
    assertNull(askFirst(""))
    assertNull(askFirst("___"))
    assertNull(askFirst("doit"))
  }
}
