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

package com.lin.agent.core.settings

import java.util.Locale

/**
 * Finding a setting among thirty-odd of them.
 *
 * Settings grew to seven categories and about thirty sections, which is past the point where
 * anybody remembers where anything is. "Where do I point it at my notes folder" is a real
 * question with a real answer - Data, then Notes - and until now the only way to answer it
 * was to open all seven and read.
 *
 * The matching rules are here, away from the screen, because they are the part that is easy
 * to get subtly wrong and easy to test. The list of what exists is the app's: these are
 * words in the user's language and this module has no resources.
 */

/**
 * Whether something described by [terms] is what [query] is looking for.
 *
 * Every word typed has to match, and a word matches by starting a word in any of the terms.
 * Both halves matter:
 *
 *  - **Every word, not any.** Typing two words is how somebody narrows a search, so "notes
 *    folder" finding everything about notes *and* everything about folders is the opposite of
 *    what they asked for.
 *  - **Starting a word, not appearing anywhere.** Prefixes let somebody stop typing early,
 *    which is the whole point on a phone keyboard; matching the middle of words makes "car"
 *    find "Scarcity" and teaches people the search is noise.
 */
fun settingMatches(query: String, terms: List<String>): Boolean {
  val wanted = words(query)
  if (wanted.isEmpty()) return false
  val haystack = terms.flatMap { words(it) }
  if (haystack.isEmpty()) return false
  return wanted.all { word -> haystack.any { it.startsWith(word) } }
}

/**
 * Whether a search is running at all.
 *
 * One character is not a search - it matches a third of everything and the screen flickers
 * through a full list on the way to a useful one. Two is where a prefix starts to mean
 * something.
 */
fun isSearching(query: String): Boolean = query.trim().length >= 2

private fun words(text: String): List<String> =
  text.lowercase(Locale.ROOT).split(NOT_LETTERS).filter { it.isNotBlank() }

/** Anything that is not a letter or a digit separates words, so "Wi-Fi" is "wi" and "fi". */
private val NOT_LETTERS = Regex("[^\\p{L}\\p{N}]+")
