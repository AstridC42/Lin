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

package com.lin.agent.core.tasks

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * The things Yoru is holding on to.
 *
 * Not reminders and not routines, which both already exist and both answer "at this moment, do
 * this". A task has no moment: it is something that is open, and the only question about it is
 * whose move it is. That question is the whole feature - an assistant that says "I looked into
 * it, I need you to decide X" and then forgets is an assistant you have to keep a list for.
 *
 * Three states, because three is what the question has as answers: Yoru is working on it, it is
 * waiting on the user, or it is finished. No priorities, no due dates, no tags. A due date is a
 * reminder and Yoru has those; a priority is a sort order nobody maintains.
 */
enum class TaskState(val id: String) {
  /** Yoru's move: being worked on, or simply open and nobody is blocked. */
  DOING("doing"),

  /** The user's move: a decision, an answer, a thing only they can do. */
  NEEDS_YOU("needs_you"),

  /** Finished. Kept for a while so "what did you do today" has an answer. */
  DONE("done");

  companion object {
    /** The state stored under [id]; anything missing or unknown reads as [DOING]. */
    fun from(id: String?): TaskState = entries.firstOrNull { it.id == id } ?: DOING
  }
}

/**
 * One open thing.
 *
 * [what] is the task in the user's words where possible. [note] is where a task gets its use:
 * what was found, what is waiting, what the question is - the part that makes "needs you"
 * answerable without reading back through a conversation.
 */
data class Task(
  val id: String,
  val what: String,
  val state: TaskState = TaskState.DOING,
  val note: String = "",
  /** The channel it belongs to, or empty for the main chat. */
  val channel: String = "",
  val createdAt: Long = 0,
  val updatedAt: Long = 0,
)

/** The longest a task's words are kept. A task is a line, not a document. */
const val LONGEST_TASK = 140

/** The longest a task's note is kept. */
const val LONGEST_TASK_NOTE = 600

/** How long a finished task stays on the list. */
const val KEEP_DONE_MILLIS = 7L * 24 * 60 * 60 * 1000

/** An id for a new task. The time plus the words, so two tasks in one millisecond differ. */
fun taskId(what: String, atMillis: Long): String =
  "t$atMillis-${(what.trim().lowercase(Locale.ROOT).hashCode().toLong() and 0xffffff).toString(16)}"

/** The words as they will be stored: one line, trimmed, capped. */
fun taskWords(raw: String, longest: Int = LONGEST_TASK): String =
  raw.replace(Regex("\\s+"), " ").trim().take(longest)

/** The tasks as stored. Anything unreadable comes back empty rather than throwing. */
fun tasksFrom(json: String?): List<Task> {
  if (json.isNullOrBlank()) return emptyList()
  return runCatching {
      val rows = JSONArray(json)
      buildList {
        for (i in 0 until rows.length()) {
          val row = rows.optJSONObject(i) ?: continue
          val what = taskWords(row.optString("what"))
          val id = row.optString("id").ifBlank { taskId(what, row.optLong("createdAt")) }
          if (what.isEmpty()) continue
          add(
            Task(
              id = id,
              what = what,
              state = TaskState.from(row.optString("state")),
              note = row.optString("note").trim().take(LONGEST_TASK_NOTE),
              channel = row.optString("channel").trim(),
              createdAt = row.optLong("createdAt"),
              updatedAt = row.optLong("updatedAt"),
            )
          )
        }
      }
    }
    .getOrDefault(emptyList())
}

/** The tasks, ready to store. */
fun tasksTo(tasks: List<Task>): String {
  val rows = JSONArray()
  for (task in tasks) {
    rows.put(
      JSONObject().apply {
        put("id", task.id)
        put("what", task.what)
        put("state", task.state.id)
        if (task.note.isNotBlank()) put("note", task.note)
        if (task.channel.isNotBlank()) put("channel", task.channel)
        put("createdAt", task.createdAt)
        put("updatedAt", task.updatedAt)
      }
    )
  }
  return rows.toString()
}

/** [tasks] with [task] added, or replaced where one already has its id. */
fun withTask(tasks: List<Task>, task: Task): List<Task> {
  val at = tasks.indexOfFirst { it.id == task.id }
  return if (at < 0) tasks + task else tasks.toMutableList().also { it[at] = task }
}

/** [tasks] without the one with this id. */
fun withoutTask(tasks: List<Task>, id: String): List<Task> = tasks.filterNot { it.id == id }

/**
 * The order the list is read in: what is waiting on the user, then what is open, then what is
 * done - and within each, the most recently touched first.
 *
 * Whose move it is decides the order, because that is the only thing a list of open work is
 * ever asked. Sorting by when it was added instead buries the one question somebody could have
 * answered this morning under nine things nobody is blocked on.
 */
fun taskOrder(tasks: List<Task>): List<Task> =
  tasks.sortedWith(compareBy<Task> { it.state.ordinal.rank() }.thenByDescending { it.updatedAt })

private fun Int.rank(): Int =
  when (this) {
    TaskState.NEEDS_YOU.ordinal -> 0
    TaskState.DOING.ordinal -> 1
    else -> 2
  }

/** Everything not finished. */
fun openTasks(tasks: List<Task>): List<Task> = taskOrder(tasks.filter { it.state != TaskState.DONE })

/**
 * Finished tasks older than [KEEP_DONE_MILLIS] dropped.
 *
 * Only the finished ones. An open task is never swept away by time passing, however long it has
 * been open - a list that quietly forgets what nobody got to is worse than no list, because it
 * looks complete.
 */
fun prunedTasks(tasks: List<Task>, nowMillis: Long, keepDoneFor: Long = KEEP_DONE_MILLIS): List<Task> =
  tasks.filterNot { it.state == TaskState.DONE && it.updatedAt > 0 && nowMillis - it.updatedAt > keepDoneFor }

/**
 * The task [text] means, or null.
 *
 * For "mark the dentist thing done", where the model has words and not an id. Exact first, then
 * one that contains the words, then one whose words are all in the task - and null the moment
 * two could be meant, because a tool that picks between two tasks on a coin toss closes the
 * wrong one and says it is done.
 */
fun taskMatching(tasks: List<Task>, text: String): Task? {
  val wanted = taskWords(text).lowercase(Locale.ROOT)
  if (wanted.isEmpty()) return null
  val open = tasks.filter { it.state != TaskState.DONE }.ifEmpty { tasks }
  open.filter { it.id == text.trim() }.singleOrNull()?.let { return it }
  open.filter { it.what.lowercase(Locale.ROOT) == wanted }.singleOrNull()?.let { return it }
  open.filter { it.what.lowercase(Locale.ROOT).contains(wanted) }.singleOrNull()?.let { return it }
  val words = wanted.split(' ').filter { it.length > 2 }
  if (words.isEmpty()) return null
  return open
    .filter { task -> words.all { task.what.lowercase(Locale.ROOT).contains(it) } }
    .singleOrNull()
}

/**
 * How the list stands, in a few words: "2 waiting on you, 1 in progress".
 *
 * Empty when there is nothing open, so a surface that shows this shows nothing at all rather
 * than "0 tasks" - which is a line that takes up a row and says the same as no row.
 */
fun taskSummary(tasks: List<Task>): String {
  val waiting = tasks.count { it.state == TaskState.NEEDS_YOU }
  val doing = tasks.count { it.state == TaskState.DOING }
  val parts = buildList {
    if (waiting > 0) add("$waiting waiting on you")
    if (doing > 0) add("$doing in progress")
  }
  return parts.joinToString(", ")
}
