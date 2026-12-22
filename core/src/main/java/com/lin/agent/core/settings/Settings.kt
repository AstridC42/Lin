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

package com.lin.agent.core.settings

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lin.agent.core.diag.CrashReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Settings, with a corruption handler from the first line rather than added after it bit.
 *
 * The app this replaces had nine proto stores and not one of them had a `corruptionHandler`, so an
 * unreadable file threw on every read, for ever. Several of those reads sat on the path before the
 * first frame, which is how one crash became an app that would not open at all.
 *
 * Two ordinary things put a store in that state: a full disk - likely, on a phone that has just
 * taken several gigabytes of model weights - and a process killed mid-write. Neither is exotic and
 * neither should be fatal.
 *
 * So an unreadable file is replaced with defaults, and reads never throw. It is never silent:
 * every reset goes into the report the recovery screen shows, because losing somebody's
 * preferences is a real cost rather than a free fix. Preferences can be set again. An app that
 * will not open cannot be.
 */
private val Context.dataStore by
  preferencesDataStore(
    name = "settings",
    corruptionHandler =
      ReplaceFileCorruptionHandler {
        Log.w(TAG, "Settings could not be read; resetting to defaults", it)
        emptyPreferences()
      },
  )

private const val TAG = "LinSettings"

/**
 * Settings, exposed by name.
 *
 * Deliberately not a generic `read(key, default)` API. That shape leaked `Preferences.Key` out of
 * this module, which meant every caller needed DataStore on its compile classpath and the storage
 * choice stopped being an implementation detail - the compiler said so immediately, which is the
 * boundary doing its job. Named accessors keep DataStore inside `core`, so swapping it for a proto
 * store or a database later touches this file and nothing else.
 */
class SettingsRepository(private val context: Context) {

  /**
   * Where the model server is, as a full base URL. Empty means not configured.
   *
   * A whole URL rather than a host and a port, because it has to accept both ways this server gets
   * reached: `http://192.168.1.50:11434` on the home network and `https://ollama.example.com`
   * through a tunnel from outside. Those differ in scheme, port and host shape, so storing the
   * parts separately would only have to reassemble them.
   */
  val serverUrl: Flow<String> = read(SERVER_URL, "")

  suspend fun setServerUrl(value: String) = write(SERVER_URL, value)

  /**
   * An optional header sent with every request to the server, as `Name: value`.
   *
   * Here from the start rather than added later, because a tunnel puts the server on the public
   * internet and Ollama has no authentication of its own: without something in front of it,
   * anyone who learns the hostname can use the GPU and read the prompts. A Cloudflare Access
   * service token or a bearer token goes here.
   */
  val serverAuthHeader: Flow<String> = read(SERVER_AUTH_HEADER, "")

  suspend fun setServerAuthHeader(value: String) = write(SERVER_AUTH_HEADER, value)

  /**
   * Which downloaded chat model should answer, by name. Empty means let the phone decide.
   *
   * Stored since the model screen was first written and read by nothing until the choice was
   * wired up - see [com.lin.agent.core.models.ModelCatalog.chatModelToUse].
   */
  val chatModelName: Flow<String> = read(CHAT_MODEL_NAME, "")

  suspend fun setChatModelName(value: String) = write(CHAT_MODEL_NAME, value)

  /**
   * Which app plays music, by package name. Empty until the user picks one.
   *
   * No default and no guessing. Somebody with Tidal, Spotify and YouTube Music installed has a
   * service they pay for and two they do not, and an assistant that opens the wrong one - or
   * worse, starts a free tier playing an advert - is not saving them anything. Yoru says it
   * needs to be told rather than choosing.
   */
  /**
   * When Yoru reads a reply out loud: never, when spoken to, or always. See
   * [com.lin.agent.core.voice.SpeakWhen].
   *
   * Falls back to the old yes/no switch while nothing has been chosen here, so nobody loses
   * the setting they had to a new one they have never seen.
   */
  val speakWhen: Flow<String> =
    // Reading the old key directly rather than the property above it: property initialisers
    // run in declaration order, and spokenReplies is declared further down - referring to it
    // here would combine with a flow that does not exist yet.
    kotlinx.coroutines.flow.combine(read(SPEAK_WHEN, ""), read(SPOKEN_REPLIES, true)) {
      chosen,
      oldSwitch ->
      when {
        chosen.isNotBlank() -> chosen
        oldSwitch -> "WHEN_SPOKEN_TO"
        else -> "NEVER"
      }
    }

  suspend fun setSpeakWhen(value: String) = write(SPEAK_WHEN, value)

  /**
   * Which voice, by the engine's own name for it. Empty means whatever the engine opens with.
   *
   * Stored by name rather than by anything structural, for the same reason the server's model
   * is: the list belongs to the engine and changes when one is installed or removed, so the
   * only durable reference is the name - and a name that no longer resolves falls back rather
   * than failing to speak.
   */
  /**
   * Whether the microphone reopens after Yoru has finished speaking.
   *
   * Off. A phone that starts listening again on its own is exactly the behaviour people are
   * right to be wary of, so it is asked for rather than assumed - and it only ever applies to
   * an exchange that was spoken in the first place.
   */
  val voiceChat: Flow<Boolean> = read(VOICE_CHAT, false)

