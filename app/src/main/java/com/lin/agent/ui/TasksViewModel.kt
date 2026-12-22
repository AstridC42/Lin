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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lin.agent.core.tasks.Task
import com.lin.agent.core.tasks.TaskState
import com.lin.agent.core.tasks.taskOrder
import com.lin.agent.tasks.TaskBook
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The task list, as the screen needs it.
 *
 * Thin on purpose: the ordering, the states and the sweeping all live in `core` where they are
 * tested, and the store is a single flow over the settings file. There is nothing here to get
 * out of step with what the model sees through the tools, because both read the same list.
 */
@HiltViewModel
class TasksViewModel @Inject constructor(private val book: TaskBook) : ViewModel() {

  /** Everything, in reading order: waiting on you, then open, then recently finished. */
  val tasks: StateFlow<List<Task>> =
    book.tasks
      .map { taskOrder(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  /** Writes one down by hand. Yours to get on with - a task you set yourself is not waiting on you. */
  fun add(what: String) {
    viewModelScope.launch { book.add(what = what) }
  }

  fun move(task: Task, to: TaskState) {
    viewModelScope.launch { book.move(task.id, to) }
  }

  fun remove(task: Task) {
    viewModelScope.launch { book.remove(task.id) }
  }
}
