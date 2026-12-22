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

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lin.agent.R
import com.lin.agent.core.fold.listPaneWidth
import com.lin.agent.core.fold.splitAcrossTheCrease
import com.lin.agent.core.history.SavedChat
import com.lin.agent.core.history.channelName
import com.lin.agent.core.history.channelsOf
import com.lin.agent.core.history.chatsIn
import com.lin.agent.core.history.When
import com.lin.agent.core.history.searchChats
import com.lin.agent.core.history.shortModelName
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import com.lin.agent.core.layout.dialState
import com.lin.agent.core.layout.AppLayout
import com.lin.agent.core.history.whenHeading
import com.lin.agent.core.media.PhotoLibrary
import com.lin.agent.core.text.Step
import com.lin.agent.core.text.domainOf
import com.lin.agent.core.text.greetingFor
import com.lin.agent.core.text.splitSources
import com.lin.agent.core.text.stepsSummary
import com.lin.agent.core.voice.Launch
import com.lin.agent.engine.Message
import kotlinx.coroutines.launch

/**
 * The conversation, full screen.
 *
 * The look is the one chosen in October 2026 out of four drawn side by side: cards on a dark
 * ground, with everything Yoru did shown as a thing you can act on rather than as grey text.
 * What survived the redesign unchanged is the rule the whole app is built on - every screen
 * says what is actually true. Which model answered is in the header, a tool that only opened
 * something says so on the card, and a message Yoru wrote is marked NOT SENT YET until the
 * person sends it.
 *
 * The chrome is all that is here. Everything below it is [ConversationBody], shared with the
 * panel Yoru wears when it is summoned - see [AssistPanel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
  launch: Launch = Launch.NORMAL,
  /** Words already said - what followed "Hey Yoru". Asked instead of opening the microphone. */
  spoken: String = "",
  /** Which summon this is, so it is acted on once. See [com.lin.agent.core.voice.Summon]. */
  token: String = "",
  onOpenSettings: () -> Unit = {},
  onGetModel: () -> Unit = {},
  /** The task list. Reached from the drawer, where the conversations are. */
  onOpenTasks: () -> Unit = {},
  viewModel: ConversationViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val chats by viewModel.chats.collectAsStateWithLifecycle()
  val channel by viewModel.channel.collectAsStateWithLifecycle()
  val notes by viewModel.channelNotes.collectAsStateWithLifecycle()
  val tasks by viewModel.openTasks.collectAsStateWithLifecycle()
  val drawer = rememberDrawerState(DrawerValue.Closed)
  val drawerScope = rememberCoroutineScope()
  val posture by rememberPosture()
  val hinge by rememberHingeLeftDp()

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    // Unfolded, or on any screen wide enough, the list of conversations stays beside the
    // conversation - the layout Gmail, Messages and every list-and-detail app use on a Fold.
    // On a phone it lives in a drawer. See listPaneWidth.
    val listWidth = listPaneWidth(maxWidth.value.toInt(), posture, hinge)
    if (listWidth != null) {
      Row(modifier = Modifier.fillMaxSize()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.width(listWidth.dp).fillMaxHeight(),
        ) {
          HistoryList(
            chats = chats,
            currentId = viewModel.currentChatId,
            currentChannel = channel,
            notes = notes,
            openTasks = tasks,
            onNewIn = viewModel::openChannel,
            onOpen = viewModel::openChat,
            onDelete = viewModel::deleteChat,
            onMove = viewModel::moveChat,
            onRename = viewModel::renameChannel,
            onNote = viewModel::setChannelNote,
            onTasks = onOpenTasks,
            onSettings = onOpenSettings,
          )
        }
        VerticalDivider()
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          ConversationFrame(state, launch, spoken, token, onOpenSettings, onGetModel, viewModel, onMenu = null)
        }
      }
    } else {
      // Past conversations in a drawer from the left, where Gemini, ChatGPT and Claude all keep
      // them. Before this a conversation was gone the moment another began.
      ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
          HistoryDrawer(
            chats = chats,
            currentId = viewModel.currentChatId,
            currentChannel = channel,
            notes = notes,
            openTasks = tasks,
            onNewIn = { name ->
              viewModel.openChannel(name)
              drawerScope.launch { drawer.close() }
            },
            onOpen = { id ->
              viewModel.openChat(id)
              drawerScope.launch { drawer.close() }
            },
            onDelete = viewModel::deleteChat,
            onMove = viewModel::moveChat,
            onRename = viewModel::renameChannel,
            onNote = viewModel::setChannelNote,
            onTasks = {
              drawerScope.launch { drawer.close() }
              onOpenTasks()
            },
            onSettings = {
              drawerScope.launch { drawer.close() }
              onOpenSettings()
            },
          )
        },
      ) {
        ConversationFrame(
          state, launch, spoken, token, onOpenSettings, onGetModel, viewModel,
          onMenu = { drawerScope.launch { drawer.open() } },
        )
      }
    }
  }
}

/** The conversation with its header: the same in a drawer layout and beside the list. */
@Composable
private fun ConversationFrame(
  state: ConversationState,
  launch: Launch,
  spoken: String,
  token: String,
  onOpenSettings: () -> Unit,
  onGetModel: () -> Unit,
  viewModel: ConversationViewModel,
  onMenu: (() -> Unit)?,
) {
  val channel by viewModel.channel.collectAsStateWithLifecycle()
  var switching by rememberSaveable { mutableStateOf(false) }
  if (switching) {
    AnswerSwitcher(viewModel = viewModel, onDismiss = { switching = false }, onSettings = { switching = false; onOpenSettings() })
  }
  val layout by viewModel.layout.collectAsStateWithLifecycle()
  val instrument = layout == AppLayout.INSTRUMENT
  val started = state.messages.isNotEmpty() || state.streaming.isNotEmpty()
  Scaffold(
    topBar = {
      Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
      Row(
        // statusBarsPadding on the column, because this replaced a TopAppBar: that applied the
        // inset itself, and a plain Row in the same slot draws under the clock.
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        // The menu only when the list is in a drawer; beside the conversation it is already open.
        if (onMenu != null) {
          IconButton(onClick = onMenu) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_history))
          }
        } else {
          Spacer(modifier = Modifier.width(12.dp))
        }
        // Which channel what you type is going to be filed in, where the app's own name would
        // be: the name is decoration and the channel is not. Tapping it opens the drawer, which
        // is where a channel is left or another one entered.
        if (channel.isNotEmpty()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              // fill = false, so a long name gives way to the buttons at the other end of the
              // bar instead of pushing them off it, and ellipsizes rather than taking its half.
              Modifier.weight(1f, fill = false)
                .clip(RoundedCornerShape(50))
                .then(if (onMenu != null) Modifier.clickable(onClick = onMenu) else Modifier)
                .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.List,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              channel,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (instrument && started) {
          // Over a transcript, the dial in small: what Yoru is doing, at a glance, in a word.
          Spacer(modifier = Modifier.weight(1f))
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Dial(state = dialOf(state), size = 52.dp)
            Text(
              stateWord(dialOf(state)),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.weight(1f))
        } else {
          // Two names in one bar is one too many, so the channel replaces it where there is one.
          if (channel.isEmpty()) {
            Text(
              stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Spacer(modifier = Modifier.weight(1f))
        }
        // Only once there is something to end. On an empty conversation it would do nothing
        // visible, which reads as a broken button.
        if (state.messages.isNotEmpty()) {
          IconButton(onClick = viewModel::startNewConversation) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.new_conversation))
          }
        }
        IconButton(onClick = onOpenSettings) {
          Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.open_settings))
        }
      }
      // Where the answers come from, under the header. On the instrument's home it is under the
      // dial instead, where there is room to say it.
      if (!instrument || started) {
        StatusLine(state, onClick = { switching = true }, modifier = Modifier.padding(horizontal = 20.dp))
      }
      }
    },
    modifier = Modifier.imePadding(),
  ) { padding ->
    // Flex mode, on the one device this app was written for. Half open with the fold across
    // the middle, the top half is upright and the bottom half is flat on the table - so the
    // conversation goes above the crease and everything you touch goes below it, rather than
    // a reply being read around a corner. Every other posture, including every phone that
    // does not fold, is the ordinary single column.
    val posture by rememberPosture()
    val split = splitAcrossTheCrease(posture)

    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      ConversationBody(
        launch = launch,
        spoken = spoken,
        token = token,
        // Fills what the screen has, which is the difference between this frame and the panel.
        fillHeight = true,
        // In Flex mode the conversation is given exactly the top half, so the composer lands
        // on the flat part under your hands.
        halfHeight = split,
        onGetModel = onGetModel,
        viewModel = viewModel,
        onSwitch = { switching = true },
      )
    }
  }
}

