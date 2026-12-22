# Security

Yoru can read notifications, the screen, contacts, the calendar and photos, and act on the phone.
Security reports are taken seriously.

## Reporting a vulnerability

Please **do not open a public issue**. Use GitHub's private reporting instead:
**Security → Report a vulnerability** on this repository. Include what an attacker could do, the
steps to reproduce, and the Yoru version.

You can expect an acknowledgement within a week. Fixes ship in the next build, and the report is
credited in the release notes unless you would rather it was not.

## Supported versions

Only the newest build receives fixes. It is the only one published: every Yoru build is a beta
and each replaces the one before it.

## Scope

In scope: the app in this repository and its build workflows. Examples: a way for a web page,
notification, message or MCP server to make Yoru act without the person's consent; leaking
conversations, memories or keys; bypassing the confirmation for messages and calls.

Out of scope: vulnerabilities in the models themselves (for example a model being talked into
saying something), in Android, or in servers you run yourself.

## Dependencies

Most libraries flagged by GitHub's dependency scan arrive with the build tools (the Android
Gradle Plugin, lint, the test platform) and never ship in the app. Patched versions of all of
them are pinned in the root `build.gradle.kts`, for the build's own classpath and for every
module. When a new advisory appears, add the fixed version there; check the result by
resolving dependencies and querying [OSV](https://osv.dev) for each one.

**Dependabot's count will not go to zero, and that is expected.** It builds its graph from the
manifests and does not evaluate `resolutionStrategy`, so it reports the version a library
*asks* for rather than the one Gradle actually resolves. Both of the high-severity alerts open
at the time of writing are this: Guava is requested at 27.0.1 and 31.1 by MediaPipe and the Car
App Library, and protobuf-javalite at 4.26.1, while the pins above resolve them to
33.7.2-android and 4.28.2 — which are precisely the fixed versions the two advisories name.

So the alert page is not the answer to "is a shipped build vulnerable". This is:

```bash
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath
```

Take the resolved version of each line (the right-hand side of any `->`), and post them to
OSV's `v1/querybatch`. Include a version you know to be vulnerable as a control: a scan that
cannot report is worse than no scan. Last run 2026-12-15 over all 288 resolved artifacts of
`:app` and `:wear` — nothing vulnerable.
