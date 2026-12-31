# TDD Evidence — Phase 1 (Addon protocol + data foundation)

Date: 2026-12-29

## Test journeys

1. **Addon URL handling** — normalize manifest/trailing slash/path prefix;
   allow local HTTP; reject remote HTTP, query/fragment, non-HTTP schemes;
   build Cinemeta-style extra args and colon-preserving video IDs; redact URLs
   in errors.
2. **Protocol parsing** — mixed string/object manifest resources, null list
   fields, flexible string/number ratings, wrapped/unwrapped meta, videos,
   stream/TorBox fields, legacy + proxy headers with case-insensitive merge,
   subtitles defaults, manifest JSON round-trip.
3. **HTTP client** — MockWebServer tests for manifest/catalog/meta/streams/
   subtitles paths and parsing; HTTP 500 -> `HttpError`; malformed JSON and
   `{"meta":null}`/null lists -> `ParseError`/empty; body-read disconnect ->
   `NetworkError`; invalid URL rejected before any request.
4. **Repository persistence** — install assigns next position and enabled=true;
   reinstall preserves enabled/position; refresh requires installed row;
   toggle/remove; corrupt stored manifest falls back to stored columns.

## RED evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
./gradlew :app:testDebugUnitTest --console=plain
```

Initial Phase 1 TDD run: compile-time RED (unresolved references to
`AddonClient`, `AddonUrl`, `AddonRepository`, `AddonDao`, `AddonEntity`).

Second RED after oracle-driven regression tests were added before fixes:

```
42 tests completed, 10 failed

FAILED AddonClientTest.nullListFieldsAreTreatedAsEmpty
FAILED AddonClientTest.mapsBodyReadFailureToNetworkError
FAILED AddonClientTest.throwsHttpErrorForNon2xxResponse
FAILED AddonClientTest.throwsParseErrorForMalformedJson
FAILED AddonParsingTest.mergesHeadersCaseInsensitivelyWithProxyWinning
FAILED AddonParsingTest.manifestResourceToleratesNullLists
FAILED AddonUrlTest.rejectsRemoteCleartextHttpButAllowsLocalHosts
FAILED AddonUrlTest.rejectsQueryAndFragmentWithoutLeakingInput
FAILED AddonRepositoryTest.corruptStoredManifestFallsBackToStoredColumns
FAILED AddonRepositoryTest.refreshUnknownAddonFailsWithoutInstallingOrRequesting
```

## GREEN evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Result:

- `BUILD SUCCESSFUL`
- Unit tests: **42 tests, 0 failures, 0 errors, 0 skipped**
- Lint: **0 errors, 15 warnings, 1 hint** (mostly dependency-update notices
  deferred because newer versions require AGP 9.1+/compileSdk 37)
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (~21 MB)

## Guarantee table

| Behavior | Guard |
|---|---|
| Addon URL normalization/rejection/redaction | `AddonUrlTest` |
| Manifest/catalog/meta/stream/subtitle parsing, null tolerance, header merge | `AddonParsingTest` |
| HTTP request paths, error mapping, body-read failure | `AddonClientTest` (MockWebServer) |
| Addon install/refresh/toggle/remove/corrupt fallback | `AddonRepositoryTest` (fake DAO) |
| Existing scaffold playback math/time formatting | `CatalogTest` |

## Oracle review

Phase 1 oracle review (read-only) reported 4 Medium and 9 Low findings. Fixed
all Medium and Low findings except the real Room DAO instrumented test, which is
deferred until Phase 2 UI wiring/device testing. Fixes covered body-read
IOException mapping, local-only cleartext network security config, null JSON
handling, backup disabled + URL redaction, case-insensitive header merge, query/
fragment rejection, refresh-unknown error, transactional insert-at-end, corrupt
manifest fallback, OkHttp call timeout, meta-null parse error, and a dedicated
monochrome launcher icon.

## Coverage / gaps

- No JaCoCo coverage task configured yet; run with `./gradlew :app:testDebugUnitTest`
  and inspect XML under `app/build/test-results/testDebugUnitTest/`.
- Room DAO implementation only exercised through a fake DAO; add instrumented
  Room test with `room-testing` when a device/emulator is available.
- No adb device attached; device install/playback not yet verified.
- No real network addon smoke test in the automated suite (MockWebServer
  fixtures only) — Phase 2 will exercise real addon URLs.

---

# TDD Evidence — Phase 2 (Addon manager + real catalog/stream UI)

Date: 2026-12-30

## Test journeys

1. **Catalog queries** — home rows from enabled catalogs with no required extras;
   browse/search only to catalogs supporting the requested extras; genre default
   and encoded search extra args; dedupe across addons; `perRow`/limit behavior;
   partial source failures return available results; all-source failures throw
   `CatalogUnavailableException` with redacted messages; no sources/blank search
   return empty without requests.
2. **Meta / episodes / streams** — meta fallback across supporting addons;
   `MetaPreview`/`MetaDetail` mapping; episode ordering and season grouping;
   movie/series non-episode videos excluded; `defaultVideoId` precedence;
   stream display title/detail/size, playable/infoHash flags, cached markers
   (`[TB+]`/`[RD+]`/`Instant`, rejecting `uncached`/`not cached`).
3. **Per-stream subtitles** — `fetchStreams` only queries stream addons and does
   not merge subtitles globally; `fetchSubtitles` starts from the selected
   stream's embedded subtitles, requests subtitle addons with `videoHash` as id
   (or `videoId` fallback) and `videoID`/`videoSize` extras, dedupes by
   `url to lang`, and surfaces redacted per-addon errors.
4. **Cancellation / transport** — `AddonClient` uses cancellable OkHttp enqueue;
   cancelling an in-flight `NO_RESPONSE` request completes promptly (<1.5s with
   a 5s call timeout); repository catches rethrow `CancellationException` in all
   query/meta/stream/subtitle paths.
5. **Addon ordering / UI flows** — `AddonDao.move` is a transactional reorder and
   `AddonRepository.move` delegates after URL normalization; addon UI handles
   install cancel/dismiss, toggle, move, remove with redacted errors. No
   instrumented UI tests.

## RED evidence

Initial Phase 2 tests were written before production classes existed and failed
at compile time with unresolved `CatalogRepository`, mappers/`toOption`,
`AddonRepository.move`, etc.

After oracle review, regression tests for all-source failures, required extras,
subtitle protocol, movie mapping, cached markers, cancellation, and move behavior
were added before the fixes. They failed at compile time on unresolved
`CatalogUnavailableException`, `SubtitlesResult`, and `fetchSubtitles`
(expected missing APIs). Assertion-level RED for every regression case was not
isolated because the parallel UI lane temporarily missed a `remember` import in
`PlayerScreen.kt`; after that import was added the compiled suite passed GREEN
on first run.

## GREEN evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export PATH="$JAVA_HOME/bin:$PATH"
cd ~/github/cliuwu-android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Result:

- `BUILD SUCCESSFUL` (exit 0, 14m 1s)
- Unit tests: **76 tests, 0 failures, 0 errors, 0 skipped** across 8 suites
  (AddonClientTest 13, AddonParsingTest 9, AddonUrlTest 10, MediaMapperTest 5,
  StreamOptionTest 4, CatalogTest 4, AddonRepositoryTest 8,
  CatalogRepositoryTest 23)
- Lint: **0 errors, 17 warnings, 1 hint** (dependency update notices and
  obsolete `-v26` mipmap notice deferred)
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (~21 MB)

## Guarantee table (Phase 2 additions)

| Behavior | Guard |
|---|---|
| Catalog required-extra filtering, dedupe, partial/all-source failures | `CatalogRepositoryTest` |
| Meta mapping, episode rules, movie `defaultVideoId` | `MediaMapperTest` |
| Stream display/cached/playable formatting and embedded subtitles | `StreamOptionTest` |
| Subtitle protocol (`videoHash`/`videoID`/`videoSize`), merge/dedupe | `CatalogRepositoryTest` |
| Cancellable HTTP requests | `AddonClientTest` (MockWebServer cancellation) |
| Addon move ordering | `AddonRepositoryTest` (fake DAO; Room transaction untested) |

## Oracle review

Phase 2 read-only oracle review reported 1 High, 4 Medium, 8 Low findings. All
addressed: cancellation propagation in repository/client/UI; per-stream subtitle
protocol; catalog all-source failure surfacing; ViewModel playback selection
survives rotation; required-extra filtering; movie/series video rules; season
grouping; null-initial addon flow avoids duplicate fetches; transactional move;
cached markers; install cancel/dismiss; backup + device-transfer exclusion rules
(`allowBackup=false`, `data_extraction_rules.xml`, `backup_rules.xml`); dead
`StreamsResult.subtitles` field removed after reconciliation. Playback selection
is intentionally not restored after process death because it contains
token-bearing stream URLs.

## Coverage / gaps (Phase 2)

- No JaCoCo coverage task configured; test counts come from JUnit XML reports.
- Room DAO still only exercised via fake DAO; transactional `move` behavior on a
  real Room DB needs an instrumented test when a device/emulator is available.
- No Compose UI/instrumented tests; UI verified by compile/lint plus code review.
- No adb device attached; APK install/run and real Cinemeta/Torrentio/TorBox
  network smoke test still pending on-device verification.
- Coil pinned to 3.4.0 because 3.5+ pulls Compose/core versions requiring
  compileSdk 37 / AGP 9.1+.
- libmpv playback, torrent engine, history/favorites/autoplay, and Android TV
  remain Phase 3–5.

---

# TDD Evidence — Phase 3 (libmpv player)

Date: 2026-12-30

## Test journeys

1. **mpv configuration (pure)** — merge/extract `User-Agent`; format
   `http-header-fields` as comma-separated list with comma escaping; drop blank
   or CR/LF-injected headers; accept only HTTP(S) URLs; map preferred subtitle
   language to mpv `slang`; build `sub-add` argv with sanitized label/lang and
   preferred-language `select` flag; dedupe subtitle URLs; locale-independent
   start/seek seconds formatting.
2. **Resume policy (pure)** — position key scoped by `videoId`; resume start
   only >= 10s; save >= 5s and not near end; clear near end; duration 0 edge.
3. **Player orchestration (fake engine)** — resume loaded and passed as `start`;
   `Stream.requestHeaders()` proxy headers reach engine options; preferred
   subtitle selected (`select`) with rest `auto`; missing preference selects
   first; subtitle fetch failure falls back to embedded subtitles and records
   error; seek ±10s/slider clamp; toggle pause; EOF clears resume; back saves
   final position and releases once; near-end clears; replay reloads from 0.
4. **Real mpv engine (device-only)** — direct `MPV` instance with catch for
   native load failure; Surface attach/detach/size; pending load until surface;
   `http-header-fields`, `start`, `slang`, `loadfile` + unpause; property flows
   for time/duration/pause/buffering; `FILE_LOADED` triggers pending `sub-add`;
   `END_FILE` maps EOF/error; release detaches, cancels flow scope, closes mpv.

## RED evidence

Phase 3 tests (`app/src/test/java/com/cliuwu/app/player/MpvConfigTest.kt`) were
written before production classes existed. First run:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export ANDROID_HOME="$HOME/.local/share/android-sdk"
./gradlew :app:testDebugUnitTest --tests 'com.cliuwu.app.player.MpvConfigTest' --console=plain
```

