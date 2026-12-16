# Connecting Yoru to other apps

What Yoru can be plugged into, how each one asks to be trusted, and which of them are built.

The ones that are built are built because they could be: a server you run, reached with a key
or a sign-in you create yourself, with nothing to register and nobody to ask. The ones that are
not need twenty minutes of your time in somebody's developer console first — that is said
plainly below rather than discovered later.

## Why the auth approach is the whole question

Yoru is a phone app that is not in any app store and is signed with your own key. That rules
some things in and some things out:

- **A key or token you make yourself** (Immich, Home Assistant, Todoist, a Telegram bot) just
  works. You paste it in; nothing else is involved.
- **A sign-in flow designed for clients** (Nextcloud's Login Flow v2, OAuth device code) works
  with nothing registered anywhere. The browser does the signing in, including two-factor, and
  hands the app a credential scoped to this one device, which you can revoke.
- **OAuth with a redirect URI** (Google, and the usual Microsoft flow) needs a client registered
  against this app's package name and signing certificate, in a project *you* own. That is not
  hard, but it cannot be done from here, and a client id pasted in is the least of it — Google's
  mail and calendar scopes are "restricted", so an unverified app also means a consent screen
  that warns your own user about your own app.
- **Anything that needs a published app** (Play Store listing, verified OAuth brand) is out.

## Built

| App | Where it runs | How it signs in | What Yoru can do |
| --- | --- | --- | --- |
| **Immich** | your own server, usually on your network | API key you make in Immich (Account Settings → API Keys), sent as `x-api-key` | Search the whole library by what is in the picture, and show what it found; list albums |
| **Nextcloud** | your own server | Login Flow v2: Yoru opens your browser, you approve, the server hands this phone its own app password — revocable from the web, and your real password never reaches the app | Find a file, read a text file, save a new file (never over an existing one); read, search, write and add to Notes |

Both are in Settings → Tools → Connections.

Two notes on what is deliberately not there. Yoru does not walk Nextcloud folders: that needs
WebDAV's `PROPFIND`, and Android's HTTP stack refuses any method outside its own list, so
finding a file goes through Nextcloud's own search instead — which is the better question
anyway. And nothing Yoru writes replaces anything: a file is refused if the path is taken, and
a note is only ever added to.

## Proposed, and what each needs from you

### Google (Gmail, Calendar, Drive, Tasks)

Most of what people want from "connect my Google account" is **already there and needs no
account at all**: the phone holds your Google calendar and contacts in Android's own providers,
and Yoru reads and writes them through `read_calendar`, `add_to_calendar` and `contact` with
nothing but a runtime permission. That covers the calendar and the address book completely.

Gmail is the real gap, and Gmail needs OAuth. To build it:

1. You make a project in Google Cloud Console, enable the Gmail API, and create an **Android**
   OAuth client for `com.lin.agent` with the SHA-1 of your release signing key (and a second one
   for the debug key, if you want it in debug builds).
2. Yoru does the authorization-code-with-PKCE flow in your browser and keeps the refresh token
   on the phone.
3. Scopes worth asking for: `gmail.readonly` to read and search, `gmail.compose` to draft.
   Sending stays staged as everything outgoing is — Yoru writes the draft, you send it.

Device-code flow, which would avoid all of the above, does not cover Gmail or Calendar scopes.
There is no way around the console step. Say the word and it gets built; the client id becomes a
settings field.

### Microsoft (Outlook mail and calendar, OneDrive, To Do)

Easier than Google, and worth doing first of the two:

1. You register an app in the Entra admin centre — free, personal accounts allowed, **public
   client**, no secret.
2. Yoru uses the **device code flow**: it shows a code, you type it at
   `microsoft.com/devicelogin` on any device, and that is the whole sign-in. No redirect URI, no
   certificate fingerprint, no verification.
3. Graph scopes: `Mail.Read`, `Calendars.ReadWrite`, `Files.Read`, `Tasks.ReadWrite`,
   `offline_access`.

All it needs from you is one client id. This is the next one to build.

### Home Assistant

A long-lived access token from your own profile page, plus the address. Then: what every device
and sensor is doing, and turning things on and off. Worth a decision before it is built — a
house has `lock` and `alarm_control_panel` entities in it as well as lamps, and the rule should
probably be that Yoru works lights, switches, media, scenes and climate freely and never touches
a lock without being told twice.

### The small ones

Each of these is an address and a token you make yourself — a day's work apiece, no registration
anywhere, if and when you want one:

- **Todoist** / **Vikunja** — tasks, with Yoru adding to them.
- **Telegram** — a bot token, so Yoru can reach you when the phone is not in your hand.
- **Jellyfin** / **Navidrome** — what to play, on your own media server.
- **Paperless-ngx** — the documents you have scanned, searchable by Yoru.
- **Miniflux** / **FreshRSS** — what is new in what you read.

### Not worth it

- **WhatsApp** — the Business API is for businesses; a personal account cannot be reached from a
  third-party app without breaking it.
- **Spotify** — needs an OAuth client, and the app already plays music through whatever player
  is on the phone.
- **Anything with a published-app requirement** — see above.

## Adding one

The shape is the same every time and takes four files:

1. `core/apps/<Service>.kt` — the wire format and nothing else: addresses, bodies, and readers
   that turn an answer into data. Pure, and tested without a server.
2. `app/web/<Service>Client.kt` — the socket. Uses `request()` from `web/Http.kt`, returns
   `Ok` / `NotSet` / `Failed`, and never throws at a caller.
3. `app/model/<Service>Tools.kt` — the tools, each saying what it needs if it is not set up.
4. `core/tools/ToolsInReach.kt` — the flag and the tool names, so the tools are withheld
   entirely until the service is connected. This matters more than it looks: every tool's name
   and description is read by the model before the first word of an answer.

Then the settings box in `ui/SettingsScreen.kt` under Connections, the state and actions in
`ui/SettingsViewModel.kt`, and a line in `ui/SettingsIndex.kt` so it can be found by searching.
