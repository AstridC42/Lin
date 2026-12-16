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

package com.lin.agent.core.models

import android.os.Build

/** What a model is for. The app loads at most one of each at a time. */
enum class ModelRole {
  /** Holds the conversation, routes, and writes briefs. Resident. */
  CHAT,

  /** Turns text and media into vectors. Loaded for a burst, then released. */
  EMBED,

  /** A small model that only turns a short command into an action. See MobileActions. */
  ACTIONS,

  /** Finds the object at a tapped point in a photo, for cutting it out. */
  SEGMENT,

  /** Yoru's own voice: text to speech on the phone. */
  VOICE,

  /** Yoru's own hearing: speech to text on the phone. */
  HEARING,

  /** Hears when somebody starts and stops talking, for [HEARING]. */
  SPEECH_DETECTOR,
}

/**
 * One downloadable build of a model: the file on the Hub, and exactly how long it is.
 *
 * The two travel together, and that is the whole point of the type. They used to be separate
 * fields - a file name that varied by chip, and one size that did not - and the downloader
 * resolved them independently: it fetched the chip-specific build and then checked its length
 * against the portable build's. On a phone with an SoC build published, that is a download that
 * can only ever fail its own length check, five times over, for about fifteen gigabytes of
 * somebody's data allowance. Paired, the mistake is not expressible.
 */
data class ModelBuild(val file: String, val sizeBytes: Long)

/**
 * One model this app knows how to run.
 *
 * Deliberately a short hand-written list rather than a fetched allowlist. The first version read a
 * remote catalogue versioned by *its own* app version, which meant pinning a file on somebody
 * else's branch and discovering - the hard way - that a stale pin left a whole feature with no
 * model at all. This app needs two or three known files, so the list is code and a change to it
 * is a commit.
 */
data class CatalogModel(
  val name: String,
  val role: ModelRole,
  /** Hugging Face repo. Apache-2.0 and ungated, so no token and no licence screen. */
  val repoId: String,
  /** The build that runs anywhere: CPU and GPU, no vendor runtime needed. */
  val portable: ModelBuild,
  /** Gigabytes of device RAM below which this should not be the default. */
  val minMemoryGb: Int,
  val contextTokens: Int,
  val supportsImages: Boolean = false,
  val supportsAudio: Boolean = false,
  /**
   * NPU builds, keyed by `Build.SOC_MODEL`.
   *
   * Carried as data and deliberately not selected by anything - see [build]. Running one needs
   * vendor runtime libraries on the device and the documented path is a command-line binary
   * rather than an app; Google ships these models GPU/CPU-only in its own app, which is the
   * clearest evidence available that the path is not ready. The sizes are here because the only
   * thing standing between this map and a working NPU download is a length to check against, and
   * leaving that to be looked up later is how the last bug happened.
   */
  val socBuilds: Map<String, ModelBuild> = emptyMap(),
  /** Where to fetch it, for a model that is not on Hugging Face. */
  val directUrl: String? = null,
) {
  /**
   * The build to use on a device whose chip reports [socModel]. Always the portable one.
   *
   * A function that ignores its argument, on purpose, and worth explaining rather than
   * simplifying away. This is the one seam where a chip name could decide which file gets
   * downloaded, and it used to: it returned the NPU build whenever the Hub had one for the chip.
   * Keeping the parameter is what lets a test name a chip and assert that nothing happens -
   * `Build.SOC_MODEL` is empty off-device, so a no-argument version could not be tested at all.
   *
   * Why there is no selection here: these builds are not interchangeable. They are bigger than
   * the portable build rather than smaller - the SM8750 build of E2B is 3.02 GB against 2.59 GB -
   * and one loaded without its vendor runtime fails inside native code, where there is no
   * exception to catch and no message to show. Choosing one has to be a decision with a working
   * loader behind it, not a map lookup on a chip name.
   */
  fun buildFor(socModel: String): ModelBuild = portable

  /** Downloaded as one archive and unpacked into a folder, rather than used as a single file. */
  val isArchive: Boolean
    get() = portable.file.endsWith(ARCHIVE_SUFFIX)

  /** The build to download and load on this device. */
  val build: ModelBuild
    get() = buildFor(currentSocModel())
}

/** `Build.SOC_MODEL` where the platform has it, empty below API 31. */
fun currentSocModel(): String =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""

/** What an archive model's download ends in. */
const val ARCHIVE_SUFFIX = ".tar.bz2"

object ModelCatalog {