/**
 * Yoru as a panel over whatever you were doing, which is what being summoned should look like.
 *
 * The full screen is the wrong shape for a ten-second question: it replaces what somebody was
 * reading, and coming back out of it is a second deliberate act. This sits at the bottom of the
 * screen over a dimmed view of where they already were, so answering a question costs them
 * nothing but the answer.
 *
 * Three decisions worth stating, because each had an obvious wrong version:
 *
 * The cap is on the panel rather than on the conversation inside it, so the conversation
 * shrinks to make room for anything else that has to be shown instead of pushing the composer
 * off the bottom of the screen. The cap is a fraction of the window rather than a number of
 * dp, so it is a panel on a phone and still a panel on a Fold's inner screen. And what is
 * above the panel dismisses it, as a sibling of the panel rather than a scrim drawn under it -
 * a full-size scrim would rely on the panel swallowing every touch that lands on it, which it
 * is under no obligation to do.
 */
@Composable
fun AssistPanel(
  launch: Launch = Launch.ASSIST,
  spoken: String = "",
  token: String = "",
  /** Opened to be typed at - the home screen bar - so the cursor starts in the box. */
  typing: Boolean = false,
  onClose: () -> Unit = {},
  /** Opens the full app, for the one thing the panel cannot do: downloading a model. */
  onGetModel: () -> Unit = {},
  viewModel: ConversationViewModel = hiltViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val panelMaxHeight = maxHeight * 0.6f

    Column(modifier = Modifier.fillMaxSize()) {
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .clickable(
              // No ripple and no sound: this is a way out, not a button. A ripple spreading
              // across somebody's home screen would be nonsense.
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onClose,
            )
      )

      Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth().heightIn(max = panelMaxHeight),
      ) {
        // One bottom inset rather than two. The keyboard's inset and the navigation bar's
        // overlap, so padding for both in turn leaves a bar-sized gap above an open keyboard.
        Column(
          modifier =
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        ) {
          // The handle says "this is a sheet, it goes away" before anybody reads a word.
          Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Box(
              modifier =
                Modifier.size(width = 36.dp, height = 4.dp)
                  .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (state.listening) {
              Box(
                modifier =
                  Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape)
              )
              Text(
                stringResource(R.string.listening),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
              )
            } else {
              Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
              state.backendId.ifEmpty { stringResource(R.string.no_model) },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RoundIconButton(onClick = onClose, description = stringResource(R.string.close_panel), small = true) {
              Icon(Icons.Filled.Close, contentDescription = null)
            }
          }

          ConversationBody(
            launch = launch,
            spoken = spoken,
            token = token,
            typeFirst = typing,
            // Takes what is left of the panel rather than all of it, so a one-line answer is
            // a one-line panel.
            fillHeight = false,
            onGetModel = onGetModel,
            viewModel = viewModel,
          )
        }
      }
    }
  }
}

/**
 * The conversation itself, and the composer: everything that is the same in both frames.
 *
 * [fillHeight] is the one difference between them. Full screen, the conversation takes the
 * space that is left so the composer sits at the bottom of the screen. In the panel it takes
 * only as much as it needs, so a one-line answer is a one-line panel and anything else that
 * has to be shown squeezes the conversation rather than pushing the composer off the bottom.
 */
