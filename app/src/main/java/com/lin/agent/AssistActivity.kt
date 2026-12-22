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

package com.lin.agent

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lin.agent.core.voice.Launch
import com.lin.agent.core.voice.Summon
import com.lin.agent.ui.AssistPanel
import com.lin.agent.ui.theme.LinTheme
import com.lin.agent.voice.WakeService
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Yoru when it is summoned rather than opened: a panel over whatever was already on screen.
 *
 * Its own activity rather than a mode of [MainActivity], and that is a platform constraint
 * rather than a preference. A window's theme is fixed when it is created, so one activity
 * cannot be both a full-screen app and a translucent panel; it would keep whichever window it
 * happened to be born with and the other way of opening Yoru would be wrong from then on. The
 * attempt to do it in one activity is in the history of this file's manifest entry.
 *
 * What arrives here: the system's assistant intent (the power button, the gesture, the
 * assistant button on a car kit), and the wake word service. All three mean the same thing -
 * somebody spoke to a phone they are not holding a keyboard for - so all three open the
 * microphone, and one of them brings the question along with it.
 *
 * `singleTask`, so a second summon reuses this panel instead of stacking another on top; which
 * is why [onNewIntent] exists and why it calls `setIntent`. Without it the panel would keep
 * reading the intent it was created with and the second question would never be heard.
 */
@AndroidEntryPoint
class AssistActivity : ComponentActivity() {

  private var summon by mutableStateOf(Summoned())

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Over the lock screen, if that was asked for. A car locks the phone by definition -
    // Android Auto locks it while projecting - so without this, being summoned while driving
    // opens a panel nobody can see. Off by default, because a panel over a locked phone shows
    // the conversation to whoever is holding it. Read blocking, and it has to be: the window
    // flags are set before the first frame or not at all.
    //
    // With a deadline on it, though. This is the main thread, before the first frame, in the
    // one path that has to feel instant - and on a cold summons it is also the first time
    // anything has asked the settings file for a value, which means a disk read. If that read
    // is slow enough to be felt, the panel opens without this one flag rather than making
    // somebody wait for it: the wrong answer here is a panel they cannot see, and the wrong
    // answer there is no panel at all.
    val overLockScreen =
      runCatching {
          kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeoutOrNull(SETTING_WAIT_MS) {
              EntryPointAccessors.fromApplication(applicationContext, SettingsEntryPoint::class.java)
                .settings()
                .answerWhenLocked
                .first()
            }
          }
        }
        .getOrNull() ?: false
    if (overLockScreen) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    }
    // The saved token wins over the intent's, which is the whole reason it is saved: this
    // activity is recreated when the device is folded, with the same intent redelivered, and
    // without it the question would be asked a second time by the act of unfolding.
    summon = summonedBy(intent, savedInstanceState?.getString(KEY_TOKEN))

    setContent {
      LinTheme {
        AssistPanel(
          launch = if (summon.typing) Launch.NORMAL else Launch.ASSIST,
          typing = summon.typing,
          spoken = summon.spoken,
          token = summon.token,
          onClose = { finish() },
          // The one thing the panel cannot do. A download belongs on a screen somebody can
          // watch, not in a strip over their home screen.
          onGetModel = { openFullApp() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    // A new summon, so no saved token: this one has not been handled.
    summon = summonedBy(intent, saved = null)
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putString(KEY_TOKEN, summon.token)
  }

  private fun summonedBy(intent: Intent?, saved: String?) =
    Summoned(
      token =
        Summon.tokenFor(
          saved = saved,
          // Minted by the wake word service, so that saying the same thing twice is two
          // summons. The system's assistant intent carries nothing of ours.
          fromIntent = intent?.getStringExtra(WakeService.EXTRA_TOKEN),
          fresh = UUID.randomUUID().toString(),
        ),
      spoken = intent?.getStringExtra(WakeService.EXTRA_SAID).orEmpty(),
      // Summoned to be typed at rather than spoken to: the widget's bar, which is a search
      // box and should behave like one. A summons opens the microphone, because somebody
      // holding the power button is not holding a keyboard - somebody who just tapped a text
      // field is. Read here with the rest of the summons so that a second tap on the bar,
      // which arrives at onNewIntent rather than at onCreate, means the same thing as the
      // first.
      typing = intent?.getBooleanExtra(EXTRA_TYPE, false) == true,
    )

  private fun openFullApp() {
    startActivity(
      Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    // The panel goes. Leaving it behind the app it just opened would put it back on screen the
    // moment somebody pressed back.
    finish()
  }

  companion object {
    private const val KEY_TOKEN = "summon_token"

    /** Set by the home screen bar: open with the keyboard up and the microphone shut. */
    const val EXTRA_TYPE = "com.lin.agent.extra.TYPE"

    /** How long the panel will wait for one setting before opening without it. */
    private const val SETTING_WAIT_MS = 250L
  }
}

/** One summon: which one it is, and whatever was already said. */
private data class Summoned(
  val token: String = "",
  val spoken: String = "",
  val typing: Boolean = false,
)
