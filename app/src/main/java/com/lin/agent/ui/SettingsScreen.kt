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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Build
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.core.net.toUri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import com.lin.agent.core.standing.StandingTask
import com.lin.agent.core.standing.Trigger
import com.lin.agent.core.standing.clockTime
import com.lin.agent.core.standing.dayNumbers
import com.lin.agent.core.persona.Answers
import com.lin.agent.core.remind.whenInWords
import com.lin.agent.core.persona.Persona
import com.lin.agent.core.persona.answeredCount
import com.lin.agent.core.persona.personaOrDefault
import com.lin.agent.core.persona.personaPrompt
import com.lin.agent.core.persona.usingDefaultPersona
import com.lin.agent.core.web.SearchProvider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.lin.agent.core.memory.Banks
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lin.agent.core.models.DownloadState
import com.lin.agent.core.models.ModelRole
import com.lin.agent.engine.ServerModel
import com.lin.agent.model.IndexState
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.platform.LocalContext
import com.lin.agent.R
import com.lin.agent.core.car.DialPolicy
import com.lin.agent.core.privileged.ShizukuState
import com.lin.agent.core.screen.TapPolicy
import com.lin.agent.screen.accessibilityGranted
import com.lin.agent.screen.openAccessibilitySettings
import com.lin.agent.core.voice.SpeakWhen
import com.lin.agent.core.voice.voiceLabel
import com.lin.agent.engine.Reasoning
import com.lin.agent.engine.ServerKind
import com.lin.agent.AssistActivity
import com.lin.agent.voice.WakeService
import com.lin.agent.voice.assistantSummonsThePanel
import com.lin.agent.voice.canAppearOverOtherApps
import com.lin.agent.voice.linIsTheAssistant
import com.lin.agent.voice.openAppearOverOtherApps
import com.lin.agent.voice.openAssistantSettings
import java.time.ZoneId

/**
 * Settings, in five groups.
 *
 * It was one page until it was fourteen sections long, at which point finding the music app
 * meant scrolling past the model downloads - so the sections are grouped behind tabs, in the
 * order somebody sets Yoru up in. Nothing moved between sections and nothing was dropped; the
 * page was cut into five.
 *
 * Each group is a function below rather than a file of its own. They are one screen's worth of
 * layout that shares one state object, and splitting them across files would mean passing that
 * state through five public signatures to no benefit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  onBack: () -> Unit,
  onOpenMemory: () -> Unit = {},
  onOpenDocuments: () -> Unit = {},
  onOpenTraining: () -> Unit = {},
  onOpenBackup: () -> Unit = {},
  onOpenSetup: () -> Unit = {},
  viewModel: SettingsViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  // Which category is open, or -1 for the home list. Saved, because on a foldable the screen is
  // recreated every time the device is opened and losing your place mid-setup is the whole
  // reason this is not one long page. An ordinal rather than the enum, because that is what
  // survives being written into a Bundle without a Saver.
  var openTab by rememberSaveable { mutableIntStateOf(-1) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    // Unfolded or on any wide screen: the categories stay on the left and the open one fills the
    // right, the same list-and-detail layout the conversation uses. On a phone it is one screen
    // at a time, with the list as home.
    val wide = maxWidth >= 600.dp
    val current = if (openTab >= 0) SettingsTab.entries[openTab.coerceIn(SettingsTab.entries.indices)] else null
    val shown = current ?: if (wide) SettingsTab.BRAIN else null

    androidx.activity.compose.BackHandler(enabled = !wide && current != null) { openTab = -1 }

    val barScroll = rememberBarScroll()
    Scaffold(
      topBar = {
        LinTopBar(
          title =
            if (!wide && current != null) stringResource(current.title)
            else if (com.lin.agent.core.layout.AppLayout.from(state.layout) == com.lin.agent.core.layout.AppLayout.INSTRUMENT)
              stringResource(R.string.panel_title)
            else stringResource(R.string.settings_title),
          scroll = barScroll,
          onBack = { if (!wide && current != null) openTab = -1 else onBack() },
        ) {
          if (wide || current == null) {
            TextButton(onClick = onOpenSetup) { Text(stringResource(R.string.settings_run_setup)) }
          }
        }
      },
      modifier = Modifier.imePadding().nestedScroll(barScroll.nestedScrollConnection),
    ) { padding ->
      if (wide) {
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
          Column(
            modifier = Modifier.width(340.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SettingsHome(state, selected = shown, onPick = { openTab = it.ordinal }, onLayout = viewModel::setLayout)
          }
          shown?.let { tab ->
            // Keyed on the tab so each category keeps its own scroll position.
            androidx.compose.runtime.key(tab) {
              SettingsPage(tab, state, viewModel, onOpenMemory, onOpenDocuments, onOpenTraining, onOpenBackup, Modifier.weight(1f).fillMaxHeight())
            }
          }
        }
      } else {
        androidx.compose.animation.AnimatedContent(
          targetState = current,
          transitionSpec = {
            val forward = targetState != null
            (androidx.compose.animation.slideInHorizontally(Motion.arrive(Motion.PAGE)) { if (forward) it / 4 else -it / 4 } +
                androidx.compose.animation.fadeIn(Motion.arrive(Motion.STANDARD))) togetherWith
              (androidx.compose.animation.slideOutHorizontally(Motion.leave(Motion.STANDARD)) { if (forward) -it / 6 else it / 6 } +
                androidx.compose.animation.fadeOut(Motion.leave()))
          },
          label = "settings",
          modifier = Modifier.padding(padding),
        ) { tab ->
          if (tab == null) {
            Column(
              modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SettingsHome(state, selected = null, onPick = { openTab = it.ordinal }, onLayout = viewModel::setLayout)
            }
          } else {
            SettingsPage(tab, state, viewModel, onOpenMemory, onOpenDocuments, onOpenTraining, onOpenBackup, Modifier.fillMaxSize())
          }
        }
      }
    }
  }
}

/** One category's page: its sections, scrolling on their own. */
@Composable
private fun SettingsPage(
  tab: SettingsTab,
  state: SettingsState,
  viewModel: SettingsViewModel,
  onOpenMemory: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenTraining: () -> Unit,
  onOpenBackup: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Exhaustive on the enum, with no else: adding a group without giving it anything to show
    // is then a compile error rather than an empty page.
    when (tab) {
      SettingsTab.BRAIN -> BrainTab(state, viewModel)
      SettingsTab.PERSONA -> PersonaTab(state, viewModel)
      SettingsTab.VOICE -> VoiceTab(state, viewModel)
      SettingsTab.PHONE -> PhoneTab(state, viewModel)
      SettingsTab.ROUTINES -> Routines(state, viewModel)
      SettingsTab.TOOLS -> ToolsTab(state, viewModel)
      SettingsTab.DATA -> DataTab(state, viewModel, onOpenMemory, onOpenDocuments, onOpenTraining, onOpenBackup)
    }
    // The last section of any page should not sit against the navigation bar.
    Spacer(modifier = Modifier.height(24.dp))
  }
}

/**
 * The settings home: a row of gauges for how things stand, the choice of layout, then the
 * categories - as tiles in the instrument layout and as rows in the foundry one.
 */
@Composable
internal fun SettingsHome(
  state: SettingsState,
  selected: SettingsTab?,
  onPick: (SettingsTab) -> Unit,
  onLayout: (com.lin.agent.core.layout.AppLayout) -> Unit,
) {
  val layout = com.lin.agent.core.layout.AppLayout.from(state.layout)

  // Seven categories and about thirty sections is past the point where anybody remembers
  // where anything is. Searching finds the section and says which category it is in, so the
  // answer teaches the layout rather than replacing it.
  var query by rememberSaveable { mutableStateOf("") }
  OutlinedTextField(
    value = query,
    onValueChange = { query = it },
    label = { Text(stringResource(R.string.settings_find)) },
    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
    trailingIcon = {
      if (query.isNotEmpty()) {
        IconButton(onClick = { query = "" }) {
          Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.settings_find_clear))
        }
      }
    },
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
  )

  if (com.lin.agent.core.settings.isSearching(query)) {
    SearchResults(query, onPick)
    return
  }

  GaugePanel(state)
  LayoutChoice(layout, onLayout)
  if (layout == com.lin.agent.core.layout.AppLayout.INSTRUMENT) {
    SettingsTab.entries.chunked(2).forEach { pair ->
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        for (tab in pair) {
          CategoryTile(
            title = stringResource(tab.title),
            summary = categorySummary(tab, state),
            icon = categoryIcon(tab),
            selected = tab == selected,
            onClick = { onPick(tab) },
            modifier = Modifier.weight(1f),
          )
        }
        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
      }
    }
  } else {
    for (tab in SettingsTab.entries) {
      CategoryRow(
        title = stringResource(tab.title),
        summary = categorySummary(tab, state),
        icon = categoryIcon(tab),
        selected = tab == selected,
        onClick = { onPick(tab) },
      )
    }
  }
}

/** Three small dials: where answers come from, how many tools are on, how many routines run. */
@Composable
private fun GaugePanel(state: SettingsState) {
  val colors = MaterialTheme.colorScheme
  val toolsTotal = state.toolListing.size
  val toolsOn = (toolsTotal - state.disabledTools.size).coerceAtLeast(0)
  val brainOnServer = state.answerOnServer && state.serverModel.isNotBlank()
  LinCard(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      MiniGauge(
        value = stringResource(if (brainOnServer) R.string.gauge_server else R.string.gauge_phone),
        fraction = 1f,
        colour = if (brainOnServer) colors.tertiary else colors.secondary,
        label = stringResource(R.string.gauge_brain),
      )
      MiniGauge(
        value = toolsOn.toString(),
        fraction = if (toolsTotal == 0) 0f else toolsOn / toolsTotal.toFloat(),
        colour = colors.primary,
        label = stringResource(R.string.gauge_tools),
      )
      MiniGauge(
        value = state.standing.size.toString(),
        fraction = (state.standing.size / 10f).coerceIn(0f, 1f),
        colour = colors.secondary,
        label = stringResource(R.string.settings_tab_routines),
      )
    }
  }
}

/** One small dial with a number in it and a word under it. The arc is the fraction. */
@Composable
private fun MiniGauge(value: String, fraction: Float, colour: androidx.compose.ui.graphics.Color, label: String) {
  val colors = MaterialTheme.colorScheme
  val rim = colors.outline
  val track = colors.surfaceContainerHigh
  val face = colors.surfaceContainer
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(modifier = Modifier.size(64.dp).semantics { contentDescription = "$label $value" }, contentAlignment = Alignment.Center) {
      androidx.compose.foundation.Canvas(modifier = Modifier.size(64.dp)) {
        val u = size.minDimension / 64f
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        drawCircle(face, radius = 30f * u, center = c)
        drawCircle(rim, radius = 30f * u, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(2f * u))
        val r = 19f * u
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(4f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(track, radius = r, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(4f * u))
        if (fraction > 0f) {
          drawArc(
            colour, -90f, 359f * fraction, false,
            topLeft = androidx.compose.ui.geometry.Offset(c.x - r, c.y - r),
            size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
            style = stroke,
          )
        }
      }
      Text(value, style = MaterialTheme.typography.labelMedium, color = colors.onSurface, maxLines = 1)
    }
    Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
  }
}

/** The two layouts, side by side: the chosen one has the brass edge. */
@Composable
private fun LayoutChoice(current: com.lin.agent.core.layout.AppLayout, onPick: (com.lin.agent.core.layout.AppLayout) -> Unit) {
  val colors = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      stringResource(R.string.layout_title),
      style = MaterialTheme.typography.labelMedium,
      color = colors.onSurfaceVariant,
      modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      for (option in com.lin.agent.core.layout.AppLayout.entries) {
        val chosen = option == current
        val name =
          stringResource(
            if (option == com.lin.agent.core.layout.AppLayout.INSTRUMENT) R.string.layout_instrument else R.string.layout_foundry
          )
        val detail =
          stringResource(
            if (option == com.lin.agent.core.layout.AppLayout.INSTRUMENT) R.string.layout_instrument_detail else R.string.layout_foundry_detail
          )
        Surface(
          onClick = { onPick(option) },
          shape = RoundedCornerShape(20.dp),
          color = if (chosen) colors.surfaceContainerHigh else colors.surfaceContainerLow,
          border = androidx.compose.foundation.BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) colors.primary else colors.outlineVariant),
          modifier = Modifier.weight(1f).semantics { selected = chosen },
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = if (chosen) colors.primary else colors.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
          }
        }
      }
    }
  }
}