@Composable
private fun ColumnScope.ConversationBody(
  launch: Launch,
  spoken: String,
  token: String,
  fillHeight: Boolean,
  /** The cursor starts in the box, because what opened this was somebody tapping a text box. */
  typeFirst: Boolean = false,
  /** Flex mode: the conversation takes the top half and nothing spans the crease. */
  halfHeight: Boolean = false,
  onGetModel: () -> Unit,
  viewModel: ConversationViewModel,
  /** Opens the choice between the server and this phone; the panel has no such choice. */
  onSwitch: () -> Unit = {},
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  var draft by rememberSaveable { mutableStateOf("") }
  val context = LocalContext.current
  // The dial only where there is room for it: the panel over another app keeps the compact look.
  val layout by viewModel.layout.collectAsStateWithLifecycle()
  val instrument = layout == AppLayout.INSTRUMENT && fillHeight
  // In the instrument layout the text box is summoned rather than always there.
  var typing by rememberSaveable { mutableStateOf(false) }
  val micPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) viewModel.startListening()
    }
  val toggleMic: () -> Unit = {
    if (state.listening) viewModel.stopListening() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
  }
  val barPhotoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let {
        viewModel.attach(it, asPicture = true, context = context)
        typing = true
      }
    }

  // "The conversation is over" is what being backgrounded looks like, and onCleared does not
  // run for that - so the digest is triggered from the lifecycle rather than from teardown.
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) viewModel.onStopped()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Once per summon. The deciding is in the view model rather than here, because "once" has to
  // survive this composition being thrown away and rebuilt - which on a foldable happens every
  // time the device is opened, and used to ask a wake-word question a second time.
  LaunchedEffect(token, launch, spoken) {
    viewModel.onSummoned(
      token = token,
      spoken = spoken,
      launch = launch,
      microphoneGranted =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED,
    )
  }
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()

  // Follow the reply as it arrives, and the new message when one is sent.
  val lastIndex = state.messages.size
  LaunchedEffect(lastIndex, state.streaming) {
    if (lastIndex > 0 || state.streaming.isNotEmpty()) {
      listState.animateScrollToItem(maxOf(0, lastIndex))
    }
  }

  // Said once, above the conversation, when what is answering is not what was asked for -
  // the server was chosen and could not be reached. Staying quiet would mean a reply from a
  // model on the phone while the user believed they were talking to the one on the server.
  if (state.notice.isNotEmpty()) {
    Text(
      state.notice,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    )
  }

  // The answer this turn's steps belong to goes after them, not before - the work is how the
  // answer was reached, which is the order every polished assistant shows it in. Until this,
  // a finished answer joined the message list and its steps rendered under the whole list,
  // so a search's tool cards sat below the reply they produced.
  val answerAfterSteps =
    !state.inProgress && state.toolRuns.isNotEmpty() &&
      state.messages.lastOrNull()?.role == Message.Role.ASSISTANT
  val shown = if (answerAfterSteps) state.messages.dropLast(1) else state.messages
  val haptics = LocalHapticFeedback.current
  val clipboard = LocalClipboardManager.current
  val actionContext = LocalContext.current
  val lastAnswer = state.messages.indexOfLast { it.role == Message.Role.ASSISTANT }
  val actionsFor: (Int, Message) -> AnswerActions? = { index, message ->
    if (message.role != Message.Role.ASSISTANT || state.inProgress) null
    else
      AnswerActions(
        onCopy = {
          clipboard.setText(AnnotatedString(splitSources(message.text).body))
          haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        },
        onSpeak = { viewModel.readAloud(splitSources(message.text).body) },
        onShare = {
          val send =
            android.content.Intent(android.content.Intent.ACTION_SEND)
              .setType("text/plain")
              .putExtra(android.content.Intent.EXTRA_TEXT, message.text)
          actionContext.startActivity(android.content.Intent.createChooser(send, null))
        },
        // Only the latest answer can be asked again: retrying an older one would rewrite
        // history the later turns were built on.
        onRetry = if (index == lastAnswer) ({ viewModel.retry() }) else null,
      )
  }

  Box(
    modifier =
      (if (halfHeight) Modifier.fillMaxHeight(0.5f) else Modifier.weight(1f, fill = fillHeight))
        .fillMaxWidth(),
    propagateMinConstraints = true,
  ) {
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // The first thing anybody sees, and until this redesign it was a title bar and a text
    // box. Only when there is genuinely nothing: a half-finished turn is not an empty screen.
    if (state.messages.isEmpty() && state.streaming.isEmpty() && state.missingModel == null) {
      item {
        if (instrument) {
          InstrumentHome(
            state = state,
            onTalk = toggleMic,
            onStop = { if (state.inProgress) viewModel.stop() else viewModel.stopSpeaking() },
            onPick = { viewModel.send(it) },
            onSwitch = onSwitch,
            modifier = Modifier.fillParentMaxHeight(),
          )
        } else {
          NothingYet(
            greeting = greetingFor(java.time.LocalTime.now().hour, state.name),
            onPick = { viewModel.send(it) },
          )
        }
      }
    }

    itemsIndexed(shown) { index, message -> Said(message, actionsFor(index, message), plate = instrument) }

    // Before the answer, collapsed, and visibly not the answer. Thinking contradicts itself
    // and abandons approaches on the way to being right, so it is offered rather than shown.
    if (state.thinking.isNotEmpty()) {
      item { Thinking(state.thinking, inProgress = state.inProgress) }
    }

    // What Yoru did, in one line, before the answer. See Steps.
    if (state.toolRuns.isNotEmpty()) {
      item { if (instrument) StepsRail(state.toolRuns) else Steps(state.toolRuns) }
    }

    // Between sending and the first word there is nothing to look at, and a screen that does not
    // move reads as a screen that did not hear you. Dots straight away; a word of reassurance
    // when it is taking long, which a cold server often does.
    if (
      state.inProgress &&
        state.streaming.isEmpty() &&
        state.thinking.isEmpty() &&
        state.toolRuns.none { it.state == ToolState.RUNNING }
    ) {
      item(key = "working") { Working(state.preparing, state.loadingModel) }
    }

    if (state.streaming.isNotEmpty()) {
      item { Said(Message(Message.Role.ASSISTANT, state.streaming), plate = instrument) }
    }
    if (answerAfterSteps) {
      item { Said(state.messages.last(), actionsFor(state.messages.lastIndex, state.messages.last()), plate = instrument) }
    }

    // Who answered, and - when it was asked for - how long it took. One line, because they
    // answer the same question: why did this reply arrive the way it did.
    //
    // The label is always on. The three are not interchangeable: an instant answer never
    // consulted a model and cannot be wrong in the ways a model is, and an answer from the
    // phone when the server was chosen is the most useful thing anybody can know about why
    // this one reads differently from the last.
    val answerer = state.answerer
    if (!state.inProgress && answerer != null) {
      item(key = "answered-by") {
        val timing = if (state.showTiming && !state.timing.isEmpty) com.lin.agent.core.diag.describeTiming(state.timing) else ""
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(start = 32.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Text(
              stringResource(
                when (answerer) {
                  com.lin.agent.core.route.Answerer.COMMANDS -> R.string.answered_instantly
                  com.lin.agent.core.route.Answerer.PHONE -> R.string.answered_on_phone
                  com.lin.agent.core.route.Answerer.SERVER -> R.string.answered_on_server
                }
              ),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
          if (timing.isNotEmpty()) {
            Text(timing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    // The pictures themselves, not a description of them. A model that cannot see an image
    // has nothing true to say about it, so the screen shows and the model stays quiet.
    if (state.shows.isNotEmpty()) {
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        ) {
          items(state.shows) { uri -> Thumbnail(uri) }
        }
      }
    }

    // One button for a grant a tool just failed without. A tool has no window and so cannot
    // ask for anything itself; left to say "it is in settings", the sentence reaches the
    // person through a 2B model and arrives as a guess. See ConversationState.needsPermission.
    if (state.needsPermission.isNotEmpty()) {
      item {
        val asking =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Cleared whichever way it was answered. A refusal that left the card up would
            // put the same button in front of somebody who has just said no.
            viewModel.permissionAnswered()
          }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              stringResource(R.string.permission_location_why),
              style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(onClick = { asking.launch(state.needsPermission) }) {
                Text(stringResource(R.string.permission_allow))
              }
              TextButton(onClick = { viewModel.permissionAnswered() }) {
                Text(stringResource(R.string.permission_not_now))
              }
            }
          }
        }
      }
    }

    if (state.error.isNotEmpty()) {
      item {
        ErrorCard(
          message = state.error,
          // A failed turn leaves the person's own message last; that is the case Try again fits.
          canRetry = state.messages.lastOrNull()?.role == Message.Role.USER && !state.inProgress,
          onRetry = viewModel::retry,
          onSettings = onGetModel,
          onDismiss = viewModel::dismissError,
        )
      }
    }
  }

  // Back to the latest, when scrolled away from it - the button every chat app has, because
  // a long answer streaming in below the fold is otherwise invisible.
  if (listState.canScrollForward && (state.messages.isNotEmpty() || state.streaming.isNotEmpty())) {
    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
      SmallFloatingActionButton(
        onClick = { scope.launch { listState.animateScrollToItem(maxOf(0, listState.layoutInfo.totalItemsCount - 1)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(bottom = 8.dp),
      ) {
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.to_latest))
      }
    }
  }
  }

  // The reply, in full, with the button that sends it. The model wrote these words; the
  // person sends them - and a notification reply has no composer and no undo, so the exact
  // text is shown rather than summarised.
  val staged by viewModel.stagedReply.collectAsStateWithLifecycle()
  staged?.let { reply ->
    val replyContext = LocalContext.current
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StateChip(
            text = stringResource(R.string.reply_not_sent),
            background = MaterialTheme.colorScheme.secondary,
            foreground = MaterialTheme.colorScheme.onSecondary,
          )
          Text(
            stringResource(R.string.reply_to, reply.to, reply.app),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(reply.text, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = { viewModel.sendStagedReply(replyContext) },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text(stringResource(R.string.reply_send))
          }
          TextButton(onClick = viewModel::discardStagedReply, shape = RoundedCornerShape(20.dp)) {
            Text(stringResource(R.string.reply_discard))
          }
        }
      }
    }
  }

  // The same shape again, for a tool on a server somebody added. The model wrote the arguments;
  // the person sends them. Every argument is shown in full and none is summarised: the card is
  // worth having only if what goes out is what was read.
  val pending by viewModel.pendingCall.collectAsStateWithLifecycle()
  pending?.let { call ->
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StateChip(
            text = stringResource(R.string.mcp_call_waiting),
            background = MaterialTheme.colorScheme.secondary,
            foreground = MaterialTheme.colorScheme.onSecondary,
          )
          Text(
            stringResource(R.string.mcp_call_on, call.server),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          stringResource(R.string.mcp_call_why, call.why),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        call.arguments.forEach { (name, value) ->
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              name,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(value, style = MaterialTheme.typography.bodyLarge)
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = viewModel::sendPendingCall,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text(stringResource(R.string.mcp_call_send))
          }
          TextButton(onClick = viewModel::discardPendingCall, shape = RoundedCornerShape(20.dp)) {
            Text(stringResource(R.string.mcp_call_discard))
          }
        }
      }
    }
  }

  val missing = state.missingModel
  if (missing != null) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.no_model_title), style = MaterialTheme.typography.titleMedium)
        Text(
          stringResource(
            R.string.no_model_body,
            missing.name,
            "%.1f".format(missing.build.sizeBytes / 1_000_000_000.0),
          ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onGetModel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
          Text(stringResource(R.string.no_model_action))
        }
      }
    }
    // Nothing below this is any use without a model, and a text box that cannot be answered
    // is worse than no text box.
    return
  }

  // What is going with the next message, and a way to change your mind before it goes.
  if (state.attached.isNotEmpty()) {
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
      items(state.attached) { item ->
        AssistChip(
          onClick = { viewModel.detach(item) },
          label = { Text(item.name, maxLines = 1) },
          trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.attach_remove)) },
        )
      }
    }
  }

  // In Flex mode the controls sit at the bottom of the flat half rather than immediately
  // under the crease, which is where a hand resting on the table reaches.
  if (halfHeight) Spacer(modifier = Modifier.weight(1f))

  if (instrument && !typing) {
    InstrumentBar(
      state = state,
      homeEmpty = state.messages.isEmpty() && state.streaming.isEmpty(),
      onType = { typing = true },
      onTalk = toggleMic,
      onStop = { if (state.inProgress) viewModel.stop() else viewModel.stopSpeaking() },
      onPhoto = {
        barPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
    )
  } else {
    Composer(
      draft = draft,
      onDraft = { draft = it },
      state = state,
      viewModel = viewModel,
      onSent = {
        draft = ""
        if (instrument) typing = false
      },
      brassMic = !instrument,
      focusOnStart = instrument || typeFirst,
      // Back to the bar when the box is left empty: it was only ever summoned to type in.
      onBlur = {
        if (instrument && draft.isBlank() && state.attached.isEmpty()) typing = false
      },
    )
  }
}

/**
 * The empty conversation.
 *
 * Four things Yoru can actually do, which is the point: a suggestion that produces "I cannot do
 * that" would be worse than a blank screen. Tapping one sends it as if it had been typed, so
 * nothing here is a special path that could work when the real one does not.
 */
@Composable
private fun NothingYet(greeting: String, onPick: (String) -> Unit) {
  var arrived by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { arrived = true }
  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      greeting,
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    // Each card carries an icon in its own colour, as Gemini's and ChatGPT's do: the picture is
    // read before the words, so the four are told apart at a glance.
    val suggestions =
      listOf(
        R.string.empty_today to rememberVectorPainter(Icons.Filled.DateRange),
        R.string.empty_music to rememberVectorPainter(Icons.Filled.PlayArrow),
        R.string.empty_flashlight to painterResource(R.drawable.ic_flashlight),
        R.string.empty_missed to rememberVectorPainter(Icons.Filled.Notifications),
      )
    val tints =
      listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
      )
    suggestions.chunked(2).forEachIndexed { row, pair ->
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        pair.forEachIndexed { column, (suggestion, icon) ->
          val text = stringResource(suggestion)
          val tint = tints[row * 2 + column]
          // Each card comes in a beat after the one before it, so the screen settles rather than
          // appearing all at once.
          AnimatedVisibility(
            visible = arrived,
            enter =
              fadeIn(Motion.arrive(delay = 120 + (row * 2 + column) * 70)) +
                slideInVertically(Motion.arrive(delay = 120 + (row * 2 + column) * 70)) { it / 5 },
            modifier = Modifier.weight(1f),
          ) {
          Card(
            onClick = { onPick(text) },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth().height(108.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Surface(shape = CircleShape, color = tint.copy(alpha = 0.16f), modifier = Modifier.size(34.dp)) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                }
              }
              Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
            }
          }
          }
        }
      }
    }

    Text(
      stringResource(R.string.empty_local),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
  }
}

