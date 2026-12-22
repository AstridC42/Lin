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
import android.text.format.DateFormat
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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.lin.agent.R
import com.lin.agent.core.car.forTheCar
import com.lin.agent.history.ChatHistory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.Date

/**
 * Yoru's latest answer on the home screen, with the question it answered.
 *
 * A card rather than a slab of text: the mark and the hour along the top, the question under
 * it in the quiet colour, the answer in the reading one. Tap it to carry on in the app, or the
 * disc to ask something else out loud. Redrawn whenever the history changes, so it is the last
 * answer rather than the last answer this widget happened to see.
 */
class LastAnswerWidget : GlanceAppWidget() {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Deps {
    fun history(): ChatHistory
  }

  override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL))

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val history = EntryPointAccessors.fromApplication(context, Deps::class.java).history()
    history.ready()
    val latest = history.chats.value.firstOrNull()
    val question = latest?.lines?.lastOrNull { it.fromUser }?.text.orEmpty()
    // The spoken form, which is the written one with the markup and the citations taken out:
    // a home screen is read at a glance and asterisks read as rubbish at that distance.
    val answer =
      latest?.lines?.lastOrNull { !it.fromUser }?.text?.let { forTheCar(it, longest = 600) }.orEmpty()
    val at =
      latest?.updatedAt?.takeIf { it > 0 }?.let {
        runCatching { DateFormat.getTimeFormat(context).format(Date(it)) }.getOrDefault("")
      }.orEmpty()
    val channel = latest?.channel.orEmpty()
    val look = widgetLook(context)
    provideContent {
      GlanceTheme(colors = widgetColors(context, look)) { Content(question, answer, at, channel) }
    }
  }

  @Composable
  private fun Content(question: String, answer: String, at: String, channel: String) {
    val context = LocalContext.current
    val size = LocalSize.current
    val tall = size.height >= TALL.height
    val wide = size.width >= WIDE.width
    Rimmed(
      radius = 24.dp,
      fill = GlanceTheme.colors.surfaceVariant,
      modifier =
        GlanceModifier.fillMaxSize()
          .appWidgetBackground()
          .clickable(actionStartActivity(WidgetActions.open(context))),
      contentAlignment = Alignment.TopStart,
    ) {
      Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
          YoruMark(size = 18.dp)
          Spacer(GlanceModifier.width(7.dp))
          Text(
            // The channel the answer came from, when it came from one: the same answer means
            // something different under "Work" than it does in the main conversation.
            channel.ifEmpty { context.getString(R.string.app_name) }.uppercase(),
            maxLines = 1,
            style = titleStyle(),
            modifier = GlanceModifier.defaultWeight(),
          )
          if (at.isNotEmpty() && wide) {
            Text(
              at,
              maxLines = 1,
              style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
              modifier = GlanceModifier.padding(end = 8.dp),
            )
          }
          MicDisc(
            size = 32.dp,
            action = actionStartActivity(WidgetActions.listen(context)),
            description = context.getString(R.string.speak),
          )
        }
        Spacer(GlanceModifier.height(if (tall) 10.dp else 7.dp))
        if (answer.isEmpty()) {
          Text(
            context.getString(R.string.widget_empty),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
            maxLines = 3,
          )
        } else {
          // The question only where there is a row to spare for it. On the smallest card the
          // answer is the thing worth keeping, and a question above it costs a quarter of
          // what there is to read.
          if (question.isNotEmpty() && wide) {
            Text(
              question,
              maxLines = if (tall) 2 else 1,
              style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
            Spacer(GlanceModifier.height(4.dp))
          }
          Text(
            answer,
            maxLines = if (tall) 9 else if (wide) 4 else 5,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
          )
        }
      }
    }
  }

  companion object {
    /** Redraws every placed copy, for when the history changes. Never fatal. */
    suspend fun refresh(context: Context) {
      runCatching { LastAnswerWidget().updateAll(context) }
    }

    /** Four cells by two: the answer, and nothing it does not need. */
    private val SMALL = DpSize(180.dp, 100.dp)
    /** Room for the question above the answer, and the hour beside the name. */
    private val WIDE = DpSize(250.dp, 100.dp)
    /** Half a screen: a whole answer, read without opening anything. */
    private val TALL = DpSize(250.dp, 190.dp)
  }
}

class LastAnswerWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = LastAnswerWidget()
}