Failed at `:app:compileDebugUnitTestKotlin` with unresolved `MpvConfig`,
`SubtitleCommand`, `PlaybackResume` (expected pre-implementation compilation
RED; log `/tmp/opencode/phase3-red.log`, exit 1). Later `PlayerViewModelTest`
first compile failed on a test fake property/interface setter clash, fixed by
renaming the fake field to `subtitleCommands`.

A separate `PlayerViewModelTest.kt` orchestration suite was added with a
`Dispatchers.setMain(UnconfinedTestDispatcher())` rule and fake engine/resume
store; its compile-time failures (missing APIs) preceded implementation.

## GREEN evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export ANDROID_HOME="$HOME/.local/share/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
cd ~/github/cliuwu-android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Result (final full run recorded after oracle fixes; log `/tmp/opencode/phase3-final.log`):
- `BUILD SUCCESSFUL` (exit 0)
- Unit tests: **104 tests, 0 failures, 0 errors, 0 skipped** across 12 suites
  (new: `MpvConfigTest` 14, `MpvEventParserTest` 3,
  `ResumePositionStoreTest` 2, `PlayerViewModelTest` 9; previous 76 retained)
- Lint: **0 errors, 17 warnings, 0 hints** (dependency-update notices and
  obsolete `-v26` mipmap notice deferred; custom `ViewConstructor` suppressed)
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (~209 MB universal,
  includes `libmpv.so` + `libplayer.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`)
- `git diff --check`: exit 0

## Guarantee table (Phase 3 additions)

| Behavior | Guard |
|---|---|
| Header merge/case precedence (`headers` + `proxyHeaders.request`) | Existing `AddonParsingTest`/`StreamOptionTest` + `PlayerViewModelTest` |
| Header formatting/sanitization, backslash/comma escaping, percent-length file-local options | `MpvConfigTest` |
| URL scheme/control filtering, subtitle `sub-add` args/selection, language aliases | `MpvConfigTest` |
| Resume thresholds/keys/clear, serialized writer order and load barrier | `MpvConfigTest`, `PlayerViewModelTest`, `ResumePositionStoreTest` |
| `END_FILE` EOF/error/file_error parsing | `MpvEventParserTest` |
| Resume load/save/clear, subtitle orchestration, controls, retry progress, back release | `PlayerViewModelTest` (fake engine) |
| Stream headers scoped file-locally (not sent to `sub-add` hosts), native `MPV` sequencing, surface lifecycle, keep-screen-on | Code review + pure config tests; no device |

## Oracle review

Read-only cause (session `ses_d3a859980ffeeHXtCrNqBU64qo`) findings all addressed
before final verification:
- [High] Stream `Authorization`/`User-Agent` were global mpv options and would
  leak to addon subtitle hosts. Fixed by removing global headers and passing
  `http-header-fields` + `user-agent` as file-local `loadfile` options with
  percent-length values (`loadfile <url> replace -1 <options>`), tested in
  `MpvConfigTest`.
- [Medium] Async resume writes could reorder/invert. Replaced per-write
  coroutines with one FIFO writer actor; `load` flows through the same queue;
  tests in `ResumePositionStoreTest`.
- [Medium] `END_FILE` error used nonexistent numeric field. Now reads
  `file_error` string via pure `MpvEventParser.endFile`, tested.
- [Medium] Header escaping ignored backslashes. Now doubles backslashes and
  escapes commas; tests cover backslashes/trailing backslash/comma.
- [Medium] Retry restarted from stale resume position. Now refreshes from
  current engine position; test `retryAfterPlaybackErrorUsesCurrentPosition`.
- [Low] Retry/subtitle fetch could overlap. Added tracked single-flight
  `retryJob`/`subtitleJob`, cancelled on exit.
- [Low] Subtitle URLs allowed non-HTTP schemes. Filtered via
  `isSupportedUrl` (HTTP(S) only, rejects control/whitespace) and tested.
- [Low] Language aliases partial. Expanded shared ISO 639-1/2/B/T map for
  Portuguese, German, Russian, Arabic, etc.; tested.
- [Low] Retry was a no-op when `MPV()` failed. Added `PlayerEngine.canRetry`,
  disabled/hid retry button for unrecoverable engine construction failure;
  tested.
- [Low] Screen could sleep during audio-only playback. Added
  `FLAG_KEEP_SCREEN_ON` effect keyed on ready/paused/ended.
- [Low] No event tests. Extracted/tested `END_FILE` parsing via
  `MpvEventParserTest`.

## Coverage / gaps (Phase 3)

- No adb device attached: real TorBox 1080p playback, headers, `sub-add`
  rendering, resume after process/activity exit, and rotation are **not**
  runtime-verified; only JVM tests + compile/lint/APK contents are verified.
- No instrumented Compose/player tests; `MpvPlayerEngine` native class loading
  and native calls are untested on JVM (engine tests use a fake).
- PiP/foreground playback not implemented (optional in Phase 3 plan).
- Resume stored in DataStore (videoId-scoped ms); Phase 4 replaces with Room
  history/progress.
- No JaCoCo coverage task configured; test counts from JUnit XML reports.

# TDD Evidence — Phase 4 (library + autoplay)

Date: 2026-12-30

## Test journeys

1. **Library persistence** — favorites upsert/remove persist through a fresh
   repository instance; `recordStarted`/`recordProgress` populate history and
   continue-watching with metadata/progress; near-end progress is ignored;
   `recordCompleted` removes continue-watching and keeps a completed history
   row.
2. **Next-episode selection** — `nextEpisodesAfter` returns later episodes in
   order; `NextEpisodeSelector` prefers a playable stream with matching
   `bingeGroup` and falls back to the first playable stream.
3. **Playback recording + autoplay** — player records start/progress/completion;
   on EOF with autoplay enabled it marks the old episode complete, switches
   `activeSelection`, loads the next episode URL, and records the next start;
   disabled autoplay leaves selection unchanged.

## RED evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export ANDROID_HOME="$HOME/.local/share/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:testDebugUnitTest \
  --tests 'com.cliuwu.app.data.local.LibraryRepositoryTest' \
  --tests 'com.cliuwu.app.data.repository.NextEpisodeSelectorTest' \
  --tests 'com.cliuwu.app.data.repository.PlaybackSelectionTest' \
  --tests 'com.cliuwu.app.ui.PlayerViewModelTest' \
  --console=plain
