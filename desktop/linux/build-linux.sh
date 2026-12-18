#!/bin/bash
# Builds the Linux packages of QSO-LOG on macOS, .deb (Ubuntu, Debian, Mint) and .rpm (ALT Linux, Fedora, openSUSE):
#   ./build-linux.sh          → dist/QSO-LOG-<version>-linux-amd64.deb and .rpm  (PCs)
#   ./build-linux.sh arm64    → dist/QSO-LOG-<version>-linux-arm64.deb and .rpm  (Raspberry Pi 3/4/5 with a 64-bit system)
#   →  /opt/qso-log, menu entry "QSO-LOG", bundled Java
#
# jpackage makes .deb files only on Linux, so the package is assembled in a Docker container of that architecture:
#   1. the app jar with Linux graphics libraries (Gradle on the Mac, -Ptarget=linux or linux-arm64);
#   2. jpackage --type deb from Temurin 17 inside eclipse-temurin:17-jdk (Ubuntu), which also trims the Java runtime;
#   3. the .rpm from the same file tree, see qso-log.spec.
#
# Needs: Docker Desktop running; on Apple Silicon the amd64 image runs through emulation (a few minutes), arm64 natively.
# There is no 32-bit ARM package: Compose's graphics library exists for 64-bit ARM only.
set -euo pipefail

ARCH="${1:-amd64}"
case "$ARCH" in
    amd64) TARGET=linux; SKIKO=linux-x64; RPM_ARCH=x86_64 ;;
    arm64) TARGET=linux-arm64; SKIKO=linux-arm64; RPM_ARCH=aarch64 ;;
    *) echo "Архитектура: amd64 или arm64" >&2; exit 1 ;;
esac

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
VERSION=$(sed -n 's/^val appVersion = "\(.*\)"/\1/p' "$ROOT/desktop/build.gradle.kts")
MAC_JDK="${MAC_JDK:-$HOME/.gradle/jdks/jdk-17.0.20.1+1/Contents/Home}"
OUT="$ROOT/desktop/build/linux-$ARCH"

docker info > /dev/null 2>&1 || { echo "Docker не запущен" >&2; exit 1; }
rm -rf "$OUT"
mkdir -p "$OUT/input" "$OUT/deb" "$OUT/rpm" "$ROOT/dist"

echo "1/4 Сборка jar для Linux $ARCH"
(cd "$ROOT" && JAVA_HOME="$MAC_JDK" ./gradlew -q :desktop:packageReleaseUberJarForCurrentOS -Ptarget=$TARGET)
# The Compose task names the jar after the host OS; its contents are for Linux.
cp "$ROOT/desktop/build/compose/jars/QSO-LOG-macos-arm64-$VERSION-release.jar" "$OUT/input/qsolog.jar"
"$ROOT/desktop/strip-natives.sh" "$OUT/input/qsolog.jar" $SKIKO
cp "$ROOT/desktop/startup-classes.txt" "$OUT/"
unzip -l "$OUT/input/qsolog.jar" | grep "libskiko-$SKIKO.so" > /dev/null || { echo "В jar нет графической библиотеки Linux" >&2; exit 1; }
cp "$ROOT/desktop/icons/icon.png" "$OUT/icon.png"

echo "2/4 Пакет .deb (jpackage в Docker)"
# Under x86 emulation GNU tar cannot stat files (statx), so dpkg-deb, the last step of jpackage, fails there.
# jpackage still leaves the finished package tree in --temp; dpkg-deb then runs in a native container,
# it does not care which architecture the package is for.
docker run --rm --platform linux/$ARCH -v "$OUT:/work" -w /work eclipse-temurin:17-jdk bash -c "
    set -e
    # jpackage requires fakeroot; the container runs as root anyway.
    printf '#!/bin/sh\nexec \"\$@\"\n' > /usr/local/bin/fakeroot && chmod +x /usr/local/bin/fakeroot
    apt-get update -qq && apt-get install -y -qq binutils > /dev/null
    jpackage --type deb --temp /work/jp --dest /work/deb --input input --main-jar qsolog.jar --main-class ru.r3xed.qsolog.MainKt \\
        --name QSO-LOG --linux-package-name qso-log --app-version $VERSION \\
        --description 'Аппаратный журнал QSO с поиском по QRZ.ru' --vendor R3XED \\
        --icon icon.png --linux-shortcut --linux-menu-group 'HamRadio;Network' --linux-app-category hamradio \\
        --linux-deb-maintainer '13299424+vladkondratyev@users.noreply.github.com' \\
        --add-modules java.base,java.desktop,java.xml,java.logging,java.prefs,java.datatransfer,java.instrument,java.sql,jdk.security.auth,jdk.unsupported,java.naming,java.management,jdk.crypto.ec,jdk.localedata,jdk.charsets,jdk.accessibility,jdk.zipfs \\
        --jlink-options '--strip-debug --no-header-files --no-man-pages --compress=2' \\
        --java-options '-Dfile.encoding=UTF-8 -XX:MaxRAMPercentage=50 -XX:+UseStringDeduplication -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=25 -XX:G1PeriodicGCInterval=120000' || true  # expected to fail at dpkg-deb, see above
    test -f /work/jp/images/DEBIAN/control
    # The program's classes ready for Java (CDS): the window opens about twice as fast. Java takes the archive only with
    # the same jar at the same path, so it is made at the installed place, by the package's own Java.
    cp -a /work/jp/images/opt/qso-log /opt/
    A=/opt/qso-log/lib/app
    /opt/qso-log/lib/runtime/bin/java -XX:MaxRAMPercentage=50 -Xshare:dump -XX:SharedClassListFile=/work/startup-classes.txt \\
        -XX:SharedArchiveFile=\$A/qsolog.jsa -cp \$A/qsolog.jar > /work/cds.log 2>&1 || { tail /work/cds.log; exit 1; }
    printf 'java-options=-XX:SharedArchiveFile=\$APPDIR/qsolog.jsa\n' | tee -a \$A/QSO-LOG.cfg >> /work/jp/images/opt/qso-log/lib/app/QSO-LOG.cfg
    chmod 644 \$A/qsolog.jsa; cp -a \$A/qsolog.jsa /work/jp/images/opt/qso-log/lib/app/
