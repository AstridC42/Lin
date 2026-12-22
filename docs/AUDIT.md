# Where Yoru actually stands

A pass over the whole app - security, capabilities, bugs - written to be read by somebody
deciding whether to rely on it every day. It says what holds up, what was fixed in the pass
itself, what is still open with a view on how much that matters, and what is not ready however
finished it looks.

Kept here rather than in a pull request so it can be corrected as things change. When something
in the "still open" list gets fixed, the line moves rather than being deleted: the history of
what was wrong is part of knowing what to trust.

**How any of this was checked.** By reading the code, by `./gradlew test` (around 1,400 unit
tests across `core` and `engine`), by `:app:lintDebug`, and by taking published APKs apart with
`aapt2`. **Nothing here has been run on a phone from the machine that wrote it** - there is no
emulator in that container and no route to the servers Yoru talks to. Every claim about how
something behaves on a device is reasoning about code, not an observation.

## Security

### What holds up

- **Every exported component is guarded.** The accessibility service by
  `BIND_ACCESSIBILITY_SERVICE`, the Shizuku provider by a permission no ordinary app holds, the
  Bluetooth receiver by a protected broadcast *and* a permission, the car service by a host
  validator that accepts only the signatures the Car App Library ships. The three activities
  that are open on purpose - the app, the panel, the listen alias - are the ones that have to
  be.
- **No custom TLS anywhere.** No `TrustManager`, no `HostnameVerifier`, nothing that quietly
  accepts a certificate it should not.
- **Pending intents are immutable** but one, and that one is the car's reply action, where
  `FLAG_MUTABLE` is what lets the system fill in the dictated text. It names an explicit
  component in this app, so nothing else can be filled in instead.
- **The debug report carries nothing secret.** Versions, device, what is switched on, which
  permissions Android granted - and the server address described ("a name on your own network")
  rather than given.
- **Actions that reach other people are staged.** A message is written, never sent; a call is
  offered, not placed.
- **Presses that cannot be undone are refused by code**, not by a sentence of prompt - see
  `core/screen/Acting.kt`.
- **Yoru is excluded from Google's cloud backup and from device-to-device transfer.** Setting
  up a new phone does not carry the memories, the server address or the keys across.

### Fixed in this pass

- **The refusal list was English only.** On a phone set to Hebrew that is not a shorter list,
  it is no list: every bank and shop app labels its one irreversible button in Hebrew and all
  of them were waved through. Hebrew is in the list now, with the Hebrew for "OK" deliberately
  left out of it.
- **A shared document could end the process.** The file was read with no cap, and the prose
  inside a `.docx` was decompressed with no cap - a 40 kB file can hold a gigabyte of the same
  byte, which is an old trick and still works. Both are capped now, and a PDF is extracted to
  400 pages rather than to however many it claims.
- **An address that sends its key in the clear now says so**, under the field where it is
  typed - but only when it is going somewhere off this network, because `http://` to a model
  server in a cupboard is how every self-hosted model server on earth is addressed.
- **MCP addresses are redacted in the log.** A server address can carry a token in its query
  string, and a token in logcat outlives the failure it was logged for.

### Still open

- **Any app on the phone can ask Yoru a question.** The panel is exported - it has to be, that
  is what makes Yoru the assistant - and it reads the question to ask from an intent extra. An
  app that wanted to could summon Yoru and put words in somebody's mouth. What stops that
  mattering is everything above: messages are staged, dangerous presses are refused, and the
  panel appears on screen while it happens. The fix is to check who the caller is and, when it
  is not this app or the system, leave the question in the composer rather than sending it -
  which wants a phone to try it on, because getting it wrong silently breaks the widget's
  one-tap questions.
- **Cleartext is permitted app-wide.** It has to be, for a server on a home network. The warning
  above is the mitigation; narrowing the network security config is not possible per-address.
- **A redirect re-sends credentials to wherever it points.** `HttpURLConnection` follows
  redirects by default and carries the request headers to the new host, so a server that has
  been taken over can ask for the token meant for it to be delivered somewhere else. The fix -
  following redirects by hand and dropping the credential when the host changes - is a day's
  work and needs a Nextcloud to test against, because the sign-in there redirects several
  times on purpose.