  /**
   * Gemma 4 E2B. The default chat model.
   *
   * Default rather than E4B even though this phone meets E4B's minimum exactly, because exactly is
   * not comfortably: 3.66 GB of weights plus an 8,192-token cache plus the system is the footprint
   * where Android's low-memory killer takes an interest, and an OOM kill runs no Java code on the
   * way down - so it leaves no stack trace and looks from outside like the app vanishing.
   */
  val GEMMA_4_E2B =
    CatalogModel(
      name = "Gemma 4 E2B",
      role = ModelRole.CHAT,
      repoId = "litert-community/gemma-4-E2B-it-litert-lm",
      // Read off the Hub, not copied from the first version's allowlist, which says 2_594_275_328. The
      // downloader verifies length, so a figure that is merely close would make every completed
      // download look wrong.
      portable = ModelBuild("gemma-4-E2B-it.litertlm", 2_588_147_712),
      minMemoryGb = 8,
      contextTokens = 8192,
      supportsImages = true,
      supportsAudio = true,
      // E2B has NPU builds and E4B does not, so there is no uniform rule here - and the naming
      // differs from the embedder's, lowercase where that one is capitalised. Both facts came
      // from listing the repositories rather than from assuming symmetry.
      socBuilds =
        mapOf(
          "SM8750" to
            ModelBuild("gemma-4-E2B-it_qualcomm_sm8750.litertlm", 3_016_294_400),
          "QCS8275" to
            ModelBuild("gemma-4-E2B-it_qualcomm_qcs8275.litertlm", 3_294_593_024),
          "Tensor G5" to
            ModelBuild("gemma-4-E2B-it_Google_Tensor_G5.litertlm", 3_113_545_589),
          "Tensor G6" to
            ModelBuild("gemma-4-E2B-it_Google_Tensor_G6.litertlm", 3_313_938_293),
        ),
    )

  /**
   * Gemma 4 E4B. Better, and a setting rather than the default. See the note above.
   *
   * No SoC builds at all, unlike E2B - so on a phone whose chip has an NPU variant, the smaller
   * model is the one with more ways to run.
   */
  val GEMMA_4_E4B =
    CatalogModel(
      name = "Gemma 4 E4B",
      role = ModelRole.CHAT,
      repoId = "litert-community/gemma-4-E4B-it-litert-lm",
      // Also from the Hub; the allowlist says 3_662_311_424.
      portable = ModelBuild("gemma-4-E4B-it.litertlm", 3_659_530_240),
      minMemoryGb = 12,
      contextTokens = 8192,
      supportsImages = true,
      supportsAudio = true,
    )

  /**
   * EmbeddingGemma 2, the 740M multimodal build.
   *
   * The 740M rather than the 270M text build, because media search is in scope: this is the same
   * 270M text backbone with a vision and an audio encoder attached, and everything lands in one
   * shared 768-dimensional space. So memory and media are searchable together rather than
   * separately, which is what makes "the photo I was talking about on Tuesday" a single query.
   */
  val EMBEDDING_GEMMA_2 =
    CatalogModel(
      name = "EmbeddingGemma 2",
      role = ModelRole.EMBED,
      repoId = "litert-community/embeddinggemma-2-740m-litert-lm",
      portable = ModelBuild("embeddinggemma-2-740m.litertlm", 484_622_336),
      minMemoryGb = 8,
      contextTokens = 8192,
      supportsImages = true,
      supportsAudio = true,
      socBuilds =
        mapOf(
          "SM8750" to
            ModelBuild("embeddinggemma-2-740m_Qualcomm_SM8750.litertlm", 543_522_816),
          "SM8850" to
            ModelBuild("embeddinggemma-2-740m_Qualcomm_SM8850.litertlm", 559_448_064),
          "SM8650" to
            ModelBuild("embeddinggemma-2-740m_Qualcomm_SM8650.litertlm", 562_659_328),
          "SM8550" to
            ModelBuild("embeddinggemma-2-740m_Qualcomm_SM8550.litertlm", 562_905_088),
          "QCS8275" to
            ModelBuild("embeddinggemma-2-740m_Qualcomm_QCS8275.litertlm", 562_888_704),
          "MT6991" to
            ModelBuild("embeddinggemma-2-740m_MediaTek_MT6991.litertlm", 895_008_768),
          "MT6993" to
            ModelBuild("embeddinggemma-2-740m_MediaTek_MT6993.litertlm", 864_681_984),
          "Tensor G5" to
            ModelBuild("embeddinggemma-2-740m_Google_Tensor_G5.litertlm", 657_656_500),
          "Tensor G6" to
            ModelBuild("embeddinggemma-2-740m_Google_Tensor_G6.litertlm", 615_713_460),
        ),
    )

  /**
   * Google's FunctionGemma 270M, fine-tuned for phone actions. Gated: the licence has to be
   * accepted on Hugging Face and a token put in settings before it will download. About 0.3 s
   * to an answer on a phone's CPU, which is why it is worth having beside a bigger model.
   */
  val MOBILE_ACTIONS =
    CatalogModel(
      name = "MobileActions 270M",
      role = ModelRole.ACTIONS,
      repoId = "litert-community/functiongemma-270m-ft-mobile-actions",
      portable = ModelBuild("mobile_actions_q8_ekv1024.litertlm", 288_964_608),
      minMemoryGb = 4,
      contextTokens = 1024,
    )

