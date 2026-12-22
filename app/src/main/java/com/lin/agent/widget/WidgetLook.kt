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
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lin.agent.R
import com.lin.agent.SettingsEntryPoint
import com.lin.agent.core.look.Look
import com.lin.agent.core.look.ThemeMode
import com.lin.agent.ui.theme.schemeFor
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first

/**
 * What the widgets are made of: whichever palette Yoru is wearing, and the two shapes they are
 * drawn with.
 *
 * Not the wallpaper's colours, unless that is the palette somebody chose. Glance defaults to
 * Material You, which on a phone with a blue wallpaper gives Yoru a blue widget and the home
 * screen a stranger on it, while every other surface Yoru has is soot and brass.
 *
 * The launcher, not this app, decides which of the two schemes is drawn, by the system's dark
 * mode - so a light or dark choice in settings is honoured here by handing the launcher the same
 * scheme twice. There is nothing else a widget can do about it.
 */
internal fun widgetColors(context: Context, look: Look): androidx.glance.color.ColorProviders {
  val light = schemeFor(look.theme, dark = false, black = false, context = context)
  val dark = schemeFor(look.theme, dark = true, black = look.black, context = context)
  return when (look.mode) {
    ThemeMode.SYSTEM -> ColorProviders(light = light, dark = dark)
    ThemeMode.LIGHT -> ColorProviders(light = light, dark = light)
    ThemeMode.DARK -> ColorProviders(light = dark, dark = dark)
  }
}

/**
 * The look the widgets are drawn with, read from the same four settings the app reads. A widget
 * is redrawn by the launcher, in its own process, which is why this is read here rather than
 * handed down: there is no app running to hand it down.
 */
internal suspend fun widgetLook(context: Context): Look =
  runCatching {
      EntryPointAccessors.fromApplication(context.applicationContext, SettingsEntryPoint::class.java)
        .settings()
        .look
        .first()
    }
    .getOrDefault(Look())

/**
 * A panel with a brass rim: one box inside another, a hairline apart.
 *
 * Drawn this way rather than as a shape drawable because a drawable would have to carry its own
 * light and dark colours in `values/` and `values-night/`, which is the palette written down a
 * second place and left to drift. Two nested boxes cost one view and read their colours from
 * the same scheme as the text in them.
 */
@Composable
internal fun Rimmed(
  radius: Dp,
  fill: ColorProvider,
  modifier: GlanceModifier = GlanceModifier,
  rim: ColorProvider = GlanceTheme.colors.outline,
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable () -> Unit,
) {
  Box(
    modifier = modifier.background(rim).cornerRadius(radius).padding(RIM),
    contentAlignment = contentAlignment,
  ) {
    Box(
      modifier = GlanceModifier.fillMaxSize().background(fill).cornerRadius(radius - RIM),
      contentAlignment = contentAlignment,
      content = content,
    )
  }
}

/** The hairline itself. One dp, so that it reads as an edge rather than as a border. */
private val RIM = 1.dp

/**
 * The brass disc with a microphone on it: the one control both widgets share.
 *
 * Sized by the caller because it is the widget's largest tap target in the bar and a quieter
 * one in the answer card, and 48dp of brass on a card that is mostly text is a button shouting
 * over the thing it belongs to.
 */
@Composable
internal fun MicDisc(size: Dp, action: Action, description: String) {
  Box(
    modifier =
      GlanceModifier.size(size)
        .background(GlanceTheme.colors.primary)
        .cornerRadius(size / 2)
        .clickable(action),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      provider = ImageProvider(R.drawable.ic_mic),
      contentDescription = description,
      colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
      modifier = GlanceModifier.size(size * 0.46f),
    )
  }
}

/** Yoru's name, as the app writes it: the terminal face, spaced out, in brass. */
@Composable
internal fun titleStyle() =
  TextStyle(
    color = GlanceTheme.colors.primary,
    fontSize = 13.sp,
    fontWeight = FontWeight.Bold,
    fontFamily = FontFamily.Monospace,
  )

/** The mark, tinted rather than full colour: it sits beside text, not on its own. */
@Composable
internal fun YoruMark(size: Dp, action: Action? = null, description: String? = null) {
  val base = GlanceModifier.size(size)
  Image(
    provider = ImageProvider(R.drawable.yoru_mark_mono),
    contentDescription = description,
    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
    modifier = if (action == null) base else base.clickable(action),
  )
}