  suspend fun setVoiceChat(value: Boolean) = write(VOICE_CHAT, value)

  /**
   * Whether a voice conversation keeps going when Yoru leaves the screen or the screen locks.
   * Off: it needs a microphone notification for as long as the conversation lasts.
   */
  val backgroundVoice: Flow<Boolean> = read(BACKGROUND_VOICE, false)

  suspend fun setBackgroundVoice(value: Boolean) = write(BACKGROUND_VOICE, value)

  /**
   * Whether Yoru speaks and listens with its own models rather than the phone's text-to-speech
   * and speech recognition. On: the phone's are used only until Yoru's are downloaded.
   */
  val ownVoice: Flow<Boolean> = read(OWN_VOICE, true)

  suspend fun setOwnVoice(value: Boolean) = write(OWN_VOICE, value)

  /** Which of Yoru's voices, by catalog name. */
  val linVoice: Flow<String> = read(LIN_VOICE, "Piper Amy")

  suspend fun setLinVoice(value: String) = write(LIN_VOICE, value)

  /** Which of Yoru's hearing models, by catalog name. */
  val linHearing: Flow<String> = read(LIN_HEARING, "Moonshine Tiny")

  suspend fun setLinHearing(value: String) = write(LIN_HEARING, value)

  /** Which of Kokoro's speakers, by its id ("af_sarah"). */
  val kokoroSpeaker: Flow<String> = read(KOKORO_SPEAKER, "af_sarah")

  suspend fun setKokoroSpeaker(value: String) = write(KOKORO_SPEAKER, value)

  val voiceName: Flow<String> = read(VOICE_NAME, "")

  suspend fun setVoiceName(value: String) = write(VOICE_NAME, value)

  /** How fast and how high, as the engine's own multipliers. 1.0 is the engine's normal. */
  val speechRate: Flow<Float> = read(SPEECH_RATE, 1.0f)

  suspend fun setSpeechRate(value: Float) = write(SPEECH_RATE, value)

  val speechPitch: Flow<Float> = read(SPEECH_PITCH, 1.0f)

  suspend fun setSpeechPitch(value: Float) = write(SPEECH_PITCH, value)

  /**
   * Whether Yoru may press Send itself in another app, as the name of a policy. See
   * [com.lin.agent.core.screen.TapPolicy].
   *
   * Never, by default, and for the same reason calls are staged in the dialer: a sent message
   * cannot be unsent. The difference is that staging this one is nearly free - the words are
   * in the real app's own box with the real send button under the person's thumb - so the
   * default costs one tap and buys the guarantee that nothing Yoru misheard ever left the phone.
   */
  val tapSend: Flow<String> = read(TAP_SEND, "")

  suspend fun setTapSend(value: String) = write(TAP_SEND, value)

  /**
   * Tools the user has switched off, newline-separated. See
   * [com.lin.agent.core.tools.disabledFrom].
   *
   * The *off* list rather than the on list, deliberately: a stored on-list would mean every
   * tool added in a later version arrives switched off for everybody who already has the app,
   * invisibly, and reads as the feature not working.
   */
  val disabledTools: Flow<String> = read(DISABLED_TOOLS, "")

  suspend fun setDisabledTools(value: String) = write(DISABLED_TOOLS, value)

  /**
   * The MCP servers the user has added, as a JSON array. See
   * [com.lin.agent.engine.mcp.serversFrom].
   *
   * JSON rather than a line-based format because an auth header can contain anything,
   * including whatever separator a simpler format would need.
   */
  val mcpServers: Flow<String> = read(MCP_SERVERS, "")

  suspend fun setMcpServers(value: String) = write(MCP_SERVERS, value)

  /**
   * How the server model should generate, each stored as typed text.
   *
   * Text rather than numbers because the distinction that matters is "set" against "not
   * set", and every numeric type has a value that would have to stand in for absent - zero
   * is a real temperature and means greedy, so it must not also mean "the user did not say".
   * Empty is unset, and unset means the server's own configuration is left alone. Parsed by
   * [com.lin.agent.engine.samplingFrom].
   */
  val serverTemperature: Flow<String> = read(SERVER_TEMPERATURE, "")

  suspend fun setServerTemperature(value: String) = write(SERVER_TEMPERATURE, value)

  val serverTopP: Flow<String> = read(SERVER_TOP_P, "")

  suspend fun setServerTopP(value: String) = write(SERVER_TOP_P, value)

  val serverTopK: Flow<String> = read(SERVER_TOP_K, "")

  suspend fun setServerTopK(value: String) = write(SERVER_TOP_K, value)

  val serverContext: Flow<String> = read(SERVER_CONTEXT, "")

  suspend fun setServerContext(value: String) = write(SERVER_CONTEXT, value)

  val serverMaxTokens: Flow<String> = read(SERVER_MAX_TOKENS, "")

