#!/usr/bin/env bash
# Rebuilds libwebp with 16 KB ELF alignment for the FFmpeg bundled by
# youtubedl-android 0.18.1.
#
# Why: that FFmpeg (a Termux build) ships five libwebp libraries linked with
# 4 KB alignment. On devices with 16 KB memory pages (Android 15+), the
# dynamic linker refuses them and FFmpeg cannot start at all, which breaks
# merging and MP3 conversion. Every other library in the package is already
# 16 KB aligned. At runtime FfmpegRuntime copies these builds over the
# originals (see FfmpegRuntime.applyLibraryOverrides).
#
# Only -z max-page-size=16384 (Android's recommended flag). Do NOT add
# -z common-page-size=16384: it pads GNU_RELRO past the RW segment, and the
# Android 11 linker then fails with "can't enable GNU RELRO protection ... Out
# of memory" (seen on a Mi 9T Pro, Android 11, 4 KB pages).
#
# Usage: tools/build-libwebp-16k.sh /path/to/libwebp-1.6.0
# Output: app/src/main/jniLibs/<abi>/libyk_*.so
set -euo pipefail

SRC=${1:?path to libwebp source tree}
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
NDK=${ANDROID_NDK:-$(ls -d "$SDK"/ndk/* | sort -V | tail -1)}
CMAKE_BIN=${CMAKE_BIN:-$(ls -d "$SDK"/cmake/* | sort -V | tail -1)/bin/cmake}
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT=$ROOT/app/src/main/jniLibs
BUILD=${TMPDIR:-/tmp}/libwebp-16k-build

for ABI in arm64-v8a armeabi-v7a x86_64; do
  rm -rf "$BUILD/$ABI" && mkdir -p "$BUILD/$ABI"
  "$CMAKE_BIN" -S "$SRC" -B "$BUILD/$ABI" -G "Unix Makefiles" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=$ABI -DANDROID_PLATFORM=android-24 \
    -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=ON \
    -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384" \
    -DWEBP_BUILD_ANIM_UTILS=OFF -DWEBP_BUILD_CWEBP=OFF -DWEBP_BUILD_DWEBP=OFF \
    -DWEBP_BUILD_GIF2WEBP=OFF -DWEBP_BUILD_IMG2WEBP=OFF -DWEBP_BUILD_VWEBP=OFF \
    -DWEBP_BUILD_WEBPINFO=OFF -DWEBP_BUILD_WEBPMUX=OFF -DWEBP_BUILD_EXTRAS=OFF \
    -DWEBP_BUILD_LIBWEBPMUX=ON > "$BUILD/$ABI.log"
  "$CMAKE_BIN" --build "$BUILD/$ABI" -j"$(nproc)" >> "$BUILD/$ABI.log"
  mkdir -p "$OUT/$ABI"
  for LIB in webp sharpyuv webpmux webpdemux webpdecoder; do
    f=$(find "$BUILD/$ABI" -maxdepth 2 -name "lib$LIB.so" | head -1)
    "$NDK"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip --strip-unneeded -o "$OUT/$ABI/libyk_$LIB.so" "$f"
  done
  echo "$ABI done"
done
