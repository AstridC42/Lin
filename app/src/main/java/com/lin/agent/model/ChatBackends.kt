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

import com.lin.agent.core.models.CatalogModel
import com.lin.agent.core.models.ModelCatalog
import com.lin.agent.core.models.ModelRole
import com.lin.agent.core.models.ModelStore
import com.lin.agent.core.settings.SettingsRepository
import com.lin.agent.engine.Sampling
import com.lin.agent.engine.samplingFrom
import com.lin.agent.engine.LlmBackend
import com.lin.agent.engine.ServerBackend
import com.lin.agent.engine.serverKindNamed
import com.lin.agent.engine.OnDeviceBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Whether there is anything to talk to. */
sealed interface ChatReadiness {
  /** Nothing downloaded and no server. The UI offers the download rather than a conversation. */
  data class NoModel(val suggested: CatalogModel?) : ChatReadiness

  /**
   * Something can answer.
   *
   * [notice] is set when what answers is not what was asked for - the server was chosen and
   * could not be reached, so the phone is standing in. Silence there would be the worst option:
   * the reply would come from a 2B model while the user believed they were talking to a 32B one.
   */
  data class Ready(val backend: LlmBackend, val notice: String = "") : ChatReadiness
}

/**
 * Decides which model answers, and says so when it is not the one that was asked for.
 *
 * There is deliberately no stand-in. For one commit this returned an echo backend when no model
 * was present, so that the app could always hold a conversation - and that was a mistake: the
 * point of the app is a real model, and a reply that only looks like one is worse than a screen
 * that says what is missing. The stand-in now lives in test sources, so this cannot reach it even
 * by accident.
 *
 * Resolution is lazy and re-checkable rather than decided once at injection, because what is
 * available changes while the app is open: a download finishes, a server comes back, somebody
 * changes their mind in settings.
 */