  /**
   * Google's Magic Touch interactive segmenter: tap a point in a photo and it outlines the object
   * there. Version 1 pinned rather than "latest", so the size the download is checked against
   * cannot change underneath it.
   */
  val MAGIC_TOUCH =
    CatalogModel(
      name = "Magic Touch",
      role = ModelRole.SEGMENT,
      repoId = "",
      portable = ModelBuild("interactive_segmentation.task", 30_525_312),
      minMemoryGb = 4,
      contextTokens = 0,
      directUrl =
        "https://storage.googleapis.com/mediapipe-models/interactive_segmenter_v2/magic_touch/int8/1/interactive_segmentation.task",
    )

  // Yoru's own voice and hearing: sherpa-onnx's packaged models, from its official releases.

  /** Piper's Amy: clear and fast - the default voice. */
  val PIPER_AMY =
    CatalogModel(
      name = "Piper Amy",
      role = ModelRole.VOICE,
      repoId = "",
      portable = ModelBuild("vits-piper-en_US-amy-medium.tar.bz2", 67_223_746),
      minMemoryGb = 2,
      contextTokens = 0,
      directUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-amy-medium.tar.bz2",
    )

  /** Kokoro: the most natural of the voices, with eleven to choose from, and slower. */
  val KOKORO =
    CatalogModel(
      name = "Kokoro",
      role = ModelRole.VOICE,
      repoId = "",
      portable = ModelBuild("kokoro-int8-en-v0_19.tar.bz2", 103_248_205),
      minMemoryGb = 4,
      contextTokens = 0,
      directUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2",
    )

  /** Moonshine Tiny: English, and fast enough to show words as they are said - the default. */
  val MOONSHINE_TINY =
    CatalogModel(
      name = "Moonshine Tiny",
      role = ModelRole.HEARING,
      repoId = "",
      portable = ModelBuild("sherpa-onnx-moonshine-tiny-en-int8.tar.bz2", 107_600_538),
      minMemoryGb = 2,
      contextTokens = 0,
      directUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-tiny-en-int8.tar.bz2",
    )

  /** Whisper Base: many languages, at about twice the size. */
  val WHISPER_BASE =
    CatalogModel(
      name = "Whisper Base",
      role = ModelRole.HEARING,
      repoId = "",
      portable = ModelBuild("sherpa-onnx-whisper-base.tar.bz2", 207_557_382),
      minMemoryGb = 3,
      contextTokens = 0,
      directUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-base.tar.bz2",
    )

  /** Silero: hears when somebody starts and stops talking. Fetched with whichever hearing. */
  val SILERO_VAD =
    CatalogModel(
      name = "Silero VAD",
      role = ModelRole.SPEECH_DETECTOR,
      repoId = "",
      portable = ModelBuild("silero_vad.onnx", 643_854),
      minMemoryGb = 1,
      contextTokens = 0,
      directUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
    )

  val voices = listOf(PIPER_AMY, KOKORO)
  val hearings = listOf(MOONSHINE_TINY, WHISPER_BASE)

  val all =
    listOf(
      GEMMA_4_E2B, GEMMA_4_E4B, EMBEDDING_GEMMA_2, MOBILE_ACTIONS, MAGIC_TOUCH,
      PIPER_AMY, KOKORO, MOONSHINE_TINY, WHISPER_BASE, SILERO_VAD,
    )

  val chatModels = all.filter { it.role == ModelRole.CHAT }

  fun byName(name: String): CatalogModel? = all.firstOrNull { it.name == name }

  /**
   * The chat model to use when the user has not chosen, given the device's memory.
   *
   * Never returns one the device cannot hold: on a phone below E2B's own minimum there is nothing
   * sensible to default to, and saying so is better than loading something that will be killed.
   */
  fun defaultChatModel(memoryGb: Int): CatalogModel? =
    chatModels.filter { it.minMemoryGb <= memoryGb }.minByOrNull { it.build.sizeBytes }

  /**
   * Which downloaded chat model should answer.
   *
   * Nothing read the user's choice before this. `chatModelName` was stored by the settings
   * screen, carried in the settings file and consulted by no one, so downloading a second
   * model gave no way to use it - the app picked for you and there was no argument to be had.
   *
   * The order is: what the user asked for, if it is actually here; otherwise the one this
   * phone should be running; otherwise the smallest thing present. A choice that is no longer
   * downloaded falls through rather than leaving the app with nothing to answer with - the
   * setting is a preference, not a promise that the file exists.
   */
  fun chatModelToUse(present: List<CatalogModel>, chosenName: String, memoryGb: Int): CatalogModel? {
    if (present.isEmpty()) return null
    present.firstOrNull { it.name == chosenName }?.let {
      return it
    }
    val preferred = defaultChatModel(memoryGb)
    return present.firstOrNull { it == preferred } ?: present.minByOrNull { it.build.sizeBytes }
  }

  /** Whether [model] is at or below the device's comfortable limit. */
  fun isComfortable(model: CatalogModel, memoryGb: Int): Boolean =
    memoryGb > model.minMemoryGb
}