/** What can be done with one answer: the row under it. Retry is only for the latest. */
private class AnswerActions(
  val onCopy: () -> Unit,
  val onSpeak: () -> Unit,
  val onShare: () -> Unit,
  val onRetry: (() -> Unit)?,
)

/** One turn. The person gets a bubble; Yoru's answer sits on the page beside its mark. */
@Composable
private fun Said(message: Message, actions: AnswerActions? = null, plate: Boolean = false) {
  val fromUser = message.role == Message.Role.USER
  // Hebrew or Arabic: Yoru's answer is laid out right to left, so it sits on the right with
  // its mark beside it. The person's own bubble stays on the right whatever the language;
  // only the text inside it turns.
  val rtl = remember(message.text) { com.lin.agent.core.text.isRightToLeft(message.text) }
  val direction =
    if (rtl && !fromUser) androidx.compose.ui.unit.LayoutDirection.Rtl
    else androidx.compose.ui.platform.LocalLayoutDirection.current
  androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides direction) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
  ) {
    if (fromUser) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        // The instrument layout sets the person's words on an engraved plate: squarer, with a
        // brass edge. The other layout keeps the round bubble.
        shape =
          if (plate) RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 4.dp, bottomStart = 12.dp)
          else RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 6.dp, bottomStart = 22.dp),
        border = if (plate) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = Modifier.widthIn(max = 300.dp),
      ) {
        Column {
        for (picture in message.attachments.filterIsInstance<com.lin.agent.engine.Attachment.Picture>()) {
          PicturePreview(picture)
        }
        if (message.text.isNotBlank()) Text(
          message.text,
          style =
            MaterialTheme.typography.bodyLarge.copy(
              textDirection = if (rtl) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Content,
              textAlign = if (rtl) androidx.compose.ui.text.style.TextAlign.Right else androidx.compose.ui.text.style.TextAlign.Start,
            ),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        }
      }
    } else {
      // The source list comes off the end and becomes chips - see splitSources.
      val sourced = remember(message.text) { splitSources(message.text) }
      Column(
        // Capped, not stretched: on a Fold's inner screen a line of text running the full
        // width is unreadable, and the same cap works folded and open.
        modifier = Modifier.widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // No box. Gemini, ChatGPT and Claude all set the answer straight on the page with a small
        // mark beside it - a long answer in a bubble is a wall in a frame, and the frame costs
        // a sixth of a phone's width on every line.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Image(
            painterResource(R.drawable.yoru_logo),
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp).size(22.dp),
          )
          // Markdown, laid out as what it meant rather than shown as what it typed.
          MarkdownText(sourced.body, modifier = Modifier.weight(1f, fill = false).padding(end = 4.dp))
        }
        // Under the text, not under the mark, so the eye runs straight down.
        Column(modifier = Modifier.padding(start = 28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (sourced.sources.isNotEmpty()) Sources(sourced.sources)
          actions?.let { AnswerRow(it) }
        }
      }
    }
  }
  }
}

/**
 * The pages an answer came from, as chips with their domain - the way Perplexity, ChatGPT and
 * Gemini show them - rather than a block of long addresses at the bottom of a chat message.
 * Numbered, so "[2]" in the answer can be matched to a chip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sources(urls: List<String>) {
  val opener = LocalUriHandler.current
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
    modifier = Modifier.padding(horizontal = 4.dp),
  ) {
    urls.forEachIndexed { index, url ->
      AssistChip(
        onClick = { runCatching { opener.openUri(url) } },
        label = {
          Text(
            "${index + 1}  ${domainOf(url)}",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        },
        shape = RoundedCornerShape(20.dp),
      )
    }
  }
}

/** Copy, read aloud, ask again, share: small and quiet, under the answer they act on. */
@Composable
private fun AnswerRow(actions: AnswerActions) {
  val tint = MaterialTheme.colorScheme.onSurfaceVariant
  Row(horizontalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.padding(start = 2.dp)) {
    QuietIcon(painterResource(R.drawable.ic_copy), stringResource(R.string.answer_copy), tint, actions.onCopy)
    QuietIcon(painterResource(R.drawable.ic_volume), stringResource(R.string.answer_speak), tint, actions.onSpeak)
    actions.onRetry?.let {
      QuietIcon(rememberVectorPainter(Icons.Filled.Refresh), stringResource(R.string.answer_retry), tint, it)
    }
    QuietIcon(rememberVectorPainter(Icons.Filled.Share), stringResource(R.string.answer_share), tint, actions.onShare)
  }
}

@Composable
private fun QuietIcon(
  painter: androidx.compose.ui.graphics.painter.Painter,
  description: String,
  tint: Color,
  onClick: () -> Unit,
) {
  IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
    Icon(painter, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
  }
}

/**
 * The turn's work, in one line, before the answer: "Searched the web · Read a page ×3".
 *
 * Collapsed by default, because on a good day nobody needs the detail - and expanded into the
 * per-tool cards with one tap, because on a bad day the detail is the diagnosis. While a step
 * runs, the line says what it is doing now. See stepsSummary.
 */
@Composable
private fun Steps(runs: List<ToolRun>) {
  var open by rememberSaveable { mutableStateOf(false) }
  val running = runs.any { it.state == ToolState.RUNNING }
  val failed = runs.any { it.state == ToolState.FAILED }
  val summary =
    stepsSummary(
      runs.map { Step(it.name, running = it.state == ToolState.RUNNING, failed = it.state == ToolState.FAILED) }
    )
  val colors = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Surface(
      onClick = { open = !open },
      shape = RoundedCornerShape(20.dp),
      color = colors.surfaceContainerLow,
      modifier = Modifier.widthIn(max = 560.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when {
          running -> CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
          failed -> Icon(Icons.Filled.Warning, null, tint = colors.error, modifier = Modifier.size(16.dp))
          else -> Icon(Icons.Filled.Check, null, tint = colors.tertiary, modifier = Modifier.size(16.dp))
        }
        Text(
          summary,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.onSurfaceVariant,
          maxLines = 2,
          modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
          if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
          contentDescription = stringResource(if (open) R.string.steps_hide else R.string.steps_show),
          tint = colors.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    AnimatedVisibility(visible = open) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { runs.forEach { ToolCard(it) } }
    }
  }
}

/**
 * What a tool did, and which of the three things happened.
 *
 * Running, done and could-not are shown differently, and never by colour alone: each carries
 * its own word. The project's rule about staged actions holds here too - a tool that only
 * opened something says so in its own result, and the model is told to repeat that rather
 * than claim the thing was done.
 */
@Composable
private fun ToolCard(run: ToolRun) {
  val colors = MaterialTheme.colorScheme
  val (label, tint) =
    when (run.state) {
      ToolState.RUNNING -> stringResource(R.string.tool_running) to colors.onSurfaceVariant
      ToolState.DONE -> stringResource(R.string.tool_done) to colors.tertiary
      ToolState.FAILED -> stringResource(R.string.tool_failed_short) to colors.error
    }

  // Tapped to see what the tool actually said. The model's version of a tool failure is a
  // paraphrase, and a paraphrase of a diagnosis is not a diagnosis: "the search settings may
  // need checking" is what the user saw, where the tool had said which of four faults it was.
  // Folded away by default, because on a good day nobody needs it.
  var open by rememberSaveable(run.name, run.said) { mutableStateOf(false) }
  val canOpen = run.said.isNotBlank()

  Surface(
    color = colors.surfaceContainer,
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier.fillMaxWidth().then(
        if (canOpen) Modifier.clickable { open = !open } else Modifier
      ),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (run.state == ToolState.RUNNING) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        }
        Text(
          run.name.replace('_', ' '),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
      }
      if (open) {
        Text(
          run.said,
          style = MaterialTheme.typography.bodySmall,
          color = colors.onSurfaceVariant,
          modifier = Modifier.padding(top = 8.dp),
        )
      } else if (canOpen) {
        Text(
          stringResource(R.string.tool_tap_to_see),
          style = MaterialTheme.typography.labelSmall,
          color = colors.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }
  }
}

/** A word with a background: the one visual that says a state rather than describing it. */
@Composable
private fun StateChip(text: String, background: Color, foreground: Color) {
  Surface(color = background, contentColor = foreground, shape = RoundedCornerShape(20.dp)) {
    Text(
      text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
    )
  }
}

/** The round icon buttons the header and the panel are built from. */
@Composable
private fun RoundIconButton(
  onClick: () -> Unit,
  description: String,
  small: Boolean = false,
  content: @Composable () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
    // The name is on the button rather than on the picture inside it, so a screen reader
    // reads one thing: the icons below are passed contentDescription = null for that reason.
    modifier =
      Modifier.size(if (small) 32.dp else 42.dp).semantics { contentDescription = description },
  ) {
    Box(contentAlignment = Alignment.Center) {
      Box(modifier = Modifier.size(if (small) 16.dp else 20.dp)) { content() }
    }
  }
}

/**
 * The composer: attach, type or speak, send.
 *
 * The microphone is a filled circle rather than another grey glyph, because speaking is how
 * this app is used in a car and from a summon, and the thing somebody reaches for at 70mph
 * should not be the same weight as the paperclip.
 */
