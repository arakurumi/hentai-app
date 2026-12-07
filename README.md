<h1 align="center">Hentai</h1>

<p align="center"><strong>A native Android client for adult anime streaming, built with Kotlin, Jetpack Compose and Media3.</strong></p>

<p align="center">
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.5.0"></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3"></a>
  <a href="https://developer.android.com/media/media3"><img src="https://img.shields.io/badge/Media3-ExoPlayer-FF6D00" alt="Media3 ExoPlayer"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white" alt="minSdk 26"></a>
  <a href="../../releases"><img src="https://img.shields.io/badge/version-1.0.0-E91E63" alt="version 1.0.0"></a>
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License: GPL v3"></a>
</p>

<p align="center">Hentai is a focused, lightweight streaming client: browse a two-column catalogue, open a title,<br>
watch natively, and pick up where you left off. Three sources ship built in — <strong>Hanime</strong>,<br>
<strong>Hentai TV</strong> (the default) and <strong>HStream</strong> — behind one Material 3 UI with light and dark themes.</p>

<p align="center"><strong>18+ only.</strong> The app is intended for adults and shows adult animated content.<br>
<strong>Not affiliated</strong> with Hanime, Hentai TV, HStream or any studio. The app hosts no media: it reads the<br>
sites' public endpoints and plays their own streams and players. All content and trademarks belong to<br>
their respective owners.</p>

---

## Contents

