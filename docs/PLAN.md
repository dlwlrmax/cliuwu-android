# cliuwu Android — Goal & Plan

## Goal

App Android cá nhân kiểu Stremio/stremio-cliuwu: cài addon theo giao thức Stremio,
duyệt catalog/search, xem metadata, chọn stream (TorBox/debrid HTTP), phát bằng
libmpv kèm phụ đề/HTTP headers, lưu tiến độ và thư viện. Giao diện bám mockup
OpenPencil (Ink/Tungsten, poster-led).

**MVP pass khi:**
1. Thêm URL addon thật → lưu manifest, bật/tắt, kéo sắp xếp.
2. Home/Discover load catalog thật từ addon; search hoạt động.
3. Detail lấy meta thật, chọn tập → stream picker lấy stream/subtitle thật.
4. Tap stream → libmpv phát video; header `behaviorHints.proxyHeaders.request`
   được truyền; subtitle addon load bằng `sub-add`.
5. Thoát/mở lại → resume đúng vị trí; history/favorites còn sau restart.
6. `testDebugUnitTest`, `lintDebug`, `assembleDebug` pass; test trên thiết bị thật.

## Decisions

- **Phạm vi:** app cá nhân, không phát hành Play Store. Android TV để Phase 5.
- **Nguồn stream:** TorBox/debrid HTTP. Không có torrent engine trong app ở MVP.
  Stream URL lấy từ addon (ví dụ Torrentio cấu hình TorBox, hoặc addon TorBox);
  app không lưu hay log API key (key nằm trong URL addon).
- **HTTP-only:** MVP chỉ phát stream `url` http(s). `infoHash`/nzb/rar để sau.
- **Player:** libmpv qua `io.github.abdallahmehiz:mpv-android-lib:0.2.2` (GPL
  do native lib; chấp nhận vì app cá nhân, không phân phối).
- **DI:** `AppContainer` thủ công; không Hilt ở MVP.
- **Build:** AGP 8.13.2, compileSdk/targetSdk 36, minSdk 26, Kotlin 2.3.21.
  Bắt buộc JDK 21 (`JAVA_HOME=~/.local/share/jdks/temurin-21`).

## Architecture

```
app/src/main/java/com/cliuwu/app/
  data/
    addon/      # protocol models, URL builder, HTTP client
    local/      # Room DB, DAO, DataStore preferences
    repository/ # addon repository, catalog/stream repositories
  domain/model/
  ui/theme/ ui/components/ ui/screens/
  player/
```

Stack: Jetpack Compose Material 3, Navigation Compose, OkHttp, kotlinx.serialization,
Room, DataStore, coroutines/Flow, Coil 3 images. Tests: JUnit + MockWebServer.

## Addon / TorBox notes

- Protocol paths: `/{resource}/{type}/{id}.json`; catalog extra args nối trực tiếp
  trong path: `search=game%20of%20thrones&skip=0` (không encode `&`, `=`).
- Stream data cần giữ: `url`, `name`, `description`, `behaviorHints.filename`,
  `videoSize`, `videos`, `subtitles`, `behaviorHints.notWebReady`,
  `behaviorHints.bingeGroup`, `behaviorHints.proxyHeaders.request/response`,
  legacy `headers`.
- TorBox resolved streams thường là HTTP URL + request headers. Nếu addon trả raw
  torrent (`infoHash`) cần resolver TorBox API → để Phase 2/3 sau khi gặp addon cụ thể.
- `usesCleartextTraffic` chỉ bật khi cần local server; stream TorBox dùng HTTPS.

## Phases

### Phase 0 — Scaffold (done)
- Compose UI theo mockup, package `com.cliuwu.app`, build debug pass.

### Phase 1 — Addon protocol + data foundation (done)
- Dependencies: OkHttp, kotlinx.serialization, Room, DataStore, coroutines.
- Models: manifest (resources string/object), catalog item, meta detail/video,
  stream + behaviorHints/proxyHeaders, subtitle.
