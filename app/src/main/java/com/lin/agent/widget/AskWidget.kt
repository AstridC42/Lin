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

package com.lin.agent.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.lin.agent.AssistActivity
import com.lin.agent.MainActivity
import com.lin.agent.R
import com.lin.agent.voice.WakeService

/** Ways into Yoru from a widget, shared by both of them. */
internal object WidgetActions {
  /** The app, with the conversation and everything behind it. */
  fun open(context: Context) =
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /** The assistant panel, already listening - the same as the "listen" shortcut. */
  fun listen(context: Context) =
    Intent()
      .setClassName(context, "com.lin.agent.ListenActivity")
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /**
   * The assistant panel with the keyboard up, which is what tapping a search bar should do.
   *
   * It does not open the whole app: somebody tapping a bar on their home screen wants to ask
   * one thing and go back to what they were doing, and the panel closes back onto the home
   * screen instead of leaving them inside Yoru.
   */
  fun type(context: Context) =
    Intent(context, AssistActivity::class.java)
      .putExtra(AssistActivity.EXTRA_TYPE, true)
      .setData("yoru://type".toUri())
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /**
   * The assistant panel, asking [question] straight away. No token, so every tap is its own
   * question; a distinct address per question, so Android keeps their taps apart.
   */
  fun ask(context: Context, question: String) =
    Intent(context, AssistActivity::class.java)
      .putExtra(WakeService.EXTRA_SAID, question)
      .setData(("yoru://ask/" + Uri.encode(question)).toUri())
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/**
 * "Ask Yoru" on the home screen: a brass-rimmed bar with three ways in.
 *
 * Three, because a bar with one tap target wastes the row it occupies. The mark opens the app
 * where the conversations are; the bar itself opens the panel with the keyboard up; the disc
 * opens the panel listening. Given a second row of height it adds the questions worth a single
 * tap, each of which goes straight to an answer without passing through a keyboard.
 */
class AskWidget : GlanceAppWidget() {

  override val sizeMode = SizeMode.Responsive(setOf(NARROW, BAR, TALL))

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val look = widgetLook(context)
    provideContent { GlanceTheme(colors = widgetColors(context, look)) { AskContent() } }
  }

  @Composable
  private fun AskContent() {
    val context = LocalContext.current
    val size = LocalSize.current
    Column(
      modifier = GlanceModifier.fillMaxSize().appWidgetBackground(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Rimmed(
        radius = 26.dp,
        fill = GlanceTheme.colors.surfaceVariant,
        modifier = GlanceModifier.fillMaxWidth().height(52.dp),
      ) {
        Row(
          modifier = GlanceModifier.fillMaxSize().padding(start = 12.dp, end = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          YoruMark(
            size = 24.dp,
            action = actionStartActivity(WidgetActions.open(context)),
            description = context.getString(R.string.widget_open),
          )
          if (size.width >= BAR.width) {
            Text(
              context.getString(R.string.widget_ask),
              maxLines = 1,
              style =
                TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 15.sp),
              modifier =
                GlanceModifier.defaultWeight()
                  .padding(start = 10.dp, end = 8.dp)
                  .clickable(actionStartActivity(WidgetActions.type(context))),
            )
          } else {
            // Two cells wide: no room for the words, but the space is still the way in to
            // typing. A Box rather than a Spacer, because a spacer takes no clicks.
            Box(
              modifier =
                GlanceModifier.defaultWeight()
                  .fillMaxSize()
                  .clickable(actionStartActivity(WidgetActions.type(context))),
              content = {},
            )
          }
          MicDisc(
            size = 42.dp,
            action = actionStartActivity(WidgetActions.listen(context)),
            description = context.getString(R.string.speak),
          )
        }
      }
      if (size.height >= TALL.height) {
        Spacer(GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
          QUICK.forEachIndexed { index, (label, question) ->
            if (index > 0) Spacer(GlanceModifier.width(6.dp))
            Quick(label = label, question = question, modifier = GlanceModifier.defaultWeight())
          }
        }
      }
    }
  }

  /**
   * One question, one tap.
   *
   * The chip says a word and sends a sentence. A chip wide enough for "What have I got on
   * today?" is a chip three to a row cannot be, and the word is what somebody reads at arm's
   * length anyway; the sentence is what Yoru is asked.
   */
  @Composable
  private fun Quick(label: Int, question: Int, modifier: GlanceModifier) {
    val context = LocalContext.current
    Rimmed(
      radius = 14.dp,
      fill = GlanceTheme.colors.primaryContainer,
      modifier =
        modifier
          .height(40.dp)
          .clickable(actionStartActivity(WidgetActions.ask(context, context.getString(question)))),
    ) {
      Text(
        context.getString(label),
        maxLines = 1,
        style =
          TextStyle(
            color = GlanceTheme.colors.onPrimaryContainer,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          ),
      )
    }
  }

  companion object {
    /** Redraws every placed copy, for when the look changes. Never fatal. */
    suspend fun refresh(context: Context) {
      runCatching { AskWidget().updateAll(context) }
    }

    /** Two cells: no room for words, so the mark and the microphone and nothing else. */
    private val NARROW = DpSize(110.dp, 56.dp)
    /** The bar as it is meant to be seen. */
    private val BAR = DpSize(180.dp, 56.dp)
    /** A second row, for the questions worth a single tap. */
    private val TALL = DpSize(180.dp, 104.dp)

    /** The word on the chip, and the question it sends. */
    val QUICK =
      listOf(
        R.string.widget_quick_today to R.string.empty_today,
        R.string.widget_quick_missed to R.string.empty_missed,
        R.string.widget_quick_music to R.string.empty_music,
      )
  }
}

class AskWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = AskWidget()
}
