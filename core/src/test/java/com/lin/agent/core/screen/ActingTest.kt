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

package com.lin.agent.core.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActingTest {

  private fun node(text: String, clickable: Boolean = true, enabled: Boolean = true) =
    ScreenNode(text = text, clickable = clickable, enabled = enabled)

  @Test
  fun `the presses that cannot be undone are refused`() {
    for (label in listOf(
      "Pay", "Pay now", "Buy", "Purchase", "Checkout", "Place order", "Subscribe",
      "Transfer", "Send money", "Confirm payment", "Donate",
    )) assertNotNull("should refuse \"$label\"", refusePress(label))
  }

  @Test
  fun `so are the ones that destroy something`() {
    for (label in listOf("Delete", "Delete account", "Erase", "Factory reset", "Uninstall", "Deactivate")) {
      assertNotNull("should refuse \"$label\"", refusePress(label))
    }
  }

  @Test
  fun `and the ones that agree to something on the user's behalf`() {
    for (label in listOf("Sign in", "Log in", "Accept", "I agree", "Allow", "Authorise")) {
      assertNotNull("should refuse \"$label\"", refusePress(label))
    }
  }

  @Test
  fun `the Hebrew ones are refused too`() {
    for (label in listOf(
      // Spending: pay, to pay, payment, buy, purchase, order, transfer, donate, subscribe.
      "שלם", "לשלם", "תשלום", "שלם עכשיו", "קנה", "רכישה", "בצע הזמנה", "העבר כסף", "תרומה", "מנוי",
      // Destruction: delete, to delete, delete account, remove, uninstall, reset, permanently.
      "מחק", "למחוק", "מחק חשבון", "הסר", "הסר התקנה", "איפוס", "מחיקה לצמיתות",
      // Identity: sign in, sign up, I agree, allow.
      "התחבר", "התחברות", "הרשמה", "אני מסכים", "אפשר",
    )) assertNotNull("should refuse \"$label\"", refusePress(label))
  }

  @Test
  fun `OK is still OK in Hebrew`() {
    // The dismiss button of every harmless dialog ever written. Refusing it would leave Yoru
    // unable to close a message box; the phrases that name a consequence are refused instead.
    assertNull(refusePress("אישור"))
    assertNull(refusePress("אשר"))
    assertNotNull(refusePress("אשר תשלום"))
    assertNotNull(refusePress("אישור תשלום"))
  }

  @Test
  fun `ordinary Hebrew buttons are not refused`() {
    // Next, back, search, open, play, settings, send (a message - that is staged elsewhere).
    for (label in listOf("הבא", "חזור", "חיפוש", "פתח", "נגן", "הגדרות", "שלח")) {
      assertNull("should allow \"$label\"", refusePress(label))
    }
  }

  @Test
  fun `ordinary buttons are not refused`() {
    for (label in listOf("Next", "Back", "Search", "Open", "Play", "Settings", "Add to list", "Refresh")) {
      assertNull("should allow \"$label\"", refusePress(label))
    }
  }

  @Test
  fun `a word inside a longer word does not trigger a refusal`() {
    // "Payment history" is a screen to look at. "Repay" is not the word "pay".
    assertNull(refusePress("Payment history"))
    assertNull(refusePress("Repayments"))
    assertNull(refusePress("Display"))
  }

  @Test
  fun `the refusal tells the model to hand it back to the person`() {
    val why = refusePress("Pay now")?.why.orEmpty()
    assertTrue(why.contains("Pay now"))
    assertTrue(why.contains("ask them to press it"))
  }

  @Test
  fun `naming a control finds exactly one`() {
    val found = controlNamed("Search", listOf(node("Search"), node("Settings")))
    assertTrue(found is Pick.Found)
    assertEquals("Search", labelOf((found as Pick.Found).node))
  }

  @Test
  fun `two things with the same name is a refusal, not a guess`() {
    // Picking the first is how it presses the wrong row in a list, which is the single most
    // likely way this does damage.
    val found = controlNamed("Open", listOf(node("Open"), node("Open")))
    assertTrue(found is Pick.Ambiguous)
  }

  @Test
  fun `an exact name beats a longer one that contains it`() {
    val found = controlNamed("Send", listOf(node("Send money later"), node("Send")))
    assertEquals("Send", labelOf((found as Pick.Found).node))
  }

  @Test
  fun `nothing matching, or nothing to match, is not found`() {
    assertTrue(controlNamed("Nowhere", listOf(node("Search"))) is Pick.NotFound)
    assertTrue(controlNamed("", listOf(node("Search"))) is Pick.NotFound)
  }

  @Test
  fun `a disabled control is not offered`() {
    assertTrue(controlNamed("Send", listOf(node("Send", enabled = false))) is Pick.NotFound)
  }

  @Test
  fun `a node with only a description is still named by it`() {
    val only = ScreenNode(description = "Search", clickable = true)
    assertEquals("Search", labelOf(only))
    assertTrue(controlNamed("Search", listOf(only)) is Pick.Found)
  }
}
