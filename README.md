<p align="center">
  <img src="docs/images/yoru-mark.svg" width="96" alt="Yoru">
</p>

<h1 align="center">Yoru</h1>

<p align="center">
  <b>A private AI assistant for Android that runs on your phone or on your own server.</b><br>
  Ask, search, and get things done on the phone, with no account, no cloud and no tracking.
</p>

<p align="center">
  Built by <a href="https://github.com/AstridC42"><b>AstridC42</b></a> with <a href="https://claude.com/claude-code">Claude Code</a> by Anthropic
</p>

<p align="center">
  <a href="../../releases">Download</a> ·
  <a href="docs/INSTALL.md">Install guide</a> ·
  <a href="docs/ARCHITECTURE.md">How it works</a> ·
  <a href="CONTRIBUTING.md">Contribute</a>
</p>

---

Yoru is an open-source replacement for Google Assistant and Gemini. It answers in a chat (or by
voice), and it can act on the phone: turn on the flashlight, open apps, set reminders, read and
draft messages, search the web and read the pages it finds, add calendar events, play music, and
press the buttons in other apps when there is no other way in.

The model that answers is yours. Yoru runs **Gemma on the phone itself**, or talks to **your own
server** (Ollama, vLLM, Unsloth or another OpenAI-compatible server). Nothing goes to
a company's cloud unless you point it there.

## Features

**Conversation**
- Chat with streaming answers, Markdown, sources as chips, copy / read aloud / retry / share.
- Conversation history in a side drawer, with search across everything.
- **Channels:** a subject with its own conversations, kept beside the main chat. Move a
  conversation into one, rename a channel; an empty channel is simply gone.
- Attach photos and documents (PDF, Word, text).
- **Photo cut-out:** tap anything in a photo to cut it out, save it as a transparent PNG, blur
  the background, share it, or ask Yoru about it. Runs on the phone (Google's Magic Touch model).
- Voice in and out with **Yoru's own voice and hearing**, on the phone (no Google speech
  services needed); Yoru can be set as the phone's default digital assistant. Voice conversations
  can carry on in the background, with the screen off or another app open.
- **A task list Yoru keeps**, for the third kind of thing it has to hold on to: not a moment
  (that is a reminder) or a schedule (a routine), but something open whose only real question is
  whose move it is. Yoru writes them down as you talk - "I will look into it", "I need you to
  decide which of these two" - and what is waiting on you is what the drawer shows first.
- **Four palettes and a way to set the rest of the look:** *Soot & brass* as drawn, *Verdigris*
  for the same instrument left in the rain, *Ember* for the inside of the furnace, *Ink* for no
  metal at all - or the wallpaper's own colours if that is what you want. Day, night or whatever
  the phone is doing; four text sizes; and true black for an OLED screen. The widgets follow it
  too. Settings → Look.
- **Home screen widgets**, in Yoru's own colours rather than the wallpaper's: an "Ask Yoru" bar
  with three ways in - the mark opens the app, the bar opens the panel with the keyboard up, the
  brass disc opens it listening - which shrinks to two cells and grows a row of one-tap
  questions; and Yoru's last answer as a card, with the question above it and a microphone for
  the next one.
- Shows the model's thinking when the model supports it, and a Stop that stops it where it is.
- **Two layouts:** *Instrument*, where a brass dial is home and voice comes first, or *Foundry*,
  where the conversation is home and the dial shrinks to a mic. Settings → Layout.
- **Write like me** (off by default): before Yoru drafts something to send *as you*, it can show
  the model two or three of your own past messages so the draft sounds like you. It never
  touches Yoru's own replies.

**Acting on the phone**
- Flashlight, Wi-Fi, Bluetooth, Do Not Disturb, airplane mode; open any app by name or by kind
  ("open gallery", "open clock").
- Reminders that notify, timers and alarms, calendar events, contacts, calls (staged by default).
- Read notifications and draft replies; nothing is sent until you tap Send.
- Find photos by what is in them, navigate, weather, media controls.
- Read the screen, and **press what is on it**, in any app — so Yoru can finish a job in an app
  that offers nothing else to hook into. Anything that spends money, deletes something or cannot
  be undone is refused by the code rather than by a sentence of prompt, and handed back to you.
- Simple commands ("flashlight on", "open camera") run **instantly**, without waiting for a model.