- URL normalize + request builder; HTTP client với error mapping; JSON tolerant.
- Room `addons` table + DAO; DataStore preferences; `AddonRepository` install /
  toggle / remove / refresh.
- Tests: URL, parse fixtures, MockWebServer integration, repository fake DAO.
- **Exit:** tests pass, app builds, fixtures chứng minh parse addon thật + TorBox
  header. ✅ 42 tests pass, lint 0 errors, debug APK built; evidence in
  `docs/TDD_EVIDENCE.md`.

### Phase 2 — Addon manager + catalog thật (done)
- UI addon manager nối repository; thêm URL từ clipboard; toggle/reorder/remove;
  hủy install đang treo; lỗi URL được redact.
- Catalog repository: gọi tất cả addon bật; home rails; discover/search/filter;
  lỗi toàn bộ nguồn được surface; tôn trọng required extras; hủy request đúng.
- Detail fetch meta thật, episodes nhóm theo mùa; stream picker theo addon;
  subtitle addon gọi theo stream đã chọn (`videoHash`/`videoSize`).
- Playback selection giữ qua rotation bằng `PlaybackViewModel`.
- **Exit:** dùng addon thật (Cinemeta + Torrentio/TorBox) load được dữ liệu;
  76 unit tests pass, lint 0 errors, debug APK built; evidence trong
  `docs/TDD_EVIDENCE.md`. Cần test thiết bị thật khi có adb.

### Phase 3 — Player libmpv (code + JVM checks done; device playback pending)
- `mpv-android-lib 0.2.2` direct `MPV` engine + Surface lifecycle; stream
  `url` http(s) only; headers from `Stream.requestHeaders()` (proxy wins) via
  `http-header-fields`; subtitles via `sub-add` (embedded + addon, preferred
  `subtitleLanguage` selected); play/pause, seek ±10s, slider, observed
  time/duration; resume saved in DataStore every 5s/on pause/exit and restored
  on reopen; loading/error/retry states.
- Checked: unit tests (incl. `MpvConfigTest`, `PlayerViewModelTest`), lint,
  debug APK with `libmpv.so`/`libplayer.so`; evidence in
  `docs/TDD_EVIDENCE.md`.
- **Exit:** 104 unit tests pass, lint 0 errors, debug APK built. Real TorBox
  1080p playback + resume + rotation still need on-device verification (no adb
  device in environment yet). PiP/foreground intentionally deferred.

### Phase 4 — Library + autoplay (done; device migration verified)
- Room v2 (`favorite_media`, `watch_progress`, `watch_history`) with explicit
  `MIGRATION_1_2` preserving addons; repository stores only metadata/progress,
  never stream URLs/headers/subtitle URLs.
- Real Thư viện tabs (Tiếp tục/Yêu thích/Lịch sử/Tải về), favorite toggle on
  detail, continue-watching rail on home, resume/progress recording, autoplay
  next episode selecting matching `bingeGroup` first then first playable.
- Checked: unit tests, lint, debug APK build; instrumented tests on physical
  CPH1912 (Android 8.1, API 27) cover real v1→v2 Room migration, library DAO,
  and libmpv native initialization; app installed and launched without crash.
  Evidence in `docs/TDD_EVIDENCE.md`.
- **Exit:** 122 JVM tests + 3 instrumented device tests pass, lint 0 errors,
  debug APK built. Account sync remains optional/deferred; real TorBox 1080p
  playback and on-device autoplay still need a live addon/stream test.

### Phase 5 — Polish + Android TV
- D-pad focus, TV navigation rail, lỗi/empty/loading, lint, release signing, docs.
- **Exit:** release APK cài được; TV test nếu có thiết bị.
- Implemented: `AppLayoutPolicy` (`navigationLayout` dùng rail cho TV hoặc
  màn hình ≥600dp, bottom bar cho điện thoại dưới 600dp; `playerKeyCommand` map
  D-pad center/enter/numpad-enter/button A → toggle, play-pause → toggle,
  `MEDIA_PLAY`/`MEDIA_PAUSE` → lệnh play/pause idempotent riêng, trái/rewind →
  lùi 10s, phải/fast-forward → tiến 10s); `PlayerScreen` dùng `onKeyEvent` sau
  child để control đang focus nhận D-pad trước, bỏ qua key repeat cho
  toggle/play/pause, focus ring 2dp màu Tungsten trên control/player/chip/card;
  manifest thêm leanback + touchscreen not-required, `LEANBACK_LAUNCHER`, banner
  PNG 320×180 có chữ `cliuwu` (`drawable-nodpi`); rail layout padding
  navigation-bar insets.
