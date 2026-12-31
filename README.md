# cliuwu-android

Android client inspired by Stremio / stremio-cliuwu: addon-based catalogs and
streams, library, and a Compose UI based on the OpenPencil mockup
(`~/Documents/cliuwu-android-mockup`).

Personal project. Android TV layout/D-pad support, release signing, and GitHub self-update are implemented.

## Stack

- Kotlin 2.3.21, Jetpack Compose + Material 3
- AGP 8.13.2, compileSdk/targetSdk 36, minSdk 26
- Gradle 8.14.3 wrapper
- Navigation Compose
- OkHttp, kotlinx.serialization, Room, DataStore, Coil 3 (images)
- Be Vietnam Pro + JetBrains Mono bundled UI fonts; system subtitle fonts plus bundled Itim (OFL)
- Dark design tokens: Ink, Surface, Elevated, Ivory, Muted, Tungsten, Cached
- Tests: JUnit + MockWebServer

## Current state

- Addon manager: install by URL or preset, enable/disable, reorder, remove;
  first-run default addons seeded from local/ignored build config; errors show
  redacted URLs
- Real catalog data: Home rails + Continue Watching rail, Discover
  type/search/genre/browse, Detail metadata, grouped episodes, and stream picker
  aggregated across enabled addons
- Stream sheet groups by addon, filters by resolution/codec/Vietsub, marks
  cached/playable sources; selecting a stream loads external subtitle addons
  using `videoHash`/`videoSize`
- Real libmpv playback: Surface lifecycle, per-file `http-header-fields`/
  User-Agent, packaged CA bundle + `tls-ca-file`, capped `sub-add` subtitles
  (8 tracks, preferred language selected), resume position, replay/retry,
  single-flight loads, and error/timeout handling
- Player controls: audio/subtitle track pickers, playback speed 0.5×–2×,
  seek ±10s + slider, volume sheet, fullscreen/immersive orientation toggle,
  manual next episode, and settings sheet; D-pad/media-key focus behavior
- mpv customization: in-app editor for `mpv.conf` / `input.conf`, SAF import
  and delete for `.lua` scripts and `.glsl` shaders (size/count/symlink guards,
  explicit trusted-file warning/confirmation); config loads on next player open
  while app-critical `tls-ca-file`/`tls-verify=yes`/`force-window=no` are
  re-enforced
- Settings screen (avatar tap on Home): preferred subtitle language,
  autoplay-next toggle, default playback speed, subtitle appearance (size, font
  family, color, outline, vertical position, bold/italic with live preview),
  addon manager shortcut, app update card, and version info
- Playback preloading: while an episode plays, the next episode's stream and
  subtitle list are prefetched in memory (bounded cache), so manual next and
  autoplay can switch instantly without duplicate network requests
- Library: Room-backed favorites, Continue Watching, watch history, progress
  persistence/cleanup; next-episode autoplay with `bingeGroup` filtering
  (last episode / failures stop cleanly) and resume after app restart
- Android TV: leanback launcher + banner, wide-screen navigation rail, D-pad
  focus rings, dedicated media play/pause keys
- GitHub self-update: release check, ABI-aware APK selection, SHA-256
  verification, bounded validated downloads, system installer handoff
- Release optimization: R8 minification + resource shrinking shrink the arm64
  APK from ~37 MB to ~25 MB; mapping file uploaded as a retained CI artifact;
  libmpv teardown runs on a serialized background thread to avoid Back-key ANRs
- Network/build performance: addon catalog, browse, search, stream, and
  subtitle requests run in parallel while preserving addon order; Gradle
  parallel execution and build cache are enabled
- Privacy: backup excludes Room DB (debrid URLs carry tokens); stream URLs,
  headers, and subtitle URLs are never persisted
- Not implemented: torrent/engine (`infoHash`/nzb), account sync, downloads tab,
  podcast/trailer extras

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

SDK path lives in `local.properties` (gitignored) or `ANDROID_HOME`; release
APKs are published from version tags (`vX.Y.Z`) via GitHub Actions.

## Future improvements

1. Cache only non-token public manifests/catalog responses (do not disk-cache
   token-bearing addon/stream URLs)
2. Prefetch default-episode stream lists on Detail and preload adjacent artwork
3. Split high-frequency player position state from control UI recomposition
4. Automated Compose UI tests for sheets, focus, mpv config editor, and fullscreen lifecycle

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
