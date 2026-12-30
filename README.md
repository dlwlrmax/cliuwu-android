# cliuwu-android

Android client inspired by Stremio / stremio-cliuwu: addon-based catalogs and
streams, library, and a Compose UI based on the OpenPencil mockup
(`~/Documents/cliuwu-android-mockup`).

Personal project. Android TV support is deferred to Phase 5.

## Stack

- Kotlin 2.3.21, Jetpack Compose + Material 3
- AGP 8.13.2, compileSdk/targetSdk 36, minSdk 26
- Gradle 8.14.3 wrapper
- Navigation Compose
- OkHttp, kotlinx.serialization, Room, DataStore, Coil 3 (images)
- Be Vietnam Pro + JetBrains Mono bundled fonts
- Dark design tokens: Ink, Surface, Elevated, Ivory, Muted, Tungsten, Cached
- Tests: JUnit + MockWebServer

## Current state (Phase 2 done — data + addon UI wiring)

- Addon manager: install by URL (Cinemeta/Torrentio presets), enable/disable,
  reorder, remove; errors show redacted URLs
- Real catalog data: Home rails, Discover type/search/genre/browse, Detail meta
  + episodes grouped by season, stream picker aggregated across enabled addons
- Stream sheet groups by addon, filters by resolution/codec/Vietsub, marks
  cached/playable sources, keeps per-stream embedded subtitles; selecting a
  stream loads external subtitle addons using `videoHash`/`videoSize`
- Addon data layer: manifest/catalog/meta/stream/subtitle models, tolerant JSON,
  URL normalization, `AddonClient`, Room `addons` table, DataStore preferences
- `CatalogRepository` with cancellable addon fetches, per-addon error isolation,
  dedupe, meta fallback, all-sources-failure surfacing, per-stream subtitles
- Playback selection survives configuration changes via `PlaybackViewModel`
- Player screen is a placeholder showing selected source/subtitles; Library
  shows Phase 4 empty states
- Backup/device-transfer exclude the addon database (debrid URLs carry tokens)
- No libmpv playback, no torrent engine, no history/favorites persistence yet

See [docs/PLAN.md](docs/PLAN.md) for goal, phases, and decisions, and
[docs/TDD_EVIDENCE.md](docs/TDD_EVIDENCE.md) for test evidence.

## Build

Requires JDK 21: system JDK 27 fails Gradle 8.14.3. A Temurin 21 JDK is at
`~/.local/share/jdks/temurin-21`.

```bash
cd ~/github/cliuwu-android
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

SDK path lives in `local.properties` (gitignored) and points to `~/android-sdk`.
No adb device is currently attached; install/run on device is still untested.

## Next steps

1. Phase 3: real playback with `io.github.abdallahmehiz:mpv-android-lib`:
   Surface lifecycle, `http-header-fields`, `sub-add`, resume position
2. Phase 4: history/favorites/progress persistence, autoplay next episode
3. Phase 5: polish, Android TV D-pad focus, release signing

## GitHub self-update

Phase 5 also includes an in-app updater that checks
`https://api.github.com/repos/dlwlrmax/cliuwu-android/releases/latest` from the
Addons screen. It offers only release APKs matching the device ABI
(falling back to a universal APK), requires a SHA-256 digest or `<apk>.sha256`
sidecar, downloads into app cache, verifies the hash, and opens Android's
system installer prompt. Silent install is not attempted.

Release automation is in `.github/workflows/release.yml` and runs on tags
`vX.Y.Z` (for example `v0.1.1`). Configure repository secrets before pushing a
tag:

- `CLIUWU_KEYSTORE_BASE64` — base64-encoded release keystore
- `CLIUWU_STORE_PASSWORD`
- `CLIUWU_KEY_ALIAS`
- `CLIUWU_KEY_PASSWORD`

The workflow runs JVM tests before any signing secrets are written, builds an
arm64-v8a release APK, writes its `.sha256` sidecar, and creates the GitHub
release from a separate least-privilege publish job. The keystore must be the
same one used for installed builds; a debug-signed or differently signed APK
cannot update over a release build.

Local release smoke build (requires ignored `keystore.properties` and the
keystore outside the repo):

```bash
./gradlew :app:assembleRelease -Pcliuwu.versionName=0.1.1 -Pcliuwu.versionCode=101
```

For the single-ABI slim APK used on phones, add
`-Pcliuwu.targetAbi=arm64-v8a`.

## Default addons

On first launch the app seeds `app/src/main/default-addons.json` through
`DefaultAddonSeeder`. Existing installations with addons and no prior seeding
state skip seeding; partial seeds and failed defaults retry on later launches
up to three attempts, and already processed URLs are never reinstalled, so user
removals stick. The committed
template contains only public addons (Cinemeta, Anime Kitsu, OpenSubtitles v3).
A personal build can place an ignored
`default-addons.local.json` at the repo root (or pass
`-Pcliuwu.defaultAddonsFile=...`) to bake in the addon URLs from a locally
configured Stremio/streamio-cliuwu `addons.json`; that file accepts either URL
strings or Stremio `{"items":[{"url":...,"disabled":false}]}` objects and is
never committed because URLs may contain private debrid tokens.