```

Compile-time RED before implementation: unresolved `LibraryRepository`,
`PlaybackEpisode`, `PlaybackLibrary`, `NextEpisodeSelector`,
`nextEpisodesAfter`, `PlaybackSelection.posterUrl/nextEpisodes`,
`PlayerViewModel.activeSelection` and new constructor parameters. Log:
`/tmp/opencode/phase4-red.log`.

## GREEN evidence

Command:

```bash
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export ANDROID_HOME="$HOME/.local/share/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain
```

Result (final after oracle fixes; log `/tmp/opencode/phase4-final.log`):
- Unit tests: **122 tests, 0 failures, 0 errors, 0 skipped** (18 new Phase 4
  tests: `LibraryRepositoryTest` 9, `NextEpisodeSelectorTest` 3,
  `PlaybackSelectionTest` 1, `PlayerViewModelTest` +5; previous 104 retained).
- Lint: **0 errors, 20 warnings** (dependency-update notices including
  instrumentation deps + pre-existing obsolete `-v26` mipmap). Debug APK
  assembled successfully.
- `git diff --check`: exit 0.

### Instrumented device evidence

Device: OPPO CPH1912, Android 8.1.0 (API 27), arm64-v8a, serial
`GYZSKNJJTCUWEUPJ`.

Command (final log `/tmp/opencode/phase4-connected-final.log`):

```bash
ANDROID_SERIAL=GYZSKNJJTCUWEUPJ ./gradlew :app:connectedDebugAndroidTest :app:lintDebug --console=plain
```

Result: **3 tests, 0 failures/errors/skipped**; lint 0 errors/20 warnings:
- `CliuwuDatabaseInstrumentedTest.migrationFromV1PreservesAddonsAndCreatesLibraryTables`
  — creates real v1 SQLite DB, opens Room v2 with `MIGRATION_1_2`, verifies
  addon preserved and favorite/progress/history queries work.
- `CliuwuDatabaseInstrumentedTest.libraryDaoDeletesProgressFromOtherEpisodesOfSameMedia`
  — real Room DAO observation/delete queries and favorite preservation; history
  `INSERT OR IGNORE` is exercised in the migration test above.
- `MpvEngineInstrumentedTest.libmpvInitializesOnDevice` — `MpvPlayerEngine`
  constructs native libmpv on API 27 without error and releases cleanly.

APK install/launch smoke: `adb install -r app-debug.apk` success;
`am start -W -n com.cliuwu.app/.MainActivity` status ok, process running,
resumed activity `com.cliuwu.app/.MainActivity`, no fatal exception in logcat.
Screenshot: `/tmp/opencode/phase4-screen.png`.

## Oracle review

Read-only review (session `ses_d3a75d467ffeVyS1IDPGH4BIfB`) findings addressed
before final verification:
- [High] `loadSelection` swapped selection before resume load, letting 5s/paused
  saves run with new selection and old ended/duration state. Fixed by loading
  resume first, CancellationException-aware handling, and generation guard
  before atomic swap/load.
- [High] `replay`/`retry` did not cancel pending autoplay. Fixed by cancelling
  `autoplayJob` and bumping selection generation; test
  `replayCancelsInFlightAutoplay`.
- [Medium] Sticky completion flag suppressed completion after seeking back and
  saving progress. Reset marker on progress save; test
  `seekingBackAfterNearEndSaveResetsCompletionMarker`.
- [Medium] `MpvPlayerEngine.load` left previous pending subtitles. Cleared on
  load and reapplied current commands after each engine load.
- [Medium] Favorite toggle was cancellable with the detail screen and rapid
  taps could race. Serialized through repository queue + mutex; detail uses
  `toggleFavoriteAsync`; test `asyncTogglesAreSerialized`.
- [Medium] Continue-watching clicks reopened default episode. Detail route now
  accepts optional `videoId`, home/library pass the episode video ID.
- [Low] Stale progress for other episodes of same series. Added
  `deleteProgressForMedia` on start/progress; test
  `switchingEpisodesReplacesStaleContinueWatchingProgress`.
- [Low] `recordStarted` reset history progress on retry/start. Added
  insert-if-absent history write; test
  `startingAgainDoesNotResetExistingHistoryProgress`.
- [Low] Unknown duration rows entered Continue Watching with negative label.
  Filter requires positive duration and clamps remaining time; test
  `zeroDurationProgressIsIgnored`.
- [Low] Autoplay stopped at first unavailable next episode. Resolver now loops
  through `nextEpisodes` until a playable matching/fallback stream resolves.
- [Low] Added persistence privacy canary test
  (`storedRowsDoNotContainStreamUrlOrHeaders`).

## Guarantee table (Phase 4 additions)

| Behavior | Guard |
|---|---|
| Favorite persistence/recreation/serialized async toggles | `LibraryRepositoryTest` (fake DAO) |
| History/progress/continue-watching, near-end/zero-duration filtering, episode replacement | `LibraryRepositoryTest` |
| Stored rows exclude stream URL/token/headers | `LibraryRepositoryTest` privacy canary |
| Next-episode ordering and `bingeGroup` preference/fallback | `PlaybackSelectionTest`, `NextEpisodeSelectorTest` |
| Player library recording, autoplay switch/disable/cancel, seeking-back completion reset | `PlayerViewModelTest` (fake engine) |
| Room schema/table SQL matches entities | KSP generated schema compared with `MIGRATION_1_2` SQL |

## Coverage / gaps (Phase 4)

- JVM tests use fake DAO/engine; instrumented device tests cover real Room
  migration/DAO and libmpv native initialization on API 27.
- Real live TorBox 1080p playback, restart persistence with user addons, and
  autoplay on device still need a configured addon/stream test.
- Account sync remains optional/deferred.
- Autoplay loops through remaining episodes and falls back to first playable;
  exhaustion/fetch failure silently stops (no dedicated error UI yet).

# TDD Evidence — Phase 5 (polish + Android TV)

Date: 2026-12-30

## Test journeys

1. **Navigation layout** — phone portrait (411dp) uses bottom bar; Android TV
   (TV UI mode) uses navigation rail; wide screen ≥600dp uses rail even
   without TV UI mode; 599dp remains bottom bar.
2. **Player D-pad mapping** — center/enter/numpad enter/button A/play-pause
   toggle playback; dedicated media play/pause map to idempotent `PLAY`/`PAUSE`;
   left/rewind seek back 10s; right/fast-forward seek forward 10s; unrelated
   keys map to `NONE`.
3. **Release installability** — signed release APK installs and launches on
   physical device without fatal exception.
4. **TV manifest/resources** — leanback feature optional, touchscreen not
   required, `LEANBACK_LAUNCHER` category and TV banner present.

## RED evidence

Added `app/src/test/java/com/cliuwu/app/ui/AppLayoutPolicyTest.kt` first.

Command:
```bash
./gradlew :app:testDebugUnitTest --tests 'com.cliuwu.app.ui.AppLayoutPolicyTest' --console=plain
```

Result: failed at `:app:compileDebugUnitTestKotlin` with unresolved
`NavigationLayout`, `navigationLayout`, `PlayerKeyCommand`, `playerKeyCommand`
(expected pre-implementation red). Exit 1; log `/tmp/opencode/phase5-red.log`.

After oracle review, added `PLAY`/`PAUSE` mapping and idempotent
`PlayerViewModel.play()/pause()` tests first. Targeted command failed at
`:app:compileDebugUnitTestKotlin` with unresolved `PLAY`, `PAUSE`, `play`,
`pause` (expected red). Exit 1; log `/tmp/opencode/phase5-oracle-red.log`.

## GREEN evidence

Implemented `AppLayoutPolicy.kt`, focus rings, TV manifest/banner, rail/bottom
layout, player key handling, and release signing config.

Commands/evidence:
- Targeted: `./gradlew :app:testDebugUnitTest --tests 'com.cliuwu.app.ui.AppLayoutPolicyTest' --console=plain`
  — exit 0; log `/tmp/opencode/phase5-green1.log`.
- Final combined after oracle fixes: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
  — exit 0; log `/tmp/opencode/phase5-oracle-final.log`. Banner PNG then moved
  from `drawable-xhdpi` to `drawable-nodpi` to clear `IconMissingDensityFolder`;
  rerun `./gradlew :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
  exit 0; log `/tmp/opencode/phase5-lint-nodpi.log`.
- Final oracle follow-up verification rerun: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
  exit 0; log `/tmp/opencode/phase5-oracle2-final.log`.
- JUnit XML: **128 tests, 0 failures, 0 errors, 0 skipped** (122 previous +
  5 `AppLayoutPolicyTest` + 1 `PlayerViewModelTest` oracle regression).
- Lint: **0 errors, 20 warnings** (`NewerVersionAvailable` 9,
  `GradleDependency` 8, `AndroidGradlePluginVersion` 2, pre-existing
  `ObsoleteSdkInt` 1).
- APKs: `app/build/outputs/apk/debug/app-debug.apk` (209 MB),
  `app/build/outputs/apk/release/app-release.apk` (202 MB).
- Release signature: `apksigner verify --print-certs` exit 0, v2 scheme true,
  signer `CN=cliuwu, OU=Personal, O=cliuwu, L=Home, ST=Home, C=VN`,
  SHA-256 `afad8ae4093ebc657a54386b8672077554e18f39cdd2cc0050de126368d0cd34`.
  Keystore/properties are local and ignored by git.