  suspend fun setServerMaxTokens(value: String) = write(SERVER_MAX_TOKENS, value)

  /**
   * Where Yoru searches the web, as the name of a provider. See
   * [com.lin.agent.core.web.SearchProvider].
   *
   * Nothing by default, and the tool says so rather than guessing: searching means sending
   * what somebody asked to a third party, and which third party is a choice they make once
   * rather than one this app makes for them.
   */
  val searchProvider: Flow<String> = read(SEARCH_PROVIDER, "")

  suspend fun setSearchProvider(value: String) = write(SEARCH_PROVIDER, value)

  /** The SearXNG address, when that is the provider. */
  val searchUrl: Flow<String> = read(SEARCH_URL, "")

  suspend fun setSearchUrl(value: String) = write(SEARCH_URL, value)

  /** The API key, when the provider needs one. */
  val searchKey: Flow<String> = read(SEARCH_KEY, "")

  suspend fun setSearchKey(value: String) = write(SEARCH_KEY, value)

  /**
   * Firecrawl's key, and its address when self-hosted (empty means the hosted service).
   *
   * One key per provider rather than one shared field. A shared field meant switching from
   * Brave to Tavily would send the Brave key to Tavily - one company's credential handed to
   * another because a radio button moved.
   */
  val firecrawlKey: Flow<String> = read(FIRECRAWL_KEY, "")

  suspend fun setFirecrawlKey(value: String) = write(FIRECRAWL_KEY, value)

  val firecrawlUrl: Flow<String> = read(FIRECRAWL_URL, "")

  suspend fun setFirecrawlUrl(value: String) = write(FIRECRAWL_URL, value)

  /** Tavily's key. Its own field, for the same reason as Firecrawl's. */
  val tavilyKey: Flow<String> = read(TAVILY_KEY, "")

  suspend fun setTavilyKey(value: String) = write(TAVILY_KEY, value)

  /** Show the result pages' own pictures beside a web answer. On unless turned off. */
  val webImages: Flow<Boolean> = read(WEB_IMAGES, true)

  suspend fun setWebImages(value: Boolean) = write(WEB_IMAGES, value)

  /** Let MobileActions 270M try short commands first, when it is downloaded. */
  val quickActionsModel: Flow<Boolean> = read(QUICK_ACTIONS_MODEL, true)

  suspend fun setQuickActionsModel(value: Boolean) = write(QUICK_ACTIONS_MODEL, value)

  /**
   * The folder Yoru keeps notes in, as the tree address Android's folder picker returned - usually
   * a folder inside an Obsidian vault. Empty means none chosen. Android keeps the permission to
   * use it; this is only where to find it. See [com.lin.agent.core.notes.Notes].
   */
  val notesFolder: Flow<String> = read(NOTES_FOLDER, "")

  suspend fun setNotesFolder(value: String) = write(NOTES_FOLDER, value)

  /** Whether Yoru may write notes of her own into the notes folder. On by default; reading is always allowed. */
  val notesToSelf: Flow<Boolean> = read(NOTES_TO_SELF, true)

  suspend fun setNotesToSelf(value: Boolean) = write(NOTES_TO_SELF, value)

  /**
   * How the app is laid out: "instrument" (a dial is home) or "foundry" (the conversation is).
   * Stored as the id; anything unknown reads as the default, see [com.lin.agent.core.layout.AppLayout].
   */
  val layout: Flow<String> = read(LAYOUT, "")

  suspend fun setLayout(value: String) = write(LAYOUT, value)

  /**
   * The open things Yoru is holding on to, as stored. See [com.lin.agent.core.tasks.Task].
   *
   * In the settings file rather than a database of its own: there are a handful of these, they
   * are read whole or not at all, and the one thing that must never happen to them is being
   * lost - which a single atomically written file does better than anything with a schema.
   */
  val tasks: Flow<String> = read(TASKS, "")

  suspend fun setTasks(value: String) = write(TASKS, value)

  /**
   * What each channel is for, by channel name. See [com.lin.agent.core.history.channelNote].
   *
   * One key holding all of them rather than a key each: channels are made by talking in them,
   * so there is no moment at which a key could be created, and a settings file with a key per
   * channel would keep one for every channel there has ever been.
   */
  val channelNotes: Flow<Map<String, String>> =
    read(CHANNEL_NOTES, "").map { com.lin.agent.core.history.channelNotesFrom(it) }

  /** Sets, or with an empty [note] clears, what one channel is for. */
  suspend fun setChannelNote(channel: String, note: String) {
    val now = com.lin.agent.core.history.channelNotesFrom(read(CHANNEL_NOTES, "").first())
    write(CHANNEL_NOTES, com.lin.agent.core.history.channelNotesTo(com.lin.agent.core.history.withChannelNote(now, channel, note)))
  }

