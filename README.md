# UniDown — Universal Downloader

**Download anything.** Paste a link. Pick a quality. Done. The file lands in your phone's **Download** folder.

UniDown is a native Android (Kotlin + Jetpack Compose) video and audio downloader built on
[yt-dlp](https://github.com/yt-dlp/yt-dlp) and FFmpeg, which run on the device.
The idea and flow come from [guralVetal/yoinks](https://github.com/guralVetal/yoinks).

* No ads, accounts, analytics, tracking or backend. Media goes straight from the site to the phone.
* yt-dlp runs on the device. The only other network call is the optional daily yt-dlp update check against GitHub releases.
* Private, login-only, DRM-protected and live content is refused with a clear message. UniDown never bypasses access controls.

## Features

| Area | What it does |
|---|---|
| Input | Paste/Clear buttons; share a link from any app (`ACTION_SEND`); open supported links (`ACTION_VIEW`); detects YouTube, Shorts, Instagram, TikTok, X, Threads, Facebook, Vimeo, Reddit, SoundCloud and others |
| Formats | Lists only the resolutions the source really offers (labelled by the short side, so a vertical 1080×1920 video is "1080p"), with size estimates, codec, fps and HDR flags; "Best" option |
| Video | MP4 (H.264 + AAC preferred, plays everywhere), MKV or WebM; separate video and audio streams merged by FFmpeg **without re-encoding** |
| Audio | MP3 at best VBR, 320, 256, 192 or 128 kbps. Bitrates far above the source's are hidden. Title, artist, album and cover art are embedded |
| Downloads | Queue with 1–4 simultaneous downloads; real progress (bytes, speed, ETA, "part 1 of 2"); pause/resume (keeps partial data); cancel; retry; waits for the network and resumes on its own (3 automatic retries); state survives restarts; foreground service with notifications |
| History | Open, share, show location, delete the file or just the history entry; files deleted outside the app are detected |
| Settings | Theme, dynamic colour, default behaviour (ask, or auto-download video/MP3), default qualities, container, concurrency, notifications, yt-dlp auto-update and manual update, engine versions, licences, diagnostic log (redacted) |

## Requirements

* Android 8.0 (API 26) or newer. Targets API 37.
* About 150 MB of storage for the engine (Python + yt-dlp + FFmpeg are unpacked on first launch, which takes a few seconds).
* Saving to Download uses MediaStore on Android 10+ and needs no permission. Android 8–9 asks for storage permission.

## Build

Prerequisites: JDK 17+ (21 recommended) and the Android SDK with platform 37.1. Gradle is downloaded by the wrapper.

```bash
# point Gradle at your SDK (or set ANDROID_HOME)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew :app:assembleDebug        # debug APKs, one per ABI
./gradlew :app:testDebugUnitTest    # unit tests (JVM + Robolectric)
```

Debug APKs: `app/build/outputs/apk/debug/app-<abi>-debug.apk` (`arm64-v8a` for almost every phone, `armeabi-v7a` for old 32-bit phones, `x86_64` for emulators).
Build fewer ABIs with `-PyoinksAbis=arm64-v8a`.

> **Why some names still say "yoinks".** The app was renamed from Yoinks to UniDown. The
> application id (`app.yoinks.android`), Kotlin package, Gradle property, keystore alias and
> internal file markers keep the old name on purpose. Changing the application id would install
> UniDown as a separate app and strand existing users' download history and settings, and
> renaming the rest buys nothing visible.

Install on a connected phone:

```bash
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

### Release

1. Create a keystore (never commit it; `*.jks` and `keystore.properties` are git-ignored):
   ```bash
   keytool -genkeypair -v -keystore yoinks-release.jks -alias yoinks -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Create `keystore.properties` in the project root:
   ```properties
   storeFile=yoinks-release.jks
   storePassword=…
   keyAlias=yoinks
   keyPassword=…
   ```
3. Build:
   ```bash
   ./gradlew :app:assembleRelease   # signed, minified APKs per ABI → app/build/outputs/apk/release/
   ./gradlew :app:bundleRelease     # AAB → app/build/outputs/bundle/release/app-release.aab
   ```
   Without `keystore.properties`, release artifacts are built **unsigned**.

### Integration tests (real network)

```bash
./gradlew :app:connectedDebugAndroidTest   # needs a device/emulator with internet
```

These download real public content through the real yt-dlp and FFmpeg. See [docs/TESTING.md](docs/TESTING.md) for the scenarios and the latest results.

## Project layout

```
app/src/main/java/app/yoinks/android/
  core/         URL parsing, platform detection, formatting, redacting logger
  domain/       models, repository interfaces, use cases, FormatOptionsBuilder
  data/         Room (history/queue), DataStore (settings), MediaStore storage, repositories
  downloader/   yt-dlp engine (command builder, progress/output/error parsing), FFmpeg runtime, DownloadManager
  service/      foreground service + notifications
  ui/           Compose screens (Home, format sheet, Downloads, Settings, Licences) + ViewModels
tools/          build-libwebp-16k.sh (see docs/ARCHITECTURE.md, "16 KB pages")
docs/           architecture, testing, distribution notes
```

## Documentation

* [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): layers, the engine choice and other key decisions, download lifecycle
* [docs/TESTING.md](docs/TESTING.md): unit and integration tests, and results
* [docs/DISTRIBUTION.md](docs/DISTRIBUTION.md): Google Play policy, F-Droid/GitHub releases, GPL obligations
* [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

## Legal

Licensed under **GPL-3.0** (required by the bundled youtubedl-android and FFmpeg); see [LICENSE](LICENSE).
Only download content you have the right to download. Respect creators and each site's terms of service.
