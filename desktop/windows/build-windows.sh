#!/bin/bash
# Builds the Windows x64 version of QSO-LOG on macOS:
#   dist/QSO-LOG-<version>-windows-x64.zip        →  QSO-LOG\QSO-LOG.exe, app\qsolog.jar, runtime\ (bundled Java)
#   dist/QSO-LOG-<version>-windows-x64-setup.exe  →  the same folder as an installer, see installer.nsi
#
# jpackage cannot build Windows installers on a Mac, so the bundle is assembled by hand:
#   1. the app jar with Windows graphics libraries (Gradle, -Ptarget=windows);
#   2. a trimmed Java runtime made by jlink from the Windows JDK's jmods (host and target JDK versions must match);
#   3. QSO-LOG.exe from Launch4j, which starts the jar with that runtime;
#   4. the installer from NSIS in a Docker container (Docker Desktop must be running).
#
# Needs (downloaded once, see README in this folder):
#   MAC_JDK   Temurin 17 for macOS            (default ~/.gradle/jdks/jdk-17.0.20.1+1/Contents/Home)
#   WIN_JDK   Temurin 17 for Windows x64, same version (default ~/.gradle/jdks/win/jdk-17.0.20.1+1)
#   LAUNCH4J  Launch4j 3.50 for macOS          (default ~/.gradle/jdks/launch4j)
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
VERSION=$(sed -n 's/^val appVersion = "\(.*\)"/\1/p' "$ROOT/desktop/build.gradle.kts")
MAC_JDK="${MAC_JDK:-$HOME/.gradle/jdks/jdk-17.0.20.1+1/Contents/Home}"
WIN_JDK="${WIN_JDK:-$HOME/.gradle/jdks/win/jdk-17.0.20.1+1}"
LAUNCH4J="${LAUNCH4J:-$HOME/.gradle/jdks/launch4j}"

for d in "$MAC_JDK/bin/jlink" "$WIN_JDK/jmods" "$LAUNCH4J/launch4j.jar"; do
    [ -e "$d" ] || { echo "Не найдено: $d" >&2; exit 1; }
done

docker info > /dev/null 2>&1 || { echo "Docker не запущен" >&2; exit 1; }

OUT="$ROOT/desktop/build/windows/QSO-LOG"
rm -rf "$ROOT/desktop/build/windows"
mkdir -p "$OUT/app" "$ROOT/dist"

echo "1/5 Сборка jar для Windows"
(cd "$ROOT" && JAVA_HOME="$MAC_JDK" ./gradlew -q :desktop:packageReleaseUberJarForCurrentOS -Ptarget=windows)
# The Compose task names the jar after the host OS; its contents are for Windows.
cp "$ROOT/desktop/build/compose/jars/QSO-LOG-macos-arm64-$VERSION-release.jar" "$OUT/app/qsolog.jar"
"$ROOT/desktop/strip-natives.sh" "$OUT/app/qsolog.jar" windows-x64
# The program makes its class archive from this list on the first run (StartupArchive.kt): the next starts are faster.
cp "$ROOT/desktop/startup-classes.txt" "$OUT/app/"
# grep without -q: with pipefail, -q exits early and the SIGPIPE to unzip would fail the check.
unzip -l "$OUT/app/qsolog.jar" | grep "skiko-windows-x64.dll" > /dev/null || { echo "В jar нет графической библиотеки Windows" >&2; exit 1; }

echo "2/5 Java для Windows (jlink)"
"$MAC_JDK/bin/jlink" --module-path "$WIN_JDK/jmods" \
    --add-modules java.base,java.desktop,java.xml,java.logging,java.prefs,java.datatransfer,java.instrument,java.sql,jdk.security.auth,jdk.unsupported,java.naming,java.management,jdk.crypto.ec,jdk.crypto.mscapi,jdk.localedata,jdk.charsets,jdk.accessibility,jdk.zipfs \
    --strip-debug --no-header-files --no-man-pages --compress=2 \
    --output "$OUT/runtime"

echo "3/5 QSO-LOG.exe (Launch4j)"
# The config's relative paths work from desktop/build as well as from here; the copy carries the version.
# Launch4j wants four numbers in fileVersion ("3.0" -> "3.0.0.0"; the template adds the last one).
WINVER=$(echo "$VERSION" | awk -F. '{ printf "%d.%d.%d", $1, $2, $3 }')
sed -e "s/@VERSION@\.0/$WINVER.0/g" -e "s/@VERSION@/$VERSION/g" "$HERE/launch4j.xml" > "$ROOT/desktop/build/launch4j.xml"
"$MAC_JDK/bin/java" -jar "$LAUNCH4J/launch4j.jar" "$ROOT/desktop/build/launch4j.xml" | grep -v "^launch4j: \(Compiling\|Linking\)" || true
[ -f "$OUT/QSO-LOG.exe" ] || { echo "Launch4j не создал exe" >&2; exit 1; }
# Latin file name (Cyrillic names in a zip made on a Mac can look garbled in Explorer); BOM + CRLF for Notepad.
{ printf '\xef\xbb\xbf'; sed 's/$/\r/' "$HERE/README.txt"; } > "$OUT/README.txt"
# The terminal (QSO-LOG.exe is a window program, its output goes nowhere): qso-log-cli help
printf '@echo off\r\nchcp 65001 > nul\r\n"%%~dp0runtime\\bin\\java.exe" -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8 -jar "%%~dp0app\\qsolog.jar" --cli %%*\r\n' > "$OUT/qso-log-cli.bat"

echo "4/5 Архив"
ZIP="$ROOT/dist/QSO-LOG-$VERSION-windows-x64.zip"
rm -f "$ZIP"
(cd "$ROOT/desktop/build/windows" && zip -q -r -X "$ZIP" "QSO-LOG")

echo "5/5 Установщик (NSIS)"
SETUP="$ROOT/dist/QSO-LOG-$VERSION-windows-x64-setup.exe"
cp "$HERE/installer.nsi" "$HERE/installer-side.bmp" "$ROOT/desktop/icons/icon.ico" "$ROOT/desktop/build/windows/"
docker run --rm -v "$ROOT/desktop/build/windows:/work" -w /work debian:bookworm bash -c "
    set -e
    apt-get update -qq && apt-get install -y -qq nsis > /dev/null 2>&1
    makensis -V2 -WX -INPUTCHARSET UTF8 -DVERSION=$VERSION -DWINVER=$WINVER.0 -DSRC=/work/QSO-LOG -DICON=/work/icon.ico -DSIDE=/work/installer-side.bmp \\
        -DOUT=/work/qso-log-setup.exe installer.nsi
"
cp "$ROOT/desktop/build/windows/qso-log-setup.exe" "$SETUP"
ls -la "$ZIP" "$SETUP"
