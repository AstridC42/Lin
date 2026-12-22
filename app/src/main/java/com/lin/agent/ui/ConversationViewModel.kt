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

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lin.agent.core.models.CatalogModel
import com.lin.agent.model.ChatBackends
import com.lin.agent.model.ChatReadiness
import com.lin.agent.engine.AgentRole
import com.lin.agent.engine.LlmBackend
import com.lin.agent.engine.LoopEvent
import com.lin.agent.engine.Attachment
import com.lin.agent.engine.Message
import com.lin.agent.engine.ToolResult
import com.lin.agent.engine.picturesNotSeen
import com.lin.agent.engine.withDocuments
import com.lin.agent.engine.reasoningNamed
import com.lin.agent.engine.ToolRegistry
import com.lin.agent.engine.TurnLoop
import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.car.inCar
import com.lin.agent.core.voice.Asked
import com.lin.agent.core.voice.Launch
import com.lin.agent.core.voice.Summon
import com.lin.agent.core.voice.shouldListenOnLaunch
import com.lin.agent.core.voice.speakWhenNamed
import com.lin.agent.core.voice.shouldListenAgain
import com.lin.agent.core.voice.shouldSpeak
import com.lin.agent.model.DelegateTool
import com.lin.agent.voice.Dictation
import com.lin.agent.voice.Heard
import com.lin.agent.voice.Speaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Constraints
import androidx.work.NetworkType
import com.lin.agent.R
import com.lin.agent.core.diag.describeFault
import com.lin.agent.core.tools.disabledFrom
import com.lin.agent.core.standing.tasksFrom
import com.lin.agent.core.persona.Answers
import com.lin.agent.core.persona.personaFrom
import com.lin.agent.core.persona.personaOrDefault
import com.lin.agent.core.persona.personaPrompt
import com.lin.agent.engine.AgentTool
import com.lin.agent.engine.capabilityPrompt
import com.lin.agent.engine.delegationIsWorthIt
import com.lin.agent.core.phone.permissionNeededBy
import android.content.pm.PackageManager
import com.lin.agent.core.calendar.todayLine
import com.lin.agent.core.history.channelName
import com.lin.agent.core.history.chatsIn
import com.lin.agent.core.memory.Digest
import com.lin.agent.core.training.TrainingArchive
import com.lin.agent.core.training.TrainingData
import com.lin.agent.core.training.TrainingTurn
import com.lin.agent.model.ConversationLog
import com.lin.agent.model.DigestWorker
import com.lin.agent.notifications.NotificationRelay
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map

/** A tool Yoru used on this turn, and how it went. */
data class ToolRun(val name: String, val state: ToolState, val said: String = "")

/** The three things that can be true of a tool call, all of which the screen shows. */
enum class ToolState {
  RUNNING,
  DONE,
  FAILED,
}

/** Marks the last still-running call of that name as finished. */
private fun List<ToolRun>.settle(name: String, ok: Boolean, said: String = ""): List<ToolRun> {
  val at = indexOfLast { it.name == name && it.state == ToolState.RUNNING }
  if (at < 0) return this
  return toMutableList().also {
    it[at] = ToolRun(name, if (ok) ToolState.DONE else ToolState.FAILED, said)
  }
}

/** What the screen draws. */
/**
 * What a turn is doing before its first word.
 *
 * Two waits, and they feel completely different. [LOADING] is minutes of reading a model off
 * storage and is worth naming and apologising for. [READING] is the model taking in the
 * question and the list of what it can do, which is seconds. Showing the same three dots for
 * both is how a load looked like a hang.
 */
enum class Preparing {
  NONE,
  LOADING,
  READING,
}

data class ConversationState(
  val messages: List<Message> = emptyList(),
  /** The reply arriving right now, token by token. Empty when nothing is in flight. */
  val streaming: String = "",
  val inProgress: Boolean = false,
  val error: String = "",
  /** Which model is answering, shown so it is never ambiguous. Empty when none is loaded. */
  val backendId: String = "",
  /**
   * Set when there is no model on the device.
   *
   * The screen offers the download rather than a text box. There is no stand-in backend to fall
   * back to - an echo that looks like a reply is worse than a screen that says what is missing.
   */
  val missingModel: CatalogModel? = null,
  /** Set when what answered is not what was asked for - see [ChatReadiness.Ready.notice]. */
  val notice: String = "",
  /** Files and pictures waiting to go with the next message. */
  val attached: List<Attachment> = emptyList(),
  /**
   * Who answered the last turn, for the small label under it.
   *
   * Null until something has. Worth showing because the three are not interchangeable: an
   * instant answer did not consult a model and cannot have been wrong in the ways a model is,
   * and an answer from the phone when the server was chosen is the single most useful thing
   * to know about why one reads differently from the last.
   */
  val answerer: com.lin.agent.core.route.Answerer? = null,
  /**
   * Whether Yoru is reading an answer aloud right now.
   *
   * Tracked so there is a way to stop her. Until this there was none: the button that says
   * Stop while an answer is being written goes back to saying Send the moment the words are
   * finished - which is exactly when the speaking starts - so the only way out of a long
   * answer being read at you was to leave the screen. An assistant you cannot interrupt is
   * one people stop letting talk.
   */
  val speaking: Boolean = false,
  /** Which part of the wait before the first word this is. See [Preparing]. */
  val preparing: Preparing = Preparing.NONE,
  /**
   * The phone model being read into memory right now, by name, or empty.
   *
   * Only while the weights are not loaded yet. Loading one is the slowest thing the app does -
   * minutes on a big model - and until this was said the screen showed the same three dots it
   * shows for a question that takes two seconds. A wait nobody can account for reads as a
   * hang; one with a name and a reason reads as a wait.
   */
  val loadingModel: String = "",
  /** How long the last turn took, when the timing readout is switched on. */
  val timing: com.lin.agent.core.diag.TurnTiming = com.lin.agent.core.diag.TurnTiming(),
  /** Whether to show [timing] at all. The setting, read per turn. */
  val showTiming: Boolean = false,
  /** The tool running right now, so a long delegation reads as busy rather than stuck. */
  /**
   * What Yoru did on this turn, in order, with what became of each.
   *
   * One list rather than a name for the running one and a list of the failed ones. The screen
   * shows all three states - running, done, could not - and two fields that each knew half of
   * that could disagree, which is how a tool that failed while another was starting showed as
   * neither.
   */
  val toolRuns: List<ToolRun> = emptyList(),
  /**
   * The model's working-out for the turn in flight, empty when it is not thinking.
   *
   * Kept only for the current turn and dropped when the answer lands. It is not part of the
   * conversation - what the model considered is not what it said - and keeping a transcript of
   * deliberations that get re-sent, digested or read back aloud is all wrong.
   */
  val thinking: String = "",
  /**
   * Tools that failed during this turn, by name.
   *
   * Shown to the user, not only fed back to the model. A failed tool used to be invisible: the
   * message went into the conversation the model sees, and a 2B model handed "that did not
   * work" will still often say it did - which is how Yoru reported remembering a name it had
   * not saved. The model's account of what it did is not evidence that it did it.
   */
  /** Pictures a tool found, shown directly rather than described by a model that cannot see. */
  val shows: List<String> = emptyList(),
  /** True while the microphone is open. Shown, because an open microphone must be visible. */
  val listening: Boolean = false,
  /** Words recognised so far, so speaking does not look like nothing happening. */
  val heard: String = "",
  /**
   * A runtime permission a tool just failed for, so the screen can offer the one button.
   *
   * Here rather than left to the tool's own failure message, because a tool has no window and
   * so cannot ask for anything: the weather tool could only say "it is in settings", which a
   * 2B model relayed as "you can check the weather in your settings". The screen asks instead,
   * and only when the permission really is missing. Empty the rest of the time.
   */
  val needsPermission: String = "",
  /** What to call the person, for the greeting on the empty screen. Empty for no name. */
  val name: String = "",
)