- Release signing đọc `keystore.properties` ở root (đã gitignore; keystore đặt
  ngoài repo tại `~/.local/share/cliuwu/release.keystore`). Thiếu/incomplete
  properties hoặc thiếu keystore thì `assembleRelease` fail rõ ràng; chỉ local
  smoke build được opt-in debug signing bằng
  `-Pcliuwu.allowDebugReleaseSigning=true`. Không commit khóa.
- Checked after oracle fixes: **128 JVM tests pass** (0 failures/errors/skipped),
  lint **0 errors** (20 warnings: 19 dependency-version notices + 1 pre-existing
  obsolete `mipmap-anydpi-v26`), debug + release APK built, missing-keystore
  release fail và debug opt-in release thành công đã kiểm, release APK 202 MB
  signed v2 (custom cert) cài và chạy trên CPH1912 Android 8.1 (launch smoke,
  screenshot), 3 instrumented device tests pass. Evidence in
  `docs/TDD_EVIDENCE.md`.
- Remaining: chưa có Android TV/emulator TV để test thực tế rail + D-pad focus;
  hành vi rail/key map mới được unit-test; live TorBox playback/autoplay vẫn chờ
  nguồn thật.

## Verification

```bash
cd ~/github/cliuwu-android
export JAVA_HOME="$HOME/.local/share/jdks/temurin-21"
export ANDROID_HOME="$HOME/.local/share/android-sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
./gradlew :app:testDebugUnitTest --console=plain
./gradlew :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain
ANDROID_SERIAL=GYZSKNJJTCUWEUPJ ./gradlew :app:connectedDebugAndroidTest --console=plain
```

## Risks / limits

- Đã test trên CPH1912 Android 8.1 (API 27) qua adb; chưa test live TorBox
  playback/autoplay vì chưa cấu hình addon/stream thật.
- URL TorBox/debrid có thể hết hạn hoặc cần headers; parser giữ nguyên headers.
- GPL libmpv chỉ ổn vì app cá nhân, không phân phối.
- Addon bên thứ ba có thể trả JSON lệch spec; parser dùng `ignoreUnknownKeys` và
  default an toàn.

## GitHub self-update (done)

- `data/update/`: `UpdateVersion` semver parsing/comparison, strict asset URL
  (HTTPS GitHub port 443, no credentials, exact repo download prefix, no
  traversal/encoded dot segments), redirect validation allowlist
  (`github.com`/`api.github.com`/`*.githubusercontent.com`), bounded manual
  redirects (max 3, redirects disabled in OkHttp), ABI token-aware asset
  selection (device ABI, then universal; x86 does not match x86_64; rejects
  arm64-only release on x86_64), selected-asset validation only, size cap
  300 MiB, SHA-256 parsing, GitHub client (public release API with bounded
  response body; 404/draft/prerelease => up to date; release asset `digest` or
  `<apk>.sha256` sidecar required), streaming downloader with capped sidecar,
  cancellation-aware OkHttp calls (prompt cancel during stalled body reads), `.part` cleanup and hash verification, and
  installer (`AppUpdater`) with cache-only FileProvider path, canonical parent
  check, and explicit unknown-source permission flow with launch-failure
  handling.
- `AppUpdateCard` on Addons screen: auto-check, release notes/version/size,
  download progress, install prompt or permission settings, error/retry.