- [Features](#features)
  - [Screens](#screens)
  - [Player](#player)
  - [Sources](#sources)
  - [Privacy and safety](#privacy-and-safety)
  - [Performance](#performance)
- [Architecture](#architecture)
  - [Source API contracts](#source-api-contracts)
- [Repository structure](#repository-structure)
- [Prerequisites](#prerequisites)
- [Installation](#installation)
- [Configuration](#configuration)
- [Quick Start](#quick-start)
- [Development](#development)
- [Testing](#testing)
- [Building](#building)
- [Usage examples](#usage-examples)
- [Deployment](#deployment)
- [Troubleshooting](#troubleshooting)
- [Contributing](#contributing)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Features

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

### Screens

Five bottom tabs: **Home · Search · Favorites · History · Settings**, plus a detail screen and the
full-screen player.

#### Home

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

#### Search

- Debounced (320 ms) title search with a compact result grid.
- Loading, empty, no-results and error states.
- Hentai TV queries its `/api/search`; Hanime and HStream filter their cached catalogues
  locally.

#### Favorites

- Local-only favourites grid with per-item removal and a confirmed *Clear all*.
- In anonymous mode the **tab stays**, but the grid is replaced by the anonymous-mode notice —
  no saved list, no count, no clear button. Data is hidden, not deleted.

#### History

- Local watch history with a progress overlay and per-item removal.
- Anonymous mode shows the same notice and stops new entries at the repository layer.

#### Detail

- 16:9 backdrop with back and heart overlays, plus quality and duration tags.
- Title, then a meta line of category and view count (each shown only when the source
  reports it), then a full-width **Play** button that becomes **Resume from 12:34** when a saved
  position exists.
- The description when the source provides one, a *Published …* date, and a **More like this**
  horizontal row of related titles.

#### Settings

- **Theme** — System / Dark / Light, applied immediately. The player is always dark.
- **Anonymous mode** — no history writes and Favorites hidden; searches are never persisted.
  Continue watching still shows the history already on the device.
- **App lock** — optional 4-digit PIN or 3×3 pattern. Only a salted PBKDF2 hash is stored; the
  app re-locks whenever it leaves the foreground.
- **Sources** — plugin list generated from the registry (**Hanime**, **Hentai TV**, **HStream**),
  with Hentai TV as the default.
- **About** — app name and version.

### Player

The player is a dedicated full-screen Activity that opens in locked landscape and starts
playing immediately when opened from the detail screen. A single tap shows or hides the
controls; they auto-hide after 3.2 seconds while playback continues. A double tap on the left
or right third of the video seeks 10 seconds back or forward and shows a short side hint.

#### Layout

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
  - **Speed** — 0.5× to 2× (0.5, 0.75, 1, 1.25, 1.5, 2).
  - **Subtitle** — Off or a track (only when the stream exposes text tracks).
- **Lock** — the top-right lock button hides every control. While locked, taps do nothing
  except reveal a small unlock button for 3 seconds. Volume is handled by the device, so the
  player intentionally has no volume slider.

#### Playback

- HLS, DASH and progressive HTTP through Media3 ExoPlayer.
- Playback starts as soon as the screen opens; there is no second play press.
- Resumes from the last saved position; progress is written every 5 seconds and on stop.
- Immersive system bars, keep-screen-on only while playing, audio focus and becoming-noisy
  handling.
- Exponential retry (1 s → 2 s → 4 s, three attempts) before showing a manual retry surface.
- The player is created once, survives rotation and is released with the screen.

#### Embed playback (Hentai TV, Hanime)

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

### Sources

Each backend is a self-contained **source plugin**, selected in **Settings → Sources** and
persisted in DataStore. Settings renders whatever the registry exposes, so no backend is
hard-coded in the UI.

| Source | Catalogue | Playback |
|---|---|---|
| **Hanime** | Public search dump (`/api/v11/search_hvs`): every title with tags, views, likes and dates | The site's watch page in the embed WebView |
| **Hentai TV** (default) | Live JSON endpoints: browse, search, genres and schema.org details | `nhplayer` embed in a locked-down WebView |
| **HStream** | `/v1/hentai-list` API plus SSR listings for Popular/Trending and genres | Native ExoPlayer from the player API; no embed |

#### HStream quality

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

### Privacy and safety

- **18+ gate** — a one-time confirmation stored in DataStore before any content is shown.
- **Local-only library** — Room tables for favourites and history; no account, sync or
  analytics.
- **Anonymous mode** — history writes are blocked in one repository choke point, so neither
  the native player nor the embed host can bypass it. The Home continue-watching shelf and the
  Favorites list are hidden behind the same notice.
- **App lock** — salted PBKDF2 hash only; the code itself is never stored.
- **Transport** — cleartext HTTP is disabled; streams must be HTTPS.
- **Backup** — `allowBackup` is off, so the local library is not copied off the device.
- **Scope** — the app reads the owners' public endpoints and plays through the site's own
  player where required. It does not extract, proxy or replay protected embed stream URLs.

### Performance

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
| `app-debug.apk` (unminified tooling) | 17 MB |

---

## Architecture

MVVM with repositories. ViewModels expose `StateFlow` UI state and repositories return
`Result<T>`, so Retrofit and Room types never reach composables. The graph is deliberately
flat: hand-rolled singletons in `ServiceLocator`, no DI framework, no multi-module build.

```mermaid
graph LR
    A[Compose screens] --> B[ViewModels]
    B --> C[Repositories]
    C --> D[Source plugins]
    C --> E[Room DAOs]
    D --> F[Shared OkHttp]
    C --> G[DataStore]
```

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

`VideoRepository` caches the active `VideoSource` behind a mutex and rebuilds it only when the
plugin id (or, for plugins that need one, the base URL) changes. `HistoryRepository` is the
single choke point where anonymous mode blocks writes, and `ResumePolicy` decides whether a saved
position is resumed or the title restarts.

### Adding a source plugin

1. Add a package under `data/source` that implements `VideoSource` (catalogue, search,
   details, stream resolution).
2. Implement `SourcePlugin` next to it: a stable `id`, a display name, and a `create()` that
   returns the source.
3. Append the plugin to `installedSourcePlugins`.

That is the whole change. `VideoRepository` resolves the persisted id lazily, Settings lists
`SourceRegistry.infos`, and switching sources reloads the Home feed. A plugin can also declare
`requiresBaseUrl` to show the endpoint editor in Settings.

### Source API contracts

#### Hentai TV

The app uses the same JSON endpoints as the website:

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/browse?sort=Most%20Recent\|Most%20Viewed\|Trending&page=&genres=` | paged catalogue |
| GET | `/api/search?q=&limit=40` | title search |
| GET | `/hentai/{slug}` | watch page; schema.org `VideoObject` supplies metadata and `embedUrl` |
| GET | `/browse` (header `RSC: 1`) | SSR genre list for the category chips |

Relative poster paths are expanded to absolute URLs. Playback uses the supplied
`nhplayer.com/v/…` embed.

#### Hanime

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

#### HStream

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

## Repository structure

```
.
├── .github/workflows/
│   ├── build.yml                 tests + debug APK on push and pull requests
│   └── release.yml               signed release on v* tags
├── app/
│   ├── build.gradle.kts          SDK levels, signing config, R8, dependencies
│   ├── proguard-rules.pro        keep rules for serialization, Retrofit and Room
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── baseline-prof.txt  baseline profile compiled into the release APK
│       │   ├── java/com/kurumi/hentai/   source tree (see Architecture above)
│       │   └── res/               English strings, themes, launcher and brand assets
│       └── test/java/com/kurumi/hentai/  56 JVM tests
├── gradle/
│   ├── libs.versions.toml        the single version catalog
│   └── wrapper/                  Gradle 9.9.3 wrapper (jar + properties)
├── build.gradle.kts              root build: plugin aliases applied `false`
├── settings.gradle.kts           repositories and the `:app` module
├── gradle.properties             Gradle/Kotlin flags, heap size, configuration cache
├── gradlew / gradlew.bat
├── local.properties              SDK path (git-ignored)
├── keystore.properties           optional release signing (git-ignored)
├── LICENSE.md
└── README.md
```

There are no Compose UI/instrumented tests, no custom lint, detekt, ktlint or spotless
configuration, and no Gradle convention plugins: the module's build script states everything.

---

## Prerequisites

| Requirement | Version | Notes |
|---|---|---|
| JDK | **25** | `compileOptions` and the Kotlin `jvmTarget` are both 25 |
| Android SDK platform | **37.2** | `compileSdk = 37`, `compileSdkMinor = 2` |
| Android build-tools | **37.0.0** | used by CI and by `apksigner` |
| Gradle | **9.9.3** | supplied by the checked-in wrapper — no local install needed |
| Device / emulator | **Android 8.0 (API 26)** | `minSdk = 26`, `targetSdk = 37` |

Everything else (AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.14, Compose BOM, Media3, Room, Retrofit,
OkHttp, Coil) is resolved from `gradle/libs.versions.toml`; there is no other toolchain to
install.

---

## Installation

### From a release

Signed APKs are attached to [Releases](../../releases/latest):

```bash
adb install -r hentai-v1.0.0.apk
```

The app requires **Android 8.0 (API 26)** or newer. The application id is `com.kurumi.hentai`;
a build signed with a different key — including early development builds — is treated as a
separate app and must be uninstalled first, which clears local favourites and history.

### From source

Point Gradle at the Android SDK with `ANDROID_HOME` or a `local.properties` file in the
project root:

```properties
sdk.dir=/path/to/android-sdk
```

```bash
./gradlew :app:assembleDebug                                  # debug build
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `gradlew.bat` instead of `./gradlew`. `local.properties` is git-ignored, and
`./gradlew :app:installDebug` builds and installs in one step on a connected device. Debug
builds use the application id `com.kurumi.hentai.debug`, so they install alongside a release
build and keep their own favourites and history.

The release variant is minified and shrunk:

```bash
./gradlew :app:assembleRelease
```

It is written to `app/build/outputs/apk/release/app-release.apk`. Without
`keystore.properties` (see [Configuration](#configuration)) that APK is **unsigned** and Android
will not install it.

---

## Configuration

### App settings

All settings live in one Preferences DataStore (`hentai_prefs`, app-private, not backed up).

| Key | Type | Default | Purpose |
|---|---|---|---|
| `age_verified` | boolean | unset | one-time 18+ gate |
| `theme_mode` | string | `SYSTEM` | `SYSTEM` / `LIGHT` / `DARK`; the player is always dark |
| `incognito` | boolean | `false` | anonymous mode: no history writes, Favorites hidden |
| `source_id` | string | `hentai.tv` | selected source plugin |
| `api_base_url` | string | empty | endpoint for plugins that declare `requiresBaseUrl` |
| `app_lock_type` / `app_lock_salt` / `app_lock_hash` | string | empty | PBKDF2 lock credential |
| `source_mode` | string | — | legacy key; `SITE`, `DEMO`, `API` migrate to `hentai.tv` |

Sources are read through `SourceRegistry`, so the persisted id falls back to the default plugin
if it is unknown. Switching sources reloads the Home feed; Settings also lets you enter an API
base URL for plugins that need one.

### Release signing

Release builds pick up signing from an optional, git-ignored `keystore.properties` in the project
root:

```properties
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Without that file, `assembleRelease` produces an unsigned APK. Keep the keystore and passwords
out of the repository; every update to an installed copy must be signed with the same key. CI uses
repository secrets instead — see [Deployment](#deployment).

---

## Quick Start

1. **Install and open** the app. The first screen is the one-time 18+ gate; confirming stores
   the flag and shows the app shell.
2. **Home** loads the default source's catalogue — Hentai TV unless you changed it.
3. **Pick a title** on Home, Search, Favourites or History to open the detail screen with its
   description, category, view count, play/resume button and *More like this* row.
4. **Press play.** HStream titles open the native player; Hentai TV and Hanime titles open the
   site's player in the locked-down WebView.
5. **Resume later** from *Continue watching* on Home or from **History**; progress is saved on
   the device.
6. **Switch catalogues** in **Settings → Sources** if a source is slow or unreachable.

The UI is English only — the module ships a single `en` resource locale.

---

## Development

### Setup

1. Install **JDK 25** and an Android SDK containing platform **37.2** and build-tools **37.0.0**.
2. Open the project root in Android Studio (or IntelliJ with the Android plugin) and set
   **Gradle JDK** to 25.
3. Let Gradle sync. The wrapper downloads Gradle 9.9.3; the version catalog supplies every
   dependency.
4. Run the `app` configuration on a device or emulator with API 26 or newer.

`gradle.properties` enables the configuration cache, parallel builds and build caching, with a
3 GB heap — no extra flags are needed.

### Common commands

| Command | Purpose |
|---|---|
| `./gradlew :app:assembleDebug` | debug APK |
| `./gradlew :app:installDebug` | build and install on the connected device |
| `./gradlew :app:assembleRelease` | minified, shrunk, signed release (when configured) |
| `./gradlew :app:testDebugUnitTest` | all 56 JVM tests |
| `./gradlew :app:testDebugUnitTest --tests "*VideoRepositoryTest"` | one suite |
| `./gradlew :app:lint` | Android Lint with AGP's default rules |

The repository has no formatter, ktlint or detekt configuration, so match the surrounding style:
Kotlin official code style, 4-space indents, trailing commas in multi-line argument lists, and
one type per file in `domain/model`. To add a backend, follow
[Adding a source plugin](#adding-a-source-plugin).

### Variants

| Variant | Application id | Minified | Notes |
|---|---|---|---|
| `debug` | `com.kurumi.hentai.debug` | no | version name suffixed `-debug`, BASIC HTTP logging |
| `release` | `com.kurumi.hentai` | R8 + `shrinkResources` | signed only when `keystore.properties` exists |

Because the debug build has a different application id, it installs next to a release build and
keeps its own favourites and history.

---

## Testing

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

The suites use JUnit 4 with `kotlinx-coroutines-test` and stub OkHttp calls, so they need no
device and touch no network.

---

## Building

```bash
./gradlew :app:assembleDebug      # debug build
./gradlew :app:testDebugUnitTest  # 56 JVM tests
./gradlew :app:assembleRelease    # minified, shrunk, signed release
```

| Output | Path |
|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK | `app/build/outputs/apk/release/app-release.apk` |

The release build also runs the `lintVitalRelease` check, so a fatal lint issue fails it.

---

## Usage examples

**Watch a title.** Home → tap a card → detail → **Play**. HStream plays in the native player;
Hentai TV and Hanime open the site's player in the app's WebView.

**Resume.** Opening a title with a saved position shows **Resume from 12:34**. Positions under
3 seconds are ignored, and a title within 8 seconds of the end starts from the beginning.

**Seek and tune playback.** Single tap shows the controls (they hide after 3.2 s). Double tap the
left or right third to jump ±10 s. The gear offers quality, speed (0.5×–2×) and subtitles.

**Search as you type.** The Search tab queries after a 320 ms pause; Hentai TV searches its API,
while Hanime and HStream filter their cached catalogues locally.

**Keep something.** Tap the heart on the detail screen; the title appears in **Favorites** and
stays on the device only.

**Pick up later.** **History** lists what you watched with a progress bar; **Continue watching**
on Home shows unfinished titles.

**Go quiet.** **Settings → Anonymous mode** stops history writes and hides Favorites without
deleting anything. **Settings → App lock** adds a PIN or pattern and re-locks when the app leaves
the foreground.

**Change catalogue.** **Settings → Sources** switches between Hanime, Hentai TV and HStream; the
Home feed reloads, and the choice is remembered.

**Install an update.** `adb install -r hentai-v1.0.1.apk` — updates must be signed with the same
key as the installed copy.

---

## Deployment

Both workflows live in `.github/workflows` and run on GitHub-hosted Ubuntu runners with JDK 25,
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

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `SDK location not found` | add `sdk.dir=…` to `local.properties` or export `ANDROID_HOME` |
| `Unsupported class file major version` | Gradle is running on a JDK newer or older than 25; set **Gradle JDK** to 17 |
| `Failed to find target with hash string 'android-37.2'` | install it with `sdkmanager "platforms;android-37.2" "build-tools;37.0.0"` |
| `assembleRelease` yields an APK Android refuses to install | it is unsigned — add `keystore.properties` (see [Configuration](#configuration)) |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | an installed copy was signed with a different key; uninstall it first. This clears local favourites and history |
| Home is empty or shows an error | the source's site is unreachable or changed shape; retry, or pick another catalogue in **Settings → Sources** |
| `… needs a base URL` message | the selected plugin declares `requiresBaseUrl`; enter its endpoint in **Settings → Sources** |
| Playback starts, then stalls on HStream | the pick exceeded the device's decoder; choose 1080p or 720p in the Quality menu |
| Embed player stays black | the device's WebView cannot render the video track; use the browser button to open the same URL in Chrome |
| `Player failed to load` | three automatic retries already ran; tap retry, or switch sources |

---

## Contributing

Bug reports and pull requests are welcome. Before opening one:

1. Run `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug`; both are what CI
   runs.
2. Match the surrounding style — the repository has no formatter or detekt/ktlint setup, so keep
   the existing conventions.
3. Add or update tests when the change touches parsing, policies or repositories; the suites are
   plain JVM tests with stub HTTP calls.
4. Never commit `local.properties`, `keystore.properties`, a keystore or captured credentials.
5. Describe what changed and why, and mention any behaviour that needs a device pass.

If a source site changes its endpoints, the fix belongs in that plugin's package
(parsing and DTOs) plus its suite, not in the UI.

---

## Disclaimer

This project is a third-party client provided for educational and personal use. It is not
affiliated with, endorsed by, or supported by any streaming site or rights holder. It hosts no
content and bypasses no paywall: where a site requires its own player, the app opens that player
unmodified. You are responsible for complying with the laws and terms of service that apply where
you live. If you are a rights holder and want a source removed, open an issue.

---

## License

Released under the [GNU General Public License v3.0](LICENSE.md). Copyright © 2026 Kurumi.

You may run, study, share and modify the software. If you distribute the program or a modified
version, you must make the complete corresponding source available under the same license and keep
the copyright and license notices intact. There is no warranty for this free software.

The license covers this source code only. It does not grant any rights to the content, streams,
players, trademarks or other material owned by the streaming sites or rights holders.