"
# jpackage finds library dependencies with ldd, which does not work under emulation either; list them here.
# libasound2t64 is the Ubuntu 24.04 name, libasound2 the older one.
DEPENDS="libc6, xdg-utils, libasound2t64 | libasound2, libx11-6, libxext6, libxrender1, libxtst6, libxi6, libfreetype6, libfontconfig1, libgl1"
docker run --rm -v "$OUT:/work" -w /work debian:stable-slim bash -c "
    set -e
    sed -i 's/^Depends: .*/Depends: $DEPENDS/' jp/images/DEBIAN/control
    sed -i 's/^Categories=.*/Categories=HamRadio;Network;/' jp/images/opt/qso-log/lib/qso-log-QSO-LOG.desktop
    # xdg-desktop-menu fails on systems without menu folders (minimal installs); a failing postinst/prerm would leave
    # the package half-installed and impossible to remove, so fall back to the plain applications folder.
    D=/opt/qso-log/lib/qso-log-QSO-LOG.desktop
    sed -i \"s|^xdg-desktop-menu install \$D\$|xdg-desktop-menu install \$D 2>/dev/null \|\| install -m 644 \$D /usr/share/applications/|\" jp/images/DEBIAN/postinst
    sed -i \"s|^xdg-desktop-menu uninstall \$D\$|xdg-desktop-menu uninstall \$D 2>/dev/null \|\| true; rm -f /usr/share/applications/qso-log-QSO-LOG.desktop|\" jp/images/DEBIAN/prerm
    grep -q 'install -m 644' jp/images/DEBIAN/postinst && grep -q 'rm -f /usr/share' jp/images/DEBIAN/prerm
    # The terminal without a window (a Pi over SSH): qso-log-cli help
    mkdir -p jp/images/usr/bin
    printf '#!/bin/sh\nexec /opt/qso-log/bin/QSO-LOG --cli \"\$@\"\n' > jp/images/usr/bin/qso-log-cli
    chmod 755 jp/images/usr/bin/qso-log-cli
    dpkg-deb --root-owner-group -Zxz -b jp/images deb/qso-log.deb
"

echo "3/4 Пакет .rpm"
# Debian 12 has rpm 4.18: rpm 6 writes a package format that ALT's rpm 4.13 does not read.
cp "$HERE/qso-log.spec" "$OUT/qso-log.spec"
docker run --rm -v "$OUT:/work" -w /work debian:bookworm bash -c "
    set -e
    apt-get update -qq && apt-get install -y -qq rpm > /dev/null 2>&1
    mkdir /tree && cp -a jp/images/opt jp/images/usr /tree/
    mkdir -p /tree/usr/share/applications
    mv /tree/opt/qso-log/lib/qso-log-QSO-LOG.desktop /tree/usr/share/applications/
    # Tells the program which file to offer as an update (DesktopUpdates.kt).
    printf 'java-options=-Dqsolog.package=rpm\n' >> /tree/opt/qso-log/lib/app/QSO-LOG.cfg
    chmod -R u=rwX,go=rX /tree
    rpmbuild -bb --quiet --target $RPM_ARCH-linux --define 'appversion $VERSION' --define 'tree /tree' \\
        --define '_rpmdir /work/rpm' --define '_rpmfilename qso-log.rpm' qso-log.spec
    rpm -qp --qf '%{name} %{version}-%{release} %{arch}\n' rpm/qso-log.rpm
"

echo "4/4 Готово"
for EXT in deb rpm; do
    cp "$OUT/$EXT/qso-log.$EXT" "$ROOT/dist/QSO-LOG-$VERSION-linux-$ARCH.$EXT"
    ls -la "$ROOT/dist/QSO-LOG-$VERSION-linux-$ARCH.$EXT"
done
