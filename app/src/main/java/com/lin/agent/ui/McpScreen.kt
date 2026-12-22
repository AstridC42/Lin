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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lin.agent.R
import com.lin.agent.mcp.ServerStatus
import com.lin.agent.model.ToolListing

/**
 * The MCP servers, on a screen of their own.
 *
 * It lived as a section inside the Tools tab, under a dropdown, below the built-in tools - and
 * the person who owns these servers could not find it: "I cannot add MCP servers at all, or
 * manage them". That is the whole argument for this file. Adding a server is a job with its
 * own fields, its own failure modes and its own checking, and a job like that belongs
 * somewhere you can get to in one tap rather than three.
 *
 * Everything about one server is in one place here: what it is called, where it is, what goes
 * in front of it, whether it answered, how many tools came back, which of those the model may
 * use, and - because this is the case that wasted days - whether the address turned out to be
 * a portal that had to be opened before anything was behind it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McpScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val servers by viewModel.mcpStatus.collectAsStateWithLifecycle()

  // The form, shared between adding and editing. `editing` is the address of the server being
  // changed, empty when something new is being added, and null when the form is closed - so
  // one piece of state says both whether to show it and what saving it means.
  var editing by rememberSaveable { mutableStateOf<String?>(null) }
  var name by rememberSaveable { mutableStateOf("") }
  var url by rememberSaveable { mutableStateOf("") }
  var header by rememberSaveable { mutableStateOf("") }

  fun close() {
    editing = null
    name = ""
    url = ""
    header = ""
  }

  val barScroll = rememberBarScroll()
  Scaffold(
    modifier = Modifier.nestedScroll(barScroll.nestedScrollConnection),
    topBar = {
      LinTopBar(stringResource(R.string.mcp_title), barScroll, onBack = onBack) {
        if (servers.isNotEmpty()) {
          TextButton(onClick = viewModel::refreshMcp) {
            Text(stringResource(R.string.settings_mcp_refresh))
          }
        }
      }
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        Column(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(vertical = 12.dp),
        ) {
          Text(
            stringResource(R.string.settings_mcp_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            stringResource(R.string.settings_mcp_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (servers.isEmpty() && editing == null) {
        item {
          Text(
            stringResource(R.string.settings_mcp_none),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 4.dp),
          )
        }
      }

      items(servers, key = { it.server.url }) { each ->
        ServerCard(
          status = each,
          tools = state.toolListing.filter { it.fromServer == each.server.name },
          disabled = state.disabledTools,
          onToolEnabled = viewModel::setToolEnabled,
          onEdit = {
            editing = each.server.url
            name = each.server.name
            url = each.server.url
            header = each.server.header
          },
          onRemove = { viewModel.removeMcpServer(each.server.url) },
        )
      }

      if (editing != null) {
        item {
          ServerForm(
            name = name,
            url = url,
            header = header,
            onName = { name = it },
            onUrl = { url = it },
            onHeader = { header = it },
            onSave = {
              val was = editing.orEmpty()
              if (was.isEmpty()) viewModel.addMcpServer(name, url, header)
              else viewModel.editMcpServer(was, name, url, header)
              close()
            },
            onCancel = ::close,
          )
        }
      } else {
        item {
          OutlinedButton(onClick = { editing = "" }, modifier = Modifier.padding(vertical = 8.dp)) {
            Text(stringResource(R.string.settings_mcp_add))
          }
        }
      }

      item { Text("", modifier = Modifier.padding(bottom = 24.dp)) }
    }
  }
}

/** One server: where it is, whether it answered, and what it gave Yoru. */
@Composable
private fun ServerCard(
  status: ServerStatus,
  tools: List<ToolListing>,
  disabled: Set<String>,
  onToolEnabled: (String, Boolean) -> Unit,
  onEdit: () -> Unit,
  onRemove: () -> Unit,
) {
  var showingTools by rememberSaveable(status.server.url) { mutableStateOf(false) }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(status.server.name, style = MaterialTheme.typography.titleSmall)
      Text(
        status.server.url,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      // Said here as well as on the form, because a server added months ago is read here.
      InTheClearNote(status.server.url)
      // The headers are named, never shown: this is a screen somebody might hold up to show
      // somebody else what is going wrong, and the value is a credential.
      val headers = status.server.authHeaders()
      if (headers.isNotEmpty()) {
        Text(
          stringResource(R.string.mcp_headers, headers.joinToString(", ") { it.first }),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        when {
          status.checking -> stringResource(R.string.settings_mcp_checking)
          status.trouble.isNotEmpty() -> status.trouble
          else -> pluralStringResource(R.plurals.settings_mcp_tools, status.toolCount, status.toolCount)
        },
        style = MaterialTheme.typography.bodySmall,
        color =
          if (status.trouble.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.error,
      )
      if (status.throughPortal) {
        Text(
          stringResource(R.string.mcp_through_portal),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (showingTools) {
        if (tools.isEmpty()) {
          Text(
            stringResource(R.string.mcp_no_tools),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        for (tool in tools) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(tool.name, style = MaterialTheme.typography.bodyMedium)
              Text(
                tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = tool.name !in disabled,
              onCheckedChange = { onToolEnabled(tool.name, it) },
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (tools.isNotEmpty() || status.toolCount > 0) {
          TextButton(onClick = { showingTools = !showingTools }) {
            Text(
              stringResource(
                if (showingTools) R.string.mcp_hide_tools else R.string.mcp_show_tools
              )
            )
          }
        }
        TextButton(onClick = onEdit) { Text(stringResource(R.string.mcp_edit)) }
        TextButton(onClick = onRemove) { Text(stringResource(R.string.settings_mcp_remove)) }
      }
    }
  }
}

/** Adding a server, and changing one: the same three fields either way. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerForm(
  name: String,
  url: String,
  header: String,
  onName: (String) -> Unit,
  onUrl: (String) -> Unit,
  onHeader: (String) -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
    // Presets, because the hard part of adding a server is knowing the exact address, and
    // getting it wrong looks identical to the server being down.
    Text(stringResource(R.string.settings_mcp_preset), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      for (preset in mcpPresets) {
        val presetName = stringResource(preset.name)
        AssistChip(
          onClick = {
            onName(presetName)
            onUrl(preset.url)
            onHeader(preset.header)
          },
          label = { Text(presetName) },
        )
      }
    }
    Text(
      stringResource(R.string.settings_mcp_preset_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
      value = url,
      onValueChange = onUrl,
      label = { Text(stringResource(R.string.settings_mcp_url)) },
      placeholder = { Text("https://example.com/mcp") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    InTheClearNote(url)
    OutlinedTextField(
      value = name,
      onValueChange = onName,
      label = { Text(stringResource(R.string.settings_mcp_name)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = header,
      onValueChange = onHeader,
      label = { Text(stringResource(R.string.settings_mcp_header)) },
      placeholder = { Text("Authorization: Bearer …") },
      // One header per line. A Cloudflare Access service token is two of them, so a
      // single-line box could not express the case this field was written for.
      singleLine = false,
      minLines = 2,
      supportingText = { Text(stringResource(R.string.settings_mcp_header_detail)) },
      modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = onSave, enabled = url.isNotBlank()) {
        Text(stringResource(R.string.settings_mcp_save))
      }
      TextButton(onClick = onCancel) { Text(stringResource(R.string.settings_mcp_cancel)) }
    }
  }
}