- Build: `buildConfig` enabled; optional `-Pcliuwu.versionName`,
  `-Pcliuwu.versionCode`, `-Pcliuwu.targetAbi` (excludes non-target ABI native
  libs); invalid/overflow version name/code fails configuration (minor/patch
  0..99, derived code in `1..2100000000`); `jniLibs.useLegacyPackaging = true`
  keeps slim APK compressed.
- `.github/workflows/release.yml`: tag `vX.Y.Z` runs in two jobs. Read-only
  build job validates strict numeric tag/versionCode, runs JVM tests before
  signing material is written, materializes secrets into ignored
  `keystore.properties`, builds signed arm64-v8a release, writes `.sha256`
  sidecar, uploads artifacts; separate publish job has `contents: write` and
  creates the release. Actions pinned to commit SHAs; checkout credentials not
  persisted; globals read-only.
- Verified: 160 JVM tests pass (0 failures/errors/skipped), lint 0 errors / 20
  warnings (19 dependency-version notices + pre-existing `ObsoleteSdkInt`),
  combined test/lint/debug/release run exit 0 (`/tmp/opencode/update-oracle-final.log`),
  update subset 32 tests pass, invalid version properties fail, workflow YAML
  parses, 5 connected instrumentation tests pass on CPH1912 Android 8.1 API 27
  (`/tmp/opencode/update-oracle-connected2.log`) including FileProvider path and
  installer path rejection. Target ABI arm64-only release APK 37 MB with
  versionCode 101/versionName 0.1.1.
- Live GitHub release: repository secrets configured, `master` pushed, tag
  `v0.1.0` published; Actions run `52705924279` passed build + publish and
  released `cliuwu-android-arm64-v8a.apk` (37,963,334 bytes,
  `sha256:0671939fe611cf57e146efcd01c4bd71b56782e573be7929c712827fd490fe80`)
  plus `.sha256` sidecar. Verified certificate SHA-256
  `afad8ae4093ebc657a54386b8672077554e18f39cdd2cc0050de126368d0cd34` and
  versionCode 100/versionName 0.1.0, arm64-v8a only.
- Live updater smoke from release-signed `0.0.9` on CPH1912: app discovered
  `v0.1.0`, displayed size/notes, downloaded and verified APK, opened
  unknown-source permission settings, enabled it, offered install, and handed
  off to Android's package installer / Play Protect. Android's installer then
  hung on this OPPO/API 27 device (`Checksum mismatch for
  dex GooglePackageInstaller.apk`), so full UI-driven upgrade was not
  completed; manual confirmation + system installer behavior remains a device
  caveat. After force-stopping the stuck system installer, `adb install -r` of
  the same live release APK over `0.0.9` succeeded (versionCode 100/versionName
  0.1.0); app launch showed Addons updater card `Phiên bản hiện tại 0.1.0` and
  `Đã là bản mới nhất.`.

## Default addons (done)

- `DefaultAddons.parse`/`parseResult`: accepts raw URL arrays or Stremio
  `{"items":[...]}` config, supports string or `{url, disabled}` entries, skips
  disabled entries, normalizes/dedupes URLs, and reports malformed JSON,
  missing `items`, and invalid-entry counts for logging.
- `DefaultAddonSeeder`: existing installs with addons and no prior seeding state
  mark seeded and skip; partial seeds and failed defaults retry on later launches
  up to 3 attempts before becoming terminal; processed URLs are skipped so user
  removals stick; valid empty configs mark seeded while malformed configs log
  and return before seeding; cancellation propagates; bookkeeping failures are
  isolated after successful installs; `default_addons_seeded` is written only
  after every default is installed or terminally resolved. `AppContainer` logs
  config and per-addon failures without token URLs.
- HomeScreen debounce was removed after review because sequential network
  fetches exceed a fixed delay, so it did not prevent seeding-induced catalog
  reloads; batching/signaling seeding completion remains a follow-up if needed.
