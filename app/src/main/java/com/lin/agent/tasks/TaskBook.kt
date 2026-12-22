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

package com.lin.agent.tasks

import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.core.tasks.KEEP_DONE_MILLIS
import com.lin.agent.core.tasks.LONGEST_TASK_NOTE
import com.lin.agent.core.tasks.Task
import com.lin.agent.core.tasks.TaskState
import com.lin.agent.core.tasks.prunedTasks
import com.lin.agent.core.tasks.taskId
import com.lin.agent.core.tasks.taskMatching
import com.lin.agent.core.tasks.taskWords
import com.lin.agent.core.tasks.tasksFrom
import com.lin.agent.core.tasks.tasksTo
import com.lin.agent.core.tasks.withTask
import com.lin.agent.core.tasks.withoutTask
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The list of open things, kept.
 *
 * Reminders fire and routines run; a task just sits there until somebody moves it, which makes
 * this the simplest store in the app and the one with the least excuse for losing anything.
 * Every change is read-modify-write against the settings file, which is written atomically and
 * whole - so a task is never half saved, and the worst a crash mid-change can cost is that one
 * change.
 *
 * Finished tasks are swept after a week, on write rather than on a timer: the sweep then
 * happens exactly when something is already being saved, and a phone that is never asked to
 * change a task has nothing to tidy.
 */
@Singleton
class TaskBook @Inject constructor(private val settings: SettingsRepository) {

  /** Every task, as stored. Order is the order they were saved in; sort with `taskOrder`. */
  val tasks: Flow<List<Task>> = settings.tasks.map { tasksFrom(it) }

  suspend fun all(): List<Task> = tasksFrom(settings.tasks.first())

  /**
   * Adds a task and gives it back, or null when there are no words to add.
   *
   * [needsYou] is the whole point of the thing: a task Yoru is getting on with and a task that
   * cannot move until the user answers are different kinds of open, and only the second one is
   * worth interrupting anybody about.
   */
  suspend fun add(what: String, note: String = "", channel: String = "", needsYou: Boolean = false): Task? {
    val words = taskWords(what)
    if (words.isEmpty()) return null
    val now = System.currentTimeMillis()
    val task =
      Task(
        id = taskId(words, now),
        what = words,
        state = if (needsYou) TaskState.NEEDS_YOU else TaskState.DOING,
        note = note.trim().take(LONGEST_TASK_NOTE),
        channel = channel.trim(),
        createdAt = now,
        updatedAt = now,
      )
    save { withTask(it, task) }
    return task
  }

  /**
   * Moves a task, and optionally says why. Returns the task as it now stands, or null when
   * nothing matched [which] - which is an id or the words somebody would say.
   */
  suspend fun move(which: String, to: TaskState, note: String? = null): Task? {
    val now = System.currentTimeMillis()
    val found = taskMatching(all(), which) ?: return null
    val moved =
      found.copy(
        state = to,
        note = note?.trim()?.take(LONGEST_TASK_NOTE) ?: found.note,
        updatedAt = now,
      )
    save { withTask(it, moved) }
    return moved
  }

  /** Forgets a task outright, for one added by mistake. */
  suspend fun remove(id: String) = save { withoutTask(it, id) }

  /** Reads, changes, prunes and writes. The one path that touches the stored list. */
  private suspend fun save(change: (List<Task>) -> List<Task>) {
    val now = System.currentTimeMillis()
    val next = prunedTasks(change(all()), now, KEEP_DONE_MILLIS)
    settings.setTasks(tasksTo(next))
  }
}
