# Hentai

**A native Android client for adult anime streaming, built with Kotlin, Jetpack Compose and Media3.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Media3](https://img.shields.io/badge/Media3-ExoPlayer-FF6D00)](https://developer.android.com/media/media3)
[![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Version](https://img.shields.io/badge/version-1.0.0-E91E63)](../../releases)

Hentai is a focused, lightweight streaming client: browse a two-column catalogue, open a title,
watch natively, and pick up where you left off. Three sources ship built in — **Hanime**,
**Hentai TV** (the default) and **HStream** — behind one Material 3 UI with light and dark themes.

> **18+ only.** The app is intended for adults and shows adult animated content.
>
> **Not affiliated** with Hanime, Hentai TV, HStream or any studio. The app hosts no media: it
> reads the sites' public endpoints and plays their own streams/players. All content and
> trademarks belong to their respective owners.

---

## Contents

- [Download](#download)
- [Highlights](#highlights)
- [Screens](#screens)
- [Player](#player)
- [Sources](#sources)
- [Privacy and safety](#privacy-and-safety)
- [Performance](#performance)
- [Build from source](#build-from-source)
- [Architecture](#architecture)
- [Source API contracts](#source-api-contracts)
- [Tests](#tests)
- [Continuous integration](#continuous-integration)
- [Project status](#project-status)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Download

Signed APKs are attached to [Releases](../../releases/latest).

```bash
adb install -r hentai-v1.0.0.apk
```

Or copy the APK to the device and allow installs from that source. The app requires **Android 8.0
(API 26)** or newer.

The application id is `com.kurumi.hentai`. A build signed with a different key — including early
development builds — is treated as a separate app and must be uninstalled first; uninstalling
clears local favourites and history.

## Highlights

- **Native, adaptive player** — Media3 ExoPlayer with HLS, DASH and progressive MP4, a custom
  YouTube-style control layer, tap-to-seek and a lock screen.
- **Up to 2160p on HStream** — 720p H.264 plus 1080p/2160p AV1 DASH renditions, chosen
  automatically from the device's decoder capabilities.
- **Three catalogues** — live JSON APIs plus hanime.tv's own search dump, not a web wrapper:
  search, genres, pagination and details are all parsed natively.
- **Quiet by design** — no account, no tracking, no analytics. Favourites and history live only
  on the device.
- **Privacy controls** — anonymous mode, a PIN/pattern app lock and a one-time 18+ gate.
- **Small release** — around **2.9 MB**, R8-minified, resource-shrunk and signed v2 + v3.

---

## Screens

Five bottom tabs: **Home · Search · Favorites · History · Settings**.

### Home

- Branded header with the app logo and the **Hentai** wordmark.
- **Hero carousel** of the five latest titles, with centred content, paging dots and gentle
  auto-advance. The active slide tints a full-page ambient gradient that fades between slides.
- Centred browse tabs — **Latest · Popular · Trending · Genre** — where *Genre* opens an
  alphabetical dropdown that stays selected until a feed tab is tapped.
- **Continue watching** shelf fed by local history.
- Responsive two-column grid of 16:9 cards with thumbnail, title, category, quality and
  duration (duration appears only when the source reports one).
- Skeleton placeholders that mirror the real hero, tabs and cards while the catalogue loads.
- Incremental pagination from the source's own page metadata.

### Search

- Debounced (320 ms) title search with a compact result grid.
- Loading, empty, no-results and error states.
- Hentai TV queries its `/api/search`; Hanime and HStream filter their cached catalogues
  locally.

### Favorites

- Local-only favourites grid with per-item removal and a confirmed *Clear all*.
- In anonymous mode the **tab stays**, but the grid is replaced by the anonymous-mode notice —
  no saved list, no count, no clear button. Data is hidden, not deleted.

### History

- Local watch history with a progress overlay and per-item removal.
- Anonymous mode shows the same notice and stops new entries at the repository layer.

### Settings

- **Theme** — System / Dark / Light, applied immediately. The player is always dark.
- **Anonymous mode** — no history writes and Favorites hidden; searches are never persisted.
  Continue watching still shows the history already on the device.
- **App lock** — optional 4-digit PIN or 3×3 pattern. Only a salted PBKDF2 hash is stored; the
  app re-locks whenever it leaves the foreground.
- **Sources** — plugin list generated from the registry in alphabetical order (**Hanime**,
  **Hentai TV**, **HStream**), with Hentai TV as the default.
- **About** — app name and version.

---

## Player

The player is a dedicated full-screen Activity that opens in locked landscape and starts
playing immediately when opened from the detail screen. A single tap shows or hides the
controls; they auto-hide after 3.2 seconds while playback continues. A double tap on the left
or right third of the video seeks 10 seconds back or forward and shows a short side hint.

### Layout

- **Top bar** — back, title, and a lock button at the right.
- **Centre** — spaced rewind 10 s, play/pause and forward 10 s controls. The seek controls show
  the step size (`10`) inside their circular arrows; play/pause is a borderless white glyph.
- **Double tap** — the left third seeks back 10 s, the right third seeks forward 10 s; the
  middle does nothing. Seeking is disabled while the player is locked.
- **Bottom** — a full-width seek bar, then `current / total` at the left and fullscreen followed
  by the settings gear at the right, aligned to the ends of the bar.
- **Seek bar** — tap anywhere to jump straight to that position; drag to scrub with a live time
  preview and a buffered range underneath. Releasing commits the seek.
- **Settings menu** — compact rows showing the current value:
  - **Quality** — Auto or a specific rendition.
  - **Speed** — 0.5× to 2×.
  - **Subtitle** — Off or a track (only when the stream exposes text tracks).
- **Lock** — the top-right lock button hides every control. While locked, taps do nothing
  except reveal a small unlock button for 3 seconds. Volume is handled by the device, so the
  player intentionally has no volume slider.

### Playback

- HLS, DASH and progressive HTTP through Media3 ExoPlayer.
- Playback starts as soon as the screen opens; there is no second play press.
- Resumes from the last saved position; progress is written every 5 seconds and on stop.
- Immersive system bars, keep-screen-on only while playing, audio focus and becoming-noisy
  handling.
- Exponential retry (1 s → 2 s → 4 s, three attempts) before showing a manual retry surface.
- The player is created once, survives rotation and is released with the screen.

### Embed playback (Hentai TV, Hanime)

Neither site exposes a bare stream URL the app may use, so playback stays on their own players in
locked-down WebViews:

- JavaScript and DOM storage only — no file access, no JS bridge, no popups, and main-frame
  navigation restricted to the player/site hosts.
- Full-bleed video with a few floating controls (back, open in browser, orientation) that fade
  while playing.
- Ads are blocked at the network layer: known ad hosts, including the player's VAST pre-roll,
  are answered with a valid **empty VAST** document, so JW Player skips the break and starts the
  main video. Player and media hosts are never touched.
- hanime's pre-roll runs on Google IMA; its SDK, measurement pings and banner hosts
  (`imasdk.googleapis.com`, `2mdn.net`, `adtrafficquality.google`, `velvetloom.net`,
  `swipey.ai`) are on the same list, so the player takes its own "ad failed" path and starts the
  content instead of a commercial.
- The WebView sends a standard Chrome mobile User-Agent because the player rejects
  WebView-marked agents.
- A browser button hands the exact embed URL to Chrome for devices whose WebView cannot render
  the video track.
- hanime.tv has no embed endpoint, so its watch page is pinned over the whole viewport
  (`#HTVPlayerContainer` set to `position: fixed; inset: 0`), with the site header, footer,
  banner slots and pre-roll overlay hidden; the poster button is pressed automatically.

App-level quality, subtitle and resume controls are unavailable inside the embed — that is the
trade-off of the site's protected player.

---

## Sources

Each backend is a self-contained **source plugin**, selected in **Settings → Sources** and
persisted in DataStore. Settings renders whatever the registry exposes, so no backend is
hard-coded in the UI.

| Source | Catalogue | Playback |
|---|---|---|
| **Hanime** | Public search dump (`/api/v11/search_hvs`): every title with tags, views, likes and dates | The site's watch page in the embed WebView |
| **Hentai TV** (default) | Live JSON endpoints: browse, search, genres and schema.org details | `nhplayer` embed in a locked-down WebView |
| **HStream** | `/v1/hentai-list` API plus SSR listings for Popular/Trending and genres | Native ExoPlayer from the player API; no embed |

### HStream quality

HStream stores each rendition as a separate manifest rather than one adaptive stream:

| Label | Source | Codec |
|---|---|---|
| `2160p48` | `2160i/manifest.mpd` | AV1 DASH, interpolated 48 fps |
| `2160p` | `2160/manifest.mpd` | AV1 DASH |
| `1080p48` | `1080i/manifest.mpd` | AV1 DASH, interpolated 48 fps |
| `1080p` | `1080/manifest.mpd` | AV1 DASH |
| `720p` | `x264.720p.mp4` | H.264 progressive |

The 48 fps variants appear only when the episode has them. The app checks
`MediaCodecList` for a `video/av01` decoder, exactly like the website does before offering
1080p/2160p. The highest supported rendition is the default; choosing another quality reloads
that rendition at the current position, so expect a short buffer.

---

## Privacy and safety

- **18+ gate** — a one-time confirmation stored in DataStore before any content is shown.
- **Local-only library** — Room tables for favourites and history; no account, sync or
  analytics.
- **Anonymous mode** — history writes are blocked in one repository choke point, so neither
  the native player nor the embed host can bypass it. The Home continue-watching shelf and the
  Favorites list are hidden behind the same notice.
- **App lock** — salted PBKDF2 hash only; the code itself is never stored.
- **Transport** — cleartext HTTP is disabled; streams must be HTTPS.
- **Scope** — the app reads the owners' public endpoints and plays through the site's own
  player where required. It does not extract, proxy or replay protected embed stream URLs.

---

## Performance

- One shared OkHttp client and connection pool for API, images and video (10 s dial, 20 s
  read/write, no `callTimeout` so long-lived streams are not aborted).
- Coil decodes thumbnails at view size with a 15% memory cache and a 64 MB disk cache.
- `LazyVerticalGrid` with stable keys and fixed columns — no nested vertical lists.
- Position and buffered state are separate flows from player UI state, keeping recomposition
  narrow.
- Hentai TV rows are cached per video (LRU 256) and genres for 15 minutes; Hanime downloads its
  catalogue once and reuses it for 10 minutes, so Home, Search and the genre chips share a
  single request.
- The embed WebView is created only when needed and destroyed with the screen; it adds no
  libraries to the APK.
- No download or preloading layer: playback streams on demand, keeping RAM, disk and data use
  minimal.
- R8 full mode plus resource shrinking, only the used vector icons, and no custom fonts. A
  baseline profile is compiled into the release APK with `profileinstaller`.

| Build | Size |
|---|---|
| `app-release.apk` (R8 + shrinkResources, signed v2 + v3) | **2.9 MB** |
| `app-debug.apk` | 17 MB (unminified tooling) |

---

## Build from source

Requirements: **JDK 17** and an Android SDK with **platform 37.2** and **build-tools 37.0.0**.
Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties` file:

```properties
sdk.dir=/path/to/android-sdk
```

```bash
./gradlew :app:assembleDebug      # debug build
./gradlew :app:testDebugUnitTest  # 56 JVM tests
./gradlew :app:assembleRelease    # minified, shrunk, signed release
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

### Local release signing

Release builds pick up signing from an optional, git-ignored `keystore.properties` in the
project root:

```properties
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Without that file, `assembleRelease` produces an **unsigned** APK that Android will not install.
Keep the keystore and passwords out of the repository; every update to an installed copy must be
signed with the same key. CI uses repository secrets instead — see
[Continuous integration](#continuous-integration).

---

## Architecture

MVVM with repositories. ViewModels expose `StateFlow` UI state and repositories return
`Result<T>`, so Retrofit and Room types never reach composables. The graph is deliberately
flat: hand-rolled singletons in `ServiceLocator`, no DI framework, no multi-module build.

```
app/src/main/java/com/kurumi/hentai/
├── MainActivity.kt                age gate -> app shell
├── HentaiApplication.kt           Coil pipeline, container init
├── core/
│   ├── di/ServiceLocator.kt       lazy singletons, source registry
│   ├── network/NetworkModule.kt   shared OkHttp client
│   ├── preferences/               DataStore (age gate, theme, incognito, lock, source)
│   └── util/                      formatting, durations, error mapping
├── domain/model/                  Video, VideoVariant, StreamingType, Category, Page,
│                                  Feed, HistoryItem — one type per file
├── data/
│   ├── local/                     Room database, entities and DAOs
│   ├── repository/                VideoRepository, FavoritesRepository, HistoryRepository
│   └── source/
│       ├── VideoSource.kt         contract every backend implements
│       ├── SourcePlugin.kt        plugin contract, ids, options, SourceInfo
│       ├── SourceRegistry.kt      installed plugins, fallback resolution
│       ├── SourcePlugins.kt       the single registration point
│       ├── ContentPolicy.kt       content-tag policy hook
│       ├── hentaitv/              HentaiTvSource, plugin, DTOs, parsing
│       ├── hanime/                HanimeSource, plugin, DTOs, parsing
│       ├── hstream/               HStreamSource, plugin, DTOs, parsing
│       └── (add your backend as a new package)
└── ui/
    ├── agegate/ home/ search/ favorites/ history/ detail/ settings/
    ├── components/                VideoCard, IncognitoBanner, chips, state panes, skeletons
    ├── icons/ theme/ navigation/
    ├── lock/                      lock state, gate, setup, keypads
    ├── player/                    PlayerActivity, PlayerScreen, PlayerControls,
    │                              PlayerSettingsMenu, PlayerViewModel, EmbedPlayerController,
    │                              AdBlocker, ResumePolicy, RetryPolicy, TrackLabels
    └── HentaiApp.kt               nav host + compact bottom bar
```

### Adding a source plugin

1. Add a package under `data/source` that implements `VideoSource` (catalogue, search,
   details, stream resolution).
2. Implement `SourcePlugin` next to it: a stable `id`, a display name, and a `create()` that
   returns the source.
3. Append the plugin to `installedSourcePlugins`.

That is the whole change. `VideoRepository` resolves the persisted id lazily, Settings lists
`SourceRegistry.infos`, and switching sources reloads the Home feed. A plugin can also declare
`requiresBaseUrl` to show the endpoint editor in Settings.

---

## Source API contracts

### Hentai TV

The app uses the same JSON endpoints as the website:

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/browse?sort=Most%20Recent\|Most%20Viewed\|Trending&page=&genres=` | paged catalogue |
| GET | `/api/search?q=&limit=40` | title search |
| GET | `/hentai/{slug}` | watch page; schema.org `VideoObject` supplies metadata and `embedUrl` |
| GET | `/browse` (header `RSC: 1`) | SSR genre list for the category chips |

Relative poster paths are expanded to absolute URLs. Playback uses the supplied
`nhplayer.com/v/…` embed.

### Hanime

| Method | Path | Purpose |
|---|---|---|
| GET | `guest.freeanimehentai.net/api/v11/search_hvs` | whole catalogue dump: slug, title, alternate titles, HTML description, tags, views, likes, cover and release date |
| — | `hanime.tv/videos/hentai/{slug}` | watch page opened in the embed player |

The dump is the same JSON the site's own search loads; feeds (Latest by upload date, Popular by
views, Trending by likes), search and the genre chips are computed locally from it and cached
for 10 minutes. Live stream URLs come from `POST /api/v11/handshake`, which requires an
AES-encrypted token **and** a signature produced by the site's WASM signer, so the app
deliberately does not resolve direct streams — playback stays in the site's player where that
handshake already runs.

### HStream

| Method | Path | Purpose |
|---|---|---|
| GET | `/v1/hentai-list` | full catalogue with episode slugs |
| GET | `/search?view=poster&order=view-count&page=N` | Popular |
| GET | `/search?view=poster&order=recently-released&page=N` | Trending |
| GET | `/search` | genre chips and filtered listings |
| GET | `/{slug}` | episode page: JSON-LD metadata, CSRF token, session cookie |
| POST | `/player/api` | form `episode_id`; returns stream path, domains and subtitle data |

`POST /player/api` needs the `_token` from the episode page and the matching session cookie.
The response points at a storage path on one of several stream domains; the app builds the
720p MP4 and AV1 DASH URLs from it.

---

## Tests

`./gradlew :app:testDebugUnitTest` — **56 JVM tests**, all passing.

| Suite | Coverage |
|---|---|
| `AgeGateMappingTest` | absent flag maps to the age gate, never the loading state |
| `AppLockHasherTest` | salted PBKDF2 hashing and verification |
| `SiteParsingTest` | catalogue rows, durations, RSC genres, JSON-LD |
| `HentaiTvSourceTest` | browse/search/watch queries and response mapping |
| `HanimeSourceTest` | catalogue dump parsing, feed ordering, search, genres |
| `HStreamSourceTest` | catalogue, search, player API, genres, AV1 variant list |
| `ResumePolicyTest` | resume thresholds, finished videos, unknown duration |
| `TrackLabelsTest` | quality labels and track de-duplication |
| `RetryPolicyTest` | attempt count and capped exponential backoff |
| `VideoRepositoryTest` | source resolution, fallback, failure wrapping, caching |
| `HistoryRepositoryTest` | progress writes, sub-second guard, clear, incognito |
| `SearchViewModelTest` | debounce, reset and result mapping |

---

## Continuous integration

Both workflows live in `.github/workflows` and run on GitHub-hosted Ubuntu runners with JDK 17,
plus `platforms;android-37.2` and `build-tools;37.0.0` installed through `sdkmanager`.

| Workflow | Trigger | What it does |
|---|---|---|
| [`build.yml`](../../actions/workflows/build.yml) | push to `main`/`master`, pull requests, manual | runs the unit tests, builds the debug APK, uploads it as an artifact (14 days) |
| [`release.yml`](../../actions/workflows/release.yml) | push of a `v*` tag | runs the unit tests, builds the signed release APK, verifies its signature, publishes a GitHub Release with the APK and its SHA-256 |

### Release secrets

`release.yml` signs with the same keystore Android requires for updates. Add these **repository
secrets** (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | key alias |
| `KEY_PASSWORD` | key password |

The workflow writes a throwaway `keystore.properties` that points at the decoded keystore, so the
key never lands in the repository or the build output.

### Publishing a release

1. Bump `versionName` / `versionCode` in `app/build.gradle.kts`.
2. Commit, then tag and push:

   ```bash
   git tag -a v1.0.0 -m "Hentai 1.0.0"
   git push origin v1.0.0
   ```

3. `release.yml` publishes `hentai-v1.0.0.apk` and `hentai-v1.0.0.apk.sha256` on the tag.

---

## Project status

`1.0.0` is the first public build.

- **Verified** — debug and release builds (R8 full mode, `lintVitalRelease`), all 56 unit tests,
  APK alignment and signature (v2 + v3), and the live Hentai TV, Hanime and HStream endpoints.
- **Needs a device pass** — player gestures, lock/unlock, AV1 1080p/2160p switching, hero
  centring, the anonymous-mode Favorites screen, and hanime.tv playback inside the embed WebView.
  If a device reports AV1 but fails to play 2160p, pick 1080p or 720p from the Quality menu.

---

## Disclaimer

This project is a third-party client provided for educational and personal use. It is not
affiliated with, endorsed by, or supported by any streaming site or rights holder. It hosts no
content and bypasses no paywall: where a site requires its own player, the app opens that player
unmodified. You are responsible for complying with the laws and terms of service that apply where
you live. If you are a rights holder and want a source removed, open an issue.

---

## License

No license has been declared for this repository. The source is published for reference; all
rights are reserved by the author.
