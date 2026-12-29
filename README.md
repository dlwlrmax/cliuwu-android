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
- OkHttp, kotlinx.serialization, Room, DataStore
- Be Vietnam Pro + JetBrains Mono bundled fonts
- Dark design tokens: Ink, Surface, Elevated, Ivory, Muted, Tungsten, Cached
- Tests: JUnit + MockWebServer

## Current state (Phase 1 done)

- Compose scaffold: Home, Discover, Library, Addons, Detail, Stream picker,
  placeholder player (UI still uses mock catalog data)
- Stremio addon data layer:
  - manifest/catalog/meta/stream/subtitle models + tolerant JSON parsing
  - addon URL normalization (`manifest.json` stripping, local HTTP only for
    localhost/127.0.0.1/10.0.2.2, no query/fragment)
  - `AddonClient` for manifest/catalog/meta/streams/subtitles with error mapping
    and redacted URLs in errors
  - Room `addons` table, DataStore preferences, `AddonRepository`
    install/refresh/toggle/remove with corrupt-manifest fallback
  - TorBox stream fields kept: URL, video size, filename, bingeGroup,
    `behaviorHints.proxyHeaders.request/response`, legacy `headers`
- No libmpv playback, no real addon UI wiring, no torrent engine yet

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

1. Phase 2: wire addon manager + real catalogs/search/detail/stream selection to
   the repository (Cinemeta + Torrentio/TorBox addons)
2. Phase 3: real playback with `io.github.abdallahmehiz:mpv-android-lib`:
   Surface lifecycle, `http-header-fields`, `sub-add`, resume position
3. Phase 4: history/favorites/progress persistence, autoplay next episode
4. Phase 5: polish, Android TV D-pad focus, release signing