- **Keys are stored in the clear in app-private storage.** The phone's own disk encryption is
  what protects them; a rooted phone or a debuggable build would give them up. Wrapping them in
  the Android keystore is possible and has its own failure mode - lose the key material and
  every token has to be entered again - so it is a decision rather than an oversight.
- **The press-refusal list covers English and Hebrew.** Any other language the phone might be
  set to is unguarded. The same treatment works; it wants somebody who reads the language.
- **PdfBox's Android port is pinned to the newest release there is**, which is from January
  2023 and behind upstream PdfBox's own hardening. There is nothing to upgrade to. The page and
  size caps above limit what a malformed PDF can do; the remaining risk is a hang or a crash in
  a worker, not the phone.
- **GitHub reports three dependency alerts on the default branch** (two high, one moderate).
  The token this pass ran with cannot read them. They are on the Security tab under Dependabot,
  and whatever they name can be patched.

### Looked at and not a problem

- Lint's six "resource should be freed" warnings are all false positives: every one of those
  cursors and streams is inside a `use { }`.
- Lint's "exported service does not require permission" is the car service, which validates its
  caller in code because Android Auto's host cannot be named by a permission.
- Nothing logs a key, a token, a message or an answer.
- The conversation history is written atomically - to a temporary file, then renamed - after
  every change, including after the question and before the answer. An interrupted answer loses
  the answer, never the question.

## Capabilities

Sixty tools, and the gaps are mostly things that need somebody else's account rather than
somebody's afternoon.

**Missing, and buildable:** background tasks ("do this later and tell me"), a browser Yoru can
act in rather than only read, reaching other devices, and reports and files as a first-class
thing rather than documents it writes.

**Missing, and blocked on a decision or an account:** mail, which needs either a Google Cloud
project with this app's release signature or an Entra client id for Microsoft; and a real
wake-word engine - see below.

**Present but only as much as the phone allows:** reading other apps' screens and pressing
things in them depends on an accessibility service the user grants by hand; the switches
Android keeps from apps need Shizuku, which needs a cable or a second device once per boot.

## Bugs

**Fixed in this pass:** holding the power button sometimes brought the whole app up instead of
the panel, for two separate reasons - the panel shared the app's task affinity, and the
hand-off for phones that still point at the main activity ran in `onCreate` only, so a summons
that arrived while the app was in the task switcher was dropped on the floor.

**Open:**

- ~~**The panel reads one setting with `runBlocking` before its first frame.**~~ Fixed: the
  read now has a quarter-second deadline, after which the panel opens without that one flag.
  The shape is forced - the window flags are set before the first frame or not at all - but
  the wrong answer there was no panel rather than a panel over a locked screen.
- **The wake word is a speech recogniser in a loop.** It works, it costs battery, and it
  depends on the phone having an on-device recogniser at all. The code says as much and keeps
  the matcher separate so a proper small model can replace the listening half.
- **The build toolchain is held at AGP 9.0.1 on purpose.** The current AndroidX releases want
  9.1, so updating them means updating the toolchain - the kind of change that compiles cleanly
  and behaves differently on a phone. It wants a device to try it on.

## What is not really ready

Said plainly, because "it builds" is not the same as "it works".

- **Nothing in this repository has been run on a phone by the machine that writes it.** The
  tests, the lint and the APK inspections are real; everything about how it feels, looks and
  behaves on hardware rests on one person trying it.
- **There are no instrumentation tests at all.** Every UI path, every widget, every
  notification and the whole voice stack are covered by reading and by use, not by anything
  that runs in CI.
- **The connections are unverified against real servers** - Immich, Nextcloud, Qdrant,
  Firecrawl, the MCP portal and any model server but the one they were written against. The
  protocol handling is unit-tested; the servers are not here.
- **The widgets have never been seen on a home screen** from here. They build; their layout at
  two cells wide, and the brass rim at small sizes, want a glance.
- **One person is the only tester.** That is the honest top of this list.
