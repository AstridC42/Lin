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

package com.lin.agent.model

import com.lin.agent.core.tasks.TaskState
import com.lin.agent.core.tasks.openTasks
import com.lin.agent.core.tasks.taskOrder
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.tasks.TaskBook

/*
 * The list of open things.
 *
 * Yoru could already fire a reminder at a moment and run a routine on a schedule, and had
 * nowhere to put the third thing: something open, with no time attached, whose only real
 * question is whose move it is. That gap shows in the only place it matters - Yoru would say "I
 * will look into it" or "I need you to decide which surgery" and then forget by the next
 * conversation, which is how somebody ends up keeping a list of what their assistant owes them.
 *
 * Three tools and no more. Add one, read them back, move one. There is deliberately no tool for
 * priorities, due dates or deleting: a due date is a reminder and Yoru has those, a priority is
 * a sort order nobody maintains, and a task removed outright is almost always a task that is
 * actually done - which is a state, and reads better in "what did you do today".
 */

/** Writes a task down, so that saying "I will look into it" means something afterwards. */
class AddTaskTool(private val book: TaskBook, private val channel: () -> String) : AgentTool {

  override val name = "add_task"

  override val description =
    "Write down something that is open and has no particular time: work you are carrying on " +
      "with, or something you need the user to decide or do."

  override val parameters =
    listOf(
      ToolParameter(
        name = "what",
        type = ParamType.STRING,
        description = "The task in one line, in the user's words where possible.",
      ),
      ToolParameter(
        name = "note",
        type = ParamType.STRING,
        description =
          "What has been found or what is waiting, so the task can be picked up later " +
            "without reading the whole conversation back. Optional.",
        required = false,
      ),
      ToolParameter(
        name = "needs_the_user",
        type = ParamType.BOOLEAN,
        description =
          "True when it cannot move until the user decides or does something; false when " +
            "it is yours to get on with.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "add_task is for open work with no time attached - use remind_me for anything that has a " +
      "moment, and add_routine for anything that repeats. Add one when you say you will look " +
      "into something, or when you need the user to decide: a task marked as needing them is " +
      "what the app shows first. Never add a task instead of doing something you can do now."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val what = (arguments["what"] as? String)?.trim().orEmpty()
    if (what.isEmpty()) return ToolResult.Failed("There is nothing to write down. Ask what the task is.")
    val note = (arguments["note"] as? String)?.trim().orEmpty()
    val needsYou = arguments["needs_the_user"] == true || arguments["needs_the_user"] == "true"
    val task =
      book.add(what = what, note = note, channel = channel(), needsYou = needsYou)
        ?: return ToolResult.Failed("That task has no words in it. Ask the user what to write down.")
    return ToolResult.Ok(
      if (task.state == TaskState.NEEDS_YOU) {
        "Written down as waiting on the user: \"${task.what}\". Tell them what you need from " +
          "them, in the answer, rather than leaving it on the list to be found."
      } else {
        "Written down: \"${task.what}\". It is on the list as yours until you move it."
      }
    )
  }
}

/** What is open, so "what have you got of mine?" does not need a screen. */
class ListTasksTool(private val book: TaskBook) : AgentTool {

  override val name = "list_tasks"

  override val description =
    "List the open tasks: what is waiting on the user first, then what Yoru is carrying on with."

  override val parameters =
    listOf(
      ToolParameter(
        name = "include_done",
        type = ParamType.BOOLEAN,
        description = "Also list what has been finished recently. Optional, default false.",
        required = false,
      )
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val withDone = arguments["include_done"] == true || arguments["include_done"] == "true"
    val all = book.all()
    val shown = if (withDone) taskOrder(all) else openTasks(all)
    if (shown.isEmpty()) {
      return ToolResult.Ok(
        if (withDone) "There are no tasks at all." else "Nothing is open. There may be finished ones."
      )
    }
    return ToolResult.Ok(
      buildString {
        append("Tasks:")
        for (task in shown) {
          append("\n- [").append(stateInWords(task.state)).append("] ").append(task.what)
          if (task.channel.isNotBlank()) append(" (in ").append(task.channel).append(')')
          if (task.note.isNotBlank()) append(" - ").append(task.note)
        }
        append("\nUse update_task to move one. Do not read the ids out to the user.")
      }
    )
  }
}

/** Moves a task: finished, back to you, or waiting on the user. */
class UpdateTaskTool(private val book: TaskBook) : AgentTool {

  override val name = "update_task"

  override val description =
    "Mark a task done, hand it back to the user, or take it on yourself - and add what you found."

  override val parameters =
    listOf(
      ToolParameter(
        name = "task",
        type = ParamType.STRING,
        description = "Which task, in the words it is written in. Enough of them to be the only match.",
      ),
      ToolParameter(
        name = "state",
        type = ParamType.STRING,
        description =
          "One of: 'done' when it is finished, 'needs_you' when it is waiting on the user, " +
            "'doing' when it is yours to get on with.",
      ),
      ToolParameter(
        name = "note",
        type = ParamType.STRING,
        description = "What changed, what was found, or what the question is. Optional.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "update_task moves a task the user already has. Mark one done when it is actually done, " +
      "not when you have said you will do it, and never claim a task is finished because you " +
      "updated it."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val which = (arguments["task"] as? String)?.trim().orEmpty()
    if (which.isEmpty()) return ToolResult.Failed("Say which task, in the words it is written in.")
    val state =
      when ((arguments["state"] as? String)?.trim()?.lowercase()) {
        "done" -> TaskState.DONE
        "needs_you",
        "needs_the_user" -> TaskState.NEEDS_YOU
        "doing",
        "" ,
        null -> TaskState.DOING
        else -> return ToolResult.Failed("A task is 'done', 'needs_you' or 'doing'.")
      }
    val note = arguments["note"] as? String
    val moved =
      book.move(which, state, note)
        ?: return ToolResult.Failed(
          "No single task matches \"$which\". Call list_tasks and use the words of the one you mean."
        )
    return ToolResult.Ok("\"${moved.what}\" is now ${stateInWords(moved.state)}.")
  }
}

private fun stateInWords(state: TaskState) =
  when (state) {
    TaskState.DOING -> "in progress"
    TaskState.NEEDS_YOU -> "waiting on the user"
    TaskState.DONE -> "done"
  }