@Composable
private fun ColumnScope.Composer(
  draft: String,
  onDraft: (String) -> Unit,
  state: ConversationState,
  viewModel: ConversationViewModel,
  onSent: () -> Unit,
  /** The microphone as a brass button with a rim, for the foundry layout. */
  brassMic: Boolean = false,
  /** Put the cursor in the box as soon as it appears. */
  focusOnStart: Boolean = false,
  /** The box was left. Only called after it had been entered. */
  onBlur: () -> Unit = {},
) {
  val attachContext = LocalContext.current
  val focus = remember { androidx.compose.ui.focus.FocusRequester() }
  var hadFocus by remember { mutableStateOf(false) }
  LaunchedEffect(focusOnStart) { if (focusOnStart) runCatching { focus.requestFocus() } }
  val photoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let { viewModel.attach(it, asPicture = true, context = attachContext) }
    }
  val filePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let { viewModel.attach(it, asPicture = false, context = attachContext) }
    }
  val micPermission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) viewModel.startListening()
    }
  var choosing by remember { mutableStateOf(false) }
  // A photo being cut out, while the cut-out screen is open over the conversation.
  var cutting by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
  val cutPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> cutting = uri }
  // Opened by Yoru ("remove the background"), with the subject picked for a start.
  var autoCut by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(viewModel) {
    viewModel.cutOutRequests.collect { picture ->
      val file = java.io.File(attachContext.cacheDir, "cutout-${System.currentTimeMillis()}.jpg")
      runCatching { file.writeBytes(picture.bytes) }.onSuccess {
        autoCut = true
        cutting = android.net.Uri.fromFile(file)
      }
    }
  }
  cutting?.let { photo ->
    CutOutScreen(
      photo = photo,
      onClose = {
        cutting = null
        autoCut = false
      },
      onAsk = viewModel::attachPicture,
      pickSubject = autoCut,
    )
  }

  // One pill holding everything, the way Gemini, ChatGPT and Claude all draw it: attach on the
  // left inside it, speak and send on the right inside it. Four separate shapes in a row read
  // as a toolbar; one shape reads as the place you talk.
  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
  ) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Box {
      IconButton(
        onClick = { if (!state.inProgress) choosing = true },
        modifier = Modifier.size(44.dp),
      ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.attach))
      }
      DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.attach_photo)) },
          onClick = {
            choosing = false
            // The photo picker, not a storage permission: it hands over the one picture
            // that was chosen and needs nothing granted.
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.attach_cutout)) },
          onClick = {
            choosing = false
            cutPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.attach_file)) },
          onClick = {
            choosing = false
            filePicker.launch(
              arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/*",
              )
            )
          },
        )
      }
    }

    TextField(
      // What the microphone has heard so far takes over the field while listening, so an
      // open microphone is never ambiguous and never silent-looking.
      value = if (state.listening) state.heard else draft,
      onValueChange = onDraft,
      modifier =
        Modifier.weight(1f)
          .focusRequester(focus)
          .onFocusChanged {
            // Tapping the box is the first sign a question is coming, and the model takes
            // longer to load than anybody takes to type. See ConversationViewModel.warmUp.
            if (it.isFocused) viewModel.warmUp()
            if (it.isFocused) hadFocus = true
            else if (hadFocus) {
              hadFocus = false
              onBlur()
            }
          },
      placeholder = {
        Text(stringResource(if (state.listening) R.string.listening else R.string.ask_placeholder))
      },
      readOnly = state.listening,
      maxLines = 6,
      colors =
        TextFieldDefaults.colors(
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
        ),
    )

    // Two buttons, not one that changes job. A single circle showing a microphone until
    // something is typed reads as "there is no send button", which is how it was reported -
    // and a send that appears only once you have typed is found by accident rather than
    // looked for.
    val sendable = (draft.isNotBlank() || state.attached.isNotEmpty()) && !state.inProgress

    Surface(
      onClick = {
        if (state.listening) viewModel.stopListening()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
      },
      shape = CircleShape,
      color =
        when {
          state.listening -> MaterialTheme.colorScheme.error
          brassMic -> MaterialTheme.colorScheme.primary
          else -> Color.Transparent
        },
      contentColor =
        when {
          state.listening -> MaterialTheme.colorScheme.onError
          brassMic -> MaterialTheme.colorScheme.onPrimary
          else -> MaterialTheme.colorScheme.onSurface
        },
      border = if (brassMic && !state.listening) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.outline) else null,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        if (state.listening) {
          Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.stop_listening),
            modifier = Modifier.size(20.dp),
          )
        } else {
          Icon(
            painterResource(R.drawable.ic_mic),
            contentDescription = stringResource(R.string.speak),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    // Send, or Stop while an answer is being written - the same place every assistant puts
    // it, because the moment somebody wants to stop is the moment their thumb is on Send.
    val haptics = LocalHapticFeedback.current
    // Stop covers being read to as well as being written to. They are one wait to the person
    // doing the waiting, and until now the button went back to Send the moment the words
    // finished - which is exactly when the speaking starts.
    val stoppable = state.inProgress || state.speaking
    Surface(
      onClick = {
        when {
          stoppable -> {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            if (state.inProgress) viewModel.stop() else viewModel.stopSpeaking()
          }
          sendable -> {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            viewModel.send(draft)
            onSent()
          }
        }
      },
      shape = CircleShape,
      // Dimmed rather than hidden when there is nothing to send: a button that comes and
      // goes is one somebody has to learn, and this one has to be obvious.
      color =
        if (sendable || stoppable) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor =
        if (sendable || stoppable) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        if (stoppable) {
          Icon(
            painterResource(R.drawable.ic_stop),
            contentDescription = stringResource(R.string.stop_answer),
            modifier = Modifier.size(18.dp),
          )
        } else {
          Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = stringResource(R.string.send),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
  }
}

@Composable
private fun Thumbnail(uri: String) {
  val context = LocalContext.current
  val fromWeb = uri.startsWith("https://") || uri.startsWith("http://")
  var failed by remember(uri) { mutableStateOf(false) }
  val bitmap: ImageBitmap? by
    produceState<ImageBitmap?>(initialValue = null, uri) {
      val bytes =
        when {
          fromWeb -> webImageBytes(uri)
          // A page picture Yoru took itself, kept in its own cache.
          uri.startsWith("file://") -> runCatching { java.io.File(java.net.URI(uri)).readBytes() }.getOrNull()
          else -> PhotoLibrary(context).bytesFor(uri)
        }
      value =
        bytes?.let { shrunk(it)?.asImageBitmap() }
      if (value == null) failed = true
    }
  // A picture from the web that will not load is left out rather than shown as an empty box.
  if (fromWeb && failed) return
  val opener = LocalUriHandler.current

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      Modifier.height(160.dp)
        .widthIn(min = 120.dp, max = if (fromWeb) 220.dp else 160.dp)
        .then(if (fromWeb) Modifier.clickable { runCatching { opener.openUri(uri) } } else Modifier),
  ) {
    bitmap?.let {
      Image(
        bitmap = it,
        contentDescription = stringResource(if (fromWeb) R.string.web_image else R.string.photo_found),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/**
 * The model's working-out, offered rather than shown.
 *
 * Open while it is thinking, closed once the answer lands: somebody who wants to know why an
 * answer took thirty seconds can open it, and nobody has to read the working to find the reply.
 */
@Composable
private fun Thinking(text: String, inProgress: Boolean) {
  var open by remember(inProgress) { mutableStateOf(inProgress) }
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    TextButton(onClick = { open = !open }, contentPadding = PaddingValues(horizontal = 8.dp)) {
      Text(
        stringResource(if (open) R.string.thinking_hide else R.string.thinking_show),
        style = MaterialTheme.typography.labelLarge,
      )
    }
    if (open) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(14.dp),
        )
      }
    }
  }
}

/**
 * Past conversations and the channels they are filed in.
 *
 * Channels first, then the main chat's conversations under Today, Yesterday, Previous 7 days
 * and Older. Tap a channel to go into it and see only its own; tap a conversation to go back
 * to it. The bin asks first, because there is no getting a conversation back.
 *
 * Searching looks in every channel at once and says which one each answer came from. Searching
 * only where you happen to be standing is how a thing you know you wrote becomes a thing the
 * app has lost.
 */
@Composable
private fun HistoryDrawer(
  chats: List<SavedChat>,
  currentId: String?,
  currentChannel: String,
  notes: Map<String, String>,
  openTasks: String,
  onNewIn: (String) -> Unit,
  onOpen: (String) -> Unit,
  onDelete: (String) -> Unit,
  onMove: (String, String) -> Unit,
  onRename: (String, String) -> Unit,
  onNote: (String, String) -> Unit,
  onTasks: () -> Unit,
  onSettings: () -> Unit,
) {
  ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp)) {
    HistoryList(
      chats,
      currentId,
      currentChannel,
      notes,
      openTasks,
      onNewIn,
      onOpen,
      onDelete,
      onMove,
      onRename,
      onNote,
      onTasks,
      onSettings,
    )
  }
}