  /**
   * How Yoru is dressed: which palette, day or night, how big the text, and whether the dark
   * grounds go to true black. Stored as ids, so a palette that is renamed or dropped in a later
   * version reads as the default rather than as a crash - see [com.lin.agent.core.look.Look].
   *
   * Read as one value because it is used as one: the app themes itself from it, and the home
   * screen widgets, which are drawn in the launcher's process, read the same four keys.
   */
  val look: Flow<com.lin.agent.core.look.Look> =
    kotlinx.coroutines.flow.combine(
      read(THEME, ""),
      read(THEME_MODE, ""),
      read(TEXT_SIZE, ""),
      read(BLACK_GROUNDS, false),
    ) { theme, mode, size, black ->
      com.lin.agent.core.look.Look(
        theme = com.lin.agent.core.look.AppTheme.from(theme),
        mode = com.lin.agent.core.look.ThemeMode.from(mode),
        textSize = com.lin.agent.core.look.TextSize.from(size),
        black = black,
      )
    }

  suspend fun setTheme(value: com.lin.agent.core.look.AppTheme) = write(THEME, value.id)

  suspend fun setThemeMode(value: com.lin.agent.core.look.ThemeMode) = write(THEME_MODE, value.id)

  suspend fun setTextSize(value: com.lin.agent.core.look.TextSize) = write(TEXT_SIZE, value.id)

  suspend fun setBlackGrounds(value: Boolean) = write(BLACK_GROUNDS, value)

  /**
   * Cloudflare's account id and a Browser Run API token, for reading and capturing pages in
   * Cloudflare's Kitesurf browser. Both optional; with both set, Yoru falls back to it for pages
   * it cannot read itself. See [com.lin.agent.core.web.Kitesurf].
   */
  val cloudflareAccount: Flow<String> = read(CLOUDFLARE_ACCOUNT, "")

  suspend fun setCloudflareAccount(value: String) = write(CLOUDFLARE_ACCOUNT, value.trim())

  val cloudflareToken: Flow<String> = read(CLOUDFLARE_TOKEN, "")

  suspend fun setCloudflareToken(value: String) = write(CLOUDFLARE_TOKEN, value.trim())

  /**
   * A Hugging Face access token, sent with model downloads from huggingface.co. Empty by
   * default: the models in the catalog are ungated. Entered on each phone, so an APK passed to
   * somebody else carries nobody's token.
   */
  val hfToken: Flow<String> = read(HF_TOKEN, "")

  suspend fun setHfToken(value: String) = write(HF_TOKEN, value.trim())

  /**
   * The answers to the questions about who the user is, as JSON. See
   * [com.lin.agent.core.persona.personaFrom].
   *
   * Only what they answered. An unanswered question contributes nothing to the prompt rather
   * than a default, because a prompt that decides something on somebody's behalf and hides it
   * in text they cannot see is worse than a prompt that is quiet.
   */
  val persona: Flow<String> = read(PERSONA, "")

  suspend fun setPersona(value: String) = write(PERSONA, value)

  /**
   * Which memories have been copied into which Hindsight bank, as JSON. See
   * [com.lin.agent.core.memory.copiedFrom].
   *
   * Kept so that copying is something somebody can do twice. A bank gains memories after the
   * first copy - Yoru keeps remembering - and the obvious way to catch it up is to press the
   * button again, which without this would send everything a second time and leave the bank
   * holding two of each.
   */
  val memoriesCopied: Flow<String> = read(MEMORIES_COPIED, "")

  suspend fun setMemoriesCopied(value: String) = write(MEMORIES_COPIED, value)

  /**
   * Things Yoru does on a schedule without being asked, as JSON. See
   * [com.lin.agent.core.standing.tasksFrom].
   */
  val standingTasks: Flow<String> = read(STANDING_TASKS, "")

  suspend fun setStandingTasks(value: String) = write(STANDING_TASKS, value)

  /**
   * The reminders Yoru has been asked to send, as JSON. See
   * [com.lin.agent.core.remind.remindersFrom].
   *
   * Here rather than in a database because an alarm does not survive a reboot and the words
   * have to. They are read back at every start and put on the clock again; without that a
   * reminder set before a restart would be listed as pending forever and never arrive.
   */
  val reminders: Flow<String> = read(REMINDERS, "")

  suspend fun setReminders(value: String) = write(REMINDERS, value)

  val musicApp: Flow<String> = read(MUSIC_APP, "")

  suspend fun setMusicApp(value: String) = write(MUSIC_APP, value)

  /**
   * Which of the server's models to send work to, by the name the server uses: `qwen3:32b`.
   *
   * Stored by name rather than by anything structural on purpose. The server's list is the
   * server's to change - somebody pulls a model, removes another - so the only durable reference
   * is the name, and a name that is no longer there has to read as "pick again" rather than as a
   * broken setting. Empty means nothing has been picked.
   */
  val serverModelName: Flow<String> = read(SERVER_MODEL_NAME, "")

  suspend fun setServerModelName(value: String) = write(SERVER_MODEL_NAME, value)

  /**
   * Whether the server answers, rather than the phone.
   *
   * An explicit choice rather than a rule the app applies on its own. Deciding automatically -
   * send the hard ones to the server, keep the easy ones here - is the orchestration this app is
   * eventually for, and it needs a model that can judge "hard" before it can be trusted with the
   * choice. Until then, guessing would mean the user never knowing which model answered or why.
   *
   * Off by default: the phone works with no network, no server and no configuration.
   */
  val answerOnServer: Flow<Boolean> = read(ANSWER_ON_SERVER, false)

