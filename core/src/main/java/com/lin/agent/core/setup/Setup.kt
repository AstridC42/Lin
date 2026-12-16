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

package com.lin.agent.core.setup

/**
 * The first-run setup's steps, in order. [essential] ones are what Yoru cannot work without;
 * the rest each switch on a feature and can be skipped.
 */
enum class SetupStep(val essential: Boolean) {
  WELCOME(false),
  BRAIN(true),
  NOTIFICATIONS(true),
  VOICE(false),
  ASSISTANT(false),
  PHONE(false),
  MESSAGES(false),
  SOUND(false),
  PHOTOS(false),
  NOTES(false),
  SCREEN(false),
  ALARMS(false),
  BATTERY(false),
  NEARBY(false),
  TOKEN(false),
  BROWSER(false),
  DONE(false),
}

/** The steps that have something to check, which is all but the first and last pages. */
val checkedSteps: List<SetupStep> = SetupStep.entries.filter { it != SetupStep.WELCOME && it != SetupStep.DONE }

/** How many of the checked steps are done, out of how many. */
fun progress(done: Set<SetupStep>): Pair<Int, Int> = checkedSteps.count { it in done } to checkedSteps.size

/** Essential steps still missing; Yoru can be used once this is empty. */
fun missingEssentials(done: Set<SetupStep>): List<SetupStep> = checkedSteps.filter { it.essential && it !in done }

/**
 * The steps the first run actually walks somebody through.
 *
 * The welcome, the things Yoru cannot work without, and the end. Three screens on most phones.
 *
 * It used to be all seventeen. Every one of them was skippable, and that is not the same as
 * not being in the way: a wall of screens between installing something and using it is read
 * as "this is going to be a project", and the thing people do with a project is put it down.
 * Everything that was cut is still offered - see [laterSteps] - at the point where somebody
 * has seen Yoru work and has a reason to want it.
 */
val guidedSteps: List<SetupStep> =
  listOf(SetupStep.WELCOME) + checkedSteps.filter { it.essential } + listOf(SetupStep.DONE)

/** Whether [step] is part of the guided run rather than something offered at the end. */
fun isGuided(step: SetupStep): Boolean = step in guidedSteps

/**
 * What is left to switch on, for the list at the end of the run and in settings.
 *
 * In the enum's order, which is roughly most to least useful, and only what is not already
 * done - a phone that already allows notifications should not be offered them.
 */
fun laterSteps(done: Set<SetupStep>): List<SetupStep> =
  checkedSteps.filter { !it.essential && it !in done }

/**
 * Where "Next" goes during the guided run: the next essential that is not already done, and
 * then the end. A phone where everything essential is already allowed goes welcome, done.
 */
fun nextGuided(current: SetupStep, done: Set<SetupStep>): SetupStep =
  guidedSteps
    .drop(guidedSteps.indexOf(current).let { if (it < 0) guidedSteps.size else it + 1 })
    .firstOrNull { it == SetupStep.DONE || it !in done } ?: SetupStep.DONE

/**
 * Where "Next" goes from [current]: the next step that is not already done, so somebody whose
 * phone already allows most of this is not walked through screens with nothing to do. Ends on
 * [SetupStep.DONE].
 */
fun nextStep(current: SetupStep, done: Set<SetupStep>): SetupStep =
  SetupStep.entries.drop(current.ordinal + 1).firstOrNull { it == SetupStep.DONE || it !in done } ?: SetupStep.DONE
