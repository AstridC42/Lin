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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextcloudTest {

  @Test
  fun `signing in reads what the server hands back, and nothing less`() {
    val body =
      """{"poll":{"token":"tok123","endpoint":"https://cloud.example.com/login/v2/poll"},
          "login":"https://cloud.example.com/login/v2/flow/abc"}"""
    val login = Nextcloud.loginFrom(body)
    assertEquals("https://cloud.example.com/login/v2/flow/abc", login?.page)
    assertEquals("https://cloud.example.com/login/v2/poll", login?.pollUrl)
    assertEquals("tok123", login?.token)
    // The flow is useless without all three, so half an answer is no answer.
    assertNull(Nextcloud.loginFrom("""{"login":"https://x/y"}"""))
    assertNull(Nextcloud.loginFrom("<html>"))
    assertEquals("token=tok%2B123", Nextcloud.pollBody("tok+123"))
  }

  @Test
  fun `the account is this device's own, and the password is not the user's`() {
    val body =
      """{"server":"https://cloud.example.com/","loginName":"otto","appPassword":"abcd1234"}"""
    val account = Nextcloud.accountFrom(body)
    assertEquals("https://cloud.example.com", account?.server)
    assertEquals("otto", account?.user)
    assertEquals("abcd1234", account?.password)
    // A 404 while the person has not finished signing in is not an account.
    assertNull(Nextcloud.accountFrom(""))
    assertEquals("otto", Nextcloud.userIdFrom("""{"ocs":{"data":{"id":"otto"}}}"""))
    assertEquals("", Nextcloud.userIdFrom("<html>"))
  }

  @Test
  fun `a file path keeps its slashes and loses its spaces`() {
    assertEquals("Documents/tax%20return.pdf", Nextcloud.encodePath("/Documents/tax return.pdf"))
    assertEquals("", Nextcloud.encodePath("  /  ".trim()))
    // Hebrew, which is most of what this user writes.
    assertEquals("%D7%9E%D7%A1%D7%9E%D7%9B%D7%99%D7%9D", Nextcloud.encodePath("מסמכים"))
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/otto/",
      Nextcloud.filesUrl("https://cloud.example.com", "otto"),
    )
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/otto/Documents/a%20b.txt",
      Nextcloud.filesUrl("https://cloud.example.com", "otto", "/Documents/a b.txt"),
    )
  }

  @Test
  fun `what the search found is read, and a result with no path is no use`() {
    val body =
      """
      {"ocs":{"meta":{"status":"ok"},"data":{"name":"Files","isPaginated":false,"entries":[
        {"title":"tax return.pdf","subline":"/Documents/tax return.pdf",
         "resourceUrl":"/apps/files/?dir=/Documents"},
        {"title":"notes.md","subline":"/notes.md"},
        {"title":"no path","resourceUrl":"/apps/files/"}
      ],"cursor":null}}}
      """
    val found = Nextcloud.foundFrom(body)
    assertEquals(2, found.size)
    assertEquals("Documents/tax return.pdf", found[0].path)
    assertEquals("notes.md", found[1].path)
    assertEquals("tax return.pdf  (in Documents)\nnotes.md", Nextcloud.describeFound(found))
    assertEquals(emptyList<Nextcloud.Found>(), Nextcloud.foundFrom("<html>login</html>"))
    assertEquals(
      "https://cloud.example.com/ocs/v2.php/search/providers/files/search?format=json&term=tax+return",
      Nextcloud.searchFilesUrl("https://cloud.example.com", " tax return "),
    )
  }

  @Test
  fun `sizes are said the way a person says them`() {
    assertEquals("0 bytes", Nextcloud.size(0))
    assertEquals("900 bytes", Nextcloud.size(900))
    assertEquals("2 kB", Nextcloud.size(2_400))
    assertEquals("2.4 MB", Nextcloud.size(2_400_000))
    assertEquals("1.2 GB", Nextcloud.size(1_200_000_000))
  }

  @Test
  fun `what can be read as text is decided by the name and by the server`() {
    assertTrue(Nextcloud.readableAsText("notes.md", ""))
    assertTrue(Nextcloud.readableAsText("thing", "text/plain"))
    assertTrue(Nextcloud.readableAsText("data.json", "application/json"))
    assertFalse(Nextcloud.readableAsText("tax.pdf", "application/pdf"))
    assertFalse(Nextcloud.readableAsText("photo.jpg", "image/jpeg"))
  }

  @Test
  fun `notes are read, searched and written`() {
    val body =
      """[{"id":76,"title":"Shopping","category":"home","modified":1376753464,"content":"milk and bread"},
          {"id":77,"title":"Work plan","category":"","modified":1376753000,"content":"ship the thing"},
          {"id":-1,"title":"broken"}]"""
    val notes = Nextcloud.notesFrom(body)
    assertEquals(2, notes.size)
    assertEquals("Shopping", notes[0].title)
    assertEquals("home", notes[0].category)
    assertEquals(listOf("Shopping"), Nextcloud.matching(notes, "milk").map { it.title })
    assertEquals(listOf("Shopping"), Nextcloud.matching(notes, "SHOPPING home").map { it.title })
    assertEquals(emptyList<String>(), Nextcloud.matching(notes, "milk bread ship").map { it.title })
    assertEquals(2, Nextcloud.matching(notes, "  ").size)
    assertEquals("Shopping  [home]  #76\nWork plan  #77", Nextcloud.describeNotes(notes))
    assertEquals("""{"title":"Milk","content":"two"}""", Nextcloud.noteBody("Milk", "two"))
    // Only what is being set: a title left out must not blank the title on the server.
    assertEquals("""{"content":"more"}""", Nextcloud.noteBody(content = "more"))
  }

  @Test
  fun `the addresses are the ones Nextcloud answers on`() {
    val base = "https://cloud.example.com"
    assertEquals("$base/index.php/login/v2", Nextcloud.startLoginUrl(base))
    assertEquals("$base/ocs/v2.php/cloud/user?format=json", Nextcloud.whoamiUrl(base))
    assertEquals("$base/ocs/v2.php/core/apppassword", Nextcloud.signOutUrl(base))
    assertEquals("$base/index.php/apps/notes/api/v1/notes", Nextcloud.notesUrl(base))
    assertEquals("$base/index.php/apps/notes/api/v1/notes?exclude=content", Nextcloud.noteTitlesUrl(base))
    assertEquals("$base/index.php/apps/notes/api/v1/notes/5", Nextcloud.noteUrl(base, 5))
    assertEquals("Basic b3R0bzpwdw==", Nextcloud.basic("otto", "pw"))
    assertEquals("true", Nextcloud.headers("otto", "pw")["OCS-APIRequest"])
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/otto/Documents/a.txt",
      Nextcloud.filesUrl(base, "otto", "Documents/a.txt"),
    )
    assertTrue(Nextcloud.configured(base, "otto", "pw"))
    assertFalse(Nextcloud.configured(base, "otto", ""))
  }
}