/** The list of past conversations, for the drawer and for the pane beside the conversation. */
@Composable
private fun HistoryList(
  chats: List<SavedChat>,
  currentId: String?,
  currentChannel: String,
  notes: Map<String, String>,
  openTasks: String,
  onNewIn: (String) -> Unit,
  onOpen: (String) -> Unit,
  onDelete: (String) -> Unit,
  onMove: (String, String) -> Unit,
  onRename: (String, String) -> Unit,
  onNote: (String, String) -> Unit,
  onTasks: () -> Unit,
  onSettings: () -> Unit,
) {
  var query by rememberSaveable { mutableStateOf("") }
  // Which channel is being looked at, or null for the top of the drawer. Where the drawer is
  // standing, not where the conversation is: you can look through Work while answering
  // something in the main chat, and nothing is moved by looking.
  var inside by rememberSaveable { mutableStateOf<String?>(null) }
  var deleting by remember { mutableStateOf<SavedChat?>(null) }
  var moving by remember { mutableStateOf<SavedChat?>(null) }
  var naming by rememberSaveable { mutableStateOf(false) }
  var renaming by rememberSaveable { mutableStateOf<String?>(null) }
  var noting by rememberSaveable { mutableStateOf<String?>(null) }
  val zone = remember { java.time.ZoneId.systemDefault() }
  val now = remember(chats) { System.currentTimeMillis() }
  val channels = remember(chats) { channelsOf(chats) }
  // A channel that has just been emptied is still where the person is standing, so it stays in
  // the list until they leave it - having the drawer fall back to the top under their hand
  // after they move the last conversation out would read as the app losing its place.
  val here = inside
  val searching = query.isNotBlank()
  val shown =
    remember(chats, query, here) {
      val of = if (searching) chats.sortedByDescending { it.updatedAt } else chatsIn(chats, here ?: "")
      searchChats(of, query)
    }
  val grouped = remember(shown, now) { shown.groupBy { whenHeading(it.updatedAt, now, zone) } }

  run {
    Column(modifier = Modifier.fillMaxHeight().statusBarsPadding().padding(horizontal = 12.dp)) {
      if (here == null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp),
        ) {
          Image(painterResource(R.drawable.yoru_logo), contentDescription = null, modifier = Modifier.size(28.dp))
          Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
        ) {
          IconButton(onClick = { inside = null }) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.history_channel_leave),
            )
          }
          Text(
            here,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { renaming = here }) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.history_channel_rename))
          }
        }
        // What this channel is for, under its name: the one thing a channel has of its own, and
        // the thing that makes it more than a folder. Shown where somebody already is rather
        // than in settings, because it is about this channel and nothing else.
        val note = com.lin.agent.core.history.channelNote(notes, here)
        Surface(
          onClick = { noting = here },
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
          Text(
            note.ifBlank { stringResource(R.string.history_channel_note_empty) },
            style = MaterialTheme.typography.bodySmall,
            color =
              if (note.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
      NavigationDrawerItem(
        label = {
          Text(
            if (here == null) stringResource(R.string.history_new_chat)
            else stringResource(R.string.history_new_chat_in, here)
          )
        },
        icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
        selected = false,
        onClick = { onNewIn(here ?: "") },
      )
      TextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text(stringResource(R.string.history_search)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors =
          TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
          ),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      )
      LazyColumn(modifier = Modifier.weight(1f)) {
        // The channels, at the top where the subjects are - but not over a search, which is
        // about the conversations themselves, and not inside a channel, which is already one.
        if (here == null && !searching) {
          item(key = "channels") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp),
            ) {
              Text(
                stringResource(R.string.history_channels),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { naming = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                  Icons.Filled.Add,
                  contentDescription = stringResource(R.string.history_channel_new),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
          if (channels.isEmpty()) {
            item(key = "channels-none") {
              Text(
                stringResource(R.string.history_channels_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
              )
            }
          }
          items(channels, key = { "channel-${it.name}" }) { channel ->
            NavigationDrawerItem(
              label = { Text(channel.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
              selected = channel.name == currentChannel,
              onClick = { inside = channel.name },
              badge = {
                Text(
                  channel.conversations.toString(),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              },
              colors = NavigationDrawerItemDefaults.colors(),
            )
          }
          item(key = "channels-end") {
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
          }
        }
        if (shown.isEmpty()) {
          item {
            Text(
              stringResource(
                if (searching) R.string.history_no_match
                else if (here != null) R.string.history_channel_empty
                else R.string.history_empty
              ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
        for (heading in When.entries) {
          val group = grouped[heading] ?: continue
          item(key = "heading-$heading") {
            Text(
              stringResource(
                when (heading) {
                  When.TODAY -> R.string.history_today
                  When.YESTERDAY -> R.string.history_yesterday
                  When.THIS_WEEK -> R.string.history_week
                  When.OLDER -> R.string.history_older
                }
              ),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
            )
          }
          items(group, key = { it.id }) { chat ->
            var menu by remember { mutableStateOf(false) }
            NavigationDrawerItem(
              label = {
                Column {
                  Text(chat.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  // Only where it is not already obvious: a search crosses the channels, so a
                  // result that says nothing about where it lives is half an answer.
                  if (searching && chat.channel.isNotBlank()) {
                    Text(
                      chat.channel,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              },
              selected = chat.id == currentId,
              onClick = { onOpen(chat.id) },
              badge = {
                Box {
                  IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                      Icons.Filled.MoreVert,
                      contentDescription = stringResource(R.string.history_more),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.history_move)) },
                      onClick = {
                        menu = false
                        moving = chat
                      },
                    )
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.history_delete)) },
                      onClick = {
                        menu = false
                        deleting = chat
                      },
                    )
                  }
                }
              },
              colors = NavigationDrawerItemDefaults.colors(),
            )
          }
        }
      }
      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      // The open things, above settings because it is read daily and settings is not. It says
      // how the list stands rather than only its name: "Tasks" on its own is a door nobody
      // opens, and "2 waiting on you" is a reason to.
      NavigationDrawerItem(
        label = {
          Text(
            if (openTasks.isBlank()) stringResource(R.string.tasks_title)
            else stringResource(R.string.tasks_open_count, openTasks)
          )
        },
        icon = { Icon(Icons.Filled.Check, contentDescription = null) },
        selected = false,
        onClick = onTasks,
      )
      NavigationDrawerItem(
        label = { Text(stringResource(R.string.open_settings)) },
        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
        selected = false,
        onClick = onSettings,
        modifier = Modifier.padding(bottom = 8.dp),
      )
    }
  }

  deleting?.let { chat ->
    AlertDialog(
      onDismissRequest = { deleting = null },
      title = { Text(stringResource(R.string.history_delete_title)) },
      text = { Text(chat.title) },
      confirmButton = {
        TextButton(
          onClick = {
            onDelete(chat.id)
            deleting = null
          }
        ) {
          Text(stringResource(R.string.history_delete_confirm))
        }
      },
      dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(android.R.string.cancel)) } },
    )
  }

  moving?.let { chat ->
    ChannelPicker(
      title = stringResource(R.string.history_move),
      channels = channels.map { it.name },
      current = chat.channel,
      onPick = {
        onMove(chat.id, it)
        moving = null
        // Follow it, so the conversation that was just filed is still in front of them.
        if (it.isNotBlank()) inside = it
      },
      onDismiss = { moving = null },
    )
  }

  if (naming) {
    ChannelName(
      title = stringResource(R.string.history_channel_new),
      initial = "",
      onDone = {
        naming = false
        if (it.isNotBlank()) {
          inside = it
          onNewIn(it)
        }
      },
      onDismiss = { naming = false },
    )
  }

  renaming?.let { was ->
    ChannelName(
      title = stringResource(R.string.history_channel_rename),
      initial = was,
      onDone = { now ->
        renaming = null
        if (now.isNotBlank() && !now.equals(was, ignoreCase = true)) {
          onRename(was, now)
          if (inside == was) inside = now
        }
      },
      onDismiss = { renaming = null },
    )
  }

  noting?.let { which ->
    ChannelNote(
      channel = which,
      initial = com.lin.agent.core.history.channelNote(notes, which),
      onDone = { said ->
        noting = null
        onNote(which, said)
      },
      onDismiss = { noting = null },
    )
  }
}

/**
 * What a channel is for, in the user's own words.
 *
 * A few lines rather than one, because this is a standing instruction and not a name - "keep
 * answers short, this is about my mother's appointments, don't offer to text anyone" is three
 * clauses and all three matter.
 *
 * Saving an empty box clears the note, which is why the button is never disabled: clearing one
 * is as deliberate as writing one, and a dialog that cannot be emptied is a dialog somebody has
 * to work out how to defeat.
 */
