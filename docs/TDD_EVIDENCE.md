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