@Singleton
class ChatBackends
@Inject
constructor(
  private val store: ModelStore,
  private val settings: SettingsRepository,
  @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) {

  private val lock = Mutex()

  @Volatile private var cached: ChatReadiness? = null

  /** When [cached] was decided, in uptime millis. Zero marks it stale: the network just changed. */
  @Volatile private var decidedAt: Long = 0

  /** How many times in a row the server has been looked for and not found. See [standInExpiry]. */
  @Volatile private var missedChecks: Int = 0

  /**
   * The phone's engine, while one is loaded.
   *
   * Held apart from [cached] because the two have different lifetimes, and conflating them was
   * costing minutes a turn. Loading a model is the single slowest thing this app does, and a
   * stand-in decision expires every forty-five seconds - so a phone answering for a server that
   * had gone was unloading and reloading several gigabytes between one question and the next,
   * for no reason: the model it reloaded was the model it had just closed.
   */
  @Volatile private var phoneEngine: OnDeviceBackend? = null

  init {
    // A new network is a new answer to "can the server be reached": the phone has left the home
    // Wi-Fi, or come back to it. Marks the decision stale; the next turn looks again.
    runCatching {
      context.getSystemService(android.net.ConnectivityManager::class.java)
        ?.registerDefaultNetworkCallback(
          object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
              decidedAt = 0
              // A new network is the event that actually changes the answer, so the backing off
              // starts again: coming home must not leave Yoru waiting six minutes to notice a
              // server that is three feet away.
              missedChecks = 0
            }
          }
        )
    }
  }

  private fun expired(ready: ChatReadiness): Boolean {
    val backend = (ready as? ChatReadiness.Ready)?.backend ?: return false
    return com.lin.agent.core.backend.readinessExpired(
      standingIn = (ready as ChatReadiness.Ready).notice.isNotEmpty(),
      onServer = backend is ServerBackend,
      ageMs = if (decidedAt == 0L) Long.MAX_VALUE else android.os.SystemClock.uptimeMillis() - decidedAt,
      missedChecks = missedChecks,
    )
  }

  /**
   * The current state, loading nothing until a turn actually needs it.
   *
   * Suspending, which it has to be: choosing between the phone and the server means reading
   * settings and asking the server whether it is there. Doing either of those from a property
   * getter would have put a network round trip on whatever thread asked.
   */
  suspend fun readiness(): ChatReadiness {
    cached?.takeIf { !expired(it) }?.let {
      return it
    }
    return lock.withLock {
      cached?.takeIf { !expired(it) }
        ?: run {
          // Decide first, then let go of what is not wanted any more. The other way round - the
          // way this was written - closed the phone's engine before asking whether the phone was
          // about to answer again, which is how a stand-in reloaded the same model every
          // forty-five seconds. See [release].
          val previous = cached
          cached = null
          resolve().also { next ->
            release(previous, keeping = (next as? ChatReadiness.Ready)?.backend)
            cached = next
            decidedAt = android.os.SystemClock.uptimeMillis()
          }
        }
    }
  }

  /**
   * Closes what was decided before, unless the new decision is using it.
   *
   * Two loaded models is several gigabytes, and on a 12 GB phone that is the difference between
   * working and being killed - so an engine nobody is using now is closed. But an engine the
   * new decision has just handed back is the one that is about to answer, and closing that is
   * how a question waited minutes for a model that was already in memory.
   */
  private fun release(previous: ChatReadiness?, keeping: LlmBackend?) {
    val backend = (previous as? ChatReadiness.Ready)?.backend ?: return
    if (backend === keeping) return
    if (backend === phoneEngine) phoneEngine = null
    (backend as? AutoCloseable)?.let { closeable -> runCatching { closeable.close() } }
  }

  /** Forgets what was decided, closing a phone engine that was loaded for it. */
  private fun dropCached() {
    release(cached, keeping = null)
    cached = null
  }

  /** Called when a download finishes or a setting changes, so the next turn re-decides. */
  /**
   * Whether the backend answering right now is the server's rather than the phone's.
   *
   * Asked by the conversation to decide whether delegation is worth anything. Read from the
   * backend that was actually chosen, not from the switch: the switch can say "use the
   * server" on a turn where the server was unreachable and the phone took over.
   */
  fun serverIsAnswering(): Boolean = (cached as? ChatReadiness.Ready)?.backend is ServerBackend

  /**
   * Whether a turn could be answered right now without waiting for a model to load.
   *
   * Answered from what has already been decided, and deliberately without deciding anything:
   * resolving would reach for the server over the network, and that round trip is part of the
   * wait this is being consulted to avoid. Not knowing counts as not ready, which is the safe
   * way round - it sends a plain command to the command layer, which is instant either way.
   */
  fun modelReadyNow(): Boolean =
    when (val backend = (cached as? ChatReadiness.Ready)?.backend) {
      null -> false
      is ServerBackend -> true
      is OnDeviceBackend -> backend.isLoaded
      else -> false
    }

  suspend fun wantsServerToAnswer(): Boolean = settings.answerOnServer.first()

  /**
   * Loads whichever model is going to answer, ahead of the first question.
   *
   * The server's, by asking it to load; the phone's, by starting its engine. Both for the same
   * reason: loading happens either while somebody is typing or after they have pressed send,
   * and the first costs them nothing. On the phone that is the difference between a question
   * that waits seconds and one that waits minutes, because a phone model is loaded by reading
   * gigabytes off storage and preparing them for the accelerator.
   */
  suspend fun warm() {
    val backend = (readiness() as? ChatReadiness.Ready)?.backend ?: return
    when (backend) {
      is ServerBackend -> backend.warm()
      is OnDeviceBackend -> withContext(Dispatchers.IO) { runCatching { backend.load() } }
      else -> Unit
    }
  }

  /** Loads the server's model ahead of the first question, when the server answers. */
  suspend fun warmServer() {
    if (!wantsServerToAnswer()) return
    (readiness() as? ChatReadiness.Ready)?.backend?.let { (it as? ServerBackend)?.warm() }
  }

  suspend fun refresh() {
    lock.withLock {
      // Closing the old engine matters: two loaded models is several gigabytes, and on a 12 GB
      // phone that is the difference between working and being killed. The server backend
      // holds nothing, so this does nothing for it.
      dropCached()
    }
  }

  /**
   * The server model, for a sub-agent to run on, whoever is answering the conversation.
   *
   * Separate from [readiness] on purpose. Who answers the user is the user's choice; what a
   * delegated task runs on is not the same question - the whole point of delegation is a phone
   * orchestrator reaching the bigger model, so this must be available while the conversation is
   * being answered on the phone.
   *
   * Reachability is not checked here. The sub-agent's own turn fails with a message if the
   * server has gone, and a probe before every delegation would add a round trip to a path that
   * is about to make a much longer one anyway.
   */
  /**
   * Whether there is a server and a model to hand work to, from the settings alone.
   *
   * Asked before each turn so that `delegate` can be withheld when there is nothing behind it.
   * Deliberately no network: this is on the path of every question, and the answer it needs -
   * "has the user configured this at all" - is two reads from a DataStore. A server that is
   * configured but unreachable still gets offered, and fails in the ordinary way with a
   * message, which is right: that is a server problem to be told about, not a feature the
   * phone does not have.
   */
  suspend fun hasServerModel(): Boolean =
    settings.serverUrl.first().isNotBlank() && settings.serverModelName.first().isNotBlank()


  /**
   * How the user wants this server to generate.
   *
   * Read fresh each time a backend is built rather than held, so a slider moved in settings
   * applies to the next question. Empty unless something was set, and empty leaves the
   * server's own configuration alone.
   */
  private suspend fun sampling(): Sampling =
    samplingFrom(
      temperature = settings.serverTemperature.first(),
      topP = settings.serverTopP.first(),
      topK = settings.serverTopK.first(),
      contextTokens = settings.serverContext.first(),
      maxOutputTokens = settings.serverMaxTokens.first(),
    )

  suspend fun serverSubAgent(): LlmBackend? {
    val url = settings.serverUrl.first()
    val model = settings.serverModelName.first()
    if (url.isBlank() || model.isBlank()) return null
    return ServerBackend(
      baseUrl = url,
      authHeader = settings.serverAuthHeader.first(),
      modelName = model,
      kind = serverKindNamed(settings.serverKind.first()),
      assumeModelExists = settings.serverModelTyped.first(),
      sampling = sampling(),
      seesImages = seesImages(url, model),
    )
  }

  private suspend fun seesImages(url: String, model: String): Boolean =
    runCatching {
        com.lin.agent.engine.ModelServer()
          .seesImages(url, settings.serverAuthHeader.first(), serverKindNamed(settings.serverKind.first()), model)
      }
      .getOrDefault(false)

  private suspend fun resolve(): ChatReadiness {
    val onDevice = localBackend()

    if (!settings.answerOnServer.first()) return onDevice?.let { ChatReadiness.Ready(it) } ?: none()

    val url = settings.serverUrl.first()
    val model = settings.serverModelName.first()
    if (url.isBlank() || model.isBlank()) {
      return onDevice?.let {
        ChatReadiness.Ready(it, notice = "No server model is chosen, so this phone is answering.")
      } ?: none()
    }

    suspend fun build(seesImages: Boolean) =
      ServerBackend(
        baseUrl = url,
        authHeader = settings.serverAuthHeader.first(),
        modelName = model,
        kind = serverKindNamed(settings.serverKind.first()),
        assumeModelExists = settings.serverModelTyped.first(),
        sampling = sampling(),
        seesImages = seesImages,
      )

    // Whether it is there is asked before anything about it. Working out whether the server's
    // model can see pictures is a second request with its own timeout, and on a server that has
    // gone that is ten seconds spent on an answer nobody will use - once per question, for as
    // long as the server is away. Asked once here rather than per turn; a turn against a server
    // that goes away mid-answer still falls back on its own.
    if (build(seesImages = false).reachable()) {
      missedChecks = 0
      return ChatReadiness.Ready(build(seesImages = seesImages(url, model)))
    }

    missedChecks = (missedChecks + 1).coerceAtMost(MISSED_CHECKS_CAP)
    return onDevice?.let {
      ChatReadiness.Ready(
        it,
        notice = "$model is not reachable right now, so this phone is answering.",
      )
    } ?: none()
  }

  private fun none(): ChatReadiness =
    ChatReadiness.NoModel(suggested = ModelCatalog.defaultChatModel(store.memoryGb()))

  /**
   * The phone's model, loading one only when there is not already one loaded for it.
   *
   * The engine is kept in [phoneEngine] and handed back as long as it is for the same file. It
   * is what makes a stand-in free to re-decide: without it, every expiry built a new engine and
   * every new engine read the whole model off storage again.
   */
  private suspend fun localBackend(): OnDeviceBackend? {
    val present = store.available(ModelRole.CHAT)
    if (present.isEmpty()) return null

    // The user's choice first, then what this phone should be running, then whatever is here.
    // Until now only the middle rule existed and the choice was read by nothing - see
    // ModelCatalog.chatModelToUse.
    val model =
      ModelCatalog.chatModelToUse(
        present = present,
        chosenName = settings.chatModelName.first(),
        memoryGb = store.memoryGb(),
      ) ?: return null

    val path = store.fileFor(model).absolutePath
    phoneEngine?.takeIf { it.modelPath == path }?.let { return it }

    // A different model from the one in memory: that one is closed here rather than left for
    // [release], because nothing is going to hand it back.
    phoneEngine?.let { old -> runCatching { old.close() } }
    return OnDeviceBackend(
        modelPath = path,
        cacheDir = store.cacheDirectory().absolutePath,
        contextTokens = model.contextTokens,
        supportsImages = model.supportsImages,
        supportsAudio = model.supportsAudio,
        baseId = model.name,
      )
      .also { phoneEngine = it }
  }

  private companion object {
    /** Far past where the backing off stops growing; only there to keep the counter bounded. */
    const val MISSED_CHECKS_CAP = 12
  }
}
