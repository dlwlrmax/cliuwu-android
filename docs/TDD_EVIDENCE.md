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