- Gradle uses `androidComponents.onVariants` with a typed generated-resource
  task. It reads `-Pcliuwu.defaultAddonsFile`, then ignored root
  `default-addons.local.json`, then committed
  `app/src/main/default-addons.json` (Cinemeta, Anime Kitsu, OpenSubtitles v3).
  Personal local override includes the five selected defaults from
  `~/.config/stremio-cliuwu/addons.json` (Cinemeta, Anime Kitsu, OpenSubtitles
  v3, AIOStreams Local, Stremio Community Subtitles); token-bearing files stay
  out of Git and public releases.
- Oracle review findings fixed (fallback path, existing-install skip,
  cancelled and logged failures, processed/terminal retry semantics, parse
  diagnostics, generated resource wiring, tests). Follow-up review fixed
  partial-seed retry when other defaults already succeeded due to existing
  addons, valid empty configs, and post-install bookkeeping isolation.
- Verified: 172 JVM tests pass; lint 0 errors / 20 warnings; debug + release APK
  built. Clean no-local-override fallback verified with public 3-addon template.
  Remaining: AIOStreams Local is Tailscale-private so CPH1912 seeded only 4 of 5
  defaults; M15 has Tailscale and must be smoke-tested separately.

## Playback crash fixes (in progress)

- `MpvPlayerEngine` extracts only the packaged `cacert.pem` via
  `MpvConfig.ensureCaBundle`, sets `tls-ca-file`, and fails closed (including
  closing `MPV`) if setup fails; direct HTTPS streams/subtitles now verify on
  emulator API 34.
- `MpvConfig.subtitleCommands` caps applied subtitle tracks at 8 while keeping
  the preferred-language track selected; 97-track flood dropped native heap
  from ~432 MB to ~289 MB on emulator.
- Oracle review findings fixed (silent TLS setup failure, native player leak
  on partial init, heavy `Utils.copyAssets` side effects replaced by CA-only
  extraction, deletion assertion in instrumentation test).
- Verified 174 JVM tests, lint 0 errors / 20 warnings, debug/release builds,
  5/5 emulator instrumentation tests, and direct AIOStreams 1080p playback on
  emulator API 34 without crash. M15 logcat/reproduction pending.

## Player controls (implemented)

- `PlayerTrackParser` reads mpv `track-list`; `MpvPlayerEngine` observes
  `track-list`/`speed` and exposes `sid`, `aid`, `speed` setters.
- `PlayerViewModel` delegates track/speed changes and adds `playNextEpisode()`
  (saves position, resolves next stream under selection-generation guards,
  independent of autoplay setting).
- `PlayerScreen`: functional bottom sheets for subtitles (with Off), audio,
  playback speed (0.5×–2×), volume, and settings; manual next button; fullscreen
  orientation + immersive system bars; clickable CC/speed/settings/volume/next.
- Oracle review fixed: manual subtitle/off survives delayed subtitle fetch
  (demotes queued `select` flags and re-issues `sid`), horizontal-scroll compact
  control row prevents portrait clipping, Back exits fullscreen first, fullscreen
  orientation driven by state + cleanup on dispose, sheets scroll/navigation-bar
  padded, audio control uses audio icon/label, manual next tracks loading/error
  and saves latest progress, volume sheet guards failures + syncs hardware
  changes, track labels include language/flags/codec, and a pending manual next
  is not cancelled when playback reaches EOF. Follow-up review found the EOF
  race; added `manualNextSurvivesEndOfFileWhileResolverIsPending` and early
  return in `handleEnded`, then removed unused `TextButtonLabel`/no-op spacer.
- Verification: 187 JVM tests pass (`/tmp/opencode/features-final3.log`), lint
  0 errors / 20 pre-existing/dependency warnings; emulator API 34 connected tests
  5/5 pass (`/tmp/opencode/features-connected2.log`); emulator UI smoke verified
  subtitle sheet, speed 1.5×, and fullscreen rotation before oracle fixes.

## Performance and stability optimization (implemented)

- Release builds enable R8 minification and resource shrinking
  (`isMinifyEnabled = true`, `isShrinkResources = true`); arm64 release APK
  drops from ~37 MB to 24,966,848 bytes. `proguard-rules.pro` keeps
  `is.xyz.mpv.**` plus native method names for libmpv JNI; release workflow
  uploads `mapping.txt` as a retained private build artifact.