@Composable
private fun ChannelNote(channel: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
  var said by rememberSaveable(initial) { mutableStateOf(initial) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.history_channel_note_title, channel)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          stringResource(R.string.history_channel_note_help),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextField(
          value = said,
          onValueChange = { said = it.take(com.lin.agent.core.history.LONGEST_CHANNEL_NOTE) },
          placeholder = { Text(stringResource(R.string.history_channel_note_hint)) },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { onDone(said) }) { Text(stringResource(R.string.history_channel_save)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
  )
}

/**
 * Where a conversation should be filed: the main chat, a channel that exists, or a new one.
 *
 * The channels it already has are offered as a list rather than a box to type the name into
 * again, because a channel typed a second time with different spacing used to be a second
 * channel - [com.lin.agent.core.history.channelsOf] now folds those together, and this makes
 * the right one a single tap in any case.
 */
@Composable
private fun ChannelPicker(
  title: String,
  channels: List<String>,
  current: String,
  onPick: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var fresh by rememberSaveable { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        NavigationDrawerItem(
          label = { Text(stringResource(R.string.history_main_chat)) },
          selected = current.isBlank(),
          onClick = { onPick("") },
          colors = NavigationDrawerItemDefaults.colors(),
        )
        for (channel in channels) {
          NavigationDrawerItem(
            label = { Text(channel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
            selected = channel.equals(current, ignoreCase = true),
            onClick = { onPick(channel) },
            colors = NavigationDrawerItemDefaults.colors(),
          )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        TextField(
          value = fresh,
          onValueChange = { fresh = it },
          placeholder = { Text(stringResource(R.string.history_channel_name)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
          onClick = { onPick(channelName(fresh)) },
          enabled = fresh.isNotBlank(),
          modifier = Modifier.align(Alignment.End),
        ) {
          Text(stringResource(R.string.history_channel_new))
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
  )
}

/** One box, for naming a channel or renaming one. */
@Composable
private fun ChannelName(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
  var name by rememberSaveable(initial) { mutableStateOf(initial) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      TextField(
        value = name,
        onValueChange = { name = it },
        placeholder = { Text(stringResource(R.string.history_channel_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      // Trimmed and cut to length here rather than only in the view model, because the drawer
      // then shows the channel it has gone into by the same name the history holds it under.
      TextButton(onClick = { onDone(channelName(name)) }, enabled = name.isNotBlank()) {
        Text(stringResource(R.string.history_channel_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
  )
}

/** A web picture's bytes, or null. Capped, so one huge image cannot fill the phone's memory. */
private suspend fun webImageBytes(url: String): ByteArray? =
  kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
        val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
          connectTimeout = 8_000
          readTimeout = 8_000
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 16) Yoru")
        }
        try {
          if (connection.responseCode !in 200..299) return@runCatching null
          if (connection.contentType?.startsWith("image/") == false) return@runCatching null
          val limit = 6 * 1024 * 1024
          connection.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(1 shl 14)
            while (true) {
              val read = input.read(buffer)
              if (read < 0) break
              out.write(buffer, 0, read)
              if (out.size() > limit) return@runCatching null
            }
            out.toByteArray()
          }
        } finally {
          connection.disconnect()
        }
      }
      .getOrNull()
  }

/** Decoded at about the size it is shown, not the size it was uploaded. */
private fun shrunk(bytes: ByteArray): android.graphics.Bitmap? =
  runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      var sample = 1
      while (bounds.outWidth / (sample * 2) >= 480 && bounds.outHeight / (sample * 2) >= 480) sample *= 2
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
    .getOrNull()

/** A photo the person sent, shown in their bubble. Decoded small, once per photo. */
@Composable
private fun PicturePreview(picture: com.lin.agent.engine.Attachment.Picture) {
  val image =
    remember(picture) {
      runCatching {
          val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
          android.graphics.BitmapFactory.decodeByteArray(picture.bytes, 0, picture.bytes.size, bounds)
          var sample = 1
          while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 600) sample *= 2
          android.graphics.BitmapFactory.decodeByteArray(
              picture.bytes, 0, picture.bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
        }
        .getOrNull()
    } ?: return
  Image(
    bitmap = image,
    contentDescription = picture.name,
    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
    modifier =
      Modifier.padding(4.dp)
        .widthIn(max = 292.dp)
        .heightIn(max = 320.dp)
        .clip(RoundedCornerShape(20.dp)),
  )
}

/**
 * What went wrong, said as a headline and a sentence, with the buttons that fit it.
 *
 * The messages underneath are written to say what to go and change; this puts them where a
 * person looks first. The first paragraph leads, the rest (a status line, a server's own words)
 * is behind "Details", and Try again is there whenever the failed turn can be asked again.
 */
@Composable
private fun ErrorCard(
  message: String,
  canRetry: Boolean,
  onRetry: () -> Unit,
  onSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  val kind = remember(message) { com.lin.agent.core.text.classifyFailure(message) }
  val (lead, detail) = remember(message) { com.lin.agent.core.text.splitFailure(message) }
  var showDetail by rememberSaveable(message) { mutableStateOf(false) }
  val headline =
    when (kind) {
      com.lin.agent.core.text.FailureKind.SERVER_UNREACHABLE -> R.string.error_server_unreachable
      com.lin.agent.core.text.FailureKind.SERVER_BUSY -> R.string.error_server_busy
      com.lin.agent.core.text.FailureKind.SERVER_REFUSED -> R.string.error_server_refused
      com.lin.agent.core.text.FailureKind.MODEL_TOO_BIG -> R.string.error_model_too_big
      com.lin.agent.core.text.FailureKind.MODEL_STUCK -> R.string.error_model_stuck
      com.lin.agent.core.text.FailureKind.NO_MODEL -> R.string.error_no_model
      com.lin.agent.core.text.FailureKind.OTHER -> R.string.error_other
    }
  val settingsHelps =
    kind in
      setOf(
        com.lin.agent.core.text.FailureKind.SERVER_UNREACHABLE,
        com.lin.agent.core.text.FailureKind.SERVER_REFUSED,
        com.lin.agent.core.text.FailureKind.MODEL_TOO_BIG,
        com.lin.agent.core.text.FailureKind.NO_MODEL,
      )
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(headline), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.error_dismiss), modifier = Modifier.size(18.dp))
        }
      }
      Text(lead, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp, bottom = 4.dp))
      if (detail.isNotEmpty() && showDetail) {
        Text(
          detail,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(end = 8.dp, bottom = 4.dp),
        )
      }
      // The card's own text colour: the accent colour reads as a clash on the red.
      val onCard = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (canRetry) TextButton(onClick = onRetry, colors = onCard) { Text(stringResource(R.string.error_retry)) }
        if (settingsHelps) TextButton(onClick = onSettings, colors = onCard) { Text(stringResource(R.string.error_settings)) }
        if (detail.isNotEmpty()) {
          TextButton(onClick = { showDetail = !showDetail }, colors = onCard) {
            Text(stringResource(if (showDetail) R.string.error_hide_details else R.string.error_details))
          }
        }
      }
    }
  }
}

/** Yoru's mark and three dots that pulse while she works, with a line once it has been a while. */
@Composable
private fun Working(preparing: Preparing = Preparing.NONE, loadingModel: String = "") {
  var seconds by remember { mutableIntStateOf(0) }
  LaunchedEffect(Unit) {
    while (true) {
      kotlinx.coroutines.delay(1000)
      seconds++
    }
  }
  val phase by
    androidx.compose.animation.core.rememberInfiniteTransition(label = "working").animateFloat(
      initialValue = 0f,
      targetValue = 3f,
      animationSpec =
        androidx.compose.animation.core.infiniteRepeatable(
          androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.LinearEasing)
        ),
      label = "dots",
    )
  val said = stringResource(R.string.working_description)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.semantics { contentDescription = said }.padding(vertical = 4.dp),
  ) {
    Image(painterResource(R.drawable.yoru_logo), contentDescription = null, modifier = Modifier.size(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
      repeat(3) { index ->
        val distance = kotlin.math.abs(phase - index).let { minOf(it, 3f - it) }
        val strength = (1f - distance).coerceIn(0f, 1f)
        Box(
          Modifier.size(7.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f + 0.65f * strength))
        )
      }
    }
    // A model being read into memory is named straight away rather than after eight seconds:
    // it is the one wait long enough that somebody needs to know it is a wait and not a hang.
    // Once it is in, the hints are about the model working rather than about loading - saying
    // "it may still be loading" when we know it is not is the kind of small untruth that
    // teaches people to ignore the whole line.
    val text =
      when {
        preparing == Preparing.LOADING && loadingModel.isNotEmpty() ->
          stringResource(R.string.working_loading, loadingModel)
        seconds >= 25 -> stringResource(R.string.working_long)
        seconds >= 8 -> stringResource(R.string.working_a_while)
        preparing == Preparing.READING -> stringResource(R.string.working_reading)
        else -> null
      }
    if (text != null) {
      Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** The two places Yoru can answer from, as a sheet: tap one to switch, and the chip follows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnswerSwitcher(viewModel: ConversationViewModel, onDismiss: () -> Unit, onSettings: () -> Unit) {
  var choices by remember { mutableStateOf<List<ConversationViewModel.AnswerChoice>>(emptyList()) }
  LaunchedEffect(Unit) { choices = viewModel.answerChoices() }
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(stringResource(R.string.switch_title), style = MaterialTheme.typography.titleMedium)
      for (choice in choices) {
        Surface(
          color = if (choice.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = if (choice.selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
          shape = RoundedCornerShape(20.dp),
          enabled = choice.available,
          onClick = {
            viewModel.chooseAnswerer(choice.onServer)
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).alpha(if (choice.available) 1f else 0.5f)) {
              Text(choice.title, style = MaterialTheme.typography.bodyLarge)
              Text(choice.detail, style = MaterialTheme.typography.bodySmall)
            }
            if (choice.selected) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.switch_in_use))
          }
        }
      }
      TextButton(onClick = onSettings) { Text(stringResource(R.string.switch_manage)) }
    }
  }
}

