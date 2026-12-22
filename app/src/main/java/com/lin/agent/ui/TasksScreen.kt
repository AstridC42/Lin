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

package com.lin.agent.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lin.agent.R
import com.lin.agent.core.tasks.LONGEST_TASK
import com.lin.agent.core.tasks.Task
import com.lin.agent.core.tasks.TaskState

/**
 * The open things, whose move each one is, and what was found so far.
 *
 * Grouped by whose move it is rather than by when anything was added, because that is the only
 * question a list of open work is ever asked. What is waiting on the user is at the top with
 * the reason underneath it - a task that says "two surgeries take new patients, which?" can be
 * answered from this screen without reading a conversation back.
 *
 * Yoru writes most of these through its tools; the box at the bottom is for the ones somebody
 * wants to put there themselves, and every row can be ticked off, handed back or thrown away by
 * hand. A list only the model can change is a list nobody trusts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(onBack: () -> Unit, viewModel: TasksViewModel = hiltViewModel()) {
  val tasks by viewModel.tasks.collectAsStateWithLifecycle()
  var fresh by rememberSaveable { mutableStateOf("") }
  val barScroll = rememberBarScroll()

  Scaffold(
    modifier = Modifier.nestedScroll(barScroll.nestedScrollConnection),
    topBar = { LinTopBar(stringResource(R.string.tasks_title), barScroll, onBack = onBack) },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        Text(
          stringResource(R.string.tasks_detail),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      }

      if (tasks.isEmpty()) {
        item {
          Text(
            stringResource(R.string.tasks_none),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        }
      }

      // One heading per state, and only where there is something under it: an empty "Done" is a
      // row that says the same as no row.
      for (state in listOf(TaskState.NEEDS_YOU, TaskState.DOING, TaskState.DONE)) {
        val of = tasks.filter { it.state == state }
        if (of.isEmpty()) continue
        item(key = "head-${state.id}") {
          Text(
            stringResource(headingOf(state)),
            style = MaterialTheme.typography.labelMedium,
            color =
              if (state == TaskState.NEEDS_YOU) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
          )
        }
        items(of, key = { it.id }) { task ->
          TaskRow(
            task = task,
            onDone = { viewModel.move(task, TaskState.DONE) },
            onReopen = { viewModel.move(task, TaskState.DOING) },
            onRemove = { viewModel.remove(task) },
          )
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
          TextField(
            value = fresh,
            onValueChange = { fresh = it.take(LONGEST_TASK) },
            placeholder = { Text(stringResource(R.string.tasks_add_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              viewModel.add(fresh)
              fresh = ""
            },
            enabled = fresh.isNotBlank(),
          ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.tasks_add))
          }
        }
      }
    }
  }
}

/** One task: what it is, what is known about it, and the two or three things to do with it. */
@Composable
private fun TaskRow(task: Task, onDone: () -> Unit, onReopen: () -> Unit, onRemove: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val finished = task.state == TaskState.DONE
  Surface(
    color = if (task.state == TaskState.NEEDS_YOU) colors.surfaceContainerHigh else colors.surfaceContainerLow,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
      Column(modifier = Modifier.weight(1f).padding(vertical = 12.dp)) {
        Text(
          task.what,
          style = MaterialTheme.typography.bodyLarge,
          color = if (finished) colors.onSurfaceVariant else colors.onSurface,
          textDecoration = if (finished) TextDecoration.LineThrough else null,
        )
        if (task.note.isNotBlank()) {
          Text(
            task.note,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
          )
        }
        if (task.channel.isNotBlank()) {
          Text(
            stringResource(R.string.tasks_in_channel, task.channel),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }
      if (finished) {
        IconButton(onClick = onReopen) {
          Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.tasks_reopen))
        }
        IconButton(onClick = onRemove) {
          Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.tasks_forget))
        }
      } else {
        IconButton(onClick = onDone) {
          Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.tasks_done))
        }
      }
    }
  }
}

private fun headingOf(state: TaskState) =
  when (state) {
    TaskState.NEEDS_YOU -> R.string.tasks_needs_you
    TaskState.DOING -> R.string.tasks_doing
    TaskState.DONE -> R.string.tasks_done_heading
  }