- `MpvPlayerEngine.release()` stops/pauses mpv synchronously, detaches the
  surface, then runs blocking `MPV.close()` on one shared daemon close thread.
  This fixes a Back-key input-dispatch ANR (`nativeDestroy` blocked main thread
  >5 s). Constructor failure cleanup uses the same async close path and close
  failures are logged.
- Oracle review fixed synchronous constructor close, no stop before teardown,
  per-session close scopes, swallowed close errors, and missing mapping artifact.
- Remaining optimization opportunities: parallel addon requests, HTTP/catalog
  caching, splitting high-frequency `time-pos` state from player control
  recomposition, and preloading adjacent content.

## Playback preloading (implemented)

- While the current episode plays, `PlayerViewModel` starts a background
  prefetch of the next episode stream selection using the same resolver as
  autoplay/manual next (`bingeGroup` preference). Manual next and autoplay
  await the in-flight prefetch or reuse its completed result, avoiding a second
  addon/stream request at the transition.
- Once the next selection resolves, external subtitles for that video are also
  prefetched asynchronously into a small bounded in-memory cache keyed by
  `videoId`; `loadSelection` consumes the cached result instead of refetching
  when the next episode starts.
- Failures/empty results stay silent during prefetch and fall back to fresh
  on-demand resolution when next is requested; pending jobs/results are cleared
  and cancelled on release. No URLs/headers/tokens are persisted.
- Tests: prefetch reuse for manual next/autoplay, awaiting in-flight prefetch
  without duplicate resolver call, cached subtitle reuse without duplicate
  fetch, failed-prefetch fallback, and release cancellation of stream and
  subtitle prefetch. Oracle follow-up kept the subtitle `Deferred` in the map
  until `await()` completes so retry/release can still cancel it. Full suite:
  194 JVM tests pass; emulator connected tests 5/5; lint 0 errors / 20 warnings.


## mpv customization and further optimization (implemented)

- `MpvCustomizationStore` manages `filesDir/mpv` (same config dir passed to
  libmpv): `mpv.conf` / `input.conf` editors, SAF import/delete for up to 16
  `.lua` scripts and 8 `.glsl` shaders, 512 KB per file / 128 KB config caps,
  canonical-path checks rejecting symlinks/outside files, sanitized names, and
  atomic writes.
- `MpvPlayerEngine` applies discovered config/input/scripts/shaders with
  `load-config-file`, `load-input-conf`, `load-script`, and
  `change-list glsl-shaders append`; app-critical `tls-ca-file` and
  `force-window=no` are re-applied after user config so broken config cannot
  disable TLS or create windows before the Surface exists. Failures are logged.
- Player menu opens an in-app mpv config sheet (edit/save configs, import/list/
  delete scripts and shaders; applies on next player open).
- `CatalogRepository` runs addon catalog, browse, search, stream, and subtitle
  fetches concurrently with `coroutineScope`/`async`, preserving addon order
  and error aggregation; `fetchMeta` remains sequential fallback. OkHttp disk
  cache deliberately omitted because addon/stream URLs carry private tokens.
- `gradle.properties` enables `org.gradle.parallel=true` and
  `org.gradle.caching=true`.
- Settings screen from Home avatar: preferred subtitle language, auto-play-next
  switch, default playback speed, subtitle appearance (font size/family/color/
  outline/position/bold/italic + preview), addon shortcut, update card, and
  version info (`SettingsOptions` + `SettingsScreen`). Subtitle style and
  default speed flow through `MpvConfig.styleOptions` into mpv options at load;
  oracle fixes add atomic stepper adjustments, ASS override forced, validated
  preference values, selectable semantics, and speed preservation on retry/replay;
  follow-up fixes correct preview position direction and collapse toggle/language
  rows to single accessible focus targets.
