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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasksTest {
  private fun task(
    what: String,
    state: TaskState = TaskState.DOING,
    at: Long = 1_000,
    note: String = "",
  ) = Task(id = taskId(what, at), what = what, state = state, note = note, createdAt = at, updatedAt = at)

  @Test
  fun `storing and reading back gives the same tasks`() {
    val tasks =
      listOf(
        task("Book the dentist", TaskState.NEEDS_YOU, note = "Two surgeries take new patients; which?"),
        task("לקנות חלב", TaskState.DOING, at = 2_000),
      )
    assertEquals(tasks, tasksFrom(tasksTo(tasks)))
  }

  @Test
  fun `rubbish in the settings file reads as no tasks`() {
    assertEquals(emptyList<Task>(), tasksFrom(null))
    assertEquals(emptyList<Task>(), tasksFrom(""))
    assertEquals(emptyList<Task>(), tasksFrom("{{{"))
    assertEquals(emptyList<Task>(), tasksFrom("""{"what":"not an array"}"""))
  }

  @Test
  fun `a row with no words is dropped rather than kept as a blank task`() {
    val read = tasksFrom("""[{"what":"  ","state":"doing"},{"what":"Real one","state":"doing"}]""")
    assertEquals(1, read.size)
    assertEquals("Real one", read.first().what)
  }

  @Test
  fun `a state that no longer exists reads as doing`() {
    val read = tasksFrom("""[{"what":"Something","state":"blocked-on-legal"}]""")
    assertEquals(TaskState.DOING, read.first().state)
  }

  @Test
  fun `words are one line and capped`() {
    assertEquals("Book the dentist", taskWords(" Book  the\n dentist \t"))
    assertEquals(LONGEST_TASK, taskWords("x".repeat(LONGEST_TASK + 50)).length)
  }

  @Test
  fun `the same task saved twice replaces rather than doubles`() {
    val one = task("Book the dentist")
    val tasks = withTask(withTask(emptyList(), one), one.copy(state = TaskState.DONE))
    assertEquals(1, tasks.size)
    assertEquals(TaskState.DONE, tasks.first().state)
  }

  @Test
  fun `whose move it is decides the order`() {
    val tasks =
      listOf(
        task("Done thing", TaskState.DONE, at = 9_000),
        task("Open thing", TaskState.DOING, at = 5_000),
        task("Your move", TaskState.NEEDS_YOU, at = 1_000),
      )
    assertEquals(listOf("Your move", "Open thing", "Done thing"), taskOrder(tasks).map { it.what })
  }

  @Test
  fun `the most recently touched comes first within a state`() {
    val tasks =
      listOf(task("Older", TaskState.NEEDS_YOU, at = 1_000), task("Newer", TaskState.NEEDS_YOU, at = 8_000))
    assertEquals(listOf("Newer", "Older"), taskOrder(tasks).map { it.what })
  }

  @Test
  fun `a finished task goes after a week and an open one never does`() {
    val week = KEEP_DONE_MILLIS
    val tasks =
      listOf(
        task("Finished ages ago", TaskState.DONE, at = 1_000),
        task("Open ages ago", TaskState.DOING, at = 1_000),
        task("Finished just now", TaskState.DONE, at = 1_000 + week),
      )
    val left = prunedTasks(tasks, nowMillis = 1_000 + week + 1).map { it.what }
    assertEquals(listOf("Open ages ago", "Finished just now"), left)
  }

  @Test
  fun `a task is found by the words somebody would say`() {
    val tasks = listOf(task("Book the dentist for Dana"), task("Pay the electricity bill"))
    assertEquals("Book the dentist for Dana", taskMatching(tasks, "dentist")?.what)
    assertEquals("Pay the electricity bill", taskMatching(tasks, "the electricity bill")?.what)
    assertEquals("Book the dentist for Dana", taskMatching(tasks, "dana dentist")?.what)
  }

  @Test
  fun `nothing is picked when two tasks could be meant`() {
    val tasks = listOf(task("Book the dentist"), task("Call the dentist back"))
    assertNull(taskMatching(tasks, "dentist"))
    assertNull(taskMatching(tasks, ""))
    assertNull(taskMatching(tasks, "something else entirely"))
  }

  @Test
  fun `a finished task is not what somebody means while an open one matches`() {
    val tasks =
      listOf(task("Book the dentist", TaskState.DONE), task("Book the dentist", TaskState.DOING, at = 2_000))
    assertEquals(TaskState.DOING, taskMatching(tasks, "book the dentist")?.state)
  }

  @Test
  fun `an id finds its task even when the words would not`() {
    val one = task("Book the dentist")
    assertEquals(one, taskMatching(listOf(one, task("Call the dentist back")), one.id))
  }

  @Test
  fun `the summary counts what is open and says nothing when nothing is`() {
    assertEquals("", taskSummary(emptyList()))
    assertEquals("", taskSummary(listOf(task("Finished", TaskState.DONE))))
    assertEquals(
      "1 waiting on you, 2 in progress",
      taskSummary(
        listOf(
          task("Your move", TaskState.NEEDS_YOU),
          task("One", TaskState.DOING),
          task("Two", TaskState.DOING, at = 2_000),
          task("Finished", TaskState.DONE),
        )
      ),
    )
  }

  @Test
  fun `open leaves out what is finished`() {
    val tasks = listOf(task("Open", TaskState.DOING), task("Finished", TaskState.DONE))
    assertEquals(listOf("Open"), openTasks(tasks).map { it.what })
  }

  @Test
  fun `two tasks made in the same millisecond get different ids`() {
    assertTrue(taskId("One thing", 5_000) != taskId("Another thing", 5_000))
  }
}