- Release signing failure/opt-in checks: temporarily moved
  `keystore.properties` aside. Aggregate `./gradlew build` exited 1 with
  "Release signing is not configured" (`/tmp/opencode/phase5-nokeystore-build.log`);
  `./gradlew :app:assembleDebug` exited 0 (no release tasks); opt-in
  `./gradlew assembleRelease -Pcliuwu.allowDebugReleaseSigning=true` exited 0
  (`/tmp/opencode/phase5-nokeystore-optin.log`); restored properties and
  rebuilt signed release, verified custom certificate SHA-256
  `afad8ae4093ebc657a54386b8672077554e18f39cdd2cc0050de126368d0cd34`.
- Device instrumented tests: `ANDROID_SERIAL=GYZSKNJJTCUWEUPJ ./gradlew :app:connectedDebugAndroidTest --console=plain`
  — exit 0; 3 tests passed on CPH1912 API 27; log
  `/tmp/opencode/phase5-oracle2-connected.log`.
- Release install/launch smoke on CPH1912 after final oracle fixes: `adb install`
  success; `adb shell am start -W -n com.cliuwu.app/.MainActivity` status ok;
  process PID running; no fatal logcat; awake non-black screenshot
  `/tmp/opencode/phase5-release-final3.png` (720×1520).
- `git diff --check`: exit 0.

## Oracle review (Phase 5)

Read-only oracle review reported 2 High, 4 Medium, 4 Low findings; all fixed:
- High: release fallback to debug signing -> strict validation + explicit local
  opt-in only, failure check recorded above.
- High: root `onPreviewKeyEvent` stealing keys from focused controls -> switched
  to post-child `onKeyEvent`, track/consume matching key ups, focus player
  surface/controls with rings.
- Medium: dedicated play/pause keys toggled incorrectly and repeats toggled ->
  `PLAY`/`PAUSE` commands + idempotent `PlayerViewModel.play()/pause()`, ignore
  repeats for toggles; regression test added.
- Medium: rail layout ignored navigation-bar insets -> `navigationBarsPadding()`
  in rail mode.
- Medium: FeaturedBanner duplicate focus targets/rings -> single Button target;
  `focusRing` uses `isFocused` only.
- Medium: player controls lacked focus rings -> added to Back/More/transport/
  Slider/bottom buttons/Retry.
- Low: TV banner lacked title text/vector suppression -> replaced with 320×180
  PNG containing `cliuwu` wordmark in `drawable-nodpi`.
- Low: wide breakpoint excluded 600–839dp -> lowered to 600dp and tests updated.
- Low: initial focus failure swallowed -> `withFrameNanos` + logged
  `IllegalStateException`.
- Low: test gaps -> extended policy tests and added play/pause idempotency test.

Oracle follow-up review found 1 High, 2 Medium, 1 Low; all fixed:
- High: D-pad/gamepad A on focused controls still bubbled to root -> root focus
  tracked with `onFocusChanged`; `playerKeyCommand(keyCode, playerRootFocused)`
  keeps D-pad/Enter/A local to focused child while media keys stay global;
  regression test added (RED `/tmp/opencode/phase5-oracle2-red.log`).
- Medium: Material3 Slider trapped D-pad focus -> preview handler moves focus
  Up/Down and leaves Left/Right to seek adjust.
- Medium: aggregate `build`/`assemble` bypassed release signing check -> moved
  validation to `gradle.taskGraph.whenReady` release packaging task detection;
  verified `./gradlew build` fails without keystore while debug-only works and
  explicit opt-in succeeds.
- Low: empty-selection Back lacked focus ring -> added `focusRing(CircleShape)`.

## Guarantee table (Phase 5 additions)

| Behavior | Guard |
|---|---|
| Rail on TV/wide screens, bottom bar on phones | `AppLayoutPolicyTest.phonePortraitUsesBottomBar`, `televisionAlwaysUsesNavigationRail`, `wideScreenUsesNavigationRail` |
| D-pad/play key mapping for player transport controls | `AppLayoutPolicyTest.dpadAndMediaKeysMapToPlayerCommands`, `playerDpadKeysRequireFocusedPlayerRootButMediaKeysStayGlobal` |
| TV manifest leanback/banner declaration | `aapt2 dump badging` + lint |
| Release APK signed/installable | `apksigner verify` + physical device install/launch |

## Coverage / gaps (Phase 5)

- No Android TV hardware/emulator available: actual focus traversal, rail
  rendering, and D-pad behavior on TV are not exercised on device; layout and
  key mapping are unit-tested.
- Existing device/unit gaps remain: live TorBox 1080p playback, on-device
  autoplay with real streams, and optional account sync.
- Release build uses `isMinifyEnabled = false`; release fails when signing
  properties/keystore are absent unless local smoke builds explicitly pass
  `-Pcliuwu.allowDebugReleaseSigning=true`.

# TDD Evidence — GitHub self-update

## RED / GREEN

- RED (initial): targeted `./gradlew :app:testDebugUnitTest --tests
  'com.cliuwu.app.data.update.*'` failed at compilation with unresolved update
  APIs (`/tmp/opencode/update-red.log`).
- GREEN (initial): updater models/client/downloader/installer implemented;
  targeted run passed (`/tmp/opencode/update-green4.log`).
- RED (oracle hardening): new redirect/ABI/cap/validation tests failed before
  implementation (`/tmp/opencode/update-oracle-red.log`).
- GREEN (oracle hardening): targeted update tests pass, 32 tests
  (`/tmp/opencode/update-oracle2-green.log`).
- Full run after oracle fixes: `./gradlew :app:testDebugUnitTest :app:lintDebug
  :app:assembleDebug :app:assembleRelease --console=plain` exited 0
  (`/tmp/opencode/update-oracle-final.log`); 160 JVM tests, 0 failures/errors/
  skipped; lint 0 errors / 20 warnings (19 dependency-version notices +
  pre-existing `ObsoleteSdkInt`).