/**
 * One conversation, for as long as the app lives.
 *
 * Not a session scoped to a screen, which is what the first version had and what forced every
 * capability to register on one conversation at once. Here the conversation is the app's spine and
 * screens are views onto it.
 *
 * [SavedStateHandle] is injected rather than ignored because this has to survive a fold: on a Fold
 * 7 the activity is recreated whenever the device opens or closes, and losing the conversation
 * each time would make the app unusable on its own hardware. Phase 1 persists it properly; this
 * keeps it across configuration changes already.
 */
@HiltViewModel
class ConversationViewModel
@Inject
constructor(
  private val backends: ChatBackends,
  private val dictation: Dictation,
  private val conversationLog: ConversationLog,
  private val work: WorkManager,
  private val relay: NotificationRelay,
  private val archive: TrainingArchive,
  private val attachments: com.lin.agent.model.Attachments,
  @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context,
  private val tools: com.lin.agent.model.Tools,
  private val whereWeAre: com.lin.agent.model.WhereWeAre,
  private val taskBook: com.lin.agent.tasks.TaskBook,
  private val mcp: com.lin.agent.mcp.McpConnections,
  private val confirmations: com.lin.agent.mcp.McpConfirmations,
  private val qdrant: com.lin.agent.web.QdrantClient,
  private val firecrawl: com.lin.agent.web.FirecrawlClient,
  private val kitesurf: com.lin.agent.web.KitesurfClient,
  private val immich: com.lin.agent.web.ImmichClient,
  private val cloudFiles: com.lin.agent.web.NextcloudClient,
  private val notesFolder: com.lin.agent.notes.NotesFolder,
  private val embedders: com.lin.agent.model.Embedders,
  private val lastSaidHolder: com.lin.agent.model.LastSaid,
  private val photoDesk: com.lin.agent.model.PhotoDesk,
  private val speaker: Speaker,
  private val settings: SettingsRepository,
  private val reminders: com.lin.agent.remind.ReminderBook,
  private val history: com.lin.agent.history.ChatHistory,
  private val quickActions: com.lin.agent.model.QuickActions,
  private val models: com.lin.agent.core.models.ModelStore,
  private val saved: SavedStateHandle,
) : ViewModel() {

  /**
   * What each channel is for. Used by the drawer to show it and by [promptForToday] to say it.
   *
   * See [com.lin.agent.core.history.channelNote]: a channel is still the conversations in it,
   * and this is the one thing it has of its own.
   */
  val channelNotes: kotlinx.coroutines.flow.StateFlow<Map<String, String>> =
    settings.channelNotes.stateIn(
      viewModelScope,
      kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000),
      emptyMap(),
    )

  /**
   * Says what a channel is for, or forgets it with an empty [note].
   *
   * It takes effect on the next conversation in that channel rather than on the one open now:
   * the system prompt is settled when a conversation starts, and changing it underneath a
   * conversation in progress is how a model's context gets thrown away mid-answer.
   */
  fun setChannelNote(channel: String, note: String) {
    viewModelScope.launch { settings.setChannelNote(channel, note) }
  }

  /**
   * How the task list stands, in a few words, for the drawer: "2 waiting on you, 1 in progress".
   *
   * Empty when nothing is open, so the drawer shows the plain word instead of a count of
   * nothing.
   */
  val openTasks: kotlinx.coroutines.flow.StateFlow<String> =
    taskBook.tasks
      .map { com.lin.agent.core.tasks.taskSummary(it) }
      .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), "")

  /** How the app is laid out: a dial for home, or the conversation. See [AppLayout]. */
  val layout: kotlinx.coroutines.flow.StateFlow<com.lin.agent.core.layout.AppLayout> =
    settings.layout
      .map { com.lin.agent.core.layout.AppLayout.from(it) }
      .stateIn(
        viewModelScope,
        kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000),
        com.lin.agent.core.layout.AppLayout.INSTRUMENT,
      )

  /**
   * What the orchestrator may do, as it stands right now.
   *
   * Read from [Tools] rather than built here. It used to be assembled in this ViewModel,
   * which was fine while nothing else needed to know what tools existed - but a settings
   * screen for switching them off has to list them, and tools from an MCP server arrive
   * while the app is running. One list, in one place, that both read.
   *
   * Taken once at the start of a turn and held for the whole of it, so a server appearing
   * mid-answer cannot change the tools half way through.
   */
  private val registry
    get() = tools.registry.value

  private val _state = MutableStateFlow(ConversationState(messages = restored()))
  val state: StateFlow<ConversationState> = _state.asStateFlow()

  /**
   * The reply written but not sent.
   *
   * Exposed straight from the relay rather than copied into the screen's state, so there is
   * exactly one answer to "is something waiting to be sent" and the Send button cannot be
   * looking at a stale copy of it.
   */
  val stagedReply = relay.staged

  /** The one call to somebody else's server waiting on a tap. See [McpConfirmations]. */
  val pendingCall = confirmations.pending

  /**
   * Runs the call the person has just agreed to, and says how it went.
   *
   * The turn that asked for it has long since finished, so there is nowhere to feed the result
   * back to the model - and that is fine, because the model was told it was staged and told not
   * to claim otherwise. The person is the one who needs to know, so the outcome goes to the
   * screen: quietly when it worked, loudly when it did not. Saying nothing after a tap on Send
   * would read as sent, which on the one feature whose whole point is knowing what went out is
   * the one thing it must not do.
   */
  fun sendPendingCall() {
    viewModelScope.launch {
      when (val outcome = confirmations.send()) {
        null -> Unit
        is ToolResult.Ok ->
          _state.update { it.copy(notice = appContext.getString(R.string.mcp_call_sent)) }
        is ToolResult.Failed ->
          _state.update {
            it.copy(error = appContext.getString(R.string.mcp_call_failed, outcome.message))
          }
      }
    }
  }

  fun discardPendingCall() = confirmations.discard()

  /**
   * Sends it, or says why not.
   *
   * [NotificationRelay.send] can fail for reasons nobody here controls - the notification was
   * dismissed while the card was on screen, or the app that posted it died and took its pending
   * intent with it. Dropping that answer would leave the card sitting there after a tap, which
   * reads as sent. On a feature whose whole point is that you know exactly what went out, a
   * failure has to be louder than nothing.
   */
  fun sendStagedReply(context: android.content.Context) {
    if (!relay.send(context)) {
      _state.update { it.copy(error = context.getString(R.string.reply_failed)) }
      relay.discard()
    }
  }

  fun discardStagedReply() = relay.discard()

  /** Past conversations, newest first, for the drawer. */
  val chats = history.chats

  /** The conversation on screen, so the drawer can mark it. */
  val currentChatId: String?
    get() = saved[KEY_CONVERSATION_ID]

  /**
   * The channel the conversation on screen belongs to, or empty for the main chat.
   *
   * A flow rather than a getter like [currentChatId], because the drawer and the composer
   * both show which channel this is and have to follow it changing; nothing else on the
   * screen changes when it does, so there would be nothing to make them look again.
   *
   * It is kept in the saved state beside the conversation id, so the channel survives the
   * screen being rebuilt and - more to the point - stays put when the half hour runs out and
   * a fresh conversation starts underneath: a new conversation in a channel is still in it.
   */
  val channel: StateFlow<String> = saved.getStateFlow(KEY_CHANNEL, "")

  /**
   * Moves to a channel and starts a conversation there. Empty goes back to the main chat.
   *
   * There is nothing to create: a channel is the conversations in it (see
   * [com.lin.agent.core.history.channelsOf]), so talking in one is what makes it. Until the
   * first message is sent nobody but the person looking at the screen knows it exists, which
   * is also why a channel opened by mistake needs no undoing.
   */
  fun openChannel(name: String) {
    // Always a fresh conversation, even when the channel is the one already open: this is
    // also what the drawer's own "new chat" does, and stopping because the channel had not
    // changed would make that button do nothing every second time it was pressed.
    saved[KEY_CHANNEL] = channelName(name)
    startNewConversation()
  }

  /**
   * Puts a past conversation in a channel, or back in the main chat with an empty [channel].
   *
   * The conversation itself is untouched - same id, same lines, same time - so this does not
   * disturb where it sits in the drawer, and the one on screen stays on screen.
   */
  fun moveChat(id: String, channel: String) {
    val chat = history.find(id) ?: return
    val to = channelName(channel)
    if (chat.channel == to) return
    history.save(chat.copy(channel = to))
    if (id == saved.get<String>(KEY_CONVERSATION_ID)) saved[KEY_CHANNEL] = to
  }

  /**
   * Gives a channel another name, carrying its conversations across.
   *
   * Nothing stops the new name being one already in use: that merges the two, which is what
   * somebody renaming "Work" to "Job" when "Job" exists means by it.
   */
  fun renameChannel(from: String, to: String) {
    val renamed = channelName(to)
    if (renamed.isEmpty()) return
    for (chat in chatsIn(history.chats.value, from)) history.save(chat.copy(channel = renamed))
    if (channel.value.equals(from.trim(), ignoreCase = true)) saved[KEY_CHANNEL] = renamed
  }

  /**
   * Brings back a past conversation, where it was left.
   *
   * The one on screen is saved first, so opening another never loses it. Marked as just active,
   * or the half-hour boundary in [conversationNow] would clear it again on the next message.
   */
  fun openChat(id: String) {
    if (_state.value.inProgress) stop()
    val chat = history.find(id) ?: return
    saved.get<String>(KEY_CONVERSATION_ID)?.let { captureNow(it) }
    saved[KEY_CONVERSATION_ID] = chat.id
    // Opening a conversation goes to where it was held: answering in the main chat a thing
    // that was asked in a channel would file the next message away from the one before it.
    saved[KEY_CHANNEL] = chat.channel
    saved[KEY_LAST_ACTIVE] = System.currentTimeMillis()
    speaker.stop()
    stopListening()
    val messages =
      chat.lines.map { Message(if (it.fromUser) Message.Role.USER else Message.Role.ASSISTANT, it.text) }
    _state.update {
      it.copy(
        messages = messages,
        attached = emptyList(),
        streaming = "",
        thinking = "",
        error = "",
        shows = emptyList(),
        toolRuns = emptyList(),
      )
    }
    saved[KEY_ROLES] = ArrayList(messages.map { it.role.name })
    saved[KEY_TEXTS] = ArrayList(messages.map { it.text })
  }

  /** Forgets a past conversation. Deleting the one on screen starts a fresh one. */
  fun deleteChat(id: String) {
    history.delete(id)
    if (id == saved.get<String>(KEY_CONVERSATION_ID)) {
      saved[KEY_CONVERSATION_ID] = java.util.UUID.randomUUID().toString()
      _state.update { it.copy(messages = emptyList(), streaming = "", error = "", toolRuns = emptyList()) }
      saved[KEY_ROLES] = ArrayList<String>()
      saved[KEY_TEXTS] = ArrayList<String>()
    }
  }

  /**
   * Takes on a file or a picture for the next message.
   *
   * Read here rather than when the message is sent, so a file that cannot be read says so
   * while the person is still looking at the composer - not after they have pressed send and
   * are waiting for an answer about it.
   */
  fun attach(uri: android.net.Uri, asPicture: Boolean, context: android.content.Context) {
    viewModelScope.launch {
      val result =
        if (asPicture) attachments.picture(uri, context) else attachments.document(uri, context)
      result
        .onSuccess { item -> _state.update { it.copy(attached = it.attached + item, error = "") } }
        .onFailure { failure ->
          _state.update { it.copy(error = failure.message ?: "That could not be attached.") }
        }
    }
  }

  fun detach(item: Attachment) = _state.update { it.copy(attached = it.attached - item) }

  /** A picture made inside the app - a cut-out - joining the next message. */
  /** Yoru asking for the cut-out editor on a photo; the screen opens it. */
  val cutOutRequests = photoDesk.cutOut

  fun attachPicture(item: Attachment.Picture) = _state.update { it.copy(attached = it.attached + item, error = "") }

  /**
   * Ends this conversation and begins another.
   *
   * Added because the half-hour boundary left nobody any way to say "that is finished" - the
   * only way to start again was to put the phone down and wait, which is not a thing to make
   * somebody do. It also ends a conversation that has grown long, which is the cheapest way
   * to get the model's full attention back.
   *
   * The one being left is recorded first, so starting a new one never loses the last.
   */
  fun startNewConversation() {
    // A new conversation is the moment to look again at what this phone can reach.
    reachNow = null
    saved.get<String>(KEY_CONVERSATION_ID)?.let { captureNow(it) }
    saved[KEY_CONVERSATION_ID] = java.util.UUID.randomUUID().toString()
    saved[KEY_LAST_ACTIVE] = System.currentTimeMillis()
    speaker.stop()
    stopListening()
    _state.update {
      it.copy(
        messages = emptyList(),
        attached = emptyList(),
        streaming = "",
        thinking = "",
        error = "",
        shows = emptyList(),
        toolRuns = emptyList(),
      )
    }
    persist(emptyList())
  }

  /** The microphone, so leaving or sending closes it. */
  private var listening: Job? = null

  /** How the question in flight arrived. Decides whether the answer is spoken. */
  private var asked = Asked.TYPED

  init {
    // Coming back to an old conversation opens a new chat rather than the old one. The old one
    // is in the history drawer; it is not cleared, only put away. A conversation still within
    // the half hour - a fold, a quick switch to another app - is kept on screen.
    if (_state.value.messages.isNotEmpty()) {
      val last: Long = saved[KEY_LAST_ACTIVE] ?: 0L
      if (TrainingData.startsNewConversation(last, System.currentTimeMillis())) startNewConversation()
    }
    refreshReadiness()
    // Asked once, in the background, so a server's tools are in the list by the time anybody
    // types. Failures are reported on the settings screen rather than here: a server that is
    // asleep should cost its own tools and nothing else, least of all the first screen.
    viewModelScope.launch { runCatching { mcp.refresh() } }
    // The periodic check is re-synced at launch as well as when the list changes, because
    // WorkManager's queue does not survive the app's data being cleared and a routine that
    // silently stopped running is worse than one that never existed.
    viewModelScope.launch {
      runCatching {
        com.lin.agent.model.Routines.sync(appContext, tasksFrom(settings.standingTasks.first()))
      }
    }
    // Reminders go back on the clock here as well as after a reboot. The boot broadcast is
    // the reliable path, but it is not the only way a phone loses its alarms - a force stop,
    // a battery optimiser, a restore onto another phone - and arming an alarm that is already
    // armed costs nothing.
    viewModelScope.launch { runCatching { reminders.rearm() } }
    // Stop on the background conversation's notification ends it here too.
    viewModelScope.launch {
      com.lin.agent.voice.VoiceSession.stops.collect {
        stopListening()
        speaker.stop()
        stop()
      }
    }
    // The small action model is loaded while the person is still reading the screen.
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) { runCatching { quickActions.warm() } }
    viewModelScope.launch {
      runCatching {
        val persona = personaOrDefault(personaFrom(settings.persona.first()))
        _state.update { it.copy(name = persona[Answers.NAME.id]?.firstOrNull().orEmpty()) }
      }
    }
  }

  /**
   * Acts on a summon, exactly once.
   *
   * Summoned as the assistant means somebody held the power button, or said "Hey Yoru", and
   * there is no keyboard in either - so the microphone opens. Said words arrive already spoken
   * and are simply asked: making somebody repeat the question they just asked is slower than
   * not having a wake word at all. Opened from the launcher, neither happens.
   *
   * The guard is the part worth having. The screen's start-up effect runs again whenever the
   * screen is recreated, and on a foldable that is every time the device is opened - so
   * unfolding the phone after a wake-word question used to ask it a second time. [token]
   * identifies the summon rather than the words, so a repeated question still goes and a
   * recreated screen does not. Remembered in saved state, because that is what survives the
   * recreation it has to outlive.
   */
  fun onSummoned(token: String, spoken: String, launch: Launch, microphoneGranted: Boolean) {
    if (Summon.alreadyHandled(saved.get<String>(KEY_SUMMON), token)) return
    saved[KEY_SUMMON] = token
    if (spoken.isNotBlank()) {
      send(spoken, spoken = true)
    } else if (shouldListenOnLaunch(launch, microphoneGranted)) {
      startListening()
    }
  }

  /** Opens the microphone and sends what it hears. */
  /**
   * Starts loading only what is actually going to answer.
   *
   * Hung off the readiness check, which already runs when the app opens and asks the server
   * whether it is there. That answer decides: while the server is reachable the phone's model
   * is left alone entirely, because loading gigabytes of weights for a model that is not going
   * to be asked anything is the whole of the cost and none of the benefit. Warming the server
   * is one small request - it holds its own weights.
   *
   * When the server is not there, the phone is answering and the load is going to happen, so
   * it starts now rather than after the first question. That is where the minutes were.
   */
  private fun warmWhateverAnswers(backend: LlmBackend) {
    if (backend is com.lin.agent.engine.ServerBackend) {
      viewModelScope.launch { runCatching { backends.warmServer() } }
      return
    }
    warmUp()
  }

  /**
   * Starts loading whichever model will answer, ahead of the first question.
   *
   * **Not at launch.** This used to run from `init`, so that the minutes a phone spends
   * reading and preparing weights overlapped with somebody typing. It did overlap - and it
   * also ran when the app was opened to change a setting, glance at a past conversation or
   * check a routine, which is most of the times an app is opened. Several gigabytes of
   * weights being read on every open is felt across the whole phone, and that is what it felt
   * like: Yoru made the device slow the moment it appeared.
   *
   * So it is tied to intent instead of to the app existing. Tapping the composer or the
   * microphone is the first unambiguous sign that a question is coming, and both happen
   * seconds before send - which is where nearly all of the original benefit was.
   *
   * [warmWhateverAnswers] calls this at launch too, but only when the server is not answering
   * and the phone is therefore going to have to. This is the path for the other case: the
   * server was reachable when the app opened and has gone since, or was never configured as
   * the answerer in the first place.
   *
   * Idempotent, because both of those can happen several times before anything is asked, and
   * each call would otherwise queue another load of the same weights.
   */
  fun warmUp() {
    if (!warming.compareAndSet(false, true)) return
    viewModelScope.launch {
      runCatching { backends.warm() }
      runCatching { prepareConversation() }
    }
  }

  private val warming = java.util.concurrent.atomic.AtomicBoolean(false)

  fun startListening() {
    warmUp()
    if (_state.value.listening) return
    // Started here, while the person is tapping the microphone - the one moment Android allows
    // it - so the conversation can carry on if they then leave the app. See VoiceSession.
    viewModelScope.launch {
      if (runCatching { settings.backgroundVoice.first() }.getOrDefault(false)) {
        com.lin.agent.voice.VoiceSession.begin(appContext)
      }
    }
    speaker.stop()
    listening?.cancel()
    _state.update { it.copy(listening = true, heard = "", error = "") }
    listening =
      viewModelScope.launch {
        dictation.listen().collect { event ->
          when (event) {
            is Heard.Partial -> _state.update { it.copy(heard = event.text) }
            is Heard.Final -> {
              _state.update { it.copy(listening = false, heard = "") }
              asked = Asked.SPOKEN
              send(event.text, spoken = true)
            }
            is Heard.Failed -> {
              _state.update { it.copy(listening = false, heard = "", error = event.message) }
              endVoiceSessionIfQuiet()
            }
          }
        }
      }
  }

  fun stopListening() {
    listening?.cancel()
    listening = null
    _state.update { it.copy(listening = false, heard = "") }
    endVoiceSessionIfQuiet()
  }

  /** The background session ends once nothing is being said, heard or answered. */
  private fun endVoiceSessionIfQuiet() {
    val now = _state.value
    if (!now.listening && !now.inProgress) com.lin.agent.voice.VoiceSession.end(appContext)
  }

  /**
   * Re-checks whether a model is available.
   *
   * Called on open and after a download finishes, because the usual sequence is that the app is
   * installed before the model exists - so the conversation has to become possible without a
   * restart.
   */
  fun refreshReadiness(afterDownload: Boolean = false) {
    viewModelScope.launch {
      if (afterDownload) backends.refresh()
      when (val readiness = backends.readiness()) {
        is ChatReadiness.NoModel ->
          _state.update {
            it.copy(missingModel = readiness.suggested, backendId = "", notice = "")
          }
        is ChatReadiness.Ready -> {
          _state.update {
            it.copy(
              missingModel = null,
              backendId = readiness.backend.id,
              notice = readiness.notice,
            )
          }
          warmWhateverAnswers(readiness.backend)
        }
      }
    }
  }

  /** The turn in flight, so Stop has something to stop. */
  private var turn: Job? = null

  /**
   * Stops the answer being written, and keeps what was written.
   *
   * Every assistant has this, and it matters more here than most: a small model that has
   * started down the wrong road will go on down it for a minute, and the only alternative was
   * to wait. What had arrived stays as the answer rather than vanishing - it was read, and
   * somebody who stopped it half way may have stopped it because they had what they needed.
   */
  fun stop() {
    if (!_state.value.inProgress) return
    turn?.cancel()
    turn = null
    speaker.stop()
    val partial = _state.value.streaming.trim()
    val messages =
      if (partial.isEmpty()) _state.value.messages
      else _state.value.messages + Message(Message.Role.ASSISTANT, "$partial …")
    _state.update {
      it.copy(
        messages = messages,
        streaming = "",
        thinking = "",
        inProgress = false,
        // A step that was running when stopped did not finish, and saying "running" forever
        // would be a lie on screen.
        toolRuns = it.toolRuns.map { run -> if (run.state == ToolState.RUNNING) run.copy(state = ToolState.FAILED) else run },
      )
    }
    persist(messages)
  }

  /**
   * Asks the last question again, in place of the answer it got.
   *
   * The answer is removed rather than kept beside a second one. Two answers to one question in
   * the history would both go back to the model on the next turn, and a model shown its own
   * contradiction tends to split the difference. Pictures that rode with the question are not
   * re-sent - they were folded into that turn - which is said here so it is not a surprise.
   */
  fun retry() {
    if (_state.value.inProgress) return
    val messages = _state.value.messages
    val lastAsked = messages.indexOfLast { it.role == Message.Role.USER }
    if (lastAsked < 0) return
    val question = messages[lastAsked].text
    val before = messages.take(lastAsked)
    _state.update { it.copy(messages = before, toolRuns = emptyList(), error = "") }
    persist(before)
    send(question)
  }

  /**
   * Runs a plain command straight away. True when it was done and answered.
   *
   * The model is a round trip to choose the tool and another to say it was done; for a
   * flashlight that is all lag and no judgement. See [com.lin.agent.core.tools.quickCommand].
   */
  private suspend fun quickly(said: String): Boolean {
    // The instant matcher first, then the small on-phone model, then - by returning false -
    // the main model on the server or the phone.
    val command =
      com.lin.agent.core.tools.quickCommand(said)
        ?: runCatching { quickActions.pick(said) }.getOrNull()
        ?: return false

    // Matched - but matching is not the same as being the right thing to do. In the middle of
    // a conversation with a model that is already loaded, the model costs nothing extra and
    // knows what was just said; answering "pause" from a pattern there is how a conversation
    // starts feeling like a vending machine. See answerWithoutModel.
    //
    // One message means this is the first thing said: a summon, a widget, a car tile, a fresh
    // chat. Those have no context to lose and every reason not to wait for weights to load.
    if (
      com.lin.agent.core.route.answererFor(
        matched = true,
        modelReady = backends.modelReadyNow(),
        midConversation = _state.value.messages.size > 1,
      ) != com.lin.agent.core.route.Answerer.COMMANDS
    ) {
      return false
    }
    if (command.tool in withheldThisTurn()) return false
    val tool = registry.find(AgentRole.ORCHESTRATOR, command.tool) ?: return false
    val before = _state.value.toolRuns
    _state.update { it.copy(toolRuns = before + ToolRun(tool.name, ToolState.RUNNING)) }
    val result = runCatching { tool.run(command.arguments) }.getOrNull()
    if (result !is com.lin.agent.engine.ToolResult.Ok) {
      // Taken back off, so the model's own attempt is the only card.
      _state.update { it.copy(toolRuns = before) }
      return false
    }
    val reply = com.lin.agent.core.tools.quickReply(result.text)
    val complete = _state.value.messages + Message(Message.Role.ASSISTANT, reply)
    _state.update {
      it.copy(
        messages = complete,
        toolRuns = it.toolRuns.settle(tool.name, ok = true, said = result.text),
        streaming = "",
        thinking = "",
        inProgress = false,
        answerer = com.lin.agent.core.route.Answerer.COMMANDS,
      )
    }
    persist(complete)
    val speaking = shouldSpeak(speakWhenNamed(settings.speakWhen.first()), asked, inCar(appContext))
    val carryOn = shouldListenAgain(settings.voiceChat.first(), asked, spoke = speaking)
    if (speaking) {
      _state.update { it.copy(speaking = true) }
      speaker.say(
        reply,
        whenDone = {
          _state.update { it.copy(speaking = false) }
          if (carryOn) startListening() else endVoiceSessionIfQuiet()
        },
      )
    } else {
      endVoiceSessionIfQuiet()
    }
    return true
  }

  /** Reads one answer aloud, whatever the spoken-replies setting says - it was asked for. */
  fun readAloud(text: String) {
    speaker.stop()
    _state.update { it.copy(speaking = true) }
    viewModelScope.launch {
      runCatching { speaker.say(text, whenDone = { _state.update { now -> now.copy(speaking = false) } }) }
        .onFailure { _state.update { now -> now.copy(speaking = false) } }
    }
  }

  /** Stops Yoru mid-sentence. The one thing a person needs while being read a long answer. */
  fun stopSpeaking() {
    speaker.stop()
    _state.update { it.copy(speaking = false) }
    endVoiceSessionIfQuiet()
  }

  fun send(text: String, spoken: Boolean = false) {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || _state.value.inProgress) return
    asked = if (spoken) Asked.SPOKEN else Asked.TYPED
    // Kept where a tool can reach it. One decision depends on the person's own words rather
    // than on the model's reading of them - whether a message should be sent or only written
    // - and that is an action with no undo. See SendMessageTool.
    rememberWhatWasSaid(trimmed)
    speaker.stop()

    // Before the message is added, because this is what decides whether it joins the previous
    // conversation or begins one - and beginning one clears what came before.
    conversationNow()

    // The user's message goes up immediately, before anything is resolved. Choosing a backend
    // can mean asking the server whether it is there, and a message that only appears once that
    // round trip finishes reads as a Send button that did nothing.
    // Documents are folded into the words; pictures ride along as attachments, because only
    // one of those is something a backend needs to know about. See withDocuments.
    val carried = _state.value.attached
    // The newest photo, for "remove the background" to work on. See CutOutTool.
    carried.filterIsInstance<Attachment.Picture>().lastOrNull()?.let { photoDesk.lastPicture = it }
    val outgoing =
      _state.value.messages +
        Message(
          role = Message.Role.USER,
          text = withDocuments(trimmed, carried),
          attachments = carried.filterIsInstance<Attachment.Picture>(),
        )
    _state.update {
      it.copy(
        messages = outgoing,
        attached = emptyList(),
        inProgress = true,
        streaming = "",
        thinking = "",
        error = "",
        toolRuns = emptyList(),
        shows = emptyList(),
      )
    }
    persist(outgoing)

    turn = viewModelScope.launch {
      try {
        // "Flashlight on", "open camera": run at once, with no model in the way. Only when
        // nothing is attached, and only if it worked - a failure goes to the model as before,
        // which can explain it or try another way.
        if (carried.isEmpty() && quickly(trimmed)) return@launch
        val readiness = backends.readiness()
        var backend =
          (readiness as? ChatReadiness.Ready)?.backend
            ?: run {
              _state.update {
                it.copy(
                  inProgress = false,
                  missingModel = (readiness as? ChatReadiness.NoModel)?.suggested,
                  error = "There is no model to answer with yet.",
                )
              }
              return@launch
            }
        var noticeNow = (readiness as ChatReadiness.Ready).notice
        var canFallBack = true
        // Measured from here: everything between the question going in and the answer coming
        // out, split so that a load, a long prompt and a slow model cannot be mistaken for
        // each other. See [TurnTiming].
        val askedAt = android.os.SystemClock.elapsedRealtime()
        var firstTokenAt = 0L
        var tokenCount = 0
        val wantsTiming = runCatching { settings.showTiming.first() }.getOrDefault(false)
        _state.update { it.copy(showTiming = wantsTiming, timing = com.lin.agent.core.diag.TurnTiming()) }
        // Two different waits, said as two different things. Reading the weights is minutes
        // and is worth naming; everything after that is the model reading the question and
        // the list of what it can do, which is seconds. Until this they were one silence with
        // the same three dots, and a wait nobody can account for reads as a hang.
        val phone = backend as? com.lin.agent.engine.OnDeviceBackend
        val wantsPictures = carried.any { it is Attachment.Picture }
        val loading = phone != null && (!phone.isLoaded || (wantsPictures && !phone.isLoadedForPictures))
        _state.update {
          it.copy(
            preparing = if (loading) Preparing.LOADING else Preparing.READING,
            loadingModel = if (loading) com.lin.agent.core.history.shortModelName(phone!!.id) else "",
          )
        }
        // The engine says when the weights are in; nothing else can. Polling a boolean a few
        // times a second for the length of a load costs nothing next to the load.
        if (loading && phone != null) {
          viewModelScope.launch {
            while (_state.value.preparing == Preparing.LOADING) {
              if (phone.isLoaded && (!wantsPictures || phone.isLoadedForPictures)) {
                _state.update { it.copy(preparing = Preparing.READING, loadingModel = "") }
                break
              }
              kotlinx.coroutines.delay(400)
            }
          }
        }

        // Run again on the phone when the server drops out half way through a turn.
        //
        // Deciding who answers happens once, before the first token, and a server that was
        // reachable then can be gone by the time the question is sent - a phone that moved off
        // the wifi the server is on is the ordinary case, not an edge one. Until this loop that
        // turn ended as an error card, and the stand-in everybody was promised only arrived if
        // somebody tapped Try again. Now the failure re-decides and the phone answers the same
        // question, with a notice saying so.
        //
        // Once only. The phone is the last resort, so a failure there is a real failure and
        // showing it is the honest thing to do.
        while (true) {
        var fellBackTo: LlmBackend? = null
        // A model with no vision, handed a picture, answers about the question alone and sounds
        // entirely confident. Nothing on screen would suggest it never saw the thing.
        val unseen = picturesNotSeen(carried, backend.capabilities.supportsImages)
        _state.update {
          it.copy(notice = listOf(noticeNow, unseen).filter { line -> line.isNotBlank() }.joinToString(" "))
        }

          // Worked out once and used twice: the prompt describes exactly the tools the turn
        // will be given, so it can neither promise one that was withheld nor stay silent
        // about one that is there.
        val withheld = withheldThisTurn()
        val offered = registry.forRole(AgentRole.ORCHESTRATOR).filterNot { it.name in withheld }

        val builder = StringBuilder()
        // Read per turn rather than held, so changing the level applies to the next question
        // instead of the next launch.
        val thinkingBuilder = StringBuilder()
        TurnLoop(
            backend = backend,
            registry = registry,
            role = AgentRole.ORCHESTRATOR,
            systemPrompt = promptForToday(offered),
            reasoning = reasoningNamed(settings.reasoning.first()),
            // Nothing to hand work to means `delegate` is not offered at all. Left in the
            // list it costs a whole exchange on questions a 2B model was always going to
            // answer itself - it writes a brief, is told there is no server, and then writes
            // the answer - which is twice the wait and a failed tool card for nothing.
            withhold = withheld,
          )
          .run(outgoing)
          .collect { event ->
            when (event) {
              is LoopEvent.Token -> {
                if (firstTokenAt == 0L) firstTokenAt = android.os.SystemClock.elapsedRealtime()
                tokenCount++
                builder.append(event.text)
                _state.update { it.copy(streaming = builder.toString(), loadingModel = "", preparing = Preparing.NONE) }
              }
              // Shown as it arrives, for the same reason tool activity is: thinking is paid for
              // in silence before the first word, and silence is indistinguishable from a hang.
              is LoopEvent.Thought -> {
                thinkingBuilder.append(event.text)
                _state.update { it.copy(thinking = thinkingBuilder.toString(), preparing = Preparing.NONE) }
              }
              // Shown while it runs. A delegated task can take a minute on a big model, and
              // silence for a minute is indistinguishable from the app having given up.
              is LoopEvent.ToolStarted ->
                _state.update {
                  it.copy(
                    toolRuns = it.toolRuns + ToolRun(event.name, ToolState.RUNNING),
                    loadingModel = "",
                    preparing = Preparing.NONE,
                  )
                }
              is LoopEvent.ToolFinished ->
                _state.update {
                  it.copy(
                    // The last running one of that name becomes what it became. Matched by name
                    // rather than by position, because a turn can run two tools at once.
                    toolRuns = it.toolRuns.settle(event.name, event.ok, event.said),
                    shows = it.shows + event.shows,
                    // A failure that is only a missing permission is worth one button rather
                    // than a sentence relayed through the model. Kept once set: two tools
                    // failing for the same grant must not clear the offer.
                    needsPermission =
                      it.needsPermission.ifEmpty {
                        if (event.ok) "" else missingGrantFor(event.name)
                      },
                  )
                }
              is LoopEvent.Done -> {
                val complete = outgoing + Message(Message.Role.ASSISTANT, event.text)
                _state.update {
                  // backendId again: it only names the accelerator once the engine has settled on
                  // one, which happens during the first turn rather than when readiness was read.
                  it.copy(
                    messages = complete,
                    streaming = "",
                    thinking = "",
                    inProgress = false,
                    loadingModel = "",
                    preparing = Preparing.NONE,
                    backendId = backend.id,
                    answerer = com.lin.agent.core.route.answererOf(backend.id),
                    timing = timingNow(backend, askedAt, firstTokenAt, tokenCount),
                  )
                }
                persist(complete)
                // In a car a spoken question gets a spoken answer whatever the switch says -
                // an answer only on screen is no answer to somebody driving.
                val speaking =
                  shouldSpeak(speakWhenNamed(settings.speakWhen.first()), asked, inCar(appContext))
                val carryOn =
                  shouldListenAgain(settings.voiceChat.first(), asked, spoke = speaking)
                if (speaking) {
                  // The microphone reopens from the engine's own "finished" callback rather
                  // than after a guessed delay: opened a moment too early it hears Yoru, and a
                  // delay long enough to be safe is long enough to feel broken.
                  _state.update { it.copy(speaking = true) }
                  speaker.say(
                    event.text,
                    whenDone = {
                      _state.update { it.copy(speaking = false) }
                      if (carryOn) startListening() else endVoiceSessionIfQuiet()
                    },
                  )
                } else {
                  endVoiceSessionIfQuiet()
                }
              }
              is LoopEvent.Failed -> {
                // The server failed, so what was decided about it is no longer trusted: this
                // looks again, and if the server really has gone the phone takes the turn.
                val serverTrouble = com.lin.agent.core.text.serverMayBeGone(event.message)
                if (serverTrouble) {
                  runCatching { backends.refresh() }
                  if (canFallBack) {
                    val again = runCatching { backends.readiness() }.getOrNull()
                    // Only the phone counts. A server that answers the reachability check again
                    // would send this straight back to the failure it just had.
                    fellBackTo =
                      (again as? ChatReadiness.Ready)?.backend?.takeIf { !backends.serverIsAnswering() }
                    noticeNow = (again as? ChatReadiness.Ready)?.notice.orEmpty()
                  }
                }
                if (fellBackTo != null) {
                  // Nothing of the failed attempt is kept: its half-written answer, its thinking
                  // and its tool cards all belonged to a turn that did not happen.
                  _state.update {
                    it.copy(streaming = "", thinking = "", toolRuns = emptyList(), error = "")
                  }
                  return@collect
                }
                val shown =
                  if (event.detail.isBlank() || event.detail.trim() == event.message.trim()) {
                    event.message
                  } else {
                    "${event.message}\n\n${event.detail}"
                  }
                _state.update {
                  it.copy(
                    streaming = "",
                    thinking = "",
                    inProgress = false,
                    loadingModel = "",
                    preparing = Preparing.NONE,
                    error = shown,
                    backendId = backend.id,
                  )
                }
                endVoiceSessionIfQuiet()
              }
            }
          }
        val next = fellBackTo ?: break
        backend = next
        // One fall back only.
        canFallBack = false
        }
      } catch (stopped: kotlinx.coroutines.CancellationException) {
        throw stopped
      } catch (failure: Throwable) {
        // A turn must not be able to close the app, and until this one line it could. Every
        // part of answering runs inside this coroutine - reading which backend is ready, the
        // engine itself, every tool the model calls, the speech engine at the end - and an
        // exception from any of them went straight past the ViewModel to the uncaught handler.
        // From the outside that is "the app crashes when I tap that card": no error, no
        // answer, nothing in the conversation, and nothing the person can tell us afterwards.
        //
        // Throwable rather than Exception on purpose. The failure most likely to arrive here
        // is an OutOfMemoryError from loading a model into a phone that has no room for it,
        // and that is an Error - caught nowhere by a `catch (e: Exception)`.
        //
        // Reported, not swallowed. The text goes where errors already go on screen, and a
        // copy goes into the report the recovery screen shows, so the next one of these is
        // something somebody can read back to us rather than a disappearance.
        android.util.Log.e("LinConversation", "The turn failed", failure)
        runCatching {
          com.lin.agent.core.diag.CrashReport.note(
            appContext,
            "turn",
            failure.stackTraceToString(),
          )
        }
        _state.update {
          it.copy(
            streaming = "",
            thinking = "",
            inProgress = false,
            error =
              "Something went wrong part-way through answering: " +
                describe(failure) +
                ". Nothing was lost - ask again.",
          )
        }
      }
    }
  }

  /**
   * The permission [toolName] needed and did not have, or empty.
   *
   * Checked here rather than trusted from the failure, because a tool fails for many reasons
   * and only one of them is fixable by a button. Offering "Allow location" for a weather
   * service that was simply unreachable would be a button that changes nothing.
   */
  private fun missingGrantFor(toolName: String): String {
    val permission = permissionNeededBy(toolName) ?: return ""
    val granted =
      runCatching { appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED }
        .getOrDefault(true)
    return if (granted) "" else permission
  }

  /** Called once the dialog has been answered, whichever way. */
  fun permissionAnswered() = _state.update { it.copy(needsPermission = "") }

  /**
   * The last thing the person themselves said.
   *
   * Read for one decision and one only: whether sending a message was asked for, as opposed
   * to writing one. That has to come from their words rather than from the model's reading of
   * them - a 2B model asked "did they want it sent?" says yes, because that is the helpful
   * answer, and sending cannot be undone. See
   * [com.lin.agent.core.screen.soundsLikeSendIt].
   */
  private fun rememberWhatWasSaid(text: String) {
    lastSaidHolder.text = text
  }

  /**
   * Tools that exist but must not be offered on this turn.
   *
   * Two reasons, and they are different in kind. `delegate` is withheld whenever handing
   * work over would buy nothing - see [delegationIsWorthIt], which covers both having no
   * server at all and the server already being the one answering. The rest are withheld
   * because the person switched them off, which is their decision and needs no
   * justification from here.
   *
   * Read per turn rather than held, so a switch flipped in settings applies to the next
   * question rather than the next launch.
   */
  private suspend fun withheldThisTurn(): Set<String> {
    val off = disabledFrom(runCatching { settings.disabledTools.first() }.getOrNull())
    val worthIt =
      delegationIsWorthIt(
        hasServerModel = backends.hasServerModel(),
        wantsServerToAnswer = backends.wantsServerToAnswer(),
        serverIsAnswering = backends.serverIsAnswering(),
      )
    return (if (worthIt) off else off + DelegateTool.NAME) + unconfigured()
  }

  /**
   * Tools that exist but have nothing behind them on this phone.
   *
   * Withheld rather than removed, so the settings screen can still list them and say what they
   * would need. Withheld rather than offered, because every tool's name, parameters and
   * guidance is read by the model before the first word of a conversation - so a tool nobody
   * set up costs the wait and then costs the answer, when a small model reaches for it and
   * gets back "that is not set up". See [outOfReach], which decides; this only finds out.
   */
  private suspend fun unconfigured(): Set<String> {
    // Worked out once per conversation, and that is not only to save the work.
    //
    // The tool list is part of what decides which on-device conversation a turn belongs to, so
    // a list that changes between turns throws away the model's whole context and re-reads the
    // system prompt mid-answer - the exact wait this step is about. Two of these checks touch
    // storage or the network and can answer differently a second apart, which would make that
    // happen for no reason anybody could see. Fixing the answer for the conversation makes the
    // shape stable by construction; picking a notes folder takes effect in the next one.
    reachNow?.let { return it }

    val reach =
      com.lin.agent.core.tools.ToolsInReach(
        notes = runCatching { notesFolder.problem() == null }.getOrDefault(false),
        knowledge = runCatching { qdrant.configured() }.getOrDefault(false),
        fetching = runCatching { firecrawl.configured() }.getOrDefault(false),
        browser = runCatching { kitesurf.available() }.getOrDefault(false),
        embedder = runCatching { embedders.present() }.getOrDefault(false),
        // Delegation has its own rule - it is about whether handing work over is worth it, not
        // about whether it could happen - so it is decided above and passed in as already true.
        delegate = true,
        screen = runCatching { com.lin.agent.screen.accessibilityGranted(appContext) }.getOrDefault(false),
        photos = runCatching { immich.configured() }.getOrDefault(false),
        cloud = runCatching { cloudFiles.configured() }.getOrDefault(false),
      )
    return com.lin.agent.core.tools.outOfReach(reach, DelegateTool.NAME).also { reachNow = it }
  }

  /** What was out of reach when this conversation started. Null until the first turn. */
  @Volatile private var reachNow: Set<String>? = null

  /**
   * Builds the conversation the first turn will need, with the prompt and tools it will use.
   *
   * Worked out exactly as a turn works it out, because a shape that does not match is wasted
   * rather than used. Best effort throughout: nothing here is needed for correctness, and a
   * failure costs only the head start.
   */
  private suspend fun prepareConversation() {
    val phone =
      (backends.readiness() as? ChatReadiness.Ready)?.backend as? com.lin.agent.engine.OnDeviceBackend ?: return
    val withheld = withheldThisTurn()
    val offered = registry.forRole(AgentRole.ORCHESTRATOR).filterNot { it.name in withheld }
    val request =
      com.lin.agent.engine.TurnRequest(
        messages = emptyList(),
        systemPrompt = promptForToday(offered),
        tools = offered.map { com.lin.agent.engine.ToolSpec(it.name, it.description, it.parametersSchema) },
      )
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { phone.prepare(request) }
  }

  /** What to show for a fault nobody designed for. See [describeFault]. */
  private fun describe(failure: Throwable) =
    describeFault(failure::class.simpleName, failure.message)

  fun dismissError() = _state.update { it.copy(error = "") }

  /** One place Yoru can answer from, for the switcher on the header chip. */
  data class AnswerChoice(val onServer: Boolean, val title: String, val detail: String, val available: Boolean, val selected: Boolean)

  /** Where answers can come from now, and which is in use. Read fresh each time the switcher opens. */
  suspend fun answerChoices(): List<AnswerChoice> {
    val onServer = settings.answerOnServer.first()
    val url = settings.serverUrl.first()
    val serverModel = settings.serverModelName.first()
    val serverReady = url.isNotBlank() && serverModel.isNotBlank()
    val phoneModel =
      com.lin.agent.core.models.ModelCatalog.byName(settings.chatModelName.first())?.takeIf { models.isPresent(it) }
        ?: com.lin.agent.core.models.ModelCatalog.chatModels.firstOrNull { models.isPresent(it) }
    return listOf(
      AnswerChoice(
        onServer = true,
        title = appContext.getString(R.string.switch_server),
        detail =
          if (serverReady) "$serverModel · ${com.lin.agent.core.diag.describeServerAddress(url)}"
          else appContext.getString(R.string.switch_server_unset),
        available = serverReady,
        selected = onServer && serverReady,
      ),
      AnswerChoice(
        onServer = false,
        title = appContext.getString(R.string.switch_phone),
        detail = phoneModel?.name ?: appContext.getString(R.string.switch_phone_unset),
        available = phoneModel != null,
        selected = !onServer || !serverReady,
      ),
    )
  }

  /** Switches where answers come from, and looks again at once so the chip and the next turn agree. */
  fun chooseAnswerer(onServer: Boolean) {
    viewModelScope.launch {
      settings.setAnswerOnServer(onServer)
      backends.refresh()
      refreshReadiness()
    }
  }

  // Saved as two parallel string lists rather than a serialised blob: SavedStateHandle survives a
  // configuration change, and keeping the shape trivial means a format mistake cannot throw during
  // one.
  /**
   * The conversation being had now, starting a new one after a long enough gap.
   *
   * Nothing in this app ends a conversation - the thread simply continues - so there has to be
   * a boundary somewhere for "a conversation" to mean anything at all. Half an hour away is
   * both how people think about it and what keeps the thread from growing past the model's
   * context for ever, which it otherwise does.
   *
   * Starting a new one clears what came before, which is visible: the scrollback goes. That is
   * the cost of the boundary and it buys two things - a corpus of complete conversations rather
   * than thirty prefixes of one, and turns that do not get slower all week.
   */
  private fun conversationNow(): String {
    val now = System.currentTimeMillis()
    val last: Long = saved[KEY_LAST_ACTIVE] ?: 0L
    val existing: String? = saved[KEY_CONVERSATION_ID]

    val id =
      if (existing == null || TrainingData.startsNewConversation(last, now)) {
        // The one that just ended is recorded before it is let go of, so a conversation is never
        // lost by walking away from it for an hour.
        if (existing != null) captureNow(existing)
        val fresh = java.util.UUID.randomUUID().toString()
        saved[KEY_CONVERSATION_ID] = fresh
        _state.update { it.copy(messages = emptyList(), streaming = "", error = "") }
        persist(emptyList())
        fresh
      } else {
        existing
      }
    saved[KEY_LAST_ACTIVE] = now
    return id
  }

  /**
   * Writes the current conversation into the training archive, if that is turned on.
   *
   * Keyed by the conversation's id, so continuing one replaces its record rather than leaving a
   * second partial copy of it - see [com.lin.agent.core.training.TrainingArchive].
   */
  private fun captureNow(conversationId: String) {
    val turns = _state.value.messages.map(::asTrainingTurn)
    viewModelScope.launch {
      if (!settings.keepTranscripts.first()) return@launch
      archive.record(conversationId, turns)
      archive.packIfReady(currentId = saved[KEY_CONVERSATION_ID])
    }
  }

  private fun asTrainingTurn(message: Message) =
    TrainingTurn(
      role =
        when (message.role) {
          Message.Role.USER -> TrainingTurn.Role.USER
          Message.Role.ASSISTANT -> TrainingTurn.Role.ASSISTANT
          Message.Role.SYSTEM -> TrainingTurn.Role.SYSTEM
          Message.Role.TOOL -> TrainingTurn.Role.TOOL
        },
      text = message.text,
      toolName = message.toolName,
    )

  /**
   * The orchestrator prompt with today's date in front of it.
   *
   * Without this the model has no idea what day it is, which makes "put it in the calendar
   * tomorrow" impossible to get right - it was guessing, and a 2B model's guess at the date is
   * a year out as often as not.
   *
   * Day resolution, and that is load-bearing rather than lazy. The system prompt is part of
   * what decides which conversation a turn can be sent to on-device, so a prompt carrying the
   * time of day would build a fresh conversation every minute and throw the history away with
   * it. The date changes once a day, which costs one rebuild.
   */
  /**
   * The system prompt for this turn: the date, who the user is, and what Yoru can do.
   *
   * All three parts are built rather than written down. The capability half used to be a
   * constant listing every tool and how to treat it, and by the time it was replaced it
   * still said Yoru could not change Wi-Fi - which Shizuku had made untrue - and said nothing
   * about the six tools added after it was written. A prompt assembled from the tools
   * actually on offer cannot drift from them. See [capabilityPrompt].
   *
   * The personal half is whatever the user answered in the quiz, or the answers Yoru ships
   * with when they have not taken it - see [DEFAULT_PERSONA]. It is never empty, because an
   * assistant that has to be told who it is talking to in every conversation is one nobody
   * finishes setting up.
   */
  private suspend fun promptForToday(offered: List<AgentTool>): String {
    val who =
      personaPrompt(
        personaOrDefault(personaFrom(runCatching { settings.persona.first() }.getOrNull()))
      )
    // Examples of how the user writes, when they asked for drafts to sound like them. Built
    // from their own past messages to Yoru, because nobody can describe their own style and a
    // few real sentences do more than a paragraph about tone. Worked out once per
    // conversation with everything else - see [reachNow] - so it cannot change the prompt
    // mid-chat and throw the model's context away.
    val style =
      if (runCatching { settings.writeLikeMe.first() }.getOrDefault(false)) {
        val mine =
          runCatching { history.chats.value.flatMap { chat -> chat.lines.filter { it.fromUser }.map { it.text } } }
            .getOrDefault(emptyList())
        com.lin.agent.core.persona.styleNote(com.lin.agent.core.persona.styleSamples(mine))
      } else ""

    // Which channel a tool should file something under, set here because this is the one place
    // that runs at the start of every turn and knows both. The engine runs the tools and
    // deliberately knows nothing about screens.
    whereWeAre.channel = channel.value

    // Where this conversation is filed, and what the user has asked for there. Read here rather
    // than carried on the conversation, so a channel renamed or a note changed takes effect on
    // the next conversation in it without touching any history.
    val here = channel.value
    val note =
      if (here.isBlank()) ""
      else
        com.lin.agent.core.history.channelPrompt(
          here,
          com.lin.agent.core.history.channelNote(
            runCatching { settings.channelNotes.first() }.getOrDefault(emptyMap()),
            here,
          ),
        )

    return com.lin.agent.core.persona.yoruPrompt(
      today = todayLine(System.currentTimeMillis()),
      persona = listOf(who, style).filter { it.isNotBlank() }.joinToString(" "),
      capabilities = capabilityPrompt(offered),
      channel = note,
    )
  }

  /**
   * What the turn cost, in the three parts.
   *
   * The load is taken from the backend rather than timed here, because only the engine knows
   * whether this turn waited for one: a question asked against weights that were already in
   * memory must report no load at all.
   */
  private fun timingNow(
    backend: com.lin.agent.engine.LlmBackend,
    askedAt: Long,
    firstTokenAt: Long,
    tokens: Int,
  ): com.lin.agent.core.diag.TurnTiming {
    val now = android.os.SystemClock.elapsedRealtime()
    val loadMs = (backend as? com.lin.agent.engine.OnDeviceBackend)?.takeLoadMillis() ?: 0L
    return com.lin.agent.core.diag.TurnTiming(
      loadMs = loadMs,
      firstTokenMs = if (firstTokenAt == 0L) 0 else (firstTokenAt - askedAt - loadMs).coerceAtLeast(0),
      generateMs = if (firstTokenAt == 0L) 0 else now - firstTokenAt,
      tokens = tokens,
    )
  }

  private fun persist(messages: List<Message>) {
    saved[KEY_ROLES] = ArrayList(messages.map { it.role.name })
    saved[KEY_TEXTS] = ArrayList(messages.map { it.text })
    // Into the history as well: what was said by either side, not tool results or prompts.
    val id = saved.get<String>(KEY_CONVERSATION_ID) ?: return
    val lines =
      messages
        .filter { (it.role == Message.Role.USER || it.role == Message.Role.ASSISTANT) && it.text.isNotBlank() }
        .map { com.lin.agent.core.history.SavedLine(it.role == Message.Role.USER, it.text) }
    if (lines.none { it.fromUser }) return
    history.save(
      com.lin.agent.core.history.SavedChat(
        id,
        com.lin.agent.core.history.chatTitle(lines),
        System.currentTimeMillis(),
        lines,
        channel.value,
      )
    )
  }

  private fun restored(): List<Message> {
    val roles: ArrayList<String> = saved[KEY_ROLES] ?: return emptyList()
    val texts: ArrayList<String> = saved[KEY_TEXTS] ?: return emptyList()
    if (roles.size != texts.size) return emptyList()
    return roles.indices.mapNotNull { i ->
      val role = Message.Role.entries.firstOrNull { it.name == roles[i] } ?: return@mapNotNull null
      Message(role, texts[i])
    }
  }

  /**
   * Called when the screen goes away, so a finished conversation can be read for memories.
   *
   * Here rather than in `onCleared`, which does not run when the app is merely backgrounded -
   * and backgrounded is what "the conversation is over" usually looks like. Enqueued rather
   * than run: the model takes long enough that doing it on the way out would hold the app
   * open, and nothing is waiting for the result.
   */
  fun onStopped() {
    val messages = _state.value.messages

    // The training copy first, and on its own terms. It is a different feature with a different
    // switch and a much lower bar - a two-message exchange is a perfectly good training
    // example, while it is nothing to write a memory about - so it must not sit behind the
    // digest's threshold or the digest's setting.
    saved.get<String>(KEY_CONVERSATION_ID)?.let { captureNow(it) }

    if (messages.size < Digest.MIN_MESSAGES) return
    viewModelScope.launch {
      if (!settings.digestConversations.first()) return@launch
      conversationLog.write(messages)
      work.enqueueUniqueWork(
        DIGEST_WORK,
        // Replace: a newer conversation supersedes an older one that has not been read yet,
        // and the log holds one at a time anyway.
        ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<DigestWorker>()
          .setConstraints(
            // Nothing waits on this, so it can wait for the phone to be idle-ish. No network
            // constraint: the model it uses is on the phone.
            Constraints.Builder()
              .setRequiresBatteryNotLow(true)
              .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
              .build()
          )
          .build(),
      )
    }
  }

  override fun onCleared() {
    // Closing the app mid-answer keeps what was written so far: stop() puts the partial answer
    // into the conversation and the history, where the drawer has it. The next launch opens a
    // new chat, and nothing said is lost.
    stop()
    // The microphone and the voice both stop with the screen. Neither is something to leave
    // running because a view model was discarded.
    stopListening()
    speaker.stop()
    super.onCleared()
  }

  private companion object {
    const val DIGEST_WORK = "digest"

    const val KEY_ROLES = "conversation_roles"
    const val KEY_TEXTS = "conversation_texts"
    const val KEY_CONVERSATION_ID = "conversation_id"
    const val KEY_CHANNEL = "conversation_channel"
    const val KEY_LAST_ACTIVE = "conversation_last_active"
    const val KEY_SUMMON = "conversation_summon"
  }
}

/** Failures that mean the server, not the phone's model, was the problem. */