/** What the dial shows for this conversation, right now. */
private fun dialOf(state: ConversationState) =
  dialState(
    listening = state.listening,
    inProgress = state.inProgress,
    toolRunning = state.toolRuns.any { it.state == ToolState.RUNNING },
    failed = state.error.isNotEmpty(),
    answered = state.messages.lastOrNull()?.role == Message.Role.ASSISTANT,
  )

/**
 * Where the answers are coming from, as one line: a verdigris lamp for the server, copper for
 * this phone, then the model's short name. Tapping it opens the switch between the two.
 *
 * Replaces the old chip in the header. The word is there as well as the colour, so the state is
 * never only a hue.
 */
@Composable
private fun StatusLine(state: ConversationState, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val server = state.backendId.endsWith("server")
  val change = stringResource(R.string.status_switch)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 44.dp)
        .clickable(onClickLabel = change, onClick = onClick),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (state.backendId.isNotEmpty()) {
      Box(
        Modifier.size(8.dp)
          .shadow(if (server) 6.dp else 0.dp, CircleShape, ambientColor = colors.tertiary, spotColor = colors.tertiary)
          .clip(CircleShape)
          .background(if (server) colors.tertiary else colors.secondary)
      )
    }
    Text(
      if (state.backendId.isEmpty()) stringResource(R.string.no_model)
      else {
        // The id carries where it ran on the end: "gemma-4-12B · server" from the server, and
        // "Gemma 4 E4B · GPU" from the phone. Saying "server" again in front of the first read
        // as "server · gemma-4-12B · server", so the server's own suffix comes off. The phone's
        // stays: which accelerator is running is worth knowing, and is not a repeat of anything.
        val name = shortModelName(state.backendId)
        stringResource(if (server) R.string.status_server else R.string.status_phone) +
          " · " +
          if (server) name.removeSuffix(" · server") else name
      },
      style = MaterialTheme.typography.labelMedium,
      color = colors.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Icon(
      Icons.Filled.KeyboardArrowDown,
      contentDescription = null,
      tint = colors.onSurfaceVariant,
      modifier = Modifier.size(16.dp),
    )
  }
}

/**
 * The brass microphone: the one big round control in either layout. Becomes a red stop while it
 * is listening and a brass stop while an answer is being written.
 */
@Composable
private fun BrassMic(size: Dp, state: ConversationState, onTalk: () -> Unit, onStop: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  // Being read to is a wait like any other, so the brass button stops that too. The two
  // layouts have to agree about this or the same gesture means different things on each.
  val stopping = (state.inProgress || state.speaking) && !state.listening
  val listening = state.listening
  val label =
    stringResource(
      when {
        listening -> R.string.stop_listening
        stopping -> R.string.stop_answer
        else -> R.string.speak
      }
    )
  Box(
    modifier = Modifier.size(size + 12.dp).border(2.dp, colors.outline, CircleShape).padding(5.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      onClick = if (stopping) onStop else onTalk,
      shape = CircleShape,
      color = if (listening) colors.error else colors.primary,
      contentColor = if (listening) colors.onError else colors.onPrimary,
      shadowElevation = 8.dp,
      modifier = Modifier.size(size).semantics { contentDescription = label },
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painterResource(if (listening || stopping) R.drawable.ic_stop else R.drawable.ic_mic),
          contentDescription = null,
          modifier = Modifier.size(size * 0.38f),
        )
      }
    }
  }
}

/**
 * The instrument layout's home: a big dial with the microphone at its centre, what Yoru is,
 * and four things she can actually do.
 */
@Composable
private fun InstrumentHome(
  state: ConversationState,
  onTalk: () -> Unit,
  onStop: () -> Unit,
  onPick: (String) -> Unit,
  onSwitch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val shortcuts =
    listOf(
      Triple(R.string.shortcut_today, R.string.empty_today, rememberVectorPainter(Icons.Filled.DateRange)),
      Triple(R.string.shortcut_music, R.string.empty_music, rememberVectorPainter(Icons.Filled.PlayArrow)),
      Triple(R.string.shortcut_torch, R.string.empty_flashlight, painterResource(R.drawable.ic_flashlight)),
      Triple(R.string.shortcut_missed, R.string.empty_missed, rememberVectorPainter(Icons.Filled.Notifications)),
    )
  val tints = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primary)
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val dial = minOf(280.dp, maxWidth - 40.dp, maxHeight * 0.44f)
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceEvenly,
    ) {
      Dial(state = dialOf(state), size = dial) {
        BrassMic(size = dial * 0.37f, state = state, onTalk = onTalk, onStop = onStop)
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          stateWord(dialOf(state)),
          style = MaterialTheme.typography.headlineSmall,
        )
        StatusLine(state, onClick = onSwitch, modifier = Modifier.width(IntrinsicSize.Max))
        Text(
          stringResource(R.string.dial_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.onSurfaceVariant,
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        shortcuts.forEachIndexed { index, (label, ask, icon) ->
          val text = stringResource(ask)
          Column(
            modifier = Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).clickable { onPick(text) }.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = colors.surfaceContainer,
              border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
              modifier = Modifier.size(56.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tints[index], modifier = Modifier.size(22.dp))
              }
            }
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = colors.onSurface)
          }
        }
      }
    }
  }
}

/**
 * The instrument layout's bottom bar: type, the microphone, a photo. On the home screen the dial
 * is the microphone, so there is only "Type instead".
 */
@Composable
private fun InstrumentBar(
  state: ConversationState,
  homeEmpty: Boolean,
  onType: () -> Unit,
  onTalk: () -> Unit,
  onStop: () -> Unit,
  onPhoto: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  if (homeEmpty) {
    Surface(
      onClick = onType,
      shape = RoundedCornerShape(28.dp),
      color = colors.surfaceContainer,
      border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp).heightIn(min = 52.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(painterResource(R.drawable.ic_keyboard), null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.dial_type_instead), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
      }
    }
    return
  }
  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    BarButton(R.drawable.ic_keyboard, R.string.bar_type, onType)
    BrassMic(size = 60.dp, state = state, onTalk = onTalk, onStop = onStop)
    BarButton(R.drawable.ic_photo, R.string.bar_photo, onPhoto)
  }
}

@Composable
private fun BarButton(icon: Int, label: Int, onClick: () -> Unit) {
  Column(
    modifier = Modifier.width(84.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/**
 * What Yoru did, drawn as a rail: a lamp for each step, joined by a line, with the word for what
 * became of it. Always open, because in this layout the work is part of the answer; tapping a
 * step shows what the tool itself said.
 */
@Composable
private fun StepsRail(runs: List<ToolRun>) {
  val colors = MaterialTheme.colorScheme
  Column(modifier = Modifier.padding(start = 4.dp)) {
    runs.forEachIndexed { index, run ->
      val last = index == runs.lastIndex
      var open by rememberSaveable(run.name, run.said) { mutableStateOf(false) }
      val (word, tint) =
        when (run.state) {
          ToolState.RUNNING -> stringResource(R.string.tool_running) to colors.onSurfaceVariant
          ToolState.DONE -> stringResource(R.string.tool_done) to colors.tertiary
          ToolState.FAILED -> stringResource(R.string.tool_failed_short) to colors.error
        }
      Row(
        modifier =
          Modifier.height(IntrinsicSize.Min)
            .then(if (run.said.isNotBlank()) Modifier.clickable { open = !open } else Modifier),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Column(modifier = Modifier.width(16.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
          Box(modifier = Modifier.padding(top = 5.dp).size(12.dp), contentAlignment = Alignment.Center) {
            when (run.state) {
              ToolState.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = colors.primary)
              ToolState.DONE ->
                Box(Modifier.size(12.dp).shadow(6.dp, CircleShape, ambientColor = tint, spotColor = tint).clip(CircleShape).background(tint))
              ToolState.FAILED -> Box(Modifier.size(12.dp).border(2.dp, tint, CircleShape))
            }
          }
          if (!last) {
            Box(Modifier.padding(top = 3.dp).width(2.dp).weight(1f).background(colors.outline.copy(alpha = 0.5f)))
          }
        }
        Column(modifier = Modifier.padding(bottom = if (last) 0.dp else 14.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(run.name.replace('_', ' '), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
            Text(word, style = MaterialTheme.typography.labelMedium, color = tint)
          }
          if (open) {
            Text(run.said, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
          }
        }
      }
    }
  }
}