/** A category as a tile: its icon above, its name and where it stands below. */
@Composable
private fun CategoryTile(
  title: String,
  summary: String,
  icon: androidx.compose.ui.graphics.painter.Painter,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainer,
    border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
    modifier = modifier.heightIn(min = 124.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
      }
      Column(modifier = Modifier.padding(top = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        if (summary.isNotEmpty()) {
          Text(
            summary,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * What a search found: the section, and the category it lives in.
 *
 * The category is shown rather than jumped past, because somebody who searches twice for the
 * same thing should end up learning where it is. Tapping opens that category - not the
 * section itself, which would need every section to be addressable and would land people in
 * the middle of a page with no sense of where they are.
 */
@Composable
private fun SearchResults(query: String, onPick: (SettingsTab) -> Unit) {
  val found =
    settingsIndex.filter { entry ->
      com.lin.agent.core.settings.settingMatches(
        query,
        listOf(stringResource(entry.title), stringResource(entry.tab.title), entry.alsoKnownAs),
      )
    }
  if (found.isEmpty()) {
    Text(
      stringResource(R.string.settings_find_nothing, query.trim()),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(16.dp),
    )
    return
  }
  for (entry in found) {
    CategoryRow(
      title = stringResource(entry.title),
      summary = stringResource(R.string.settings_find_in, stringResource(entry.tab.title)),
      icon = categoryIcon(entry.tab),
      selected = false,
      onClick = { onPick(entry.tab) },
    )
  }
}

@Composable
private fun CategoryRow(title: String, summary: String, icon: androidx.compose.ui.graphics.painter.Painter, selected: Boolean, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          title,
          style = MaterialTheme.typography.titleMedium,
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (summary.isNotEmpty()) {
          Text(
            summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          )
        }
      }
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** How many car tiles are filled in, for the closed section's one line. */
@Composable
private fun carShortcutsSummary(state: SettingsState): String =
  state.carShortcuts.filterNot { it.isEmpty }.joinToString(", ") { com.lin.agent.core.car.carShortcutLabel(it) }

/**
 * The knowledge base: a Qdrant of the user's own, and what Yoru may put in it.
 *
 * Address, key and collection, and a button that asks the database how much it holds - which
 * is the only honest way to show that it works. A field that looks filled in says nothing
 * about whether anything answers at the other end, and the failure people actually hit is a
 * typo in an address they will swear is right.
 */
@Composable
private fun ColumnScope.KnowledgeBase(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_knowledge, summary = state.knowledgeCount) {
    Text(
      stringResource(R.string.settings_knowledge_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
      value = state.qdrantUrl,
      onValueChange = viewModel::setQdrantUrl,
      label = { Text(stringResource(R.string.settings_knowledge_url)) },
      placeholder = { Text("http://192.168.1.10:6333") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = state.qdrantKey,
      onValueChange = viewModel::setQdrantKey,
      label = { Text(stringResource(R.string.settings_knowledge_key)) },
      singleLine = true,
      visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = state.qdrantCollection,
      onValueChange = viewModel::setQdrantCollection,
      label = { Text(stringResource(R.string.settings_knowledge_collection)) },
      placeholder = { Text(com.lin.agent.core.knowledge.Qdrant.DEFAULT_COLLECTION) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedButton(onClick = viewModel::checkKnowledge) {
        Text(stringResource(R.string.settings_knowledge_check))
      }
      if (state.knowledgeCount.isNotBlank()) {
        Text(
          state.knowledgeCount,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Text(
      stringResource(R.string.settings_knowledge_fetching),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * The user's own apps: their photo library and their cloud.
 *
 * One section rather than one per service, because what they have in common is the thing worth
 * saying: each is a server the user runs, reached with a key or a sign-in of their own, and
 * neither involves anybody else's account. The two boxes inside differ only in how a server
 * asks to be trusted - Immich by a key the user makes, Nextcloud by a sign-in in the browser
 * that hands this phone an app password of its own.
 *
 * Both say what happened when they were asked, in the server's own words. A field that looks
 * filled in says nothing about whether anything answers at the other end, and "connected" is a
 * claim this screen should only make when something has answered.
 */
@Composable
private fun ColumnScope.Connections(state: SettingsState, viewModel: SettingsViewModel) {
  val context = LocalContext.current
  Section(R.string.settings_connections, summary = connectionsSummary(state)) {
    Text(
      stringResource(R.string.settings_connections_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    LinCard(Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(stringResource(R.string.settings_immich), style = MaterialTheme.typography.titleSmall)
        Text(
          stringResource(R.string.settings_immich_detail),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = state.immichUrl,
          onValueChange = viewModel::setImmichUrl,
          label = { Text(stringResource(R.string.settings_immich_url)) },
          placeholder = { Text("http://192.168.1.10:2283") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = state.immichKey,
          onValueChange = viewModel::setImmichKey,
          label = { Text(stringResource(R.string.settings_immich_key)) },
          singleLine = true,
          visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedButton(onClick = viewModel::checkPhotoLibrary) {
            Text(stringResource(R.string.settings_immich_check))
          }
          if (state.immichState.isNotBlank()) {
            Text(
              state.immichState,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    LinCard(Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(stringResource(R.string.settings_cloud), style = MaterialTheme.typography.titleSmall)
        Text(
          stringResource(R.string.settings_cloud_detail),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = state.nextcloudUrl,
          onValueChange = viewModel::setNextcloudUrl,
          label = { Text(stringResource(R.string.settings_cloud_url)) },
          placeholder = { Text("https://cloud.example.com") },
          singleLine = true,
          enabled = state.nextcloudUser.isBlank(),
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.nextcloudUser.isNotBlank()) {
          Text(
            stringResource(R.string.settings_cloud_signed_in_as, state.nextcloudUser),
            style = MaterialTheme.typography.bodySmall,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          if (state.nextcloudUser.isBlank()) {
            OutlinedButton(
              onClick = {
                viewModel.signInToCloud { page ->
                  // Their own browser, not a web view inside this app: the whole point of the
                  // flow is that the sign-in happens somewhere the app cannot watch.
                  val opened =
                    runCatching {
                        context.startActivity(
                          android.content.Intent(android.content.Intent.ACTION_VIEW, page.toUri())
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                      .isSuccess
                  if (!opened) viewModel.cloudCouldNotOpen()
                }
              },
              enabled = !state.nextcloudSigningIn,
            ) {
              Text(stringResource(R.string.settings_cloud_sign_in))
            }
          } else {
            OutlinedButton(onClick = viewModel::checkCloud) { Text(stringResource(R.string.settings_cloud_check)) }
            TextButton(onClick = viewModel::signOutOfCloud) { Text(stringResource(R.string.settings_cloud_sign_out)) }
          }
          if (state.nextcloudState.isNotBlank()) {
            Text(
              state.nextcloudState,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

/** What is connected, for the closed section's one line. */
@Composable
private fun connectionsSummary(state: SettingsState): String {
  val connected =
    listOfNotNull(
      stringResource(R.string.settings_immich).takeIf { state.immichUrl.isNotBlank() && state.immichKey.isNotBlank() },
      stringResource(R.string.settings_cloud).takeIf { state.nextcloudUser.isNotBlank() },
    )
  return connected.joinToString(", ")
}

@Composable
private fun categoryIcon(tab: SettingsTab): androidx.compose.ui.graphics.painter.Painter =
  when (tab) {
    SettingsTab.BRAIN -> painterResource(R.drawable.ic_cat_brain)
    SettingsTab.PERSONA -> rememberVectorPainter(Icons.Filled.Face)
    SettingsTab.VOICE -> painterResource(R.drawable.ic_cat_voice)
    SettingsTab.PHONE -> rememberVectorPainter(Icons.Filled.Phone)
    SettingsTab.ROUTINES -> painterResource(R.drawable.ic_cat_routines)
    SettingsTab.TOOLS -> rememberVectorPainter(Icons.Filled.Build)
    SettingsTab.DATA -> rememberVectorPainter(Icons.AutoMirrored.Filled.List)
  }

@Composable
private fun categorySummary(tab: SettingsTab, state: SettingsState): String =
  when (tab) {
    SettingsTab.BRAIN ->
      if (state.answerOnServer && state.serverModel.isNotBlank()) stringResource(R.string.summary_brain_server, state.serverModel)
      else if (state.chatModel.isNotBlank()) stringResource(R.string.summary_brain_phone, state.chatModel)
      else stringResource(R.string.summary_models_none)
    SettingsTab.PERSONA ->
      if (state.persona.isEmpty()) stringResource(R.string.summary_persona_default)
      else stringResource(R.string.summary_persona_answered, com.lin.agent.core.persona.answeredCount(state.persona), Answers.entries.size)
    SettingsTab.VOICE -> voiceSummary(state)
    SettingsTab.PHONE -> stringResource(R.string.summary_phone)
    SettingsTab.ROUTINES -> pluralStringResource(R.plurals.summary_routines, state.standing.size, state.standing.size)
    SettingsTab.TOOLS ->
      stringResource(R.string.summary_tools, (state.toolListing.size - state.disabledTools.size).coerceAtLeast(0), state.toolListing.size)
    SettingsTab.DATA -> stringResource(R.string.summary_data)
  }

/**
 * The groups, in the order they are shown.
 *
 * An enum rather than a list of labels so that the tabs and what each one shows cannot drift
 * apart: the `when` that draws them has no else, so a group added here without content does
 * not compile.
 *
 * The order is roughly "what answers" to "what it keeps", which is also the order somebody
 * sets Yoru up in: a model first, because nothing works without one.
 */
internal enum class SettingsTab(@param:StringRes val title: Int) {
  BRAIN(R.string.settings_tab_brain),
  PERSONA(R.string.settings_tab_persona),
  VOICE(R.string.settings_tab_voice),
  PHONE(R.string.settings_tab_phone),
  ROUTINES(R.string.settings_tab_routines),
  TOOLS(R.string.settings_tab_tools),
  DATA(R.string.settings_tab_data),
}

/**
 * What answers, and how hard it thinks.
 *
 * Reasoning sits with the models rather than on its own: it is a property of the model doing
 * the answering, and it is the thing somebody reaches for straight after choosing one.
 */
@Composable
private fun ColumnScope.ModelsTab(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_models_heading, summary = modelsSummary(state)) {
    Text(
      stringResource(R.string.settings_device, state.memoryGb, state.socModel.ifEmpty { "?" }),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // Collapsed to what matters right now: the model answering and anything downloading.
    // The full catalogue is one tap away rather than a wall of cards on every visit.
    var allModels by rememberSaveable { mutableStateOf(false) }
    val busy = { line: ModelLine ->
      line.name == state.chatModel ||
        line.download is DownloadState.Waiting ||
        line.download is DownloadState.Running ||
        line.download is DownloadState.Failed
    }
    val shown = if (allModels) state.models else state.models.filter(busy).ifEmpty { state.models }
    for (line in shown) {
      LinCard(Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(line.name, style = MaterialTheme.typography.bodyLarge)
          Text(
            line.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          // Only for what is actually here. Offering to use something not downloaded would
          // be a button that cannot work.
          if (line.present && line.model.role == ModelRole.CHAT) {
            if (state.chatModel == line.name) {
              TextButton(onClick = { viewModel.useChatModel(line.name) }) {
                Text(stringResource(R.string.model_chosen))
              }
            } else {
              OutlinedButton(onClick = { viewModel.useChatModel(line.name) }) {
                Text(stringResource(R.string.model_use))
              }
            }
          }
          when (val download = line.download) {
            DownloadState.Waiting ->
              // Indeterminate, because nothing is moving yet. Showing a bar stuck at zero is
              // how a queued download gets mistaken for a broken one.
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    stringResource(R.string.download_waiting),
                    style = MaterialTheme.typography.bodySmall,
                  )
                  TextButton(onClick = { viewModel.cancelDownload(line.model) }) {
                    Text(stringResource(R.string.download_stop))
                  }
                }
              }
            is DownloadState.Running -> {
              // Determinate where the total is known, which it is from the catalogue. A
              // spinner for a twenty-minute transfer tells the user nothing.
              LinearProgressIndicator(
                progress = { download.percent / 100f },
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  stringResource(
                    R.string.download_progress,
                    download.percent,
                    "%.1f".format(download.receivedBytes / 1_000_000_000.0),
                    "%.1f".format(download.totalBytes / 1_000_000_000.0),
                  ),
                  style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { viewModel.cancelDownload(line.model) }) {
                  Text(stringResource(R.string.download_stop))
                }
              }
            }
            is DownloadState.Failed ->
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  download.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
                // Resuming, not restarting: whatever arrived is still on disk.
                Button(onClick = { viewModel.download(line.model) }) {
                  Text(stringResource(R.string.download_retry))
                }
              }
            else ->
              if (line.present) {
                Text(
                  stringResource(R.string.download_ready),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              } else {
                Button(onClick = { viewModel.download(line.model) }) {
                  Text(stringResource(R.string.download_start))
                }
              }
          }
        }
      }
    }
    if (shown.size < state.models.size || allModels) {
      TextButton(onClick = { allModels = !allModels }, modifier = Modifier.fillMaxWidth()) {
        Text(
          if (allModels) stringResource(R.string.settings_models_fewer)
          else stringResource(R.string.settings_models_all, state.models.size)
        )
        Icon(
          if (allModels) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
          contentDescription = null,
        )
      }
    }
    // Only once it is here: a switch for a model that is not downloaded does nothing.
    if (state.models.any { it.present && it.model.role == ModelRole.ACTIONS }) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { viewModel.setQuickActionsModel(!state.quickActionsModel) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_quick_actions), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_quick_actions_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = state.quickActionsModel, onCheckedChange = viewModel::setQuickActionsModel)
      }
    }
    // This phone's own token, so an APK handed to somebody else downloads on their account.
    var tokenShown by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
      value = state.hfToken,
      onValueChange = viewModel::onHfTokenChanged,
      label = { Text(stringResource(R.string.settings_hf_token)) },
      placeholder = { Text("hf_…") },
      supportingText = { Text(stringResource(R.string.settings_hf_token_help)) },
      singleLine = true,
      visualTransformation =
        if (tokenShown) androidx.compose.ui.text.input.VisualTransformation.None
        else androidx.compose.ui.text.input.PasswordVisualTransformation(),
      trailingIcon = {
        TextButton(onClick = { tokenShown = !tokenShown }) {
          Text(stringResource(if (tokenShown) R.string.settings_hide else R.string.settings_show))
        }
      },
      modifier = Modifier.fillMaxWidth(),
    )
    // Still shown now that downloading works, because copying a file in is the one way to
    // avoid spending two and a half gigabytes of somebody's allowance twice.
    Text(
      stringResource(R.string.settings_models_where),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      state.modelsDirectory,
      style = MaterialTheme.typography.bodySmall,
      fontFamily = FontFamily.Monospace,
      modifier = Modifier.padding(bottom = 32.dp),
    )
  }

  Section(R.string.settings_reasoning_heading, summary = reasoningSummary(state)) {
    Text(
      stringResource(R.string.settings_reasoning_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinCard(Modifier.fillMaxWidth()) {
      Column {
        // Radio rows rather than a slider: there are three of them and each one needs a
        // sentence saying what it costs, which a slider has nowhere to put.
        ReasoningChoice(
          level = Reasoning.OFF,
          label = R.string.settings_reasoning_off,
          detail = R.string.settings_reasoning_off_detail,
          selected = state.reasoning,
          onPick = viewModel::setReasoning,
        )
        ReasoningChoice(
          level = Reasoning.BRIEF,
          label = R.string.settings_reasoning_brief,
          detail = R.string.settings_reasoning_brief_detail,
          selected = state.reasoning,
          onPick = viewModel::setReasoning,
        )
        ReasoningChoice(
          level = Reasoning.THOROUGH,
          label = R.string.settings_reasoning_thorough,
          detail = R.string.settings_reasoning_thorough_detail,
          selected = state.reasoning,
          onPick = viewModel::setReasoning,
        )
      }
    }
    // Said plainly, because the levels mean something different depending on which model is
    // answering and a setting that silently means two things is worse than one that explains.
    if (state.answerOnServer) {
      Text(
        stringResource(R.string.settings_reasoning_unavailable),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

}

/**
 * The machine at the other end: where it is, what it is, and which of its models to use.
 *
 * The address is a single free-text URL rather than a host and a port, because it has to accept
 * both ways this server gets reached: a LAN address at home, and a Cloudflare tunnel hostname
 * from outside. Those differ in scheme, port and host shape.
 *
 * The header field is here from the start rather than added later, and it is worth saying why: a
 * tunnel puts the server on the public internet, and Ollama has no authentication of its own.
 * Without something in front of it, anyone who learns the hostname can use the GPU and read the
 * prompts. This is where a Cloudflare Access service token or a bearer token goes.
 */
@Composable
private fun ColumnScope.ServerTab(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_server_heading, summary = serverSummary(state)) {
    Text(
      stringResource(R.string.settings_server_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // Which kind, before the address, because it decides what a correct address looks like
    // and what the key field is for.
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      ServerKind.entries.forEach { kind ->
        FilterChip(
          selected = state.serverKind == kind,
          onClick = { viewModel.setServerKind(kind) },
          label = { Text(serverKindLabel(kind)) },
        )
      }
    }
    Text(
      stringResource(serverKindDetail(state.serverKind)),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OutlinedTextField(
      value = state.ollamaUrl,
      onValueChange = viewModel::onUrlChanged,
      label = { Text(stringResource(R.string.settings_server_url)) },
      placeholder = { Text(serverKindPlaceholder(state.serverKind)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = state.ollamaAuthHeader,
      onValueChange = viewModel::onAuthHeaderChanged,
      label = { Text(stringResource(R.string.settings_server_header)) },
      placeholder = { Text("Authorization: Bearer ...") },
      // Not single-line, because a Cloudflare Access service token is two headers and this
      // field exists for exactly that case.
      singleLine = false,
      minLines = 1,
      maxLines = 4,
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      stringResource(R.string.settings_server_header_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = viewModel::save) { Text(stringResource(R.string.settings_save)) }
      if (state.saved) {
        Text(
          stringResource(R.string.settings_saved),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(top = 14.dp),
        )
      }
    }
  }

  Section(R.string.settings_server_models_heading) {
    Text(
      stringResource(R.string.settings_server_models_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ServerModels(
      state = state.serverModels,
      picked = state.serverModel,
      typed = state.serverModelTyped,
      onCheck = viewModel::checkServer,
      onPick = viewModel::pickServerModel,
      onType = viewModel::typeServerModel,
    )
  }

}

/** Where answers come from: this phone or the user's server. The first thing on the Brain tab. */
@Composable
private fun ColumnScope.AnswerSection(state: SettingsState, viewModel: SettingsViewModel) {
  Section(
    R.string.settings_answer_heading,
    // Not a dropdown: two rows, and it is the fact the whole tab is about.
    collapsible = false,
    summary = stringResource(if (state.answerOnServer) R.string.summary_on_server else R.string.summary_on_phone),
  ) {
    Text(
      stringResource(R.string.settings_answer_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinCard(Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(vertical = 4.dp)) {
        ChoiceRow(
          title = stringResource(R.string.settings_answer_phone),
          detail = stringResource(R.string.settings_answer_phone_detail),
          selected = !state.answerOnServer,
          onPick = { viewModel.setAnswerOnServer(false) },
        )
        ChoiceRow(
          title = stringResource(R.string.settings_answer_server),
          detail = stringResource(R.string.settings_answer_server_detail),
          selected = state.answerOnServer,
          onPick = { viewModel.setAnswerOnServer(true) },
        )
      }
    }
  }
}

/**
 * Everything about what answers, in the order somebody works through it: who answers, the
 * server it might be, the models on this phone, how hard they think, and fine-tuning.
 */
@Composable
private fun ColumnScope.BrainTab(state: SettingsState, viewModel: SettingsViewModel) {
  AnswerSection(state, viewModel)
  ServerTab(state, viewModel)
  ModelsTab(state, viewModel)
  Sampling(state, viewModel)
}

/**
 * How the server model should generate.
 *
 * Blank means Yoru sends nothing for that field and the server's own configuration decides,
 * which is the default and usually the right answer: somebody who runs a model has already
 * set it up. These are here because the person who owns that server asked to be able to
 * change it from the phone.
 *
 * Only the server. The phone's own model runs under a different engine with different knobs,
 * and one set of boxes pretending to drive both would be a lie on the screen.
 */
@Composable
private fun ColumnScope.Sampling(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_sampling_heading) {
    Text(
      stringResource(R.string.settings_sampling_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // Said before the boxes, because it is the one consequence somebody cannot see coming: a
    // model sampling at temperature while emitting an exact tool-call grammar writes calls that
    // do not parse, and the symptom is Yoru saying it could not do something it can.
    Text(
      stringResource(R.string.settings_sampling_warning),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    NumberSetting(
      value = state.serverTemperature,
      onChange = viewModel::onTemperatureChanged,
      label = R.string.settings_sampling_temperature,
      hint = R.string.settings_sampling_temperature_hint,
    )
    NumberSetting(
      value = state.serverTopP,
      onChange = viewModel::onTopPChanged,
      label = R.string.settings_sampling_top_p,
      hint = R.string.settings_sampling_top_p_hint,
    )
    NumberSetting(
      value = state.serverTopK,
      onChange = viewModel::onTopKChanged,
      label = R.string.settings_sampling_top_k,
      hint = R.string.settings_sampling_top_k_hint,
    )
    NumberSetting(
      value = state.serverContext,
      onChange = viewModel::onServerContextChanged,
      label = R.string.settings_sampling_context,
      hint = R.string.settings_sampling_context_hint,
    )
    NumberSetting(
      value = state.serverMaxTokens,
      onChange = viewModel::onMaxTokensChanged,
      label = R.string.settings_sampling_max_tokens,
      hint = R.string.settings_sampling_max_tokens_hint,
    )

    // Said here because this is where somebody looks for it. Thinking is one setting that
    // applies to both the phone's model and the server's, so it lives on the Models tab rather
    // than being duplicated into two controls that could disagree.
    Text(
      stringResource(R.string.settings_sampling_thinking),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 8.dp),
    )

    TextButton(onClick = { viewModel.clearSampling() }) {
      Text(stringResource(R.string.settings_sampling_clear))
    }
  }

}

/**
 * One numeric setting, with what leaving it blank means written underneath.
 *
 * The keyboard is the decimal one rather than a plain number pad: two of these take a
 * fraction, and a pad with no decimal point makes a temperature of 0.8 impossible to type.
 */
@Composable
private fun NumberSetting(
  value: String,
  onChange: (String) -> Unit,
  @StringRes label: Int,
  @StringRes hint: Int,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(stringResource(label)) },
    supportingText = { Text(stringResource(hint)) },
    placeholder = { Text(stringResource(R.string.settings_sampling_unset)) },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
  )
}

/**
 * Being spoken to and answering out loud, and the two permissions that decide whether either
 * works at all - see linIsTheAssistant and canAppearOverOtherApps.
 */
@Composable
private fun ColumnScope.VoiceTab(state: SettingsState, viewModel: SettingsViewModel) {
  // Two things the phone grants and this screen only reports: whether Yoru is the assistant, and
  // whether it may open a window from the background. Both are set in the phone's own settings,
  // so both are stale the moment somebody goes there and comes back - hence read again on every
  // return to the front rather than once.
  val systemContext = LocalContext.current
  var isAssistant by remember { mutableStateOf(linIsTheAssistant(systemContext)) }
  // Not the same question as whether Yoru holds the role: a phone told "Yoru" before the panel
  // existed points at the whole app by name, and the summons then goes the long way round.
  var summonsThePanel by remember { mutableStateOf(assistantSummonsThePanel(systemContext)) }
  var mayAppearOverOtherApps by remember { mutableStateOf(canAppearOverOtherApps(systemContext)) }
  val systemLifecycle = LocalLifecycleOwner.current
  DisposableEffect(systemLifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        isAssistant = linIsTheAssistant(systemContext)
        summonsThePanel = assistantSummonsThePanel(systemContext)
        mayAppearOverOtherApps = canAppearOverOtherApps(systemContext)
      }
    }
    systemLifecycle.lifecycle.addObserver(observer)
    onDispose { systemLifecycle.lifecycle.removeObserver(observer) }
  }

  // Closed, although it is the first thing on the tab: it is the longest section in the app,
  // and a tab that opens on two screens of switches is a tab nobody reads. The summary says
  // where voice stands, which is what opening it used to be for.
  Section(R.string.settings_voice_heading, summary = voiceSummary(state)) {
    Text(
      stringResource(R.string.settings_voice_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OwnVoiceCard(state, viewModel)
    // Three ways rather than a switch. "When spoken to" is the default and the one worth
    // having - a phone that answers a typed question out loud in a quiet room is the reason
    // people turn these off - but somebody who wants a voice assistant should be able to say so.
    Text(
      stringResource(R.string.settings_spoken_replies),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 4.dp),
    )
    for (speak in SpeakWhen.entries) {
      ChoiceRow(
        title = stringResource(speakWhenLabel(speak)),
        detail = stringResource(speakWhenDetail(speak)),
        selected = state.speakWhen == speak,
        onPick = { viewModel.setSpeakWhen(speak) },
      )
    }

    // A conversation rather than a series of questions: ask out loud, hear the answer, reply,
    // without reaching for the phone in between. Off by default, because a microphone that
    // reopens by itself is the thing people are right to be wary of.
    LinCard(Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            stringResource(R.string.settings_voice_chat),
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            stringResource(R.string.settings_voice_chat_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = state.voiceChat, onCheckedChange = viewModel::setVoiceChat)
      }
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.settings_background_voice), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.settings_background_voice_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = state.backgroundVoice, onCheckedChange = viewModel::setBackgroundVoice)
      }
    }

    // The voice itself. Asked for when this group is opened rather than at start-up: the
    // engine takes a moment to come up, and asking it too early gives an empty list that
    // nothing would refresh.
    LaunchedEffect(Unit) { viewModel.loadVoices() }
    val sample = stringResource(R.string.settings_voice_sample)

    Text(
      stringResource(R.string.settings_voice_which),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 12.dp),
    )
    if (state.voices.isEmpty()) {
      Text(
        stringResource(R.string.settings_voice_none),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    for (voice in state.voices) {
      ChoiceRow(
        title = voiceLabel(voice),
        // The engine's own name, which is the only thing telling two identical-looking
        // voices apart - and the thing to quote if one of them misbehaves.
        detail = voice.name,
        selected = state.voiceName == voice.name,
        onPick = { viewModel.useVoice(voice.name, sample) },
      )
    }

    if (state.voices.isNotEmpty()) {
      LinCard(Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            stringResource(R.string.settings_voice_speed, "%.1f".format(state.speechRate)),
            style = MaterialTheme.typography.bodyMedium,
          )
          Slider(
            value = state.speechRate,
            onValueChange = viewModel::setSpeechRate,
            onValueChangeFinished = { viewModel.previewVoice(sample) },
            valueRange = 0.5f..2.0f,
            steps = 14,
          )
          Text(
            stringResource(R.string.settings_voice_pitch, "%.1f".format(state.speechPitch)),
            style = MaterialTheme.typography.bodyMedium,
          )
          Slider(
            value = state.speechPitch,
            onValueChange = viewModel::setSpeechPitch,
            onValueChangeFinished = { viewModel.previewVoice(sample) },
            valueRange = 0.5f..2.0f,
            steps = 14,
          )
        }
      }
    }

    val voiceContext = LocalContext.current
    OutlinedButton(
      // More voices are the system's to install, not Yoru's: an engine like Google's or
      // Samsung's downloads them there, and a neural one installed from elsewhere appears in
      // the list above as soon as it is the phone's engine.
      onClick = { openVoiceSettings(voiceContext) },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(stringResource(R.string.settings_voice_more))
    }
    Text(
      stringResource(R.string.settings_voice_more_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val context = LocalContext.current

    // Whether Yoru is actually the assistant, read again every time this screen comes back to
    // the front - because the only way to change it is to leave for the system's settings and
    // come back, so a value read once is stale exactly when somebody is looking at it.

    // Said before the button rather than after it, because this is the answer to the question
    // somebody opens this section with: the power button does nothing, is Yoru even set? Three
    // states and not two - null is the phone declining to say, and guessing "no" there would
    // be a made-up fact on the one screen meant to clear this up.
    var noAssistantScreen by remember { mutableStateOf(false) }
    Text(
      stringResource(
        when (isAssistant) {
          true -> R.string.settings_assistant_is_lin
          false -> R.string.settings_assistant_is_other
          null -> R.string.settings_assistant_unknown
        }
      ),
      style = MaterialTheme.typography.bodyMedium,
      color =
        if (isAssistant == true) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.error,
    )
    if (isAssistant == true && summonsThePanel == false) {
      Text(
        stringResource(R.string.settings_assistant_old_door),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    OutlinedButton(
      // Android gives no way to request the assistant role directly - it is the user's
      // choice to make in their own settings, which is correct. This only takes them there,
      // to whichever of those screens the phone actually has: starting one it does not
      // throws, and this button used to swallow that and look broken.
      onClick = { noAssistantScreen = !openAssistantSettings(context) },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(stringResource(R.string.settings_set_assistant))
    }
    Text(
      stringResource(
        if (noAssistantScreen) R.string.settings_assistant_no_screen
        else R.string.settings_assistant_detail
      ),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // The panel, from inside the app. Half a feature and half a diagnosis: it is the only way
    // to see the thing without a working summon, and whether it appears from here says which
    // half is broken - Yoru, or the phone's idea of which app it should be asking.
    OutlinedButton(
      onClick = {
        runCatching {
          context.startActivity(
            Intent(context, AssistActivity::class.java)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          )
        }
      },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(stringResource(R.string.settings_try_panel))
    }
    Text(
      stringResource(R.string.settings_try_panel_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  val wakeContext = LocalContext.current
  val wakePermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.setWakeWord(on = true, granted = granted)
      if (granted) WakeService.start(wakeContext)
    }
  // One switch and a sentence, so: no dropdown, and the switch on the header. Listening for a
  // name is the commonest thing on this tab to want turned off in a hurry - in a meeting, in a
  // car with somebody else in it - and making that two taps and a scroll was wrong.
  Section(
    R.string.settings_wake_heading,
    collapsible = false,
    checked = state.wakeWord,
    onCheckedChange = { wanted ->
      if (wanted) {
        wakePermission.launch(Manifest.permission.RECORD_AUDIO)
      } else {
        viewModel.setWakeWord(on = false, granted = false)
        WakeService.stop(wakeContext)
      }
    },
  ) {
    Text(
      stringResource(R.string.settings_wake_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  Section(R.string.settings_car_shortcuts, summary = carShortcutsSummary(state)) {
    Text(
      stringResource(R.string.settings_car_shortcuts_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // Four fixed slots rather than a list that can be added to. The grid in the car is four
    // tiles whatever is set here, and a list somebody can grow would quietly drop whatever did
    // not fit on a screen they are not looking at.
    state.carShortcuts.forEachIndexed { slot, shortcut ->
      LinCard(Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = shortcut.label,
            onValueChange = { viewModel.setCarShortcut(slot, shortcut.copy(label = it)) },
            label = { Text(stringResource(R.string.settings_car_shortcut_label, slot + 1)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = shortcut.say,
            onValueChange = { viewModel.setCarShortcut(slot, shortcut.copy(say = it)) },
            label = { Text(stringResource(R.string.settings_car_shortcut_say)) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }

  Section(R.string.settings_car_heading) {
    Text(
      stringResource(R.string.settings_car_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinCard(Modifier.fillMaxWidth()) {
      Column {
        // First, because it is the one that works inside Android Auto itself.
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_car_chat), style = MaterialTheme.typography.bodyLarge)
            Text(
              stringResource(R.string.settings_car_chat_detail),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = state.carChat, onCheckedChange = viewModel::setCarChat)
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              stringResource(R.string.settings_car_notification),
              style = MaterialTheme.typography.bodyLarge,
            )
            Text(
              stringResource(R.string.settings_car_notification_detail),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = state.carNotification, onCheckedChange = viewModel::setCarNotification)
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              stringResource(R.string.settings_car_locked),
              style = MaterialTheme.typography.bodyLarge,
            )
            Text(
              stringResource(R.string.settings_car_locked_detail),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = state.answerWhenLocked,
            onCheckedChange = viewModel::setAnswerWhenLocked,
          )
        }
      }
    }

    // The second half of a working wake word, and the half nobody would guess at. Shown only
    // while the wake word is on: it is not a permission to ask for otherwise.
    if (state.wakeWord) {
      Text(
        stringResource(
          if (mayAppearOverOtherApps) R.string.settings_overlay_granted
          else R.string.settings_overlay_missing
        ),
        style = MaterialTheme.typography.bodySmall,
        color =
          if (mayAppearOverOtherApps) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.error,
      )
      if (!mayAppearOverOtherApps) {
        OutlinedButton(
          onClick = { openAppearOverOtherApps(systemContext) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(stringResource(R.string.settings_overlay_button))
        }
      }
    }
  }

}

/**
 * What Yoru may touch on the phone itself.
 *
 * Ordered by what somebody came here to do, and that order was earned the hard way. This tab
 * used to be ten closed cards, four of which held a single button, and the two that matter most
 * - screen access and the borrowed shell - were nested *inside* the photos card, where nobody
 * would ever find them. Now: calls first, because that is the one with a decision in it; then
 * everything the phone has to grant, as four rows in one card rather than four cards with a
 * chevron each; then the lists; then the two powerful ones, at the top level where they belong.
 */
@Composable
private fun ColumnScope.PhoneTab(state: SettingsState, viewModel: SettingsViewModel) {
  Calls(state, viewModel)
  PhoneAccess(state, viewModel)
  Reminders(state, viewModel)
  MusicApp(state, viewModel)
  Photos(state, viewModel)
  ScreenAccess(state, viewModel)
  BorrowedPrivileges(viewModel)
}

/** Whether Yoru dials itself or stages the call. Three rows, so it is a card, not a dropdown. */
@Composable
private fun ColumnScope.Calls(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_phone_heading, collapsible = false) {
    Text(
      stringResource(R.string.settings_direct_calls),
      style = MaterialTheme.typography.bodyLarge,
    )
    // Three choices rather than a switch, because the right answer is different at a desk and
    // at 70mph: staging the call costs one tap, and that tap is the thing nobody should be
    // doing while driving. The permission is asked for as a dialling choice is made, and a
    // refusal leaves it on "never" - a stored yes the permission does not back would make this
    // lie about what Yoru can do.
    val callPermission =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setDialPolicy(viewModel.wantedDialPolicy, granted = granted)
      }
    for (policy in DialPolicy.entries) {
      ChoiceRow(
        title = stringResource(dialPolicyLabel(policy)),
        detail = stringResource(dialPolicyDetail(policy)),
        selected = state.dialPolicy == policy,
        onPick = {
          if (policy == DialPolicy.NEVER) {
            viewModel.setDialPolicy(policy, granted = false)
          } else {
            viewModel.wantedDialPolicy = policy
            callPermission.launch(Manifest.permission.CALL_PHONE)
          }
        },
      )
    }
  }
}

/**
 * Everything the phone itself has to grant, in one card.
 *
 * Four permissions that each used to be a collapsed card holding one button. The dropdown was
 * buying nothing: there was never anything underneath it but the button, and four chevrons in a
 * row is how a settings screen starts feeling like a filing cabinet. As rows, what is allowed
 * and what is not can be read in one look, which is the actual question.
 *
 * All four are read again on every return to the front. Three of them are granted in the
 * phone's own settings, outside this app, so anything remembered here is stale the moment
 * somebody goes and grants it - and "allow" that stays on screen after you allowed it reads as
 * the app being broken.
 */
@Composable
private fun ColumnScope.PhoneAccess(state: SettingsState, viewModel: SettingsViewModel) {
  val context = LocalContext.current
  val calendarPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.refreshCalendarAccess(granted)
    }
  var notifications by remember { mutableStateOf(false) }
  var doNotDisturb by remember { mutableStateOf(false) }
  var location by remember { mutableStateOf(false) }
  val lifecycle = LocalLifecycleOwner.current
  DisposableEffect(lifecycle) {
    val check = {
      notifications =
        runCatching {
            androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context)
              .contains(context.packageName)
          }
          .getOrDefault(false)
      doNotDisturb =
        runCatching {
            context.getSystemService(android.app.NotificationManager::class.java)
              ?.isNotificationPolicyAccessGranted == true
          }
          .getOrDefault(false)
      location =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
          PackageManager.PERMISSION_GRANTED
    }
    check()
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) check()
    }
    lifecycle.lifecycle.addObserver(observer)
    onDispose { lifecycle.lifecycle.removeObserver(observer) }
  }
  val locationPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      location = granted
    }

  Section(R.string.settings_access_heading, collapsible = false) {
    Text(
      stringResource(R.string.settings_access_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LinCard(Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(vertical = 4.dp)) {
        AccessRow(
          title = stringResource(R.string.settings_messages_heading),
          detail = stringResource(R.string.settings_messages_detail),
          granted = notifications,
          // Notification access cannot be requested - only granted by the user in their own
          // settings, which for this capability is right.
          onAsk = {
            runCatching {
              context.startActivity(
                Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
          },
        )
        AccessRow(
          title = stringResource(R.string.settings_calendar_heading),
          detail = stringResource(R.string.settings_calendar_detail),
          granted = state.calendarPermitted,
          onAsk = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) },
        )
        AccessRow(
          title = stringResource(R.string.settings_weather_heading),
          detail = stringResource(R.string.settings_weather_detail),
          granted = location,
          onAsk = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
        )
        AccessRow(
          title = stringResource(R.string.settings_sound_heading),
          detail = stringResource(R.string.settings_sound_detail),
          granted = doNotDisturb,
          onAsk = {
            runCatching {
              context.startActivity(
                Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
          },
        )
      }
    }
  }
}

/** One permission: what it is for, and either a tick or the one button that grants it. */
@Composable
private fun AccessRow(title: String, detail: String, granted: Boolean, onAsk: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(
        detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (granted) {
      Icon(
        Icons.Filled.Check,
        contentDescription = stringResource(R.string.settings_access_on),
        tint = MaterialTheme.colorScheme.primary,
      )
    } else {
      TextButton(onClick = onAsk) { Text(stringResource(R.string.settings_access_allow)) }
    }
  }
}

/**
 * The reminders that exist, which is a question a sentence from a model cannot settle.
 *
 * A dropdown, because it is a list of unknown length, with how many there are on the header so
 * that the commonest question - are there any? - is answered without opening it.
 */
@Composable
private fun ColumnScope.Reminders(state: SettingsState, viewModel: SettingsViewModel) {
  Section(
    R.string.settings_reminders_heading,
    summary =
      if (state.reminders.isEmpty()) stringResource(R.string.settings_reminders_none)
      else pluralStringResource(R.plurals.settings_reminders_count, state.reminders.size, state.reminders.size),
  ) {
    Text(
      stringResource(R.string.settings_reminders_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (!state.exactAlarms) {
      // Said plainly rather than hidden, because the symptom - a reminder arriving at 18:04 -
      // is otherwise indistinguishable from a bug.
      Text(
        stringResource(R.string.settings_reminders_exact),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      TextButton(onClick = viewModel::askForExactAlarms) {
        Text(stringResource(R.string.settings_reminders_exact_fix))
      }
    }

    if (state.reminders.isEmpty()) {
      Text(stringResource(R.string.settings_reminders_none), style = MaterialTheme.typography.bodyMedium)
    }

    val now = remember(state.reminders) { System.currentTimeMillis() }
    for (reminder in state.reminders) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(reminder.text, style = MaterialTheme.typography.bodyLarge)
          Text(
            whenInWords(reminder.atMillis, now, ZoneId.systemDefault()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(onClick = { viewModel.cancelReminder(reminder.id) }) {
          Text(stringResource(R.string.settings_reminders_cancel))
        }
      }
    }
  }
}

/** Which player Yoru asks to play something. A list, so a dropdown, with the choice on show. */
@Composable
private fun ColumnScope.MusicApp(state: SettingsState, viewModel: SettingsViewModel) {
  Section(
    R.string.settings_music_heading,
    summary = state.musicApps.firstOrNull { it.packageName == state.musicApp }?.label.orEmpty(),
  ) {
    Text(
      stringResource(R.string.settings_music_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (state.musicApps.isEmpty()) {
      Text(
        stringResource(R.string.settings_music_none),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    for (app in state.musicApps) {
      ChoiceRow(
        title = app.label,
        detail = app.packageName,
        selected = state.musicApp == app.packageName,
        onPick = { viewModel.useMusicApp(app.packageName) },
      )
    }
  }
}

/** Reading the camera roll into Yoru's memory, so a photo can be found by what is in it. */
@Composable
private fun ColumnScope.Photos(state: SettingsState, viewModel: SettingsViewModel) {
  Section(
    R.string.settings_photos_heading,
    summary =
      if (state.photosIndexed > 0)
        pluralStringResource(R.plurals.settings_photos_indexed, state.photosIndexed, state.photosIndexed)
      else "",
  ) {
    Text(
      stringResource(R.string.settings_photos_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val photoPermission =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.indexPhotos(granted)
      }
    when (val indexing = state.photoIndex) {
      is IndexState.Running ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (indexing.total > 0) {
            LinearProgressIndicator(
              progress = { indexing.done.toFloat() / indexing.total },
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              if (indexing.total > 0) {
                stringResource(R.string.settings_photos_progress, indexing.done, indexing.total)
              } else stringResource(R.string.settings_photos_preparing),
              style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = viewModel::stopIndexing) {
              Text(stringResource(R.string.settings_photos_stop))
            }
          }
        }
      is IndexState.Failed ->
        Text(
          indexing.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      else -> Unit
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedButton(
        onClick = { photoPermission.launch(photoPermissionName()) },
        enabled = state.photoIndex !is IndexState.Running,
      ) {
        Text(
          stringResource(
            if (state.photosIndexed > 0) R.string.settings_photos_continue
            else R.string.settings_photos_start
          )
        )
      }
      if (state.photosIndexed > 0) {
        TextButton(onClick = viewModel::clearPhotoIndex) {
          Text(stringResource(R.string.settings_photos_clear))
        }
      }
    }
    Text(
      if (state.photosIndexed > 0) {
        pluralStringResource(R.plurals.settings_photos_indexed, state.photosIndexed, state.photosIndexed)
      } else stringResource(R.string.settings_photos_none),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * Yoru's screen access, and the one setting that decides whether it may press send.
 *
 * Read from the phone's own list on every return to the front rather than held: it is granted
 * in system settings, outside this app, so anything remembered here is stale the moment
 * somebody goes and grants it.
 */
@Composable
private fun ColumnScope.ScreenAccess(state: SettingsState, viewModel: SettingsViewModel) {
  val context = LocalContext.current
  var granted by remember { mutableStateOf(accessibilityGranted(context)) }
  val lifecycle = LocalLifecycleOwner.current
  DisposableEffect(lifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) granted = accessibilityGranted(context)
    }
    lifecycle.lifecycle.addObserver(observer)
    onDispose { lifecycle.lifecycle.removeObserver(observer) }
  }

  Section(R.string.settings_screen_heading) {
    Text(
      stringResource(R.string.settings_screen_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      stringResource(if (granted) R.string.settings_screen_on else R.string.settings_screen_off),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 8.dp),
    )
    // Said before the button rather than after it. What this grants is real, and somebody should
    // read what it is while deciding rather than while undoing it.
    Text(
      stringResource(R.string.settings_screen_warning),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = { openAccessibilitySettings(context) }) {
      Text(stringResource(R.string.settings_screen_grant))
    }

    Text(
      stringResource(R.string.settings_tap_send),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 12.dp),
    )
    for (policy in TapPolicy.entries) {
      ChoiceRow(
        title = stringResource(tapPolicyLabel(policy)),
        detail = "",
        selected = state.tapSend == policy,
        onPick = { viewModel.setTapSend(policy) },
      )
    }
    Text(
      stringResource(R.string.settings_tap_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

}

private fun tapPolicyLabel(policy: TapPolicy) =
  when (policy) {
    TapPolicy.NEVER -> R.string.settings_tap_never
    TapPolicy.WHEN_ASKED -> R.string.settings_tap_asked
    TapPolicy.ALWAYS -> R.string.settings_tap_always
  }

/**
 * Shizuku: the shell's privileges, borrowed, so the radios are really set.
 *
 * Five states and a different button for each, because from the outside they all look the same
 * - a switch that did not move - and "install it", "start it", "allow Yoru" and "allow Yoru from
 * inside Shizuku" are four different things to do. See
 * [com.lin.agent.core.privileged.shizukuState].
 */
@Composable
private fun ColumnScope.BorrowedPrivileges(viewModel: SettingsViewModel) {
  val lifecycle = LocalLifecycleOwner.current
  var state by remember { mutableStateOf(viewModel.shizukuState()) }
  DisposableEffect(lifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      // Read again on every return, because the two likeliest ways this changes - Shizuku
      // being started, and Yoru being allowed in Shizuku's own window - both happen in
      // another app while this screen is in the background.
      if (event == Lifecycle.Event.ON_RESUME) state = viewModel.shizukuState()
    }
    lifecycle.lifecycle.addObserver(observer)
    onDispose { lifecycle.lifecycle.removeObserver(observer) }
  }

  Section(R.string.settings_shell_heading) {
    Text(
      stringResource(R.string.settings_shell_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      stringResource(shellStateLabel(state)),
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(top = 8.dp),
    )
    when (state) {
      ShizukuState.READY -> Unit
      ShizukuState.NOT_INSTALLED ->
        OutlinedButton(onClick = { viewModel.openWhereToGetShizuku() }) {
          Text(stringResource(R.string.settings_shell_get))
        }
      ShizukuState.NOT_RUNNING -> {
        OutlinedButton(onClick = { viewModel.openShizuku() }) {
          Text(stringResource(R.string.settings_shell_open))
        }
        Text(
          stringResource(R.string.settings_shell_restart),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      ShizukuState.NOT_PERMITTED ->
        OutlinedButton(
          onClick = {
            viewModel.requestShizuku()
            // Not read back here: the answer arrives in Shizuku's own dialog, after this
            // returns, and the ON_RESUME above is what notices it.
          }
        ) {
          Text(stringResource(R.string.settings_shell_ask))
        }
      ShizukuState.REFUSED ->
        OutlinedButton(onClick = { viewModel.openShizuku() }) {
          Text(stringResource(R.string.settings_shell_open))
        }
    }
  }

}

private fun shellStateLabel(state: ShizukuState) =
  when (state) {
    ShizukuState.READY -> R.string.settings_shell_ready
    ShizukuState.NOT_INSTALLED -> R.string.settings_shell_missing
    ShizukuState.NOT_RUNNING -> R.string.settings_shell_stopped
    ShizukuState.NOT_PERMITTED -> R.string.settings_shell_unasked
    ShizukuState.REFUSED -> R.string.settings_shell_refused
  }

/**
 * Every tool Yoru has, with a switch for each.
 *
 * Worth having for two reasons that pull in the same direction. A tool the model should not
 * reach for is one it will reach for eventually - a 2B model offered twenty tools picks the
 * wrong one often enough to be worth a switch - and every tool in the list costs tokens in
 * every prompt, on a phone, before the first word of the answer.
 *
 * Switched off rather than removed: the tool is still listed, still described, and can be
 * switched back on. What changes is only that the model is not told it exists.
 */
@Composable
private fun ColumnScope.ToolsTab(state: SettingsState, viewModel: SettingsViewModel) {
  // Connecting something comes before tuning it, and the list of every tool comes last of all.
  // Each of these used to be somewhere else: the MCP servers were nested inside the tool list,
  // below forty switch rows, where adding a server meant scrolling past all of them to reach a
  // control nobody could see was there - reported as the feature having been removed, which is
  // what unreachable means to the person holding the phone.
  Connections(state, viewModel)

  McpServers(viewModel)

  WebSearch(state, viewModel)

  KnowledgeBase(state, viewModel)

  // Closed. Forty-odd switch rows is the longest thing on this screen, it is the last thing
  // anybody needs, and how many are on is the only part of it worth seeing at a glance.
  Section(
    R.string.settings_tools_heading,
    summary =
      stringResource(
        R.string.settings_tools_count,
        state.toolListing.size - state.disabledTools.size,
        state.toolListing.size,
      ),
  ) {
    Text(
      stringResource(R.string.settings_tools_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    for (tool in state.toolListing) {
      val on = tool.name !in state.disabledTools
      val from = tool.fromServer
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clickable { viewModel.setToolEnabled(tool.name, !on) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(tool.name, style = MaterialTheme.typography.bodyLarge)
          Text(
            // Said on the row rather than left to the prefix in the name: a tool that goes over
            // the network to somebody else's server is a different thing from one that runs on
            // the phone, and the person switching it should be able to see which it is.
            if (from.isEmpty()) tool.description
            else stringResource(R.string.settings_tools_remote, from, tool.description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = on, onCheckedChange = { viewModel.setToolEnabled(tool.name, it) })
      }
    }
  }
}

/**
 * Where Yoru searches.
 *
 * Nothing by default, and the search tool says so plainly rather than guessing: a search
 * sends what somebody asked to a third party, and which third party is a choice they make
 * once rather than one this app makes for them.
 *
 * Two providers, neither of them scraped. Fetching a search engine's HTML and pulling the
 * results out was tried first and both of the obvious endpoints answered a plain request
 * with a block page - a feature that works until it quietly does not, for reasons nobody
 * holding the phone could diagnose.
 */
@Composable
private fun ColumnScope.WebSearch(state: SettingsState, viewModel: SettingsViewModel) {
  Section(R.string.settings_search_heading) {
    Text(
      stringResource(R.string.settings_search_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    for (provider in SearchProvider.entries) {
      ChoiceRow(
        title = stringResource(searchProviderLabel(provider)),
        detail = stringResource(searchProviderDetail(provider)),
        selected = state.searchProvider == provider,
        onPick = { viewModel.setSearchProvider(provider) },
      )
    }

    when (state.searchProvider) {
      // None of these needs anything filled in.
      SearchProvider.NONE,
      SearchProvider.WIKIPEDIA,
      SearchProvider.DUCKDUCKGO -> Unit
      SearchProvider.FIRECRAWL -> {
        OutlinedTextField(
          value = state.firecrawlKey,
          onValueChange = viewModel::onFirecrawlKeyChanged,
          label = { Text(stringResource(R.string.settings_search_firecrawl_key)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        // Empty means the hosted service. Self-hosted Firecrawl is the reason this field
        // exists: the same people who run their own model server run their own scraper.
        OutlinedTextField(
          value = state.firecrawlUrl,
          onValueChange = viewModel::onFirecrawlUrlChanged,
          label = { Text(stringResource(R.string.settings_search_firecrawl_url)) },
          placeholder = { Text("https://api.firecrawl.dev") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      SearchProvider.TAVILY ->
        OutlinedTextField(
          value = state.tavilyKey,
          onValueChange = viewModel::onTavilyKeyChanged,
          label = { Text(stringResource(R.string.settings_search_tavily_key)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      SearchProvider.SEARXNG -> {
        OutlinedTextField(
          value = state.searchUrl,
          onValueChange = viewModel::onSearchUrlChanged,
          label = { Text(stringResource(R.string.settings_search_url)) },
          placeholder = { Text("https://searx.example.com") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        // The misconfiguration everybody hits, said before they hit it: SearXNG serves JSON
        // only when it is switched on, and otherwise answers 403 or an HTML page.
        Text(
          stringResource(R.string.settings_search_searxng_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      SearchProvider.BRAVE ->
        OutlinedTextField(
          value = state.searchKey,
          onValueChange = viewModel::onSearchKeyChanged,
          label = { Text(stringResource(R.string.settings_search_key)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
    }

    Row(
      modifier = Modifier.fillMaxWidth().clickable { viewModel.setWebImages(!state.webImages) }.padding(vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(stringResource(R.string.settings_web_images), style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(R.string.settings_web_images_detail),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = state.webImages, onCheckedChange = viewModel::setWebImages)
    }

    Text(
      stringResource(R.string.settings_search_fallback_note),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // One real search, and what it actually got. Four different faults all read as "I
    // couldn't find anything" in the conversation; a status and a count tell them apart.
    TextButton(onClick = viewModel::trySearch, enabled = !state.searchTrying) {
      Text(
        stringResource(
          if (state.searchTrying) R.string.settings_search_trying else R.string.settings_search_try
        )
      )
    }
    if (state.searchTrial.isNotEmpty()) {
      Text(
        state.searchTrial,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

  Section(R.string.settings_kitesurf_heading, summary = onOff(com.lin.agent.core.web.Kitesurf.configured(state.cloudflareAccount, state.cloudflareToken))) {
    Text(
      stringResource(R.string.settings_kitesurf_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
      value = state.cloudflareAccount,
      onValueChange = viewModel::onCloudflareAccountChanged,
      label = { Text(stringResource(R.string.settings_kitesurf_account)) },
      singleLine = true,
      isError = state.cloudflareAccount.isNotBlank() && !com.lin.agent.core.web.Kitesurf.validAccount(state.cloudflareAccount),
      supportingText = {
        if (state.cloudflareAccount.isNotBlank() && !com.lin.agent.core.web.Kitesurf.validAccount(state.cloudflareAccount)) {
          Text(stringResource(R.string.settings_kitesurf_account_bad))
        }
      },
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = state.cloudflareToken,
      onValueChange = viewModel::onCloudflareTokenChanged,
      label = { Text(stringResource(R.string.settings_kitesurf_token)) },
      singleLine = true,
      visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
      modifier = Modifier.fillMaxWidth(),
    )
    TextButton(onClick = viewModel::tryKitesurf, enabled = !state.kitesurfTrying) {
      Text(stringResource(if (state.kitesurfTrying) R.string.settings_search_trying else R.string.settings_kitesurf_try))
    }
    if (state.kitesurfTrial.isNotEmpty()) {
      Text(
        state.kitesurfTrial,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

}

private fun searchProviderLabel(provider: SearchProvider) =
  when (provider) {
    SearchProvider.NONE -> R.string.settings_search_none
    SearchProvider.WIKIPEDIA -> R.string.settings_search_wikipedia
    SearchProvider.DUCKDUCKGO -> R.string.settings_search_duckduckgo
    SearchProvider.FIRECRAWL -> R.string.settings_search_firecrawl
    SearchProvider.TAVILY -> R.string.settings_search_tavily
    SearchProvider.SEARXNG -> R.string.settings_search_searxng
    SearchProvider.BRAVE -> R.string.settings_search_brave
  }

private fun searchProviderDetail(provider: SearchProvider) =
  when (provider) {
    SearchProvider.NONE -> R.string.settings_search_none_detail
    SearchProvider.WIKIPEDIA -> R.string.settings_search_wikipedia_detail
    SearchProvider.DUCKDUCKGO -> R.string.settings_search_duckduckgo_detail
    SearchProvider.FIRECRAWL -> R.string.settings_search_firecrawl_detail
    SearchProvider.TAVILY -> R.string.settings_search_tavily_detail
    SearchProvider.SEARXNG -> R.string.settings_search_searxng_detail
    SearchProvider.BRAVE -> R.string.settings_search_brave_detail
  }

/**
 * The MCP servers the user has added, and what each is doing.
 *
 * A server is a URL the model's tool calls are sent to, so the screen says that plainly. The
 * tools it provides appear in the list above with the server's name on them, and can be
 * switched off one at a time like any other.
 *
 * Status is shown per server rather than as one line, because the useful case is the mixed
 * one: a remote server working while a laptop at home is asleep. One being unreachable does
 * not cost the others their tools.
 */
/**
 * Hindsight, with a door of its own.
 *
 * Underneath, each bank is an MCP server like any other, and one could be added through the
 * section below by typing the address and the headers. They are here as well because a memory
 * bank is not a tool somebody adds once and forgets: it is where Yoru's memory lives, it sits
 * with Memory in this tab because that is where a person goes looking for it, and finding it
 * otherwise meant knowing that a memory bank is an MCP server - an implementation detail
 * nobody holding the phone should have to know.
 *
 * Several of them now, rather than one. A bank is recognised by the name it is stored under
 * (see [com.lin.agent.core.memory.Banks]), so this box and the MCP list below are two views of
 * the same stored entries and cannot disagree. The bare name "Hindsight", from when there
 * could only be one, still counts as a bank - the entry already on the phone must not quietly
 * disappear from the screen that manages it.
 */
@Composable
private fun ColumnScope.Hindsight(viewModel: SettingsViewModel) {
  val servers by viewModel.mcpStatus.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val banks = servers.filter { Banks.isBank(it.server.name) }
  var label by rememberSaveable { mutableStateOf("") }
  var url by rememberSaveable { mutableStateOf("") }
  var header by rememberSaveable { mutableStateOf("") }

  Section(
    R.string.settings_hindsight,
    summary = banks.joinToString(", ") { Banks.labelOf(it.server.name).ifEmpty { it.server.url } },
  ) {
    Text(
      stringResource(R.string.settings_hindsight_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    for (bank in banks) {
      val name = bank.server.name
      LinCard(Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            Banks.labelOf(name).ifEmpty { stringResource(R.string.settings_bank_unnamed) },
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            bank.server.url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            when {
              bank.checking -> stringResource(R.string.settings_mcp_checking)
              bank.trouble.isNotEmpty() -> bank.trouble
              else ->
                pluralStringResource(R.plurals.settings_mcp_tools, bank.toolCount, bank.toolCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = viewModel::refreshMcp) {
              Text(stringResource(R.string.settings_mcp_refresh))
            }
            TextButton(onClick = { viewModel.removeMcpServer(bank.server.url) }) {
              Text(stringResource(R.string.settings_mcp_remove))
            }
          }
          // The copy is offered per bank rather than once, because "already copied" is
          // counted per bank: a memory that has gone to his own bank has not gone to a
          // shared one.
          TextButton(
            onClick = { viewModel.copyMemoriesInto(name) },
            enabled = state.copying.isEmpty() && bank.toolCount > 0,
          ) {
            Text(
              if (state.copying == name) stringResource(R.string.settings_bank_copying)
              else stringResource(R.string.settings_bank_copy)
            )
          }
          Text(
            stringResource(R.string.settings_bank_copy_keeps),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (state.copyResult.isNotEmpty()) {
      Text(state.copyResult, style = MaterialTheme.typography.bodySmall)
    }

    OutlinedTextField(
      value = label,
      onValueChange = { label = it },
      label = { Text(stringResource(R.string.settings_bank_label)) },
      supportingText = { Text(stringResource(R.string.settings_bank_label_detail)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = url,
      onValueChange = { url = it },
      label = { Text(stringResource(R.string.settings_hindsight_url)) },
      placeholder = { Text("https://…/mcp/<bank>/") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = header,
      onValueChange = { header = it },
      label = { Text(stringResource(R.string.settings_mcp_header)) },
      supportingText = { Text(stringResource(R.string.settings_mcp_header_detail)) },
      singleLine = false,
      minLines = 2,
      modifier = Modifier.fillMaxWidth(),
    )
    Button(
      onClick = {
        viewModel.addBank(label, url, header)
        label = ""
        url = ""
        header = ""
      },
      shape = RoundedCornerShape(20.dp),
      enabled = url.isNotBlank(),
    ) {
      Text(stringResource(R.string.settings_bank_add))
    }
    Text(
      stringResource(R.string.settings_hindsight_not_yet),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun ColumnScope.McpServers(viewModel: SettingsViewModel) {
  val servers by viewModel.mcpStatus.collectAsStateWithLifecycle()
  var adding by rememberSaveable { mutableStateOf(false) }
  var name by rememberSaveable { mutableStateOf("") }
  var url by rememberSaveable { mutableStateOf("") }
  var header by rememberSaveable { mutableStateOf("") }

  Section(R.string.settings_mcp_heading) {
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

    if (servers.isEmpty()) {
      Text(
        stringResource(R.string.settings_mcp_none),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 4.dp),
      )
    }

    for (each in servers) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(each.server.name, style = MaterialTheme.typography.bodyLarge)
          Text(
            each.server.url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            when {
              each.checking -> stringResource(R.string.settings_mcp_checking)
              each.trouble.isNotEmpty() -> each.trouble
              else ->
                pluralStringResource(R.plurals.settings_mcp_tools, each.toolCount, each.toolCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color =
              if (each.trouble.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.error,
          )
          TextButton(onClick = { viewModel.removeMcpServer(each.server.url) }) {
            Text(stringResource(R.string.settings_mcp_remove))
          }
        }
      }
    }

    if (adding) {
      // Presets, because the hard part of adding a server is knowing the exact address, and
      // getting it wrong looks identical to the server being down. Home Assistant is the one
      // worth shipping: its own documentation sends people to /mcp_server/sse, which is the
      // older transport Yoru does not speak - Yoru POSTs JSON-RPC, which is /api/mcp. Somebody
      // following those docs would have got a server that never answers and no way to tell why.
      Text(
        stringResource(R.string.settings_mcp_preset),
        style = MaterialTheme.typography.labelLarge,
      )
      @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
      androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (preset in mcpPresets) {
          val presetName = stringResource(preset.name)
          androidx.compose.material3.AssistChip(
            onClick = {
              name = presetName
              url = preset.url
              header = preset.header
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
        onValueChange = { url = it },
        label = { Text(stringResource(R.string.settings_mcp_url)) },
        placeholder = { Text("https://example.com/mcp") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(R.string.settings_mcp_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = header,
        onValueChange = { header = it },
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
        Button(
          onClick = {
            viewModel.addMcpServer(name, url, header)
            name = ""
            url = ""
            header = ""
            adding = false
          },
          enabled = url.isNotBlank(),
        ) {
          Text(stringResource(R.string.settings_mcp_save))
        }
        TextButton(onClick = { adding = false }) { Text(stringResource(R.string.settings_mcp_cancel)) }
      }
    } else {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { adding = true }) {
          Text(stringResource(R.string.settings_mcp_add))
        }
        if (servers.isNotEmpty()) {
          TextButton(onClick = { viewModel.refreshMcp() }) {
            Text(stringResource(R.string.settings_mcp_refresh))
          }
        }
      }
    }
  }

}

/** What Yoru keeps: memories, documents, the training copies, and a way out of all of it. */
@Composable
private fun ColumnScope.DataTab(
  state: SettingsState,
  viewModel: SettingsViewModel,
  onOpenMemory: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenTraining: () -> Unit,
  onOpenBackup: () -> Unit,
) {
  // Memory first, because it is what the tab is for, and then the things that are kept
  // elsewhere. The four buttons at the bottom of this card used to be inside Memory: a backup
  // is not a memory, the training copies are not memories, and filing them in there meant the
  // tab's own name was the one place you would not look for them.
  Memory(state, viewModel, onOpenMemory)

  NotesSection(state, viewModel)

  Hindsight(viewModel)

  // Three buttons, so no chevron: hiding three buttons behind one is the shape this screen
  // had too much of.
  Section(R.string.settings_keeps_heading, collapsible = false) {
    Text(
      stringResource(R.string.settings_keeps_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = onOpenDocuments, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.documents_title))
    }
    OutlinedButton(onClick = onOpenTraining, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.training_title))
    }
    OutlinedButton(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.backup_title))
    }
  }

  Section(
    R.string.settings_timing,
    collapsible = false,
    checked = state.showTiming,
    onCheckedChange = viewModel::setShowTiming,
  ) {
    Text(
      stringResource(R.string.settings_timing_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  AboutSection(viewModel)
}

/** What Yoru remembers: whether it learns from finished conversations, and the list itself. */
@Composable
private fun ColumnScope.Memory(
  state: SettingsState,
  viewModel: SettingsViewModel,
  onOpenMemory: () -> Unit,
) {
  Section(R.string.settings_memory_heading, collapsible = false) {
    LinCard(Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            stringResource(R.string.settings_digest),
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            stringResource(R.string.settings_digest_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.digestConversations,
          onCheckedChange = viewModel::setDigestConversations,
        )
      }
    }

    OutlinedButton(
      onClick = onOpenMemory,
      modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
      Text(stringResource(R.string.settings_open_memory))
    }
  }
}

/** Version, who made Yoru, and a copy of the debug info for when something needs reporting. */
@Composable
internal fun ColumnScope.AboutSection(viewModel: SettingsViewModel) {
  val context = LocalContext.current
  val version = remember {
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
  }
  val copied = stringResource(R.string.about_copied)
  Section(R.string.about_heading) {
    Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyLarge)
    Text(
      stringResource(R.string.about_made_by),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(
        onClick = {
          val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
          clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Yoru debug info", viewModel.debugInfo()))
          android.widget.Toast.makeText(context, copied, android.widget.Toast.LENGTH_SHORT).show()
        }
      ) {
        Text(stringResource(R.string.about_copy_debug))
      }
      TextButton(
        onClick = {
          runCatching {
            context.startActivity(
              android.content.Intent(android.content.Intent.ACTION_VIEW, "https://github.com/AstridC42/Lin".toUri())
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
          }
        }
      ) {
        Text(stringResource(R.string.about_source))
      }
    }
    Text(
      stringResource(R.string.about_debug_note),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * The notes folder: where Yoru reads and writes the user's Markdown notes, usually a folder inside
 * their Obsidian vault. Chosen with Android's own folder picker, so Yoru gets that folder and
 * nothing else on the phone.
 */
@Composable
internal fun ColumnScope.NotesSection(state: SettingsState, viewModel: SettingsViewModel) {
  LaunchedEffect(state.notesFolder) { viewModel.refreshNotes() }
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      uri?.let(viewModel::chooseNotesFolder)
    }
  Section(R.string.notes_heading, summary = notesSummary(state)) {
    Text(
      stringResource(R.string.notes_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (state.notesFolder.isNotBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(state.notesLabel, style = MaterialTheme.typography.bodyLarge)
          Text(
            when {
              !state.notesAccess -> stringResource(R.string.notes_access_lost)
              state.notesCount == null -> stringResource(R.string.notes_counting)
              else -> pluralStringResource(R.plurals.notes_count, state.notesCount, state.notesCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color =
              if (state.notesAccess) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
          )
        }
      }
    }
    if (state.notesMessage.isNotEmpty()) {
      Text(state.notesMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button(onClick = { picker.launch(com.lin.agent.notes.NotesFolder.pickerStart()) }) {
        Text(stringResource(if (state.notesFolder.isBlank()) R.string.notes_choose else R.string.notes_change))
      }
      if (state.notesFolder.isNotBlank()) {
        TextButton(onClick = viewModel::removeNotesFolder) { Text(stringResource(R.string.settings_standing_remove)) }
      }
    }
    if (state.notesFolder.isNotBlank()) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { viewModel.setNotesToSelf(!state.notesToSelf) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.notes_to_self), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.notes_to_self_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = state.notesToSelf, onCheckedChange = viewModel::setNotesToSelf)
      }
    }
    Text(
      stringResource(R.string.notes_tip),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * The server's model list, and the choice of one.
 *
 * Every state says what to do next rather than only what happened, because this screen is where
 * somebody finds out their phone cannot reach their server and there is no logcat on a phone. The
 * messages come from the client, which is where the status code and the exception are, and are
 * written as sentences for that reason.
 */
@Composable
private fun ServerModels(
  state: ServerModelsState,
  picked: String,
  typed: Boolean,
  onCheck: () -> Unit,
  onPick: (String) -> Unit,
  onType: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(onClick = onCheck, enabled = state !is ServerModelsState.Checking) {
        Text(
          stringResource(
            if (state is ServerModelsState.Unknown) R.string.settings_server_check
            else R.string.settings_server_recheck
          )
        )
      }
      if (state is ServerModelsState.Found && state.models.isNotEmpty()) {
        Text(
          stringResource(R.string.settings_server_found, state.models.size),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    when (state) {
      ServerModelsState.Unknown ->
        Text(
          stringResource(R.string.settings_server_unknown),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      ServerModelsState.Checking ->
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Text(
            stringResource(R.string.settings_server_checking),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      is ServerModelsState.Failed -> {
        Text(
          state.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
        // Not every server lists its models, and that is a configuration rather than a fault -
        // Unsloth's own documentation says to type the id in when a server does not expose
        // /models. Without this the whole feature is a dead end behind a list that was only
        // ever a convenience.
        TypedModel(picked = picked, typed = typed, onType = onType)
      }
      is ServerModelsState.Found ->
        if (state.models.isEmpty()) {
          Text(
            stringResource(R.string.settings_server_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          // A name that is no longer on the server is said out loud rather than silently
          // unselected: the setting is still there, and the user is the one who decides what
          // replaces it.
          if (picked.isNotEmpty() && state.models.none { it.name == picked }) {
            Text(
              stringResource(R.string.settings_server_missing_pick, picked),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          LinCard(Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
              for (model in state.models) {
                ServerModelRow(
                  model = model,
                  selected = model.name == picked,
                  onPick = { onPick(model.name) },
                )
              }
            }
          }
        }
    }
  }
}

@Composable
private fun ServerModelRow(model: ServerModel, selected: Boolean, onPick: () -> Unit) =
  ChoiceRow(title = model.name, detail = describe(model), selected = selected, onPick = onPick)

/**
 * One group of settings, in a card with its name above it.
 *
 * The One UI shape, and it is worth saying why it is worth the trouble. A settings tab is a
 * list of unrelated decisions, and as one flat column the only thing separating "which model
 * answers" from "what Yoru may do to the phone" is a slightly larger line of text. Grouping
 * them into cards makes the boundary a thing you can see without reading, which is what lets
 * somebody find a setting by scrolling rather than by reading every line.
 *
 * The heading sits outside the card rather than inside it, which is the detail that makes
 * this read as One UI rather than as a list of boxes: the label belongs to the group, and a
 * label inside the box looks like the first row of it.
 */
@Composable
private fun ColumnScope.Section(
  @StringRes title: Int,
  open: Boolean = false,
  collapsible: Boolean = true,
  /**
   * One line of where this stands, under the title.
   *
   * Shown while the section is closed, and always on a section that does not collapse - there
   * it is the only place it could go, and "answered on this phone" under the heading is worth
   * more than the two rows below it saying the same thing by which one is ticked.
   */
  summary: String = "",
  /**
   * A switch on the header, for a section that is a feature with an off.
   *
   * Null for a section that is not one - a list of models is not a thing you switch off. Where
   * there is one, it belongs here rather than as the first row inside, because turning a
   * feature off is the commonest reason to go looking for it and opening the section to reach
   * its only control is a step that buys nothing. The switch takes its own taps, so hitting it
   * does not also expand the section.
   */
  checked: Boolean? = null,
  onCheckedChange: (Boolean) -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  // Saved per section, so turning the phone or unfolding it keeps what was open.
  var expanded by rememberSaveable { mutableStateOf(open || !collapsible) }
  val turn by androidx.compose.animation.core.animateFloatAsState(
    if (expanded) 180f else 0f,
    label = "chevron",
  )
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .then(if (collapsible) Modifier.clickable { expanded = !expanded } else Modifier)
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = if (expanded) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
          if (summary.isNotEmpty() && (!expanded || !collapsible)) {
            Text(
              summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
          }
        }
        if (checked != null) {
          Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
        if (collapsible) {
          Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = turn },
          )
        }
      }
      androidx.compose.animation.AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          content = content,
        )
      }
    }
  }
}

/**
 * A choice among a few options that shows only the current one until tapped: the label, what
 * is chosen, and a chevron. Long lists of radio rows are what made this screen feel heavy.
 */
@Composable
private fun CollapsedPicker(
  label: String,
  current: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  val turn by androidx.compose.animation.core.animateFloatAsState(
    if (expanded) 180f else 0f,
    label = "chevron",
  )
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(current, style = MaterialTheme.typography.bodyLarge)
        }
        Icon(
          Icons.Filled.KeyboardArrowDown,
          contentDescription = null,
          modifier = Modifier.graphicsLayer { rotationZ = turn },
        )
      }
      androidx.compose.animation.AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.padding(start = 4.dp, end = 8.dp, bottom = 8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          content = content,
        )
      }
    }
  }
}

/**
 * The questions that make Yoru somebody's assistant rather than anybody's.
 *
 * A free-text box labelled "system prompt" would be cheaper to build and worse in every other
 * way: most people would leave it empty, and the rest would write something that fights the
 * half of the prompt describing what Yoru can actually do. A short questionnaire asks only
 * what the app genuinely cannot work out, and composes the rest.
 *
 * What is shown at the bottom is the real text, not a summary of it. Somebody handing an
 * assistant standing instructions about themselves should be able to read exactly what it
 * was told - and a preview that paraphrased would be the one part of this screen that could
 * quietly lie.
 */
@Composable
private fun ColumnScope.PersonaTab(state: SettingsState, viewModel: SettingsViewModel) {
  Section(
    R.string.settings_style,
    collapsible = false,
    checked = state.writeLikeMe,
    onCheckedChange = viewModel::setWriteLikeMe,
  ) {
    Text(
      stringResource(R.string.settings_style_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }

  Section(R.string.settings_persona_heading, collapsible = false) {
    Text(
      stringResource(R.string.settings_persona_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      stringResource(
        R.string.settings_persona_progress,
        answeredCount(state.persona),
        Answers.entries.size,
      ),
      style = MaterialTheme.typography.bodyMedium,
    )
  }

  for (question in Answers.entries) {
    // Each question closed, with its own answer on the header. Eleven open cards was the worst
    // of this screen: somebody who wanted to change the name Yoru calls them had to scroll past
    // ten expanded questions to find it, and could not see any of their answers on the way. Now
    // the tab reads as the eleven answers, and the one being changed is the one that opens.
    Section(questionLabel(question), summary = answerSummary(question, state.persona)) {
      questionHint(question)?.let {
        Text(
          stringResource(it),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      val answered = state.persona[question.id].orEmpty()
      when (question.kind) {
        Answers.Kind.TEXT ->
          OutlinedTextField(
            value = answered.firstOrNull().orEmpty(),
            onValueChange = { viewModel.setPersonaAnswer(question.id, listOf(it)) },
            singleLine = question != Answers.ABOUT,
            modifier = Modifier.fillMaxWidth(),
          )
        Answers.Kind.ONE_OF ->
          for (option in question.options) {
            ChoiceRow(
              title = stringResource(optionLabel(question, option)),
              detail = "",
              selected = option in answered,
              // Picking the chosen one again clears it, because every question here is
              // optional and a radio group with no way back would make that untrue.
              onPick = {
                viewModel.setPersonaAnswer(
                  question.id,
                  if (option in answered) emptyList() else listOf(option),
                )
              },
            )
          }
        Answers.Kind.ANY_OF ->
          for (option in question.options) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    viewModel.setPersonaAnswer(
                      question.id,
                      if (option in answered) answered - option else answered + option,
                    )
                  }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Checkbox(
                checked = option in answered,
                onCheckedChange = { on ->
                  viewModel.setPersonaAnswer(
                    question.id,
                    if (on) answered + option else answered - option,
                  )
                },
              )
              Text(
                stringResource(optionLabel(question, option)),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
              )
            }
          }
      }
    }
  }

  Section(R.string.settings_persona_preview_heading) {
    // Deliberately the prompt Yoru will really be given, not the answers on this screen. Until
    // somebody answers a question of their own that is the shipped set, and a preview that went
    // blank while Yoru carried on being personal would be a screen lying about the app.
    val shipped = usingDefaultPersona(state.persona)
    val composed = personaPrompt(personaOrDefault(state.persona))
    if (shipped) {
      Text(
        stringResource(R.string.settings_persona_preview_shipped),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      composed.ifBlank { stringResource(R.string.settings_persona_preview_empty) },
      style = MaterialTheme.typography.bodyMedium,
      color =
        if (composed.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurface,
    )
    Text(
      stringResource(R.string.settings_persona_preview_note),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!shipped) {
      TextButton(onClick = { viewModel.clearPersona() }) {
        Text(stringResource(R.string.settings_persona_clear))
      }
    }
  }
}

/**
 * Things Yoru does on a schedule without being asked.
 *
 * The feature that makes "assistant" mean something other than "chat window": a question
 * somebody asks every morning is a question they should have to ask once.
 *
 * Shown here rather than under Tools because it is not a capability - it is a standing
 * instruction about what Yoru should do with the capabilities it has, which is the same kind
 * of thing as the rest of this tab.
 */
@Composable
private fun ColumnScope.Routines(state: SettingsState, viewModel: SettingsViewModel) {
  var adding by rememberSaveable { mutableStateOf(false) }
  var ask by rememberSaveable { mutableStateOf("") }
  var hour by rememberSaveable { mutableStateOf("8") }
  var minute by rememberSaveable { mutableStateOf("00") }
  var days by rememberSaveable { mutableStateOf(setOf<Int>()) }
  var trigger by rememberSaveable { mutableStateOf(Trigger.TIME) }
  var device by rememberSaveable { mutableStateOf("") }
  var speak by rememberSaveable { mutableStateOf(false) }
  var onlyIfNeeded by rememberSaveable { mutableStateOf(false) }
  val context = LocalContext.current
  var nearby by remember {
    mutableStateOf(
      context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    )
  }
  val askNearby =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> nearby = granted }
  // Routines added by voice while this screen was closed.
  LaunchedEffect(Unit) { viewModel.reloadStanding() }

  // The only section on its tab, so collapsing it would hide the tab's entire contents behind
  // a chevron and leave an empty screen above it.
  Section(R.string.settings_standing_heading, collapsible = false, summary = pluralStringResource(R.plurals.summary_routines, state.standing.size, state.standing.size)) {
    Text(
      stringResource(R.string.settings_standing_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (state.standing.isEmpty() && !adding) {
      Text(stringResource(R.string.settings_standing_none), style = MaterialTheme.typography.bodyMedium)
      // The one almost everybody wants, without having to word it. Composing a good morning
      // brief from a blank text box is a small piece of writing, and a blank box is where
      // most people decide they will set this up later.
      // Read here rather than in the click: a composable reads resources, a lambda does not,
      // and LocalContext.getString misses a configuration change.
      val briefAsk = stringResource(R.string.routine_brief_ask)
      OutlinedButton(
        onClick = {
          viewModel.saveStanding(
            StandingTask(
              id = java.util.UUID.randomUUID().toString(),
              ask = briefAsk,
              hour = 7,
              minute = 30,
              trigger = Trigger.TIME,
              onlyIfNeeded = true,
            )
          )
        }
      ) {
        Text(stringResource(R.string.routine_brief_add))
      }
    }

    for (task in state.standing) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(task.ask, style = MaterialTheme.typography.bodyLarge)
              Text(
                whenLine(task) +
                  (if (task.speak) " · " + stringResource(R.string.routine_speaks) else "") +
                  (if (task.onlyIfNeeded) " · " + stringResource(R.string.routine_quiet) else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(checked = task.enabled, onCheckedChange = { viewModel.setStandingEnabled(task.id, it) })
          }
          Row {
            TextButton(onClick = { viewModel.runStanding(task.id) }) { Text(stringResource(R.string.routine_try)) }
            TextButton(onClick = { viewModel.removeStanding(task.id) }) {
              Text(stringResource(R.string.settings_standing_remove))
            }
          }
        }
      }
    }

    if (adding) {
      OutlinedTextField(
        value = ask,
        onValueChange = { ask = it },
        label = { Text(stringResource(R.string.settings_standing_ask)) },
        placeholder = { Text(stringResource(R.string.routine_ask_hint)) },
        supportingText = { Text(stringResource(R.string.routine_ask_help)) },
        modifier = Modifier.fillMaxWidth(),
      )
      Text(stringResource(R.string.routine_when), style = MaterialTheme.typography.labelLarge)
      @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
      androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (each in Trigger.entries) {
          FilterChip(selected = trigger == each, onClick = { trigger = each }, label = { Text(stringResource(triggerLabel(each))) })
        }
      }
      when (trigger) {
        Trigger.TIME ->
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = hour,
              onValueChange = { hour = it.filter(Char::isDigit).take(2) },
              label = { Text(stringResource(R.string.settings_standing_hour)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = minute,
              onValueChange = { minute = it.filter(Char::isDigit).take(2) },
              label = { Text(stringResource(R.string.settings_standing_minute)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }
        Trigger.CHARGING ->
          Text(
            stringResource(R.string.routine_charging_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        Trigger.BLUETOOTH_CONNECTED, Trigger.BLUETOOTH_DISCONNECTED -> {
          if (!nearby) {
            Text(
              stringResource(R.string.routine_nearby_needed),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { askNearby.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
              Text(stringResource(R.string.routine_nearby_allow))
            }
          }
          OutlinedTextField(
            value = device,
            onValueChange = { device = it },
            label = { Text(stringResource(R.string.routine_device)) },
            placeholder = { Text(stringResource(R.string.routine_device_any)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (nearby) {
            val paired = remember(nearby) { viewModel.pairedDevices() }
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              for (name in paired) {
                FilterChip(selected = device == name, onClick = { device = name }, label = { Text(name) })
              }
            }
          }
        }
      }
      Text(
        stringResource(R.string.settings_standing_days),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        for (day in 1..7) {
          FilterChip(
            selected = day in days,
            onClick = { days = if (day in days) days - day else days + day },
            label = { Text(dayInitial(day)) },
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { speak = !speak }) {
        Text(stringResource(R.string.routine_speak), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = speak, onCheckedChange = { speak = it })
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onlyIfNeeded = !onlyIfNeeded },
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.routine_only_if_needed), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.routine_only_if_needed_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = onlyIfNeeded, onCheckedChange = { onlyIfNeeded = it })
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          enabled = ask.isNotBlank(),
          onClick = {
            viewModel.saveStanding(
              StandingTask(
                id = java.util.UUID.randomUUID().toString(),
                ask = ask.trim(),
                hour = hour.toIntOrNull()?.coerceIn(0, 23) ?: 8,
                minute = minute.toIntOrNull()?.coerceIn(0, 59) ?: 0,
                days = days,
                trigger = trigger,
                device = if (trigger == Trigger.BLUETOOTH_CONNECTED || trigger == Trigger.BLUETOOTH_DISCONNECTED) device.trim() else "",
                speak = speak,
                onlyIfNeeded = onlyIfNeeded,
              )
            )
            ask = ""
            days = emptySet()
            device = ""
            speak = false
            onlyIfNeeded = false
            trigger = Trigger.TIME
            adding = false
          },
        ) {
          Text(stringResource(R.string.settings_standing_save))
        }
        TextButton(onClick = { adding = false }) {
          Text(stringResource(R.string.settings_standing_cancel))
        }
      }
    } else {
      OutlinedButton(onClick = { adding = true }) {
        Text(stringResource(R.string.settings_standing_add))
      }
    }
    Text(
      stringResource(R.string.routine_by_voice),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

private fun triggerLabel(trigger: Trigger) =
  when (trigger) {
    Trigger.TIME -> R.string.routine_trigger_time
    Trigger.CHARGING -> R.string.routine_trigger_charging
    Trigger.BLUETOOTH_CONNECTED -> R.string.routine_trigger_bt_on
    Trigger.BLUETOOTH_DISCONNECTED -> R.string.routine_trigger_bt_off
  }

/** When a routine runs, in words: the trigger, then the days. */
@Composable
private fun whenLine(task: StandingTask): String {
  val device = task.device.ifBlank { stringResource(R.string.routine_device_any_short) }
  val start =
    when (task.trigger) {
      Trigger.TIME -> clockTime(task)
      Trigger.CHARGING -> stringResource(R.string.routine_trigger_charging)
      Trigger.BLUETOOTH_CONNECTED -> stringResource(R.string.routine_when_bt_on, device)
      Trigger.BLUETOOTH_DISCONNECTED -> stringResource(R.string.routine_when_bt_off, device)
    }
  return start + " · " + whichDays(task)
}

/** Monday first, matching the day numbers the tasks use. */
@Composable
private fun whichDays(task: StandingTask): String {
  val days = dayNumbers(task)
  return if (days.isEmpty()) stringResource(R.string.settings_standing_everyday)
  else days.joinToString(" ") { dayInitial(it) }
}

private fun dayInitial(day: Int): String =
  java.time.DayOfWeek.of(day.coerceIn(1, 7))
    .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())

private fun questionLabel(question: Answers) =
  when (question) {
    Answers.NAME -> R.string.persona_q_name
    Answers.TONE -> R.string.persona_q_tone
    Answers.LENGTH -> R.string.persona_q_length
    Answers.LANGUAGE -> R.string.persona_q_language
    Answers.PLACE -> R.string.persona_q_place
    Answers.UNITS -> R.string.persona_q_units
    Answers.USES -> R.string.persona_q_uses
    Answers.ASK_FIRST -> R.string.persona_q_ask_first
    Answers.UNSURE -> R.string.persona_q_unsure
    Answers.BIG -> R.string.persona_q_big
    Answers.ABOUT -> R.string.persona_q_about
  }

/**
 * What this question is answered with, in a line for the closed header.
 *
 * Empty for an unanswered one, which the header then simply leaves out - "not answered" on ten
 * rows would be ten rows of noise, and the count of answered questions is already said above.
 *
 * The option labels are looked up through [optionLabel], so an answer stored by an older
 * version whose option no longer exists is skipped rather than crashing the screen on it.
 */
@Composable
private fun answerSummary(question: Answers, persona: Persona): String {
  val answered = persona[question.id].orEmpty().filter { it.isNotBlank() }
  if (answered.isEmpty()) return ""
  if (question.kind == Answers.Kind.TEXT) return answered.first()
  val labels = mutableListOf<String>()
  for (option in answered) {
    if (option in question.options) labels.add(stringResource(optionLabel(question, option)))
  }
  return labels.joinToString(", ")
}

private fun questionHint(question: Answers): Int? =
  when (question) {
    Answers.NAME -> R.string.persona_q_name_hint
    Answers.LANGUAGE -> R.string.persona_q_language_hint
    Answers.PLACE -> R.string.persona_q_place_hint
    Answers.ASK_FIRST -> R.string.persona_q_ask_first_hint
    Answers.ABOUT -> R.string.persona_q_about_hint
    else -> null
  }

/**
 * The label for one option.
 *
 * An exhaustive `when` over the pair rather than a built resource name, so an option added
 * in core without a label here is a compile error instead of a blank row on the screen.
 */
private fun optionLabel(question: Answers, option: String): Int =
  when (question to option) {
    Answers.TONE to "plain" -> R.string.persona_o_tone_plain
    Answers.TONE to "warm" -> R.string.persona_o_tone_warm
    Answers.TONE to "precise" -> R.string.persona_o_tone_precise
    Answers.TONE to "playful" -> R.string.persona_o_tone_playful
    Answers.LENGTH to "short" -> R.string.persona_o_length_short
    Answers.LENGTH to "medium" -> R.string.persona_o_length_medium
    Answers.LENGTH to "full" -> R.string.persona_o_length_full
    Answers.UNITS to "metric" -> R.string.persona_o_units_metric
    Answers.UNITS to "imperial" -> R.string.persona_o_units_imperial
    Answers.USES to "messages" -> R.string.persona_o_uses_messages
    Answers.USES to "calendar" -> R.string.persona_o_uses_calendar
    Answers.USES to "music" -> R.string.persona_o_uses_music
    Answers.USES to "lookups" -> R.string.persona_o_uses_lookups
    Answers.USES to "memory" -> R.string.persona_o_uses_memory
    Answers.USES to "phone" -> R.string.persona_o_uses_phone
    Answers.USES to "writing" -> R.string.persona_o_uses_writing
    Answers.ASK_FIRST to "send" -> R.string.persona_o_ask_first_send
    Answers.ASK_FIRST to "call" -> R.string.persona_o_ask_first_call
    Answers.ASK_FIRST to "settings" -> R.string.persona_o_ask_first_settings
    Answers.ASK_FIRST to "play" -> R.string.persona_o_ask_first_play
    Answers.ASK_FIRST to "open" -> R.string.persona_o_ask_first_open
    Answers.UNSURE to "say_so" -> R.string.persona_o_unsure_say_so
    Answers.UNSURE to "look_it_up" -> R.string.persona_o_unsure_look_it_up
    Answers.BIG to "here" -> R.string.persona_o_big_here
    Answers.BIG to "delegate" -> R.string.persona_o_big_delegate
    else -> error("no label for ${question.id}=$option")
  }

/** One pickable row: a radio button, a name, and a line about what picking it means. */
@Composable
private fun ChoiceRow(title: String, detail: String, selected: Boolean, onPick: () -> Unit) {
  Row(
    // The whole row, not just the button: a radio button is a small target on a phone, and these
    // lists are read with a thumb.
    modifier = Modifier.fillMaxWidth().clickable(onClick = onPick).padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onPick)
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 6.dp, end = 8.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      if (detail.isNotEmpty()) {
        Text(
          detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/**
 * The line under a server model's name: size, parameter count, quantisation.
 *
 * Assembled from whatever the server actually reported rather than from a format string with
 * placeholders, because any of the three can be missing - an older server does not send the
 * details block - and "20.0 GB · ·" is worse than "20.0 GB".
 */
private fun describe(model: ServerModel): String =
  listOf(
      if (model.sizeBytes > 0) "%.1f GB".format(model.sizeBytes / 1_000_000_000.0) else "",
      model.parameterSize,
      model.quantization,
    )
    .filter { it.isNotEmpty() }
    .joinToString(" · ")

/**
 * The photo permission this Android version actually uses.
 *
 * Three of them across the versions this app supports, and asking for the wrong one is denied
 * silently rather than with an error - which looks exactly like the user refusing.
 */
private fun photoPermissionName(): String =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    android.Manifest.permission.READ_MEDIA_IMAGES
  } else {
    @Suppress("DEPRECATION") android.Manifest.permission.READ_EXTERNAL_STORAGE
  }

/** One reasoning level, with what it costs underneath its name. */
@Composable
private fun ReasoningChoice(
  level: Reasoning,
  @StringRes label: Int,
  @StringRes detail: Int,
  selected: Reasoning,
  onPick: (Reasoning) -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .selectable(selected = selected == level, onClick = { onPick(level) })
        .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected == level, onClick = { onPick(level) })
    Column(modifier = Modifier.weight(1f)) {
      Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
      Text(
        stringResource(detail),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** The name shown on a chip. Not localised: these are product names. */
private fun serverKindLabel(kind: ServerKind): String =
  when (kind) {
    ServerKind.OLLAMA -> "Ollama"
    ServerKind.VLLM -> "vLLM"
    ServerKind.UNSLOTH -> "Unsloth"
  }

/** What to type for this kind, which is the whole reason the kinds are listed separately. */
@StringRes
private fun serverKindDetail(kind: ServerKind): Int =
  when (kind) {
    ServerKind.OLLAMA -> R.string.settings_server_kind_ollama
    ServerKind.VLLM -> R.string.settings_server_kind_vllm
    ServerKind.UNSLOTH -> R.string.settings_server_kind_unsloth
  }

private fun serverKindPlaceholder(kind: ServerKind): String =
  when (kind) {
    ServerKind.OLLAMA -> "http://192.168.1.50:11434"
    ServerKind.VLLM -> "http://192.168.1.50:8000"
    ServerKind.UNSLOTH -> "http://192.168.1.50:8080"
  }

/**
 * Typing the model's name instead of picking it.
 *
 * Shown when the list could not be had. The name is taken on trust, which is the point: the
 * server has said nothing about what it holds, so the only authority left is the person who set
 * it up. It is remembered as typed, which is what stops the app falling back to the phone every
 * time the list fails again.
 */
@Composable
private fun TypedModel(picked: String, typed: Boolean, onType: (String) -> Unit) {
  var draft by rememberSaveable(picked) { mutableStateOf(picked) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      stringResource(R.string.settings_server_type_detail),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
      value = draft,
      onValueChange = { draft = it },
      label = { Text(stringResource(R.string.settings_server_type_label)) },
      placeholder = { Text("unsloth/gemma-4-27b") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(onClick = { onType(draft) }, enabled = draft.isNotBlank()) {
        Text(stringResource(R.string.settings_server_type_use))
      }
      if (typed && picked.isNotBlank()) {
        Text(
          stringResource(R.string.settings_server_type_using, picked),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.CenterVertically),
        )
      }
    }
  }
}

private fun dialPolicyLabel(policy: DialPolicy): Int =
  when (policy) {
    DialPolicy.NEVER -> R.string.settings_dial_never
    DialPolicy.IN_THE_CAR -> R.string.settings_dial_in_the_car
    DialPolicy.ALWAYS -> R.string.settings_dial_always
  }

private fun dialPolicyDetail(policy: DialPolicy): Int =
  when (policy) {
    DialPolicy.NEVER -> R.string.settings_dial_never_detail
    DialPolicy.IN_THE_CAR -> R.string.settings_dial_in_the_car_detail
    DialPolicy.ALWAYS -> R.string.settings_dial_always_detail
  }

private fun speakWhenLabel(speak: SpeakWhen): Int =
  when (speak) {
    SpeakWhen.NEVER -> R.string.settings_speak_never
    SpeakWhen.WHEN_SPOKEN_TO -> R.string.settings_speak_spoken_to
    SpeakWhen.ALWAYS -> R.string.settings_speak_always
  }

private fun speakWhenDetail(speak: SpeakWhen): Int =
  when (speak) {
    SpeakWhen.NEVER -> R.string.settings_speak_never_detail
    SpeakWhen.WHEN_SPOKEN_TO -> R.string.settings_speak_spoken_to_detail
    SpeakWhen.ALWAYS -> R.string.settings_speak_always_detail
  }

/**
 * Opens the phone's own text-to-speech settings, where voices and engines are installed.
 *
 * Tried in order and caught rather than resolved first, like the assistant screens: package
 * visibility can hide a screen from resolveActivity that opens perfectly well.
 */
private fun openVoiceSettings(context: android.content.Context) {
  val screens =
    listOf("com.android.settings.TTS_SETTINGS", "android.settings.ACCESSIBILITY_SETTINGS")
  for (action in screens) {
    val opened =
      runCatching {
          context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
          true
        }
        .getOrDefault(false)
    if (opened) return
  }
}

/**
 * Yoru's own voice and hearing: on or off, which voice and which hearing, each downloaded from
 * here. Until they are, the phone's own text-to-speech and recognition are used.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OwnVoiceCard(state: SettingsState, viewModel: SettingsViewModel) {
  val sample = stringResource(R.string.own_voice_sample)
  LinCard(Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.own_voice_title), style = MaterialTheme.typography.bodyLarge)
          Text(
            stringResource(R.string.own_voice_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(checked = state.ownVoice, onCheckedChange = viewModel::setOwnVoice)
      }
      if (!state.ownVoice) return@Column

      val voiceName = com.lin.agent.core.models.ModelCatalog.voices.firstOrNull { it.name == state.linVoice }?.name ?: state.linVoice
      val speaker =
        if (state.linVoice == com.lin.agent.core.models.ModelCatalog.KOKORO.name)
          " · " + com.lin.agent.core.voice.LinVoices.speakerLabel(state.kokoroSpeaker)
        else ""
      CollapsedPicker(stringResource(R.string.own_voice_voice), voiceName + speaker) {
      for (model in com.lin.agent.core.models.ModelCatalog.voices) {
        val detail = if (model == com.lin.agent.core.models.ModelCatalog.KOKORO) R.string.own_voice_kokoro else R.string.own_voice_piper
        OwnModelRow(state, model, detail, selected = state.linVoice == model.name, onSelect = { viewModel.setLinVoice(model.name) },
          onDownload = { viewModel.download(model) }, onTry = { viewModel.tryOwnVoice(model, sample) })
      }
      val kokoro = state.models.firstOrNull { it.model == com.lin.agent.core.models.ModelCatalog.KOKORO }
      if (state.linVoice == com.lin.agent.core.models.ModelCatalog.KOKORO.name && kokoro?.present == true) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 48.dp, bottom = 4.dp)) {
          for (id in com.lin.agent.core.voice.LinVoices.KOKORO_SPEAKERS) {
            FilterChip(
              selected = state.kokoroSpeaker == id,
              onClick = {
                viewModel.setKokoroSpeaker(id)
                viewModel.tryOwnVoice(com.lin.agent.core.models.ModelCatalog.KOKORO, sample)
              },
              label = { Text(com.lin.agent.core.voice.LinVoices.speakerLabel(id)) },
            )
          }
        }
      }
      }

      val hearingName = com.lin.agent.core.models.ModelCatalog.hearings.firstOrNull { it.name == state.linHearing }?.name ?: state.linHearing
      CollapsedPicker(stringResource(R.string.own_voice_hearing), hearingName) {
      for (model in com.lin.agent.core.models.ModelCatalog.hearings) {
        val detail = if (model == com.lin.agent.core.models.ModelCatalog.WHISPER_BASE) R.string.own_voice_whisper else R.string.own_voice_moonshine
        OwnModelRow(state, model, detail, selected = state.linHearing == model.name, onSelect = { viewModel.setLinHearing(model.name) },
          onDownload = { viewModel.downloadHearing(model) }, onTry = null)
      }
      }
    }
  }
}

/** One voice or hearing model: choose it, download it, and (for a voice) hear it. */
@Composable
private fun OwnModelRow(
  state: SettingsState,
  model: com.lin.agent.core.models.CatalogModel,
  detail: Int,
  selected: Boolean,
  onSelect: () -> Unit,
  onDownload: () -> Unit,
  onTry: (() -> Unit)?,
) {
  val line = state.models.firstOrNull { it.model == model }
  val megabytes = model.build.sizeBytes / 1_000_000
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onSelect)
    Column(modifier = Modifier.weight(1f)) {
      Text(model.name, style = MaterialTheme.typography.bodyMedium)
      Text(
        stringResource(detail, megabytes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    when {
      line?.present == true -> if (onTry != null) TextButton(onClick = onTry) { Text(stringResource(R.string.own_voice_try)) }
      line?.download is com.lin.agent.core.models.DownloadState.Running ->
        Text("${(line.download as com.lin.agent.core.models.DownloadState.Running).percent}%", style = MaterialTheme.typography.labelMedium)
      line?.download is com.lin.agent.core.models.DownloadState.Waiting -> Text("…", style = MaterialTheme.typography.labelMedium)
      else -> TextButton(onClick = onDownload) { Text(stringResource(R.string.own_voice_download)) }
    }
  }
}

// One-line summaries for closed sections: where each one stands, so the screen can be read
// without opening anything.

@Composable
private fun onOff(on: Boolean): String = stringResource(if (on) R.string.summary_on else R.string.summary_off)

@Composable
private fun modelsSummary(state: SettingsState): String {
  val downloaded = state.models.count { it.present && it.model.role == ModelRole.CHAT }
  return if (state.chatModel.isNotBlank()) stringResource(R.string.summary_models_chosen, state.chatModel, downloaded)
  else stringResource(R.string.summary_models_none)
}

@Composable
private fun reasoningSummary(state: SettingsState): String =
  state.reasoning.name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun serverSummary(state: SettingsState): String =
  if (state.ollamaUrl.isBlank()) stringResource(R.string.summary_server_none)
  else
    com.lin.agent.core.diag.describeServerAddress(state.ollamaUrl) +
      " · " + state.serverModel.ifBlank { stringResource(R.string.summary_server_no_model) }

@Composable
private fun voiceSummary(state: SettingsState): String =
  if (state.ownVoice) stringResource(R.string.summary_voice_own, state.linVoice) else stringResource(R.string.summary_voice_phone)

@Composable
private fun notesSummary(state: SettingsState): String =
  when {
    state.notesFolder.isBlank() -> stringResource(R.string.summary_notes_none)
    !state.notesAccess -> stringResource(R.string.notes_access_lost)
    state.notesCount != null -> state.notesLabel + " · " + pluralStringResource(R.plurals.notes_count, state.notesCount, state.notesCount)
    else -> state.notesLabel
  }