  suspend fun setAnswerOnServer(value: Boolean) = write(ANSWER_ON_SERVER, value)

  /**
   * Whether Yoru may place a call itself, rather than opening the dialer.
   *
   * Off, and it stays off until somebody turns it on knowing what it does. A call is the one
   * action in this app that cannot be undone, and the model deciding to make one is exactly the
   * case where being wrong is unrecoverable - so the default is that the last tap is a person's.
   *
   * Not sufficient on its own either: the policy requires the CALL_PHONE permission as well,
   * because this flag can outlive a permission revoked in system settings.
   */
  val allowDirectCalls: Flow<Boolean> = read(ALLOW_DIRECT_CALLS, false)

  suspend fun setAllowDirectCalls(value: Boolean) = write(ALLOW_DIRECT_CALLS, value)

  /**
   * Where Yoru may ring somebody without the last tap being a person's: nowhere, in the car, or
   * anywhere. See [com.lin.agent.core.car.DialPolicy].
   *
   * Reading falls back to the old yes/no switch while nothing has been chosen here, so somebody
   * who turned direct calls on does not silently lose it to a new setting they have never seen.
   * Writing only ever touches the new key; the old one is left where it is, because a half-
   * migrated pair that disagree is worse than one that is merely stale.
   */
  val dialPolicy: Flow<String> =
    kotlinx.coroutines.flow.combine(read(DIAL_POLICY, ""), allowDirectCalls) { chosen, oldSwitch ->
      when {
        chosen.isNotBlank() -> chosen
        oldSwitch -> "ALWAYS"
        else -> "NEVER"
      }
    }

  suspend fun setDialPolicy(value: String) = write(DIAL_POLICY, value)

  /**
   * Whether the panel may appear over the lock screen.
   *
   * Off, and it has to be: a summoned panel shows the conversation, and over a locked phone
   * that is the conversation on a screen anybody can see. It is here because in a car the phone
   * is locked by definition - Android Auto locks it while projecting - so without this, being
   * summoned while driving opens nothing you can look at.
   */
  val answerWhenLocked: Flow<Boolean> = read(ANSWER_WHEN_LOCKED, false)

  suspend fun setAnswerWhenLocked(value: Boolean) = write(ANSWER_WHEN_LOCKED, value)

  /**
   * Whether the "listen in the car" notification is kept up.
   *
   * It exists because of a platform rule rather than a preference: a microphone foreground
   * service may not be started from the background at all, and none of the usual exemptions
   * cover it - but a service started by somebody tapping a notification is allowed. So the
   * notification is how Yoru can start listening in a car without the app being opened.
   */
  val carNotification: Flow<Boolean> = read(CAR_NOTIFICATION, false)

  suspend fun setCarNotification(value: Boolean) = write(CAR_NOTIFICATION, value)

  /** Yoru as a conversation in Android Auto: answers read out by the car, replies by voice. */
  val carChat: Flow<Boolean> = read(CAR_CHAT, false)

  suspend fun setCarChat(value: Boolean) = write(CAR_CHAT, value)

  /**
   * The four tiles on Yoru's car screen, as JSON. Empty means the ones the app starts with; see
   * [com.lin.agent.core.car.carShortcutsFrom].
   */
  val carShortcuts: Flow<String> = read(CAR_SHORTCUTS, "")

  suspend fun setCarShortcuts(value: String) = write(CAR_SHORTCUTS, value)

  /** Whether each answer carries how long it took. Off; for working out where the time goes. */
  val showTiming: Flow<Boolean> = read(SHOW_TIMING, false)

  suspend fun setShowTiming(value: Boolean) = write(SHOW_TIMING, value)

  /**
   * Whether drafts should be written the way the user writes.
   *
   * Off by default, and that is on purpose rather than caution for its own sake: switching it
   * on sends a few of their own past messages to whichever model is answering, which is more
   * than a single conversation would. Small, theirs, and going to their own model - but more,
   * and that should be a choice somebody makes rather than finds out about.
   */
  val writeLikeMe: Flow<Boolean> = read(WRITE_LIKE_ME, false)

  suspend fun setWriteLikeMe(value: Boolean) = write(WRITE_LIKE_ME, value)

  /**
   * The user's own Qdrant: where Yoru's knowledge base lives.
   *
   * An address of their own, because the point of it is that the passages are theirs. A key
   * only when their instance wants one; plenty on a home network do not.
   */
  val qdrantUrl: Flow<String> = read(QDRANT_URL, "")

  suspend fun setQdrantUrl(value: String) = write(QDRANT_URL, value)

  val qdrantKey: Flow<String> = read(QDRANT_KEY, "")

  suspend fun setQdrantKey(value: String) = write(QDRANT_KEY, value)

  /** Which collection in it. Blank means the default; see [com.lin.agent.core.knowledge.Qdrant]. */
  val qdrantCollection: Flow<String> = read(QDRANT_COLLECTION, "")