- Oracle hardening: re-apply `tls-verify=yes` after custom config; explicit
  Lua/input trust warning + import confirmation dialog; canonical managed-dir
  validation rejecting symlinked `mpv`/`scripts`/`shaders` dirs and store
  traversal; guarded SAF launcher and background IO for editor/import/delete;
  `browse(limit)` consumes deferreds in order and cancels remaining requests
  once limit is reached; forced option failures fail engine init; sheet/SAF
  state restored across recreation; config writes validate both payloads before
  writing; Settings navigation uses `launchSingleTop`.
- Verification: final JVM/connected results in TDD evidence; emulator API 34
  connected tests include custom `mpv.conf` `speed=1.25` with `tls-verify=no`
  attempted override.
- Remaining optimization opportunities: high-frequency `time-pos` state split
  from player controls; avoid duplicate DataStore+Room progress writes; cache
  public-only manifests/catalog responses; Detail/preload artwork prefetch.

## Settings audit (v0.1.7)

- Auto-play-next uses the shared accessible toggle row (single focus target,
  `Role.Switch`); toggles use atomic DataStore edits to avoid rapid-tap loss.
- Bullet controls disable at numeric bounds; editable choices scroll focused
  chips into view for D-pad.
- Language picker is a compact horizontal radio-chip row rather than 13 full
  rows; preview height avoids bottom clipping at `sub-pos=100`.
- Instrumented preference test covers toggles, clamping, normalization and
  persistence; emulator audit verified state after app restart.
- Follow-up audit fixes: dark-gray preview backdrop exposes outline; disabled
  stepper icons use disabled color; selected language chip auto-scrolls into
  view; arbitrary RGB hex preview colors supported; concurrent preference edit
  instrumentation covers toggles and outline/position bounds.

## Runtime performance pass (v0.1.8)

- Throttle player `time-pos` StateFlow emissions to 250ms (seek jumps emit
  immediately) via `TimePosGate`.
- Keep 5s resume persistence but coalesce Room library progress writes to every
  3rd savable periodic tick; pause/back/next/seek/EOF force immediate persistence.
- Seek updates engine position optimistically and persists target immediately;
  non-finite `time-pos` samples ignored; gate/coalescer reset per engine load.
- Remaining candidates: dedicated position flow split, manifest/catalog TTL
  cache, Detail stream/artwork preload, Gradle configuration cache.

## Position flow split and configuration cache (v0.1.9)

- Separate `positionSeconds` StateFlow from `EngineState`; isolate timeline UI
  in `PlayerTimeline` so time ticks only recompose slider/time labels.
- Enable Gradle configuration cache; verified full debug/release build plus
  tests/lint and emulator instrumentation.
- Next candidates: public catalog in-memory TTL cache; Detail stream/artwork
  prefetch.

Oracle hardening: removed stale `EngineState.positionSeconds`; explicit fake
position flow updates; execution-time `validateReleaseSigning` task protects
cached release builds; final 223 JVM tests, connected 7/7, lint 0 errors / 20
warnings.

## Placeholder controls cleanup (v0.1.10)

- Wired Detail ⋮ menu (Share, Copy ID, Open Addon Manager); removed dead
  Download button, Downloads tab placeholder, and disabled Stremio sync row.

## Player auto-rotation (v0.1.11)

- Phone player now uses `FULL_USER` so rotating the device automatically
  switches portrait/landscape when system auto-rotate is enabled while
  respecting the rotation lock; fullscreen forces landscape; TV remains
  unspecified. Verified on CPH1912 API 27 portrait/landscape auto-rotate
  and Android 14 emulator rotate cycle.

## Fonts, Stremio account sync, and additional settings

- More system subtitle fonts with preview + mpv family mapping, plus bundled Itim (OFL) asset copied to `filesDir/mpv/fonts` and `sub-fonts-dir` applied as app-managed (non-fatal warning if rejected).
- Stremio account login/auth-key flow, addon and library sync (local data stays Room/DataStore; password never stored).
- New settings: hardware decoding (`hwdec auto/no`), Stremio account section, clear watch history/progress/resume positions.
- Tests added for account client/sync, remote library import/clear, font mapping, hardware decoding option.
