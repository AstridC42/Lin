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


package com.lin.agent.core.memory

import org.json.JSONArray
import org.json.JSONObject

/**
 * Which memories have already been copied into which bank.
 *
 * Keyed by the bank's stored server name, holding the memory row ids that have gone over.
 * Ids rather than a count or a high-water mark: a memory can be deleted from the phone, and
 * then a count is wrong in a way nobody can see and a high-water mark silently skips
 * everything older than the newest thing already sent.
 *
 * Unreadable reads as nothing copied. The cost of getting that wrong is a second copy of some
 * memories in a bank, which is visible and fixable; the cost of treating a damaged value as
 * "all done" is memories that never arrive and nobody ever finds out.
 */
fun copiedFrom(stored: String?): Map<String, Set<Long>> {
  val text = stored.orEmpty().trim()
  if (text.isEmpty()) return emptyMap()
  val json = runCatching { JSONObject(text) }.getOrNull() ?: return emptyMap()
  val out = mutableMapOf<String, Set<Long>>()
  for (bank in json.keys()) {
    val ids = json.optJSONArray(bank) ?: continue
    val kept = (0 until ids.length()).mapNotNull { ids.opt(it) as? Number }.map { it.toLong() }
    if (kept.isNotEmpty()) out[bank] = kept.toSet()
  }
  return out
}

/** The same, back to JSON. */
fun storedCopied(copied: Map<String, Set<Long>>): String {
  val json = JSONObject()
  copied.forEach { (bank, ids) ->
    if (bank.isNotBlank() && ids.isNotEmpty()) json.put(bank, JSONArray(ids.sorted()))
  }
  return json.toString()
}

/**
 * What a copy into [bank] still has to send.
 *
 * Newest last. A bank read in the order things were remembered is a bank whose own ordering
 * means something, and [MemoryStore.all] hands them back newest first.
 */
fun stillToCopy(all: List<Memory>, copied: Map<String, Set<Long>>, bank: String): List<Memory> {
  val done = copied[bank].orEmpty()
  return all.filter { it.id !in done && it.text.isNotBlank() }.sortedBy { it.createdAt }
}

/** What happened, for a screen that has to say something true about it. */
data class CopyOutcome(val sent: Int, val failed: Int, val trouble: String = "") {
  val ok: Boolean
    get() = trouble.isEmpty() && failed == 0
}