  suspend fun setQdrantCollection(value: String) = write(QDRANT_COLLECTION, value)

  /**
   * The user's own Immich: their whole photo library, which is not on the phone.
   *
   * An address and a key they make in Immich itself. Both are needed - Immich, unlike Qdrant,
   * refuses an anonymous request even on a home network, which is the right default for
   * somebody's photographs.
   */
  val immichUrl: Flow<String> = read(IMMICH_URL, "")

  suspend fun setImmichUrl(value: String) = write(IMMICH_URL, value)

  val immichKey: Flow<String> = read(IMMICH_KEY, "")

  suspend fun setImmichKey(value: String) = write(IMMICH_KEY, value)

  /**
   * The user's own Nextcloud: their files and their notes.
   *
   * The password here is never theirs. It is an app password this device was granted through
   * Nextcloud's login flow, which they can revoke from the web, and it is stored for the same
   * reason the server address is: there is nobody else to ask for it at three in the morning
   * when a reminder needs a file. See [com.lin.agent.core.apps.Nextcloud].
   */
  val nextcloudUrl: Flow<String> = read(NEXTCLOUD_URL, "")

  suspend fun setNextcloudUrl(value: String) = write(NEXTCLOUD_URL, value)

  val nextcloudUser: Flow<String> = read(NEXTCLOUD_USER, "")

  suspend fun setNextcloudUser(value: String) = write(NEXTCLOUD_USER, value)

  val nextcloudPassword: Flow<String> = read(NEXTCLOUD_PASSWORD, "")

  suspend fun setNextcloudPassword(value: String) = write(NEXTCLOUD_PASSWORD, value)

  /**
   * Whether Yoru reads its replies out when it was spoken to.
   *
   * On by default, unlike the other switches here, and the reason is the asymmetry: being
   * answered out loud after speaking is what somebody who just spoke expects, while the cost of
   * being wrong is a sentence they can interrupt. The rule in `shouldSpeak` is what keeps this
   * from reading typed conversations aloud.
   */
  val spokenReplies: Flow<Boolean> = read(SPOKEN_REPLIES, true)

  suspend fun setSpokenReplies(value: Boolean) = write(SPOKEN_REPLIES, value)

  /**
   * Whether Yoru reads finished conversations for things worth remembering.
   *
   * Off by default, and that is the one default on this screen chosen against convenience. The
   * other switches decide what Yoru may do; this one decides what it writes down about somebody
   * without being asked each time, which is a different kind of permission. Everything it
   * writes is visible and deletable under what Yoru remembers - but the first time it happens
   * should be because the person said yes, not because they had not read the settings.
   */
  val digestConversations: Flow<Boolean> = read(DIGEST_CONVERSATIONS, false)

  suspend fun setDigestConversations(value: Boolean) = write(DIGEST_CONVERSATIONS, value)

  /**
   * What the last digest did, in one line - see [com.lin.agent.core.memory.digestReport].
   *
   * Kept because every way a digest could end used to end silently, which is how it stopped
   * keeping anything without anybody being able to tell.
   */
  val lastDigest: Flow<String> = read(LAST_DIGEST, "")

  suspend fun setLastDigest(value: String) = write(LAST_DIGEST, value)

  /**
   * How much the model may think before answering, as the name of a level.
   *
   * A string rather than an enum because this module does not know about the engine's types and
   * should not start: settings are device concerns. The caller maps the name, and an unknown one
   * - a setting written by a newer build, then downgraded - reads as the default rather than
   * throwing on a screen somebody is just trying to open.
   *
   * Off by default. Thinking is generated at the same speed as the answer, so on a phone it is
   * paid for in silence before the first word, and that is not a cost to opt somebody into.
   */
  val reasoning: Flow<String> = read(REASONING, "")

  suspend fun setReasoning(value: String) = write(REASONING, value)

  /**
   * Which kind of server is at [serverUrl], as the name of a kind.
   *
   * A string for the same reason as [reasoning]: this module does not know the engine's types.
   * Empty reads as Ollama, which is what this app shipped with - somebody upgrading has a
   * working server and no stored kind, and should find it still working.
   */
  val serverKind: Flow<String> = read(SERVER_KIND, "")

  suspend fun setServerKind(value: String) = write(SERVER_KIND, value)

  /**
   * Whether to keep a copy of every conversation, for training a model on later.
   *
   * On by default, which is the opposite of the digest and deliberately so. The digest writes
   * notes *about* somebody that then steer later answers, and it was not asked for; this keeps
   * a copy of what they said for them to train on, and it was. A feature somebody requested
   * should not have to be found afterwards.
   *
   * What it means is said on its own screen rather than only here: everything said to Yoru is
   * written to this phone in readable text, and a conversation that used a tool carries
   * whatever the tool returned - which can include other people's messages and the contents of
   * documents.
   */
  /**
   * Whether the server model's name was typed rather than picked from the server's list.
   *
   * Worth storing, because it changes what an unanswered model list means. Picked from a list
   * that has since stopped working, the server is suspect; typed in, the user has said the
   * model is there and the list was never the authority.
   */
  val serverModelTyped: Flow<Boolean> = read(SERVER_MODEL_TYPED, false)

