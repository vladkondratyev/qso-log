#!/bin/bash
# Takes the libraries of the other systems out of an app jar (about 16 MB): sqlite-jdbc, JNA, jSerialComm and the FT8
# decoder carry them for every system. Also the signature files, which are invalid once jars are merged.
#   strip-natives.sh <jar> linux-x64 | linux-arm64 | windows-x64
set -euo pipefail
JAR="$1"
case "$2" in
    linux-x64) KEEP='org/sqlite/native/Linux/x86_64|com/sun/jna/linux-x86-64|Linux/x86_64|ft8/linux-x64' ;;
    linux-arm64) KEEP='org/sqlite/native/Linux/aarch64|com/sun/jna/linux-aarch64|Linux/armv8_64|ft8/linux-arm64' ;;
    windows-x64) KEEP='org/sqlite/native/Windows/x86_64|com/sun/jna/win32-x86-64|Windows/x86_64|ft8/windows-x64' ;;
    *) echo "Система: linux-x64, linux-arm64, windows-x64" >&2; exit 1 ;;
esac
LIST="$(mktemp)"; trap 'rm -f "$LIST"' EXIT
unzip -Z1 "$JAR" > "$LIST.all"
grep -E '^(org/sqlite/native|com/sun/jna/[a-z0-9]+-[a-z0-9-]+|Windows|Linux|OSX|Android|FreeBSD|OpenBSD|Solaris|ft8)/.*[^/]$' "$LIST.all" | grep -vE "^($KEEP)/" > "$LIST"
grep -E '^META-INF/[^/]*\.(SF|RSA|DSA|EC)$' "$LIST.all" >> "$LIST" || true
rm -f "$LIST.all"
zip -q -d "$JAR" -@ < "$LIST"
for K in ${KEEP//|/ }; do
    unzip -Z1 "$JAR" | grep "^$K/." > /dev/null || { echo "В jar нет $K" >&2; exit 1; }
done
