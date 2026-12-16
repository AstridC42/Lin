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

import android.content.Context
import com.lin.agent.core.screen.Pick
import com.lin.agent.core.screen.controlNamed
import com.lin.agent.core.screen.labelOf
import com.lin.agent.core.screen.refusePress
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.ParamType
import com.lin.agent.engine.ToolParameter
import com.lin.agent.engine.ToolResult
import com.lin.agent.screen.LinAccessibility
import com.lin.agent.screen.accessibilityGranted

/**
 * Pressing and typing in the app in front, which is the half of screen access Yoru never had.
 *
 * Reading a screen answers "what does this say". This answers "do that for me" - the thing an
 * assistant on a phone is actually for, and the one Yoru could not do at all: it could read
 * any app and act in none of them.
 *
 * **Three things keep this from being dangerous, and none of them is the model being careful.**
 *
 * The first is [refusePress]: a short, tested list of labels that spend money, destroy
 * something or agree to something, refused by the code whatever the model decides. A prompt
 * asking a model to be careful is advice; this is not.
 *
 * The second is that an ambiguous name is refused rather than guessed. Two rows both saying
 * "Open" means the model has not identified one, and taking the first is precisely how this
 * presses the wrong thing in a list.
 *
 * The third is that nothing is remembered between calls. Each press re-reads the screen and
 * finds the control again, because a node goes stale the moment anything moves and acting on
 * a stale one either does nothing or hits whatever took its place.
 *
 * What is deliberately absent: scrolling, swiping, gestures, and pressing by position. All of
 * them act on something nobody named, which is the property that makes a mistake unexplainable
 * afterwards.
 */
class ScreenActTool(private val context: Context) : AgentTool {

  override val name = "use_screen"

  override val description =
    "Press a button or type into a box in the app the user is looking at. Name the control by " +
      "the words on it. Read the screen first to see what is there."

  override val parameters =
    listOf(
      ToolParameter(
        name = "control",
        type = ParamType.STRING,
        description = "The words on the button or box, exactly as they appear on screen.",
      ),
      ToolParameter(
        name = "text",
        type = ParamType.STRING,
        description = "Type this into the box instead of pressing it. Leave out to press.",
        required = false,
      ),
    )

  override val roles = setOf(AgentRole.ORCHESTRATOR)

  override val guidance =
    "Use use_screen only when the user asked you to do something in the app they are looking " +
      "at. Call read_screen first and name a control by the words actually on it. It will " +
      "refuse anything that spends money, deletes, or signs in - when it does, tell the user " +
      "what you found and let them press it themselves. One step at a time: press, then read " +
      "the screen again to see what happened, rather than guessing what comes next."

  override suspend fun run(arguments: Map<String, Any?>): ToolResult {
    val wanted = (arguments["control"] as? String)?.trim().orEmpty()
    if (wanted.isEmpty()) return ToolResult.Failed("Say which control, using the words on it.")
    val typing = (arguments["text"] as? String)?.takeIf { it.isNotBlank() }

    if (!accessibilityGranted(context)) {
      return ToolResult.Failed(
        "Yoru cannot act on other apps' screens. That needs Yoru's screen access, which the " +
          "user grants in Settings, under Phone."
      )
    }
    val live =
      LinAccessibility.live
        ?: return ToolResult.Failed("Yoru's screen access is on but not connected yet. Ask the user to try again.")

    // Read now rather than trusting anything from an earlier call: the screen has moved.
    val nodes = runCatching { live.nodes() }.getOrDefault(emptyList())
    if (nodes.isEmpty()) return ToolResult.Failed("Nothing could be read on the screen in front.")

    val control =
      when (val pick = controlNamed(wanted, nodes)) {
        is Pick.Found -> pick.node
        Pick.NotFound ->
          return ToolResult.Failed(
            "There is nothing called \"$wanted\" on the screen. Read the screen again and use " +
              "the words that are actually on it."
          )
        is Pick.Ambiguous ->
          return ToolResult.Failed(
            "More than one thing is called \"$wanted\" (${pick.labels.joinToString(", ")}). " +
              "Say which one, or ask the user."
          )
      }

    if (typing != null) {
      if (!control.editable) {
        return ToolResult.Failed("\"${labelOf(control)}\" is not something you can type into.")
      }
      val typed = runCatching { live.type(control, typing) }.getOrDefault(false)
      return if (typed) ToolResult.Ok("Typed it into \"${labelOf(control)}\". Nothing has been sent or confirmed.")
      else ToolResult.Failed("That box would not take the text. Ask the user to type it.")
    }

    // The one check that is not the model's to make.
    refusePress(labelOf(control))?.let { return ToolResult.Failed(it.why) }

    val pressed = runCatching { live.press(control) }.getOrDefault(false)
    return if (pressed) {
      ToolResult.Ok(
        "Pressed \"${labelOf(control)}\". Read the screen again to see what happened before " +
          "doing anything else."
      )
    } else {
      ToolResult.Failed("\"${labelOf(control)}\" would not press. Ask the user to do it.")
    }
  }
}