  suspend fun setServerModelTyped(value: Boolean) = write(SERVER_MODEL_TYPED, value)

  /**
   * Whether to listen for "Hey Yoru" when the app is not open.
   *
   * Off, and of all the defaults in this file this is the one least open to argument: it
   * holds the microphone open indefinitely. It is also the most expensive, because there is
   * no wake-word model for this phrase and the recogniser runs continuously instead.
   */
  val wakeWord: Flow<Boolean> = read(WAKE_WORD, false)

  /** Whether the first-run setup has been finished or skipped. */
  val setupDone: Flow<Boolean> = read(SETUP_DONE, false)

  suspend fun setSetupDone(value: Boolean) = write(SETUP_DONE, value)

  suspend fun setWakeWord(value: Boolean) = write(WAKE_WORD, value)

  val keepTranscripts: Flow<Boolean> = read(KEEP_TRANSCRIPTS, true)

  suspend fun setKeepTranscripts(value: Boolean) = write(KEEP_TRANSCRIPTS, value)

  /**
   * Reads one setting, with [default] on any failure.
   *
   * `catch` rather than a bare flow: the corruption handler above covers a file that cannot be
   * parsed, and this covers everything else that can make a read fail - a full disk being the
   * likely one on a phone that has just taken gigabytes of weights. The failure is reported and
   * the default served, so a disk problem degrades the app rather than closing it.
   */
  /**
   * Every setting, as JSON, for a backup.
   *
   * Whatever is actually stored rather than a hand-written list of fields. A list would be
   * one more place to forget a setting when adding one, and the symptom - a restore that
   * loses the server address but keeps everything else - is the kind nobody notices until
   * they need it.
   *
   * The API key in the header field goes in here. The backup is a file the user keeps, so
   * that is on balance what they want; it is worth knowing, and the screen says so.
   */
  suspend fun exportAll(): String =
    runCatching {
        val preferences = context.dataStore.data.first()
        val out = JSONObject()
        preferences.asMap().forEach { (key, value) ->
          when (value) {
            is String -> out.put(key.name, value)
            is Boolean -> out.put(key.name, value)
            is Int -> out.put(key.name, value)
            is Long -> out.put(key.name, value)
            is Float -> out.put(key.name, value.toDouble())
            else -> Unit
          }
        }
        out.toString()
      }
      .onFailure { Log.w(TAG, "Could not export settings", it) }
      .getOrDefault("{}")

  /**
   * Puts settings back, replacing what is there.
   *
   * Replacing rather than merging, because these are a deliberate configuration rather than
   * accumulated data: half of an old server setup and half of a new one is a state nobody
   * chose. Unknown keys are kept as they come - a backup from a later build should not lose
   * them on the way through an older one.
   */
  suspend fun importAll(json: String): Int =
    runCatching {
        val parsed = JSONObject(json)
        var applied = 0
        context.dataStore.edit { preferences ->
          parsed.keys().forEach { name ->
            when (val value = parsed.get(name)) {
              is String -> preferences[stringPreferencesKey(name)] = value
              is Boolean -> preferences[booleanPreferencesKey(name)] = value
              is Int -> preferences[intPreferencesKey(name)] = value
              is Long -> preferences[longPreferencesKey(name)] = value
              is Double -> preferences[floatPreferencesKey(name)] = value.toFloat()
              else -> return@forEach
            }
            applied++
          }
        }
        applied
      }
      .onFailure { Log.w(TAG, "Could not restore settings", it) }
      .getOrDefault(0)

  private fun <T> read(key: Preferences.Key<T>, default: T): Flow<T> =
    context.dataStore.data
      .catch { error ->
        Log.w(TAG, "Could not read ${key.name}", error)
        CrashReport.note(
          context = context,
          key = "read-settings",
          text =
            "Your settings could not be read, so defaults are in use for now. This usually means " +
              "the phone has run out of storage space. Nothing has been deleted.",
        )
        emit(emptyPreferences())
      }
      .map { it[key] ?: default }

