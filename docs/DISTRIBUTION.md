# Distribution notes

## Summary

| Channel | Fit | Notes |
|---|---|---|
| **GitHub Releases** (per-ABI signed APKs) | ✅ Recommended | No policy conflicts. Attach the `arm64-v8a` APK as the main download. |
| **F-Droid** | ✅ Good fit (GPL-3.0, no trackers) | F-Droid builds from source. The prebuilt binaries in youtubedl-android and the committed `libyk_*.so` would need a from-source recipe (Seal's F-Droid metadata is a precedent). It may get the "NonFreeNet"/"Tracking: none" anti-feature labels for YouTube. |
| **Google Play** | ⚠️ Expect rejection as is | See below. |

## Google Play: policy problems

These are problems in Play policy, not in the code. Read the current policy text before submitting, because it changes.

1. **YouTube downloading.** Google Play removes apps that download YouTube content without authorization. The relevant sections are the *Intellectual Property* policy and the YouTube Terms of Service, which forbid downloading unless YouTube shows a download button or link. Established yt-dlp-based apps (Seal, YTDLnis, NewPipe) are distributed outside Play for this reason. A Play build would at least have to block YouTube URLs.
2. **Downloading executable code.** The *Device and Network Abuse* policy forbids an app from updating itself or downloading executable code (dex, JAR, .so, Python) from anywhere other than Play. The yt-dlp self-update downloads Python code, so a Play build has to disable it: hide the setting and skip `autoUpdateIfDue`. It would then ship yt-dlp updates only through app updates, which means extractors break more often between releases.
3. **Target API, 16 KB pages, foreground service type.** These are already handled. The app targets API 37, its native libraries are 16 KB aligned (including the libwebp rebuild), and `dataSync` FGS with `onTimeout` handling is declared. Play Console asks for a justification and a short video of the `dataSync` foreground service in use: "user-initiated media download in progress".
4. **Data safety form.** The app collects no data and shares none. The only network endpoints it contacts are the sites the user pastes and `api.github.com`/`github.com` for the yt-dlp update.
5. **Content ratings and IP complaints.** Downloaders draw takedown notices. The app shows a "download only what you have the right to" notice in Settings. Keep a contact address on the store listing.

If a Play build is pursued anyway, add a `play` product flavor that:

* turns the yt-dlp self-update off (`BuildConfig` flag),
* refuses YouTube and YouTube Music URLs in `UrlParser`/`GetMediaInfoUseCase` with an explanatory message,
* keeps everything else the same.

That flavor is **not** implemented in this repository.

## Release checklist

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest` (the second needs a device with internet).
3. Run `./gradlew :app:assembleRelease :app:bundleRelease` with `keystore.properties` present.
4. Install the release APK on a real arm64 phone and smoke-test it: one merged video, one MP3, share from another app, and pause and resume.
5. Publish the APKs and SHA-256 checksums. Link the source tag; this is a GPL obligation (see THIRD_PARTY_NOTICES.md).

## GPL obligations

When you distribute binaries, also provide the complete corresponding source for this app, including `tools/build-libwebp-16k.sh`. Point to the upstream sources of youtubedl-android, FFmpeg (Termux build scripts), Python and libwebp at the versions bundled. Do not add any proprietary SDK (ads, analytics) that is incompatible with GPL-3.0.
