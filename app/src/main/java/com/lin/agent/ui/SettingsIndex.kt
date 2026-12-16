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

import androidx.annotation.StringRes
import com.lin.agent.R

/**
 * What can be found by searching settings: every section, the category it lives in, and the
 * words somebody is likely to type looking for it.
 *
 * A hand-written list, and that is a deliberate choice over discovering the sections from the
 * screen itself. The useful search terms are mostly *not* in the headings - nobody types
 * "Data" looking for their Obsidian vault, they type "obsidian" or "markdown" - so the list
 * has to carry words the screen never shows. The cost is that a new section has to be added
 * here too; a test keeps the categories honest, and a section missing from the index is
 * findable by opening its category, which is where everybody looked before this existed.
 */
internal data class SettingEntry(
  val tab: SettingsTab,
  @param:StringRes val title: Int,
  /** Words that are not in the title but are what somebody would actually type. */
  val alsoKnownAs: String = "",
)

internal val settingsIndex: List<SettingEntry> =
  listOf(
    SettingEntry(SettingsTab.BRAIN, R.string.settings_models_heading, "model download gemma gguf phone local"),
    SettingEntry(SettingsTab.BRAIN, R.string.settings_server_heading, "ollama url address api lan ip llama"),
    SettingEntry(SettingsTab.BRAIN, R.string.settings_server_models_heading, "ollama model name"),
    SettingEntry(SettingsTab.BRAIN, R.string.settings_answer_heading, "where answers come from switch phone server"),
    SettingEntry(SettingsTab.BRAIN, R.string.settings_reasoning_heading, "thinking budget"),
    SettingEntry(SettingsTab.BRAIN, R.string.settings_sampling_heading, "temperature top-p top-k context tokens"),
    SettingEntry(SettingsTab.PERSONA, R.string.settings_persona_heading, "personality character tone name about me"),
    SettingEntry(SettingsTab.PERSONA, R.string.settings_persona_preview_heading, "prompt preview"),
    SettingEntry(SettingsTab.PERSONA, R.string.settings_style, "writing style drafts sound like me tone"),
    SettingEntry(SettingsTab.VOICE, R.string.settings_voice_heading, "speech tts speak aloud piper kokoro language"),
    SettingEntry(SettingsTab.VOICE, R.string.settings_wake_heading, "hey yoru wake word listening microphone"),
    SettingEntry(SettingsTab.VOICE, R.string.settings_car_heading, "android auto driving watch wear os wrist"),
    SettingEntry(SettingsTab.VOICE, R.string.settings_car_shortcuts, "android auto tiles driving"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_phone_heading, "calls dialling contacts"),
    SettingEntry(
      SettingsTab.PHONE,
      R.string.settings_access_heading,
      "permission permissions allow access notifications calendar location do not disturb",
    ),
    SettingEntry(SettingsTab.PHONE, R.string.settings_sound_heading, "volume silent vibrate ringer"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_messages_heading, "sms texts notifications reply"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_calendar_heading, "events diary appointments"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_music_heading, "spotify player playback app"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_reminders_heading, "alarms timers"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_weather_heading, "forecast location"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_photos_heading, "pictures gallery index find"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_screen_heading, "read screen accessibility"),
    SettingEntry(SettingsTab.PHONE, R.string.settings_shell_heading, "shizuku adb privileged"),
    SettingEntry(SettingsTab.ROUTINES, R.string.settings_tab_routines, "automation triggers schedule charging bluetooth"),
    SettingEntry(SettingsTab.ROUTINES, R.string.settings_standing_heading, "standing instructions always rules"),
    SettingEntry(SettingsTab.TOOLS, R.string.settings_tools_heading, "what yoru can do switch off"),
    SettingEntry(SettingsTab.TOOLS, R.string.settings_search_heading, "web search tavily firecrawl wikipedia provider key"),
    SettingEntry(SettingsTab.TOOLS, R.string.settings_knowledge, "qdrant vector database rag collection embeddings"),
    SettingEntry(SettingsTab.TOOLS, R.string.settings_kitesurf_heading, "cloudflare browser screenshot page"),
    SettingEntry(SettingsTab.TOOLS, R.string.settings_mcp_heading, "model context protocol servers remote tools"),
    SettingEntry(
      SettingsTab.TOOLS,
      R.string.settings_connections,
      "immich photo library nextcloud cloud files notes google microsoft accounts api key sign in",
    ),
    SettingEntry(SettingsTab.DATA, R.string.notes_heading, "obsidian vault folder markdown"),
    SettingEntry(SettingsTab.DATA, R.string.settings_memory_heading, "remember forget facts"),
    SettingEntry(SettingsTab.DATA, R.string.settings_hindsight, "memory bank hindsight mcp collective"),
    SettingEntry(
      SettingsTab.DATA,
      R.string.settings_keeps_heading,
      "documents files training copies backup export restore",
    ),
    SettingEntry(SettingsTab.DATA, R.string.settings_timing, "speed how long tokens per second"),
    SettingEntry(SettingsTab.DATA, R.string.about_heading, "version debug report build licences"),
  )
