# Architecture and decisions

## Layers (Clean Architecture + MVVM)

```
ui (Compose screens, ViewModels; StateFlow)
  │  uses
domain (models, use cases, repository interfaces, FormatOptionsBuilder; no Android dependencies)
  ▲  implemented by
data (Room, DataStore, MediaStore storage, repository implementations)
downloader (MediaEngine → YtDlpEngine, FfmpegRuntime, DownloadManager)
service (foreground service, notifications)
```

Hilt wires everything together (`di/AppModule.kt` and `di/BindingsModule.kt`). Coroutines and Flow are used throughout, with blocking work on `@IoDispatcher`.

## Engine: why youtubedl-android

yt-dlp is the only practical engine that covers YouTube, Instagram, TikTok, X and 1,800+ other sites, and it is updated every few days as sites change. Re-implementing extractors in Kotlin would break within weeks.
[youtubedl-android](https://github.com/JunkFood02/youtubedl-android) 0.18.1 packages a Python 3.12 runtime, the yt-dlp zipapp, QuickJS (needed for YouTube's JS challenges) and a Termux FFmpeg 7.1.1 as native libraries. It is used by Seal and other established apps.

Consequences:

* **GPL-3.0** for the whole app.
* `jniLibs.useLegacyPackaging = true`: the binaries must be extracted to `nativeLibraryDir` so they can be executed.
* About 50 MB per ABI, so APKs are split per ABI and Play serves the right split from the AAB.
* yt-dlp self-updates from GitHub (stable channel, at most once a day, never during downloads). This matters for policy; see DISTRIBUTION.md.

Only these wrapper APIs are used: `YoutubeDL.init`, `FFmpeg.init`, `execute(request, processId, callback)`, `destroyProcessById` and `updateYoutubeDL`. Everything else (flag building, progress, errors) is the app's own pure Kotlin code with unit tests, so swapping the wrapper later would be contained.

### 16 KB pages (Android 15+)

The FFmpeg in youtubedl-android 0.18.1 links five libwebp libraries built with 4 KB ELF alignment. On 16 KB-page devices (the Pixel 7 API 37 image, and new hardware) the dynamic linker refuses to load them. FFmpeg then cannot start, so merging and MP3 conversion fail. yt-dlp only reports "ffmpeg not found" and quietly downloads a worse single-file format.

Fix: `tools/build-libwebp-16k.sh` rebuilds libwebp 1.6.0 with the NDK and `-z max-page-size=16384` (and deliberately *not* `-z common-page-size=16384`, which pads GNU_RELRO into an unmapped gap so that the Android 11 linker fails with "can't enable GNU RELRO protection … Out of memory"), keeping the same sonames. The script's output is committed as `jniLibs/<abi>/libyk_*.so`. `FfmpegRuntime.applyLibraryOverrides()` copies these over the extracted originals after every `FFmpeg.init()`, comparing file contents rather than sizes. Every symbol FFmpeg imports from libwebp was checked against the new builds. `FfmpegRuntime` also sets `LD_LIBRARY_PATH` to include the Python package's `libc++_shared.so`, which FFmpeg's librubberband needs.

## Info, then download

1. `GetMediaInfoUseCase` runs `yt-dlp --dump-single-json` with `--no-playlist --playlist-items 1`. The JSON is parsed by `YtDlpInfoParser` (storyboards are dropped and the first entry of a multi-item post is used) and cached under `cacheDir/info`.
2. `FormatOptionsBuilder` turns the real format list into choices. It keeps only heights that exist, labels each by its short side, estimates size and offers MP3 bitrates that make sense for the source. Its preference order matches the selector in `YtDlpCommandBuilder.videoSelector`, so the label shown is what gets downloaded.
3. The download reuses the cached JSON with `--load-info-json` if it is under 30 minutes old. Otherwise it extracts again.
4. Output goes to a private work dir (`noBackupFilesDir/work/<id>`). yt-dlp writes the final path to `.yoinks-result` via `--print-to-file after_move:filepath`.
5. `MediaStoreStorage` publishes the file to `Download/` through `MediaStore.Downloads` with `IS_PENDING` (API 29+), or to the legacy public Download directory with permission (API 26–28). Name collisions are resolved without overwriting existing files. The work dir is then deleted.

### Honest progress

A `--progress-template` line (`YOINKS|status|downloaded|total|estimate|speed|eta|frag|frags`) is parsed by `YtDlpOutputParser`. `ProgressTracker` combines the video and audio parts into one figure and reports "part 1 of 2". When the size is unknown, the UI shows an indeterminate bar with the bytes downloaded. Post-processing steps (`[Merger]`, `[ExtractAudio]`, `[EmbedThumbnail]` and others) become named stages. No percentage is ever invented.

### Errors

`YtDlpErrorClassifier` maps the last `ERROR:` line to an `ErrorType` (unsupported, unavailable, private, login required, DRM, geo/IP block, live, network, rate-limit or anti-bot wall, extraction failed, format unavailable, FFmpeg, storage). It uses ordered regex rules that have unit tests, including messages seen on real devices. The UI shows a plain-language message and offers a "Details" button with the redacted yt-dlp text.

## Download manager

* **Room is the source of truth** (`downloads` table): queue order, status, preset, file URI, error and retry counters. Live progress is kept in memory as a `StateFlow` and written to Room every 2 s.
* **States:** `QUEUED → RUNNING → PROCESSING → COMPLETED`, plus `PAUSED`, `WAITING_FOR_NETWORK`, `FAILED` and `CANCELLED`.
* **Pause** stops the process tree and keeps the partial files, so resume continues from them with `--continue`. **Cancel** stops it and deletes the work dir.
* `ProcessReaper` kills any leftover Python or FFmpeg children by matching the work-dir path in `/proc/*/cmdline`. Killing only the Python parent would let FFmpeg keep writing.
* **Network:** a network failure moves the task to `WAITING_FOR_NETWORK`. When connectivity returns (ConnectivityManager callback, plus a 5 s poll as a fallback) the task is requeued. There are at most 3 automatic retries, and a task offline for more than 15 minutes is marked as failed.
* **Restarts:** on start, tasks left `RUNNING` or `PROCESSING` become `PAUSED` with the reason "interrupted"; the user resumes them.
* **Storage check:** a download needs free space of at least estimate × 2.1 + 50 MB, because the parts, the merged file and the copy in Downloads exist together at the peak.
* **Foreground service** (`dataSync`): runs while any task is active, shows combined progress and stops itself when the queue is empty. Android 15+ `onTimeout` pauses everything cleanly.

## UI and design system

The UI follows the UniDown references in `docs/design`: dark glassmorphism on a navy background,
with purple/violet gradients for primary actions.

* **Tokens.** `ui/theme/Color.kt` holds the brand palette and `UniDownColors` (glass fills,
  borders, glows, gradients), read through `UniDownTheme.colors`. `Theme.kt` maps the same palette
  onto Material 3 for the stock components. Dark is the default. Light is a full second token set.
  Dynamic color (Android 12+, off by default) only re-tints Material accents; backgrounds and
  gradients stay on brand.
* **Components** (`ui/components`): `UniDownTopBar`, `UniDownLogo`/`UniDownWordmark`,
  `PlatformIcon`, `PlatformIconCollage`, `UrlInputField`, `PrimaryGradientButton`,
  `SecondaryButton`, `PlatformCard`, `DownloadMediaCard`, `SegmentedTabs`,
  `BottomNavigationBar`, `EmptyState`, `LoadingState` and the `glass`/`ambientBackground`
  modifiers. Platform tiles are drawn on Canvas from vector paths, so there are no bitmaps or
  emoji and they stay sharp at any size.
* **Edge-to-edge.** The NavHost draws behind the system bars. The floating bottom bar measures itself,
  and each screen gets that height as `contentPadding`, so lists scroll under the bar. The bar hides
  while the keyboard is open.
* **Layouts.** At 720dp and wider, Home switches to two columns. Downloads uses an adaptive
  grid (`GridCells.Adaptive(150.dp)`, two columns on phones). Settings caps its width on wide screens.

## Privacy and security

* The app makes no network calls of its own other than the yt-dlp update check (GitHub API). It has no analytics and no crash reporter.
* `AppLogger` writes a size-capped rotating local log (`filesDir/logs`, 512 KB per file). `Redactor` strips cookie and authorization headers, token-like query parameters (`token`, `sig`, `key`, `auth`, …) and the values of `--cookies`/`--cookies-from-browser` and password arguments. The log is shared only when the user taps "Share diagnostic log".
* There are no credentials, cookies or keys in the repo. Signing comes from a git-ignored `keystore.properties`.
* Nothing in the app bypasses DRM or login walls. These cases are classified and explained to the user.
