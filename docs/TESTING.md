# Testing

## Unit tests (JVM, Robolectric): `./gradlew :app:testDebugUnitTest`

71 tests. The pure logic gets the most coverage, because that is where regressions hide:

| Suite | What it covers |
|---|---|
| `UrlParserTest`, `PlatformDetectorTest` | Extracting links from shared text, rejecting non-URLs, recognising hosts (YouTube/Shorts/Music, X, Instagram/Reels, Threads, TikTok, …) |
| `YtDlpInfoParserTest` | Real yt-dlp JSON fixtures (YouTube, TikTok, SoundCloud, playlist, live): formats, storyboards dropped, first entry of multi-item posts |
| `FormatOptionsBuilderTest` | Only resolutions that really exist; vertical video labelled by its short side; H.264 preference for MP4; size estimates; MP3 bitrates gated by source quality |
| `YtDlpCommandBuilderTest` | Exact flags for video, MP3, merge formats, output template, progress template, `--print-to-file` |
| `ProgressParsingTest` | Progress lines, unknown sizes, multi-part (video + audio) combined progress, post-processing stages |
| `YtDlpErrorClassifierTest` | Error messages from yt-dlp mapped to error types, including messages captured on a device (“This video is unavailable”, TikTok IP block, YouTube bot wall, Vimeo login) |
| `FormattersAndRedactorTest` | Size, speed and ETA formatting; secrets removed from logs (cookies, auth headers, token query params, `--cookies`, passwords) |
| `DownloadManagerTest` | Queue, concurrency limit, pause/resume keeps partial data, cancel deletes work dir, failure classification and retry re-extraction, waiting for network and requeue when online, recovery after process death, storage check |

## Integration tests (device, real network): `./gradlew :app:connectedDebugAndroidTest`

`app/src/androidTest/.../EngineIntegrationTest.kt` uses the **real** yt-dlp, Python and FFmpeg inside the app, the real Room database and MediaStore. Nothing is mocked. Finished files are checked with `MediaMetadataRetriever` (has video/audio, height) and by reading the MP3's ID3 tags.

Sites change and block anonymous clients, so the tests are written to report honestly:
* Instagram, TikTok and Threads accept **either** a successful extraction **or** a correctly *classified* refusal. The outcome is logged with tag `YoinksIT`.
* YouTube tests are **skipped** (never passed) when YouTube shows its "confirm you're not a bot" wall to the test network.

### Latest run: 2026-12-04, Pixel 7 emulator, API 37.1, x86_64, 16 KB pages, yt-dlp 2026.11.23

| # | Scenario | Content | Result |
|---|---|---|---|
| 1 | YouTube video with multiple resolutions | Big Buck Bunny `aqz-KE-bpKQ` | ✅ 2160/1440/1080/720/480/360/240/144 listed, sorted |
| 2 | YouTube Shorts URL | `/shorts/jNQXAC9IVRw` | ✅ detected as Shorts, extracted |
| 3 | Instagram Reel | `/reel/Chunk8-jurw/` | ✅ *classified refusal*: Instagram requires login for anonymous clients from this network (`AUTH_REQUIRED`). **No Instagram download was verified.** |
| 4 | TikTok video | `@scout2015/video/6718335390845095173` | ✅ extracted (10 formats). TikTok sometimes refuses anonymous clients (“IP address is blocked”, “Unable to extract webpage video data”), so the test retries once. |
| 5 | X/Twitter video, full download | NASA post (US government work) | ✅ 360p MP4 with audio saved to `Download/` |
| 6 | Threads post | `@zuck/post/C3cSs3ksB4W` | ✅ *classified refusal* `UNSUPPORTED_SITE`: current yt-dlp has **no Threads extractor**, and Threads redirects anonymous clients. **Threads downloads do not work today.** |
| 7 | MP3 extraction | NASA post on X | ✅ MP3 with ID3 title (TIT2) and cover art (APIC) |
| 8 | Separate video + audio merged by FFmpeg | YouTube `C0DPdy98e4c` (480p H.264 + AAC) | ✅ merged MP4 has video at 480 and audio |
| 9 | Unsupported URL | `https://example.com/` | ✅ `UNSUPPORTED_SITE` |
| 10 | Network interruption | Wi-Fi and data turned off with `svc` | ✅ extraction fails with `NETWORK`; the download waits as `WAITING_FOR_NETWORK`, is requeued automatically when the network returns, and completes |

The run took about 5 minutes. Across several runs YouTube showed its anti-bot wall now and then, after many requests from the emulator in a short time. Those tests were then skipped, as designed.

### Manual checks on the release build (R8-minified, signed with a throwaway key)

* Fresh install, engine unpack, and automatic yt-dlp update from 2025.11.12 to 2026.11.23. A link shared from another app opens the format sheet with real resolutions and sizes.
* A 720p download shows real progress ("15% · 1.4 MB · 632 KB/s · part 1 of 2"), the file appears in `Download/` through MediaStore, and the Downloads tab shows its badge and list.

### Real phone: Xiaomi Mi 9T Pro (Android 11, MIUI 12.5, arm64, 4 KB pages)

* The first build failed every merged download with `ffmpeg not found`. On the phone, FFmpeg refused to start: `can't enable GNU RELRO protection for libwebpmux.so: Out of memory`. The cause was the `-z common-page-size=16384` flag in the libwebp rebuild. It was harmless on the Android 16 emulator and fatal on Android 11.
* After the fix, FFmpeg and ffprobe 7.1.1 start on the phone. A 720p X video (separate H.264 and AAC streams) was downloaded with the bundled yt-dlp in the app's sandbox and merged into an MP4 (h264 720p + aac).
* The rebuilt libraries happened to be exactly the same size as the broken ones, so the app kept the broken copies. The override now compares file contents.

### Bugs these tests found and fixed

* FFmpeg could not start on 16 KB-page Android (4 KB-aligned libwebp and a missing `libc++_shared.so` path). yt-dlp silently fell back to worse formats. See ARCHITECTURE.md.
* The network callback never reported "offline", so tasks waiting for the network never resumed.
* The foreground service could crash with "Bad notification" if its channel wasn't created yet.
* The release build crashed on first launch because R8 stripped classes Commons Compress loads by reflection.
* The yt-dlp self-update replaced the zipapp while another yt-dlp process was reading it (`ZipImportError`). Updates now wait for running processes.
* The Home screen showed a stale yt-dlp version after an update.
* The error classifier read "ffprobe and ffmpeg not found" as "media unavailable" because of the words "not found". FFmpeg and storage errors are now checked first, and failed downloads have a "Details" button that shows the full error text.