- Instrumented: `ANDROID_SERIAL=GYZSKNJJTCUWEUPJ ./gradlew
  :app:connectedDebugAndroidTest --console=plain` exited 0, 5 tests on CPH1912
  Android 8.1 API 27 (`/tmp/opencode/update-oracle-connected2.log`), including
  new `AppUpdaterInstrumentedTest` FileProvider cache-path and outside-file
  rejection tests. Initial connected run failed only because a release-signed
  app was still installed (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`); uninstalled
  old test install and reran green.
- Follow-up oracle verification: two residual findings fixed. `withValidatedGet`
  now cancels the OkHttp call immediately when the job enters cancelling state
  via an unconfined cancellation watcher (not only on completion), with a
  stalled-body cancellation test; `AppUpdateCard` error branch now retains the
  install action when an APK was already downloaded.
- Build configuration validation: invalid `cliuwu.versionName=0.1.100` and
  `cliuwu.versionCode=abc` both fail Gradle configuration exit 1
  (`/tmp/opencode/update-version-invalid.log`,
  `/tmp/opencode/update-vcode-invalid.log`).

## Guarantee table

| Guarantee | Test / evidence |
| --- | --- |
| Semver comparison; versionName parse | `UpdateCoreTest` (8 tests) |
| Public release API parsing, headers, 404/draft/prerelease => up-to-date, error mapping, malformed JSON, oversized chunked response, validated redirects | `GitHubUpdateClientTest` (13 tests) |
| Asset URL allowlist, strict HTTPS host/port/credentials, traversal/encoded dot-segment rejection, redirect host allowlist | `UpdateCoreTest` |
| ABI token selection, universal fallback, x86 vs x86_64, arm64 asset rejected on x86_64, malformed unrelated asset ignored | `UpdateCoreTest` |
| Size cap and zero-byte rejection | `UpdateCoreTest` |
| SHA-256 parsing/sidecar, streaming download/progress, hash mismatch rejection, oversized/chunked download, sidecar cap, redirect rejection, unsafe sidecar URL rejection, cancellation (including stalled body read) call cancel + partial cleanup | `UpdateDownloaderTest` (11 tests) |
| FileProvider exposes only `cache/updates`, outside file rejected, installer rejects outside updates directory | `AppUpdaterInstrumentedTest` on CPH1912 |
| Invalid/overflow version name/code fails configuration | Gradle exit 1 logs above |
| Target-ABI slim release build has only arm64-v8a native libs, version 0.1.1/code 101 | `aapt2 dump badging` + `unzip -l` on release APK (37 MB) |
| Release workflow YAML parses; two-job least-privilege structure; pinned actions | `python3` YAML parse; static inspect |

## Oracle review fixes

Read-only oracle review of updater raised: redirect validation bypass, workflow
signing/write-token exposure, versionCode collision/overflow, unbounded API
body buffering, unknown-source settings launch crash, sidecar buffering after
length check, x86 substring ABI mismatch, malformed unrelated asset blocking
selection, blocking OkHttp calls ignoring cancellation, and evidence/test gaps.
Fixes: manual bounded redirects with per-hop allowlist and redirects disabled;
workflow split build (read-only, tests before secrets) and publish
(`contents: write`), actions pinned to SHAs, checkout credentials not persisted;
strict version property validation; bounded streaming response reader; sidecar
streaming cap; token-based ABI matching; selected asset validated after
selection; cancellation-aware OkHttp calls with `.part` cleanup; launch failure
handling; added regression tests and `AppUpdaterInstrumentedTest`.

## Live release and device smoke

- Repository secrets `CLIUWU_KEYSTORE_BASE64`, `CLIUWU_STORE_PASSWORD`,
  `CLIUWU_KEY_ALIAS`, `CLIUWU_KEY_PASSWORD` configured for
  `dlwlrmax/cliuwu-android`; `master` pushed and tag `v0.1.0` created.
- GitHub Actions release run `52705924279` succeeded (build + publish).
  Published assets: `cliuwu-android-arm64-v8a.apk` (37,963,334 bytes with API
  digest `sha256:0671939fe611cf57e146efcd01c4bd71b56782e573be7929c712827fd490fe80`)
  and `.sha256` sidecar. Downloaded APK verified with `sha256sum -c`,
  `apksigner` (signer SHA-256
  `afad8ae4093ebc657a54386b8672077554e18f39cdd2cc0050de126368d0cd34`), and
  `aapt2 dump badging`: package `com.cliuwu.app`, versionCode 100, versionName
  0.1.0, arm64-v8a only.
- CPH1912 live updater smoke from locally built release-signed `0.0.9`
  (`versionCode=9`): Addons screen found `v0.1.0 · 36.2 MB` from GitHub, APK
  downloaded to cache, unknown-source permission screen opened, after enabling
  and returning the UI offered `Cài đặt v0.1.0`, and tapping it opened Android
  `PackageInstallerActivity` (`com.google.android.packageinstaller/.InstallInstalling`)
  followed by Google Play Protect. The OPPO/API 27 system installer hung in
  `InstallInstalling` after Play Protect (`Checksum mismatch for dex
  GooglePackageInstaller.apk` in logcat); no app crash. Force-stopping system
  package installer returned to the app.
- After `adb shell am force-stop com.google.android.packageinstaller`,
  `adb install -r` of the live release APK over installed `0.0.9` succeeded:
  device reports `versionCode=100`, `versionName=0.1.0`. Relaunched app opened
  Addons and displayed `Phiên bản hiện tại 0.1.0 · GitHub Releases` with
  `Đã là bản mới nhất.` (`/tmp/opencode/ui-010.xml`). UI-driven tapping of
  Android's system installer dialog remained the only blocked step due the
  OPPO/API 27 package-installer hang after Play Protect.

## Coverage / gaps

- Covered at JVM level: update policy, API client with MockWebServer,
  downloader streaming/hash/cleanup/caps/cancellation/redirects, ABI/URL
  validation, selected-asset validation. Instrumented on CPH1912: FileProvider
  cache-path scoping, outside-file rejection, installer path validation.
- Verified live: GitHub release discovery, release workflow build/publish,
  release asset checksum/signature/build metadata, on-device download,
  unknown-source Settings intent, permission enable/return state, and handoff to
  Android package installer / Play Protect.
- Remaining gap: full tap-through install of the update over an installed
  release was blocked by the CPH1912 OPPO/API 27 system package installer
  hanging after Play Protect; retest on another device with a healthy package
  installer. AppUpdater gallery/unknown-source Settings intent on a device
  without such a handler is covered by production catch but not device-tested.
- Updater trusts GitHub TLS and release asset SHA-256; no silent install or
  background auto-install.

# TDD Evidence — Default addons seeding

## RED / GREEN

- Added `DefaultAddonsTest` and `DefaultAddonSeederTest` before implementation;
  RED failed compiling unresolved `DefaultAddons`/`DefaultAddonSeeder`
  (`/tmp/opencode/default-addons-red.log`).
- GREEN targeted run after implementing parser/seeder/preferences/resource
  generation passed (`/tmp/opencode/default-addons-green.log`,
  `/tmp/opencode/default-addons-green2.log`).
- Stremio object-item parsing (`{"items":[{"url":...,"disabled":false}]}` and
  disabled skip) added after inspecting the real `addons.json`; targeted test
  rerun passed.

## Guarantee table

| Guarantee | Test / evidence |
| --- | --- |
| URL array, object `items`, disabled skip, normalization/dedupe, malformed JSON, malformed config diagnostics, invalid-entry count | `DefaultAddonsTest` (5 tests) |
| Sequential install, partial-seed retry with existing addons, existing-install skip, valid-empty config, cancellation propagation, processed URL skip, terminal failure, bookkeeping failure isolation, mark seeded | `DefaultAddonSeederTest` (7 tests) |
| Private override ignored; committed template has only public addons | `.gitignore` check + `app/src/main/default-addons.json` |
| Typed generated-resource task with local override/public fallback | `GenerateDefaultAddonsRes` via `androidComponents.onVariants`; clean fallback build verified `app/src/main/default-addons.json` gives 3 items |
| Existing install with addons does not reseed; user-removed defaults are not resurrected | seeder tests + DataStore processed keys |
| Seed failures logged redacted and bounded by attempts | `DefaultAddonSeeder` tests + `AppContainer` logging (no token URL in logs) |

## Verification

Oracle review findings were fixed before this evidence run: fallback path
`app/src/main/default-addons.json`, existing-install skip, cancellation
propagation, redacted failure logs, processed/attempt tracking with bounded
retries, parse diagnostics, typed variant resource wiring, and tests. Follow-up
oracle review found and we fixed: partial seeds must retry despite existing
partial addons (`hasPriorSeedState`), valid empty configs mark seeded while
malformed configs skip seeding, and bookkeeping failures no longer turn a
successful install into a retry loop; Home reload debounce was removed because
it did not actually batch network-fetched inserts.

`./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
(with ignored local override temporarily moved aside to verify clean fallback)
exited 0 (`/tmp/opencode/default-addons-oracle-final.log`): 171 JVM tests, 0
failures/errors/skipped; lint 0 errors / 20 warnings (dependency-version
notices + pre-existing `ObsoleteSdkInt`). After the follow-up fixes, targeted
`DefaultAddonsTest`/`DefaultAddonSeederTest` passed
(`/tmp/opencode/default-addons-oracle2-green.log`); full verification rerun is
recorded below. With local override present, personal
build contains the five selected `stremio-cliuwu` addons (Cinemeta, Anime
Kitsu, OpenSubtitles v3, AIOStreams Local, Stremio Community Subtitles); public
template stays token-free with three public addons.

Live smoke on CPH1912 API 27 fresh install seeded 4 of 5 defaults; AIOStreams
Local is Tailscale-private and unreachable from that phone. Seeder failed and
logged it without exposing the token. M15 Tailscale device smoke remains
pending.

Follow-up full verification after partial-seed/empty-config/bookkeeping fixes:
`./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
exited 0 (`/tmp/opencode/default-addons-oracle2-final.log`): 172 JVM tests, 0
failures/errors/skipped; lint 0 errors / 20 warnings (dependency notices +
pre-existing `ObsoleteSdkInt`). Personal arm64 release APK
(`/tmp/opencode/cliuwu-0.1.1-arm64-personal.apk`, versionName 0.1.1,
versionCode 101) includes the five selected defaults; public fallback template
contains three public addons.

# TDD Evidence — Playback crash fixes (TLS CA + subtitle cap)

## Findings

- Live direct AIOStreams/TorBox HTTPS playback on emulator API 34 exposed a real
  libmpv integration defect: the library ships `assets/cacert.pem` but does not
  copy it nor set `tls-ca-file`, so curl failed TLS verification for every
  direct stream and subtitle URL. CPH1912 earlier only played through the
  temporary HTTP local proxy. `MpvPlayerEngine` now extracts the packaged `cacert.pem` via
  `MpvConfig.ensureCaBundle` before creating `MPV` and sets `tls-ca-file` to
  `filesDir/cacert.pem`, closing the native player if setup fails.
- With TLS working, the player applied all 97 fetched subtitles via `sub-add`
  at once; emulator logcat showed continuous `Track added` and native heap
  ~432 MB (PSS ~555 MB). That flood is the leading suspect for M15 native
  crash/OOM. `MpvConfig.subtitleCommands` now caps tracks at
  `MAX_SUBTITLE_TRACKS = 8` while keeping the preferred-language track
  selected even when it appears later in the list.

## RED / GREEN

- Added `MpvConfigTest.subtitleCommandsCapTracksAndKeepPreferredSelection`
  (track 20 of 30 preferred must be selected in an 8-track list); targeted
  JVM run passed after implementation (`/tmp/opencode/subcap-build.log`).
- `MpvConfigTest.caBundleCopiesPackagedAssetAndRejectsMissingAsset` covers
  extraction and missing-asset failure. Instrumentation
  `MpvEngineInstrumentedTest.libmpvInitializesOnDevice` deletes
  `filesDir/cacert.pem`, asserts deletion, then asserts the engine recreates a
  >100 KB CA bundle. Oracle follow-up also required checking copy and
  `setOptionString` failures, closing `MPV` on partial init, and avoiding the
  library's full `Utils.copyAssets` font/config side effects on the main thread.

## Guarantee table

| Guarantee | Test / evidence |
| --- | --- |
| HTTPS CA bundle copied and configured before stream/subtitle loads | `MpvConfigTest` CA extraction test; `MpvEngineInstrumentedTest` CA-file assertions; emulator logcat shows 0 TLS errors for direct `https://` stream/subtitle opens |
| Subtitle track list bounded | `MpvConfigTest.subtitleCommandsCapTracksAndKeepPreferredSelection`; emulator `Track added` stayed at 8, native heap dropped from ~432 MB to ~289 MB |
| Preferred subtitle still selected within cap | same JVM test plus existing alias/fallback tests |
| Direct AIOStreams HTTPS 1080p playback | emulator API 34: played to 2:38+ with direct HTTPS stream and 97 fetched subtitles advertised (`CC 97`), no FATAL/SIGSEGV |

Follow-up verification after oracle fixes: full
`./gradlew :app:testDebugUnitTest` exited 0 (`/tmp/opencode/crashfix-fulltests.log`):
174 JVM tests, 0 failures; `:app:lintDebug` 0 errors / 20 warnings
(`/tmp/opencode/crashfix-final2.log`); emulator API 34 connected tests 5/5
passed (`/tmp/opencode/crashfix-connected2.log`); direct AIOStreams HTTPS
1080p smoke reached 0:16 with 8 `Track added`, 0 TLS errors, no fatal
(`/tmp/opencode/emu-smoke-install.log`). Remaining gap: M15 crash
reproduction/logcat not yet available; the two fixes target confirmed TLS
failure and subtitle-flood memory pressure, but device confirmation is
pending.

# TDD Evidence — Player controls (tracks, speed, next, fullscreen)

## RED / GREEN

- Added `PlayerTrackTest` (4 tests) for mpv `track-list` parsing and speed
  formatting, plus three `PlayerViewModelTest` cases for track/speed delegation,
  manual next episode with autoplay disabled, and the no-next guard.
- RED: `./gradlew :app:testDebugUnitTest --tests 'com.cliuwu.app.player.PlayerTrackTest' --tests 'com.cliuwu.app.ui.PlayerViewModelTest'`
  failed at `:app:compileDebugUnitTestKotlin` with unresolved `PlayerTrack`,
  `selectSubtitleTrack`, `selectAudioTrack`, `setSpeed`, and `playNextEpisode`
  (`/tmp/opencode/features-red.log`).
- GREEN: targeted tests passed (`/tmp/opencode/features-green1.log`); after
  oracle fixes full
  `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
  exited 0 (`/tmp/opencode/features-final3.log`): 187 JVM tests, 0 failures/
  errors/skipped; lint 0 errors / 20 warnings (19 dependency notices +
  pre-existing `ObsoleteSdkInt`); emulator API 34 connected tests 5/5 passed
  (`/tmp/opencode/features-connected2.log`).

## Features and guarantee table

| Guarantee | Test / implementation |
| --- | --- |
| mpv audio/subtitle tracks parsed with selected ids | `PlayerTrackTest.parsesAudioAndSubtitleTracksWithSelection`, `handlesMissingOrDisabledSelection`, `handlesNullAndMalformedNodes`; `PlayerTrackParser` |
| Track selection and speed reach engine | `PlayerViewModelTest.trackAndSpeedSelectionsDelegateToEngine`; `PlayerEngine` `selectSubtitleTrack`/`selectAudioTrack`/`setSpeed`; `MpvPlayerEngine` sets `sid`/`aid`/`speed` |
| Manual next works with autoplay off and saves progress | `PlayerViewModelTest.manualNextEpisodeWorksWhenAutoplayDisabledAndSavesProgress`, `manualNextEpisodeIsIgnoredWithoutNextEpisodes` |
| Speed displays locale-independently | `PlayerTrackTest.formatsPlaybackSpeedForControls`; `formatSpeed` |
| Player UI controls functional | `PlayerScreen` sheets for subtitle/audio/speed/volume/settings, fullscreen/immersive toggle, next button, clickable CC/speed/audio; emulator smoke opened subtitle/speed sheets, selected 1.5×, and fullscreen rotated to landscape |
| Manual subtitle/off not overridden by delayed fetch | `MpvConfigTest.withoutSelectionFlagsDemotesPreferredTrackBeforeApplying`; `MpvPlayerEngine` tracks `manualSubtitleSelection`, demotes `select` flags, re-issues `sid` after `sub-add` |
| Manual next loading/error, latest progress, and EOF race | `PlayerViewModelTest.manualNextSurfacesLoadingFailureAndSavesLatestProgress`, `manualNextReportsResolverFailure`, `manualNextReportsWhenNoSourceFound`, `manualNextSurvivesEndOfFileWhileResolverIsPending` |
| Duplicate track labels distinguishable | `PlayerTrackTest.labelsIncludeLanguageAndFlagsForDuplicateTracks`; labels append language/flags/codec |

## Coverage / gaps

- Oracle follow-up fixes applied: delayed subtitle race, portrait control-row
  overflow (horizontal scroll), Back/fullscreen lifecycle cleanup, scrollable
  sheets, audio icon/label, manual-next loading/error, volume guard + hardware
  sync, enriched track labels, and manual-next EOF race (pending resolver no
  longer cancelled by `handleEnded`). Removed unused `TextButtonLabel` and a
  no-op menu spacer. Emulator smoke covered subtitle/speed/fullscreen before
  fixes; automated Compose UI tests for all sheets/portrait focus, and M15
  playback confirmation, remain gaps.

# Performance optimization and ANR fix (R8 + async libmpv teardown)

## Verification approach (substitute tests)

- R8/keep rules cannot be validated by JVM unit tests because libmpv/JNI and
  APK packaging are Android-runtime concerns. Substitute verification:
  - Release build with `-Pcliuwu.versionName=0.1.3 -Pcliuwu.versionCode=103
    -Pcliuwu.targetAbi=arm64-v8a` exited 0 (`/tmp/opencode/opt-final2.log`),
    producing 24,966,848-byte APK (previously ~37 MB) and 44,519,715-byte
    `mapping.txt`.
  - Emulator API 34 installed R8 release, loaded catalogs, played 1080p HTTPS
    H264 via libmpv, then Back returned to Detail with no ANR/FATAL.
  - Earlier emulator smoke opened `CC` subtitle picker and changed speed to
    1.5×.
- Root cause of the Back ANR came from `/data/anr/anr_2026-12-30-16-50-40-713`:
  main thread blocked in `is.xyz.mpv.MPV.nativeDestroy` via synchronous
  `MPV.close()` from `onBack`/`onCleared`.
- After async close fix, full JVM/lint/build command exited 0: 187 JVM tests,
  0 failures/errors/skipped, lint 0 errors / 20 warnings (dependency notices +
  pre-existing `ObsoleteSdkInt`); emulator connected tests 5/5 passed after
  uninstalling the newer release (`/tmp/opencode/opt-connected2.log`).
- Oracle findings fixed: stop/pause mpv before teardown, serialize close on one
  shared daemon thread with logged failures, reuse async close in constructor
  failure path, upload R8 mapping artifact.

## Guarantees

| Guarantee | Evidence |
| --- | --- |
| Release dex/resources are minified/shrunk | R8 build log, APK bytes 24.97 MB vs ~37 MB, emulator playback |
| libmpv JNI survives R8 | emulator R8 release playback + screenshots/logcat |
| Back no longer blocks main thread on `nativeDestroy` | ASYNC close implementation, emulator Back smoke no ANR |
| R8 mapping retained for crashes | workflow copies `mapping.txt` to private artifact |

# TDD Evidence — Playback preloading (next episode + subtitles)

## RED / GREEN

- Added four `PlayerViewModelTest` cases: `prefetchesNextEpisodeAndReusesItForManualNext`,
  `manualNextAwaitsInFlightPrefetchWithoutResolvingTwice`,
  `prefetchedNextSubtitlesAreAppliedWithoutRefetching`, and
  `nextPrefetchIsClearedOnRelease`.
- RED: targeted test run failed before implementation (`prefetchesNextEpisodeAndReusesItForManualNext`
  and `prefetchedNextSubtitlesAreAppliedWithoutRefetching` failed; log
  `/tmp/opencode/preload-red.log`). Updated `autoplayDisabledKeepsEndedSelection`
  to assert prefetch occurs once without switching selection.
- GREEN: targeted run passed (`/tmp/opencode/preload-green2.log`); full
  `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`
  exited 0 (`/tmp/opencode/preload-final1.log`): 191 JVM tests, 0 failures/errors/skipped;
  lint 0 errors / 20 warnings.
- Oracle follow-up fixes: keep prefetched subtitle `Deferred` in the map until
  `await()` completes so retry/release can cancel it (removing it early leaked
  in-flight work and caused duplicate requests); added tests for release
  cancellation of stream/subtitle prefetch, failed-prefetch fallback, and
  autoplay reuse. Final full run: 194 JVM tests pass, lint 0 errors / 20
  warnings (`/tmp/opencode/preload-final2.log`); emulator connected tests 5/5
  (`/tmp/opencode/preload-connected2.log`).

## Guarantee table

| Guarantee | Test / implementation |
| --- | --- |
| Next episode stream prefetched in background | `prefetchesNextEpisodeAndReusesItForManualNext`; `startNextPrefetch` on `loadSelection` |
| Manual next/autoplay reuses prefetch without duplicate resolver call | `manualNextAwaitsInFlightPrefetchWithoutResolvingTwice`; `resolveNextFor` joins in-flight prefetch |
| Next episode subtitles prefetched and reused without refetch | `prefetchedNextSubtitlesAreAppliedWithoutRefetching`; bounded `prefetchedSubtitles` deferred map consumed in `fetchSubtitles` |
| Release cancels prefetch and does not switch selection | `nextPrefetchIsClearedOnRelease`, `prefetchedSubtitlesAreCancelledOnRelease`; `persistAndRelease` cleanup |
| Failed prefetch falls back to fresh resolution | `failedPrefetchFallsBackToFreshResolveForManualNext` |
| Autoplay reuses cached resolution | `autoplayReusesCachedNextResolution` |
| Autoplay disabled still never switches automatically | `autoplayDisabledKeepsEndedSelection` (asserts prefetch call count but active selection remains unchanged) |

## Coverage / gaps

- Prefetch is in-memory only per PlayerViewModel session; process death clears
  it by design. No persisted stream URLs/tokens.
- Detail-screen stream list and artwork prefetch are not yet implemented; only
  next-episode playback preloading is covered.


# TDD Evidence — mpv customization and parallel addon requests

## RED / GREEN

- Added `MpvCustomizationTest` (9 cases): empty plan, discovery ordering,
  oversized/symlink ignore, script/shader count caps, command order/failure
  names, and store read/write/import/sanitize/caps; added
  `CatalogRepositoryTest.homeRowsFetchesAddonCatalogsConcurrentlyAndKeepsOrder`
  using a `CountDownLatch` that only releases when a second addon request runs
  while the first is blocked.
- RED: targeted `:app:testDebugUnitTest` failed at compile with unresolved
  `MpvCustomization` (`/tmp/opencode/custom-opt-red.log`), then after initial
  code the concurrency test failed until `CatalogRepository` was parallelized
  (`/tmp/opencode/custom-opt-green1.log`).
- GREEN: after parallel repository and `CopyOnWriteArrayList` test-fixture fix,
  targeted tests + debug assemble passed (`/tmp/opencode/custom-ui-compile2.log`).
- UI: `PlayerSheet.MPV_CONFIG` editor sheet wires `MpvCustomizationStore` for
  config edits and SAF imports, lists/deletes scripts/shaders, shows apply-next-open
  hint and error/status text.
- Instrumentation: `MpvEngineInstrumentedTest.appliesCustomMpvConfigOnEngineInit`
  writes `tls-verify=no\nspeed=1.25` to `mpv.conf`, initializes `MpvPlayerEngine`,
  awaits `state.speed == 1.25`, reads back effective `tls-verify == true` and
  `force-window == no`, and restores raw previous config bytes in `finally`.
- Oracle fixes: forced TLS/window options tested by
  `MpvConfigTest.forcedOptionsKeepTlsVerificationAndWindowGuard`; symlinked
  config/scripts directories and delete/import/store caps tested by
  `MpvCustomizationTest`; SAF launch guarded; config sheet reads/writes on
  `Dispatchers.IO` with trust warning + confirmation; `browse(limit)` now
  cancels remaining deferreds; settings screen options tested by
  `SettingsOptionsTest`; second review fixes: rebuild engine on any forced-option
  rejection (fail closed), `rememberSaveable` sheet state with pickers hoisted
  to `PlayerScreen`, script/shader lists refreshed on reopen and loaded flag only
  after successful read, SAF stream named before open and closed with `use`,
  atomic two-file config validation (`writeConfigs`), `launchSingleTop` settings
  navigation, and linked-file test cleanup.
- Final full run: 207 JVM tests, 0 failures/errors/skipped, lint 0 errors / 20 warnings (`/tmp/opencode/settings-final3.log`); emulator API 34 connected tests 6/6 pass (`/tmp/opencode/settings-connected2.log`); `git diff --check` clean. Emulator UI smoke verified Settings screen (`/tmp/opencode/settings-screen.xml`): subtitle-language list (Tiếng Việt/English/日本語/한국어/中文/Français/Español/Português/Deutsch) and auto-play-next switch visible; logcat no fatal/ANR.

## Guarantee table

| Guarantee | Test / implementation |
| --- | --- |
| Custom config/input/scripts/shaders discovered in deterministic order | `MpvCustomizationTest` discovery/order tests |
| Oversized/symlink/outside files ignored; counts capped | `MpvCustomizationTest` ignore/limit tests; `MpvCustomizationStore` canonical checks |
| mpv commands invoked in expected order and failures reported | `MpvCustomizationTest` apply test; `load-config-file`/`load-input-conf`/`load-script`/`change-list glsl-shaders append` |
| Store sanitizes names, overwrites safely, deletes files | `MpvCustomizationTest` store test |
| Addon catalogs fetched concurrently while preserving order | `homeRowsFetchesAddonCatalogsConcurrentlyAndKeepsOrder`; parallel `CatalogRepository` |
| Custom mpv config applies on engine init without breaking TLS | `appliesCustomMpvConfigOnEngineInit` (config attempts `tls-verify=no`); `forcedOptionsKeepTlsVerificationAndWindowGuard`; re-enforced `tls-ca-file`/`tls-verify=yes`/`force-window=no` |
| Symlinked mpv config/scripts dirs and unsafe store ops rejected | `rejectsSymlinkedConfigDirectoryForDiscoveryAndStore`, `rejectsSymlinkedScriptsDirectoryAndLinkedFiles` |
| Delete/import caps work | `storeDeletesScriptsAndShadersAndEnforcesCaps` |
| Settings preferences/labels validated | `subtitleLanguageOptionsAreUniqueAndContainDefaults`, `labelForMatchesCaseInsensitivelyAndFallsBackToCode` |

## Coverage / gaps

- Compose UI editing/import flows are smoke-tested via emulator UI, not yet
  automated Compose tests.
- mpv config/scripts apply on next player open; live reload while playing is
  not implemented.
- `gradle.properties` parallel/build-cache and configuration-cache flags are
  verified by successful full builds and configuration-cache reuse
  (`/tmp/opencode/perf-oracle3-reuse2.log`).


## Settings: subtitle appearance and default speed

- RED: `MpvConfigStyleTest` (`styleOptionsClampAndFormatSubtitleAppearance`,
  `optionsCarrySubtitleStyleAndPlaybackSpeed`) and `SettingsStyleOptionsTest`
  (`stylePresetsProvideSafeKnownChoices`) failed compile before `SubtitleStyle`,
  `MpvConfig.styleOptions`, font/color presets and VM plumbing existed
  (`/tmp/opencode/settings-style-red.log`).
- GREEN: targeted tests + debug build passed (`/tmp/opencode/settings-style-green.log`).
- Implemented: `SubtitleStyle` defaults; DataStore flows/setters for size 30–80,
  font family (`sans-serif`/`serif`/`monospace`), color palette, outline 0–8,
  position 10–100, bold/italic, default playback speed 0.25–3.0; Settings UI
  with live preview, steppers/chips toggles; `PlayerViewModel` passes style and
  default speed in `MpvOptions`; `MpvPlayerEngine.startPendingLoad` applies
  `sub-font-size`, `sub-font`, `sub-color`, `sub-border-size`, `sub-pos`,
  `sub-bold`, `sub-italic`, `speed`.
- Oracle fixes: relative atomic DataStore stepper edits (`adjustSubtitle*`) prevent rapid-tap lost updates; retry/replay preserve current engine speed while new videos use default; preview renders outline and vertical position; `sub-ass-override=force` applies user style to ASS subtitles; font/color normalized on read/write; choice chips use selectable/radio semantics; preference flow reads rethrow cancellation; removed dead `colorLabel`.
- Follow-up oracle fixes: preview position mapping corrected (`settings: sub-pos=100` bottom) via testable `SettingsOptions.subtitlePreviewTopInsetDp`; toggle and language rows are single focus targets with `Role.Switch`/`Role.RadioButton` semantics; added position-direction test.
- Final full run: 214 JVM tests, 0 failures/errors/skipped, lint 0 errors / 20 warnings (`/tmp/opencode/settings-style-final3.log`); `git diff --check` clean. Emulator UI smoke verified Settings preview/stepper controls (`/tmp/opencode/style-settings.xml`).

## Settings audit (v0.1.7)

- Found/fixed: auto-play-next row still had duplicate row/Switch focus plus click-only semantics; now uses `SettingsToggleRow` with `toggleable(Role.Switch)` and `Switch(onCheckedChange = null)`.
- Toggle writes now use atomic DataStore edits (`toggleAutoPlayNext`, `toggleSubtitleBold`, `toggleSubtitleItalic`) so rapid double-taps cannot overwrite each other; stepper icons disable at bounds.
- Preferred subtitle language list replaced by compact horizontally scrolling choice chips (same selectable/radio semantics + focus bring-into-view), keeping subtitle appearance reachable without scrolling through 13 rows.
- Horizontal choice chips request bring-into-view on focus for TV D-pad; preview height increased to avoid clipping at position 100%; addon shortcut uses `Role.Button`.
- Added instrumentation `SettingsPreferencesInstrumentedTest.settingsTogglesAndStyleAdjustmentsPersistAtomically` for concurrent toggles/adjustments, clamping (font/outline/position), bold/italic, invalid font/color normalization, and restore.
- Follow-up oracle fixes: preview backdrop changed to dark gray so black outline layers are visible; disabled stepper icons now inherit disabled color; selected language chip scrolls into view on entry; preview parses any RGB hex (`subtitlePreviewColorArgb`); instrumentation now runs concurrent edits and asserts outline/position bounds.
- Verification: 215 JVM tests pass, 7/7 emulator connected tests pass (`/tmp/opencode/settings-audit-connected2.log`), lint 0 errors / 20 warnings (`/tmp/opencode/settings-audit-final2.log`); emulator UI audit verified compact layout, toggle/language/font changes persist after force-stop + relaunch.

## Runtime performance pass (v0.1.8)

- `MpvPlayerEngine` now gates `time-pos` UI updates through `TimePosGate`
  (250ms cadence, immediate emit on >=1.5s seek jump, invalid values ignored,
  reset per load), cutting player StateFlow/Compose recompositions while keeping
  seek feedback responsive.
- `PlayerViewModel` keeps 5s resume writes but coalesces Room library/history
  progress writes to every 3rd savable periodic tick; pause, seek, next, back
  and EOF still flush/clear library immediately through a pure
  `ProgressWriteCoalescer`. Seek below the 5s resume threshold clears resume
  and library progress so stale checkpoints cannot restore.
- Tests: `TimePosGateTest` (throttle + jump/invalid), `ProgressWriteCoalescerTest`
  (coalesce + forced flush); full verification 222 JVM tests, 7/7 emulator
  connected tests, lint 0 errors / 20 warnings (`/tmp/opencode/perf-final3.log`,
  `/tmp/opencode/perf-connected2.log`).
- Oracle follow-up fixes: non-finite `time-pos` samples skipped before gating;
  seek resets gate + updates position optimistically and immediately persists
  target resume/library (clears near-end completion correctly); coalescer reset
  on engine load (retry/replay/new selection); seek below 5s clears resume and
  library progress; docs specify every 3rd savable tick; tests added for seek
  persistence, sub-threshold seek clear, periodic coalescing/forced pause flush,
  reset/negative gate behavior.
- Remaining opportunities: split high-frequency time into a dedicated flow to
  avoid any PlayerScreen recomposition; in-memory TTL cache for public
  manifests/catalog; preload Detail streams/artwork; enable Gradle configuration
  cache after checking custom task compatibility.

## Player position flow split and build cache (v0.1.9)

- `PlayerEngine.positionSeconds` is now a separate `StateFlow<Double>`; mpv
  `time-pos` updates and optimistic seeks publish only to it, not `EngineState`.
  `PlayerScreen` isolates timeline slider/time label in `PlayerTimeline`, so
  control overlays and player body no longer recompose on position ticks.
- `PlayerViewModel` reads `engine.positionSeconds` for seek/pause/save/back
  persistence; test `positionFlowUpdatesWithoutEmittingControlState` verifies
  control state does not emit while resume/library still save the new position.
- Added `org.gradle.configuration-cache=true`; full test/lint/debug/release run
  stored configuration-cache entry and passed (223 JVM tests, lint 0 errors / 20
  warnings, `/tmp/opencode/perf-split-final.log`); emulator connected 7/7
  (`/tmp/opencode/perf-split-connected.log`).
- Remaining: TTL in-memory cache for public catalog requests; Detail stream and
  artwork prefetch.
- Oracle follow-up: removed duplicate `EngineState.positionSeconds` (no stale
  field); `FakeEngine` updates position explicitly on load/seek and state edits
  no longer reset it; configuration-cache release guard moved to an execution
  task `validateReleaseSigning` wired to release tasks, verified cache reuse
  (`Reusing configuration cache`, `validateReleaseSigning` executed) and release
  failure without `keystore.properties` (`/tmp/opencode/perf-oracle3-nokeystore.log`);
  opt-in debug signing passes (`/tmp/opencode/perf-oracle3-optin.log`).
  Final verification: 223 JVM tests, lint 0 errors / 20 warnings, emulator
  connected 7/7 (`/tmp/opencode/perf-oracle3-final.log`,
  `/tmp/opencode/perf-oracle3-connected.log`).

## Placeholder controls cleanup (v0.1.10)

- Detail header ⋮ menu now has working Share, Copy ID, and Open Addon
  Manager actions; Share text is tested by `MediaActionsTest`.
- Removed nonfunctional Detail Download icon, Library Downloads tab, and
  disabled Stremio account-sync placeholder row until those features are
  implemented.
- Oracle fixes: header icon buttons expose content descriptions; invalid restored
  Library tab falls back to Continue Watching.
- RED: `MediaActionsTest` failed to compile without `MediaActions`
  (`/tmp/opencode/placeholders-red.log`). GREEN: 224 JVM tests pass, lint 0
  errors / 20 warnings, debug and release builds pass
  (`/tmp/opencode/placeholders-final2.log`).

## Player auto-rotation (v0.1.11)

- `playerOrientation(isTelevision, fullscreen)` maps phones to
  `SCREEN_ORIENTATION_FULL_USER` during playback (landscape and portrait
  follow the sensor when system auto-rotate is enabled, while respecting the
  user's rotation lock) and locks
  `SENSOR_LANDSCAPE` only while fullscreen is enabled. Television remains
  `UNSPECIFIED`.
- RED: `AppLayoutPolicyTest.playerAutoRotatesOnPhonesAndLocksLandscapeInFullscreen`
  failed unresolved before implementation (`/tmp/opencode/orient-red.log`).
- Device checks on CPH1912 API 27 (app 0.1.11 personal, Local Test Streams):
  - auto-rotate off: player stayed portrait `720x1424`, rotation `0`.
  - auto-rotate on: player switched to landscape `1520x720`, rotation `1`.
  - auto-rotate off again: returned portrait `720x1424`, rotation `0`; process
    stayed alive, no fatal/ANR.
- Android 14 emulator (app 0.1.11): active player switched
  `ROTATION_0 -> 270 -> 180 -> ... -> 0` via `adb emu rotate`, process stayed
  alive, no fatal/ANR.

## Additional subtitle fonts, Stremio account sync, and settings (in progress)

Implemented:
- Extra subtitle font choices mapped to Android system families (`sans-serif-condensed`, `serif-monospace`, `cursive`, `casual`, `sans-serif-smallcaps`); preview uses matching Compose/Typeface families; mpv receives Android internal family names (`Roboto Condensed`, `Cutive Mono`, `Dancing Script`, `Coming Soon`, `Carrois Gothic SC`).
- Stremio account login (`/api/login` and `/api/loginWithToken`), addon collection pull, datastore library pull, remote addon install respecting disabled flag, and library favorite/progress import. Auth key/email/name stored in private DataStore; password is never stored.
- Settings additions: hardware decoding toggle (`hwdec=auto/no`), Stremio account section (login via email/password or Auth Key, sync addon/library, logout), and clear watch history/progress/resume data with confirmation.
- New tests: `StremioAccountClientTest` (5), `LibraryRepositoryTest` remote import/clear cases, `MpvConfigTest` font/hardware decoding mapping, `SettingsOptionsTest` font list.
- Verification: Oracle fixes: secrets use non-saved state and password keyboard; remote import uses `shouldClear` and only saves valid progress; favorite metadata/local newer progress preserved; clear/import serialized through repository queue; sync applies disabled flag and imports flagged completions; response read bounded; timestamps accept numeric/offset forms; hwdec keeps custom mpv config unless software mode explicitly selected; logout/clear errors handled; invalid fonts normalized in preview.

Final verification: 236 JVM tests passed, 0 failures/errors/skipped; lint 0 errors / 20 warnings; debug/release builds passed (`/tmp/opencode/fonts-sync-oracle-final.log`), `git diff --check` clean.

## Bundled Itim subtitle font

- Added single bundled OFL font asset `fonts/Itim-Regular.ttf` (license `assets/licenses/Itim-OFL.txt`), Settings choice `Itim`, preview via `Typeface.createFromAsset`, and mpv mapping `Itim`.
- Engine copies asset once to `filesDir/mpv/fonts/Itim-Regular.ttf` and sets `sub-fonts-dir` (non-fatal warning if rejected), after user custom config.
- Verification: 236 JVM tests pass, lint 0 errors/20 warnings, debug + release builds pass (`/tmp/opencode/itim-final.log`).
