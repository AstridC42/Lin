# Releasing Yoru

All builds are made by GitHub Actions; nothing is built by hand.

**Yoru publishes one thing: the newest beta.** There is no stable track and no numbered release.
That is deliberate - a stable release sets an expectation this app cannot meet, and a second,
older download on the page only ever answered "which of these two is broken" wrongly.

| | |
| --- | --- |
| Tag | `yoru-0.1.0-dev.<run>`, one per build |
| When | every push to `main` that changes the app, or the workflow run by hand |
| Version name | `0.1.0-dev.<run>` |
| Marked | pre-release, always |

Each build is its own release because the repository uses immutable releases: a release is
created as a draft, its files are attached, and only then is it published, after which it cannot
change - so a single rolling release cannot be refilled. Each build then deletes every other
published release and its tag, leaving exactly one on the page. **Drafts are never touched**: a
draft is something somebody made and did not publish.

GitHub's `releases/latest` link does not resolve to anything here, because that link means *the
newest release that is not a pre-release* and every build is one. Link to the releases page.

It all comes from [`release_yoru.yml`](../.github/workflows/release_yoru.yml), which runs the
unit tests, builds release APKs for each ABI plus a universal one, writes `SHA256SUMS.txt`, and
publishes them with notes listing what changed since the build before and the signing
certificate's fingerprint. **Actions → Tidy releases** puts the page right by hand if something
was ever published out of band.

## Versions

`versionCode` is `1000 + the workflow's run number`, so every build is newer than the last and
Android accepts it as an update. Never reset it.

## Signing

Every build must be signed with the same key, or Android refuses to update an installed copy
(people would have to uninstall and lose their data).

The workflow signs with, in order of preference:

1. **Repository secrets** `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, if
   set. This is the right setup for a public repository: secrets are never given to workflows from
   forks.
2. Otherwise a keystore kept in the Actions cache (`star-ci-signing-key-v2`), created once and
   kept alive by [`keep-signing-key.yml`](../.github/workflows/keep-signing-key.yml), which reads
   it twice a week so GitHub does not evict it.

[`create-signing-key.yml`](../.github/workflows/create-signing-key.yml) makes a new keystore for
option 1. **Run it once at most**: a new key cannot update builds signed with the old one.
