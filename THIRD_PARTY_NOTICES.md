# Third-party notices

UniDown (formerly Yoinks Android) is distributed under the **GNU General Public License v3.0** (see `LICENSE`).
It has to be: it bundles youtubedl-android and FFmpeg builds that are GPL-licensed.

| Component | Version | License | Use |
|---|---|---|---|
| [youtubedl-android](https://github.com/yausername/youtubedl-android) (JunkFood02 fork, `io.github.junkfood02.youtubedl-android`) | 0.18.1 | GPL-3.0 | Android wrapper that runs yt-dlp and FFmpeg |
| [yt-dlp](https://github.com/yt-dlp/yt-dlp) | 2025.11.12 bundled, self-updates from GitHub | Unlicense | Media extraction and download |
| [FFmpeg](https://ffmpeg.org) (Termux build, inside youtubedl-android) | 7.1.1 | GPL-2.0-or-later (built with GPL components such as x264/x265) | Merging streams, MP3 conversion, metadata/cover art |
| [Python](https://www.python.org) (inside youtubedl-android) | 3.12 | PSF License 2.0 | Runtime for yt-dlp |
| [QuickJS](https://bellard.org/quickjs/) (inside youtubedl-android) | — | MIT | JavaScript runtime that yt-dlp needs for some YouTube formats |
| [libwebp](https://chromium.googlesource.com/webm/libwebp) | 1.6.0, rebuilt by `tools/build-libwebp-16k.sh` | BSD-3-Clause | Replaces FFmpeg's 4 KB-aligned libwebp so FFmpeg loads on 16 KB-page devices |
| AndroidX (Compose, Material 3, Navigation, Lifecycle, Room, DataStore, Core) | see `gradle/libs.versions.toml` | Apache-2.0 | UI, persistence |
| [Dagger Hilt](https://dagger.dev/hilt/) | 2.61 | Apache-2.0 | Dependency injection |
| [Kotlin](https://kotlinlang.org), kotlinx.coroutines, kotlinx.serialization | see version catalog | Apache-2.0 | Language and libraries |
| [Coil](https://coil-kt.github.io/coil/) | 3.6.3 | Apache-2.0 | Thumbnails |
| [OpenSSL](https://www.openssl.org) (inside the Python package) | 3.x | Apache-2.0 | TLS for yt-dlp |
| OkHttp, Apache Commons IO (transitive) | — | Apache-2.0 | Used by the wrapper |
| [Jackson](https://github.com/FasterXML/jackson) (transitive, youtubedl-android) | — | Apache-2.0 | JSON in the wrapper |

The app does not modify yt-dlp, Python or FFmpeg. The rebuilt libwebp is unmodified upstream source;
only the linker page-size flags differ. The script that builds it is in `tools/`.

## Brand icons

The platform glyphs on the Home screen (YouTube, Instagram, TikTok, Facebook, X, Reddit, Vimeo,
Twitch, SoundCloud, Dailymotion, Pinterest, Bilibili, Bandcamp) are vector paths from
[Simple Icons](https://simpleicons.org) 15.x, released under **CC0 1.0**. The app draws its own tiles
around them. The marks themselves are trademarks of their owners. They are shown only to say which
sites a pasted link can come from; UniDown is not affiliated with or endorsed by any of them.

## Inspiration

The product idea and flow (paste a link → pick a quality → file lands in Downloads) come from
[guralVetal/yoinks](https://github.com/guralVetal/yoinks) (MIT, © 2026 Pablo Stanley).
No code from it is used: it is a TypeScript desktop/CLI app, and this is a separate native Android implementation.

## Corresponding source (GPL)

If you distribute APKs you must also offer the corresponding source. This repository is that source,
together with the published sources of the components above at the listed versions.
The in-app "Open-source licenses" screen lists the same components.
