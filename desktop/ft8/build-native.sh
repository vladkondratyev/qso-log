#!/bin/bash
# The FT8 decoder (app/src/main/cpp, the same C code as on the phone) for the computers: run after changing that code.
#   → desktop/src/main/resources/ft8/{macos,windows-x64,linux-x64,linux-arm64}/…   (about 100 KB each, kept in git)
# Needs: Xcode command line tools, Docker, the macOS and Windows JDK 17 (their JNI headers, see desktop/windows).
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$(cd "$HERE/../.." && pwd)"
SRC="$ROOT/app/src/main/cpp"; OUT="$ROOT/desktop/src/main/resources/ft8"; TMP="$ROOT/desktop/build/ft8"
MAC_JDK="${MAC_JDK:-$HOME/.gradle/jdks/jdk-17.0.20.1+1/Contents/Home}"
WIN_JDK="${WIN_JDK:-$HOME/.gradle/jdks/win/jdk-17.0.20.1+1}"
FILES="jni.c qso_ft8.c ft8_lib/ft8/constants.c ft8_lib/ft8/crc.c ft8_lib/ft8/decode.c ft8_lib/ft8/encode.c ft8_lib/ft8/ldpc.c ft8_lib/ft8/message.c ft8_lib/ft8/text.c ft8_lib/common/monitor.c ft8_lib/fft/kiss_fft.c ft8_lib/fft/kiss_fftr.c"
mkdir -p "$TMP/include/win32" "$OUT/macos" "$OUT/windows-x64" "$OUT/linux-x64" "$OUT/linux-arm64"
rm -rf "$TMP/src"; cp -R "$SRC" "$TMP/src"; SRC="$TMP/src"
sed -i "" "s/^#define LOG_PRINTF.*/#define LOG_PRINTF(...) ((void)0)/" "$SRC/ft8_lib/ft8/debug.h"
cp "$MAC_JDK/include/jni.h" "$TMP/include/"; cp "$MAC_JDK/include/darwin/jni_md.h" "$TMP/include/"; cp "$WIN_JDK/include/win32/jni_md.h" "$TMP/include/win32/"
# LOG_PRINTF is silenced: the library tells its FFT size on every start, which would spoil the terminal.
FLAGS="-O2 -fvisibility=hidden -shared -I. -Ift8_lib"

(cd "$SRC" && clang $FLAGS -fPIC -arch arm64 -arch x86_64 -mmacosx-version-min=11.0 -I"$TMP/include" -o "$OUT/macos/libqsoft8.dylib" $FILES -lm)
# Ubuntu 18.04 for its old C library (2.27): the result runs on every later Linux.
docker run --rm --platform linux/arm64 -v "$SRC:/src:ro" -v "$OUT:/out" -v "$TMP/include:/jni:ro" -w /src ubuntu:18.04 bash -c "
    set -e
    apt-get update -qq && apt-get install -y -qq gcc libc6-dev gcc-x86-64-linux-gnu libc6-dev-amd64-cross > /dev/null 2>&1
    x86_64-linux-gnu-gcc $FLAGS -fPIC -s -I/jni -o /out/linux-x64/libqsoft8.so $FILES -lm
    gcc $FLAGS -fPIC -s -I/jni -Wl,-z,max-page-size=65536 -o /out/linux-arm64/libqsoft8.so $FILES -lm" &
LINUX=$!
docker run --rm -v "$SRC:/src:ro" -v "$OUT:/out" -v "$TMP/include:/jni:ro" -w /src debian:bookworm bash -c "
    set -e
    apt-get update -qq && apt-get install -y -qq gcc-mingw-w64-x86-64 > /dev/null 2>&1
    # The Windows C library has no stpcpy.
    printf '#include <string.h>\nstatic inline char* stpcpy(char* d, const char* s) { size_t n = strlen(s); memcpy(d, s, n + 1); return d + n; }\n' > /tmp/stpcpy.h
    x86_64-w64-mingw32-gcc -include /tmp/stpcpy.h -fno-builtin-stpcpy $FLAGS -s -static-libgcc -I/jni/win32 -I/jni -o /out/windows-x64/qsoft8.dll $FILES -lm"
wait $LINUX
file "$OUT"/*/*; ls -l "$OUT"/*/*