**Knowledge**
- Web search with fallbacks: DuckDuckGo (no setup), SearXNG, Brave, Firecrawl, Tavily, Wikipedia.
- Notes in your Obsidian vault: choose a folder in the vault and Yoru can search, read, create and add to
  your Markdown notes ("what did I write about the trip?", "add milk to my shopping list"). It opens only
  that folder, through Android's folder picker, and never deletes or rewrites your text. Yoru also keeps a
  notebook of her own in a "Yoru notes" folder there (one note per topic, dated entries) that you can read,
  and write in, from Obsidian.
- Optional [Cloudflare Kitesurf](https://developers.cloudflare.com/browser-run/kitesurf/) browser: reads pages that
  need JavaScript or turn phones away, and shows a screenshot of a page. Your own Cloudflare token; page
  addresses are sent to Cloudflare.
- Reads the top pages, answers from their content with numbered citations, and shows pictures.
- **Knowledge base:** read a page or a whole site into a [Qdrant](https://qdrant.tech/) database
  of your own — or hand Yoru a document, or text you dictate, to keep — then search all of it
  later. Pages are fetched by Firecrawl (yours or the hosted one); every passage is turned into
  a vector on the phone, so the text itself only ever reaches your Qdrant.
- Long-term memory: remembers facts you tell it, and can learn from finished conversations.
- **Memory banks (Hindsight):** as many as you like, each an MCP memory server of your own — one
  for yourself, a shared one for a household later. What Yoru already remembers on the phone can
  be copied into a bank, and the copy on the phone stays where it is.
- **Your own apps:** search your whole Immich photo library by what is in the picture, and
  find, read and write files and notes in your Nextcloud. Signing in to Nextcloud happens in
  your browser and gives this phone its own revocable app password. See
  [docs/CONNECTIONS.md](docs/CONNECTIONS.md) for what else can be connected and what each needs.
- A short "about you" quiz sets tone, length, units and more.

**Everywhere**
- Android Auto: a car screen with a mic button, and a hands-free chat through the car's messaging.
- Wear OS: the same conversation appears on your wrist with a reply button, so you can ask by
  voice from the watch and read the answer there. Nothing to install on the watch — it is the
  phone app's notification, and the phone does the thinking.
- Routines: questions Yoru asks itself on a schedule and notifies you with the answer — or,
  if you ask it to, stays quiet unless the answer is worth telling you.
- MCP client: connect Yoru to any Model Context Protocol server for more tools, on a screen of
  its own — add, edit and remove servers, set the headers they need, see what each one answered
  and switch its tools on and off one at a time. Presets for the addresses that are easy to get
  wrong, and a server that turns out to be an MCP *portal* is opened rather than reported as
  having three tools.
- Optional Shizuku integration for switches Android normally keeps from apps.
- Built for foldables: unfolded, the chat list sits beside the conversation (split on the hinge
  when half open like a book); in tabletop mode the conversation goes above the crease.

## Models

| Where | What | Notes |
| --- | --- | --- |
| On the phone | Gemma 4 E2B / E4B (LiteRT-LM) | Downloads in the app, 2.6–3.7 GB. Works offline. |
| On the phone | MobileActions 270M (optional) | Handles short commands in about 0.3 s. Gated: needs a Hugging Face token. |
| On the phone | EmbeddingGemma 2 (optional) | Memory, photo and knowledge search by meaning. |
| On the phone | Magic Touch (optional) | Photo cut-out. 30 MB, downloads the first time you use it. |
| On the phone | Piper Amy or Kokoro | Yoru's voice. 67 MB (fast) or 103 MB (most natural, 11 voices). |
| On the phone | Moonshine Tiny or Whisper Base, with Silero | Yoru's hearing. 108 MB (English) or 208 MB (many languages). |
| Your server | Any model on Ollama, vLLM, Unsloth or another OpenAI-compatible server | Settings → Model server. |

Each message goes to the fastest thing that can handle it: an instant command, then the small
on-phone model, then your main model. Yoru checks the server when you open the app and only
loads the phone's own model when the server is not answering.

Tools work against a server model whether or not its chat template knows how to report a call:
Yoru sends the tools both ways, reads calls written into the reply as well as reported properly,
and runs them. A model that names a tool without calling it, and then describes a result it was
never given, is the one failure an assistant must not have.

## Install

Grab `yoru-…-arm64-v8a.apk` from the [releases page](../../releases) and open it on the phone.
That one APK is the whole app — there is nothing separate to install for the car or the watch.
Android 12 or newer. The first run walks through the few things Yoru needs and leaves the rest
for later; Settings has a search box for finding any of it again. The
[install guide](docs/INSTALL.md) covers the warnings Android and Samsung show for apps from
outside the Play Store.

There are two downloads there, and the difference is worth knowing before you pick one:

- **The test build** (`yoru-0.1.0-dev.…`) is published from every push to `main` and is the one
  with the current work in it. It also has whatever broke this week.
- **The stable release** (`yoru-v…`) is cut by hand and is usually older - at the time of
  writing, considerably older.

Take the version numbers at face value rather than the word "latest". GitHub's
`releases/latest` means *the newest release that is not a pre-release*, and every test build is
marked as one - so that link serves the hand-cut stable however long ago it was made. This page
used to point at it, which is a good way to install a two-month-old app and wonder why nothing
has changed.

Both are signed with the same key, so one installs over the other without losing anything.

## Privacy

- No account, no analytics, no ads. Yoru has no servers of its own.
- Conversations, memory and settings stay on the phone, in the app's private storage.
- Nothing leaves by itself. Yoru is excluded from Google's cloud backup **and** from Android's
  device-to-device transfer, so setting up a new phone from this one does not carry Yoru's
  memories, your server address or your keys across. The Backup screen is the only way they
  move, and you drive it.
- Yoru talks only to what you configure: your model server, the search service you choose, and
  Hugging Face for model downloads. Each key you enter is stored on your phone only.
- Actions that reach other people (messages and calls) are staged for you to confirm.

## Build from source

```bash
git clone https://github.com/AstridC42/Lin.git
cd Lin
./gradlew :app:assembleDebug
```

Needs JDK 21 and the Android SDK (platform 37). See [docs/BUILDING.md](docs/BUILDING.md).

The repository is still called `Lin`, which is what the app was called before it was Yoru. The
Android package id is `com.lin.agent` for the same reason, and both stay as they are: renaming
the package would install a second app beside the first and leave everything the first one had
stored behind it.

## Project layout

```
app/      Android app: UI (Jetpack Compose), tools, voice, car, notifications, DI (Hilt)
engine/   The turn loop, on-device (LiteRT-LM) and server backends, tool calling, MCP
core/     Plain Kotlin logic with unit tests: search, reading, memory, persona, settings, …
docs/     Install, building, architecture, releasing, and the development log
```

## Contributing

Contributions are welcome: bug reports, ideas and pull requests. Start with
[CONTRIBUTING.md](CONTRIBUTING.md). Security issues: see [SECURITY.md](SECURITY.md).

## License

Yoru is licensed under the [Apache License 2.0](LICENSE). Models are downloaded by you from their
publishers and are covered by their own terms (for Gemma, the
[Gemma Terms of Use](https://ai.google.dev/gemma/terms)).

## Author

Yoru is created and maintained by [AstridC42](https://github.com/AstridC42), and was built with
[Claude Code](https://claude.com/claude-code), Anthropic's AI coding assistant.

## Thanks

Yoru was born from [Google AI Edge Gallery](https://github.com/google-ai-edge/gallery), which showed
what on-device models can do on a phone and where the idea for Yoru started. Yoru is now its own app,
written from scratch, and runs on Google's [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM)
and [Gemma](https://ai.google.dev/gemma) models.

Yoru is not affiliated with, endorsed by, or sponsored by Google.

Yoru's name is written on its icon in Sherman's Circular Gallifreyan, Loren Sherman's fan-made
alphabet, which he makes free for anyone to use ([shermansplanet.com](https://shermansplanet.com/)).
Doctor Who, and the idea of a circular Gallifreyan language, are the BBC's; Yoru is not affiliated
with or endorsed by them either.

Yoru's look comes from the Astrid-design system — soot and brass, copper and verdigris, with the
instrument faces drawn in code rather than shipped as pictures. Its text face is
[IBM Plex Mono](https://github.com/IBM/plex) (SIL Open Font License), and its titles are set in
BigBlue Terminal by [VileR](https://int10h.org/) (CC BY-SA 4.0), both in their
[Nerd Fonts](https://www.nerdfonts.com/) v3.5.1 builds, cut down to the characters Yoru uses.