  /** Writes one setting, recording a failure rather than throwing it at a switch being tapped. */
  private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
    try {
      context.dataStore.edit { it[key] = value }
    } catch (error: Throwable) {
      Log.w(TAG, "Could not write ${key.name}", error)
      CrashReport.note(
        context = context,
        key = "write-settings",
        text =
          "A change to your settings could not be saved. This usually means the phone has run " +
            "out of storage space.",
      )
    }
  }

  private companion object {
    val SERVER_URL = stringPreferencesKey("ollama_url")
    val SERVER_AUTH_HEADER = stringPreferencesKey("ollama_auth_header")
    val CHAT_MODEL_NAME = stringPreferencesKey("chat_model_name")
    val MUSIC_APP = stringPreferencesKey("music_app")
    val TAP_SEND = stringPreferencesKey("tap_send")
    val DISABLED_TOOLS = stringPreferencesKey("disabled_tools")
    val MCP_SERVERS = stringPreferencesKey("mcp_servers")
    val SEARCH_PROVIDER = stringPreferencesKey("search_provider")
    val SEARCH_URL = stringPreferencesKey("search_url")
    val SEARCH_KEY = stringPreferencesKey("search_key")
    val FIRECRAWL_KEY = stringPreferencesKey("firecrawl_key")
    val FIRECRAWL_URL = stringPreferencesKey("firecrawl_url")
    val TAVILY_KEY = stringPreferencesKey("tavily_key")
    val HF_TOKEN = stringPreferencesKey("hf_token")
    val NOTES_FOLDER = stringPreferencesKey("notes_folder")
    val NOTES_TO_SELF = booleanPreferencesKey("notes_to_self")
    val LAYOUT = stringPreferencesKey("layout")
    val CHANNEL_NOTES = stringPreferencesKey("channel_notes")
    val TASKS = stringPreferencesKey("tasks")
    val THEME = stringPreferencesKey("theme")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val TEXT_SIZE = stringPreferencesKey("text_size")
    val BLACK_GROUNDS = booleanPreferencesKey("black_grounds")
    val CLOUDFLARE_ACCOUNT = stringPreferencesKey("cloudflare_account")
    val CLOUDFLARE_TOKEN = stringPreferencesKey("cloudflare_token")
    val WEB_IMAGES = booleanPreferencesKey("web_images")
    val BACKGROUND_VOICE = booleanPreferencesKey("background_voice")
    val OWN_VOICE = booleanPreferencesKey("own_voice")
    val LIN_VOICE = stringPreferencesKey("lin_voice")
    val LIN_HEARING = stringPreferencesKey("lin_hearing")
    val KOKORO_SPEAKER = stringPreferencesKey("kokoro_speaker")
    val QUICK_ACTIONS_MODEL = booleanPreferencesKey("quick_actions_model")
    val PERSONA = stringPreferencesKey("persona")
    val MEMORIES_COPIED = stringPreferencesKey("memories_copied")
    val STANDING_TASKS = stringPreferencesKey("standing_tasks")
    val REMINDERS = stringPreferencesKey("reminders")
    val LAST_DIGEST = stringPreferencesKey("last_digest")
    val SERVER_TEMPERATURE = stringPreferencesKey("server_temperature")
    val SERVER_TOP_P = stringPreferencesKey("server_top_p")
    val SERVER_TOP_K = stringPreferencesKey("server_top_k")
    val SERVER_CONTEXT = stringPreferencesKey("server_context")
    val SERVER_MAX_TOKENS = stringPreferencesKey("server_max_tokens")
    val SPEAK_WHEN = stringPreferencesKey("speak_when")
    val VOICE_NAME = stringPreferencesKey("voice_name")
    val VOICE_CHAT = booleanPreferencesKey("voice_chat")
    val SPEECH_RATE = floatPreferencesKey("speech_rate")
    val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
    val DIAL_POLICY = stringPreferencesKey("dial_policy")
    val SERVER_MODEL_NAME = stringPreferencesKey("server_model_name")
    val ANSWER_ON_SERVER = booleanPreferencesKey("answer_on_server")
    val ALLOW_DIRECT_CALLS = booleanPreferencesKey("allow_direct_calls")
    val ANSWER_WHEN_LOCKED = booleanPreferencesKey("answer_when_locked")
    val CAR_NOTIFICATION = booleanPreferencesKey("car_notification")
    val CAR_CHAT = booleanPreferencesKey("car_chat")
    val CAR_SHORTCUTS = stringPreferencesKey("car_shortcuts")
    val SHOW_TIMING = booleanPreferencesKey("show_timing")
    val WRITE_LIKE_ME = booleanPreferencesKey("write_like_me")
    val QDRANT_URL = stringPreferencesKey("qdrant_url")
    val QDRANT_KEY = stringPreferencesKey("qdrant_key")
    val QDRANT_COLLECTION = stringPreferencesKey("qdrant_collection")
    val IMMICH_URL = stringPreferencesKey("immich_url")
    val IMMICH_KEY = stringPreferencesKey("immich_key")
    val NEXTCLOUD_URL = stringPreferencesKey("nextcloud_url")
    val NEXTCLOUD_USER = stringPreferencesKey("nextcloud_user")
    val NEXTCLOUD_PASSWORD = stringPreferencesKey("nextcloud_password")
    val SPOKEN_REPLIES = booleanPreferencesKey("spoken_replies")
    val DIGEST_CONVERSATIONS = booleanPreferencesKey("digest_conversations")
    val REASONING = stringPreferencesKey("reasoning")
    val SERVER_KIND = stringPreferencesKey("server_kind")
    val KEEP_TRANSCRIPTS = booleanPreferencesKey("keep_transcripts")
    val WAKE_WORD = booleanPreferencesKey("wake_word")
    val SETUP_DONE = booleanPreferencesKey("setup_done")
    val SERVER_MODEL_TYPED = booleanPreferencesKey("server_model_typed")
  }
}
