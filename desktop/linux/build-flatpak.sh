#!/bin/bash
# Builds the Flatpak of QSO-LOG, a single file for any Linux with Flatpak (Fedora Silverblue, Steam Deck, Mint, …):
#   ./build-flatpak.sh          → dist/QSO-LOG-<version>-linux-amd64.flatpak
#   ./build-flatpak.sh arm64    → dist/QSO-LOG-<version>-linux-arm64.flatpak
# Run build-linux.sh for the same architecture first: the Flatpak takes the program from the tree jpackage made there.
#
# The program carries its own Java, so nothing is compiled here: the tree goes to /app, a launcher, the menu entry and
# the icon are added, and the result is exported with ostree (no sandbox is needed to build, only to run). The runtime,
# org.freedesktop.Platform, comes from Flathub when the file is installed.
#
# Install: flatpak install --user QSO-LOG-<version>-linux-amd64.flatpak
# The log stays in ~/.local/share/qso-log, the same folder as the .deb and .rpm packages use: moving between them keeps
# it. Not available inside Flatpak: starting other programs with the log (TQSL, "Запуск программ") — they live outside.
set -euo pipefail

ARCH="${1:-amd64}"
case "$ARCH" in
    amd64) FARCH=x86_64 ;;
    arm64) FARCH=aarch64 ;;
    *) echo "Архитектура: amd64 или arm64" >&2; exit 1 ;;
esac
APPID=ru.qso_log.QSOLOG
RUNTIME=25.08

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
VERSION=$(sed -n 's/^val appVersion = "\(.*\)"/\1/p' "$ROOT/desktop/build.gradle.kts")
OUT="$ROOT/desktop/build/linux-$ARCH"
test -d "$OUT/jp/images/opt/qso-log" || { echo "Сначала: build-linux.sh $ARCH" >&2; exit 1; }
docker info > /dev/null 2>&1 || { echo "Docker не запущен" >&2; exit 1; }
rm -rf "$OUT/flatpak"
mkdir -p "$OUT/flatpak"
cp "$ROOT/desktop/icons/icon.png" "$OUT/flatpak/icon.png"
DATE=$(date +%Y-%m-%d)

docker run --rm -v "$OUT:/work" -w /work debian:bookworm bash -c "
    set -e
    apt-get update -qq && apt-get install -y -qq flatpak > /dev/null 2>&1
    B=/build; F=\$B/files
    mkdir -p \$F/share/applications \$F/share/icons/hicolor/512x512/apps \$F/share/metainfo \$F/bin
    cp -a jp/images/opt/qso-log \$F/qso-log
    # The Java class archive (CDS) was made for /opt/qso-log; at /app Java would refuse it with a warning.
    sed -i '/SharedArchiveFile/d' \$F/qso-log/lib/app/QSO-LOG.cfg
    rm -f \$F/qso-log/lib/app/qsolog.jsa \$F/qso-log/lib/qso-log-QSO-LOG.desktop
    # Tells the program which file to offer as an update (DesktopUpdates.kt).
    printf 'java-options=-Dqsolog.package=flatpak\n' >> \$F/qso-log/lib/app/QSO-LOG.cfg
    # Flatpak gives each app its own XDG_DATA_HOME; the log stays where the other Linux packages keep it.
    printf '#!/bin/sh\nexport XDG_DATA_HOME=\"\$HOME/.local/share\"\nexec /app/qso-log/bin/QSO-LOG \"\$@\"\n' > \$F/bin/qso-log
    printf '#!/bin/sh\nexport XDG_DATA_HOME=\"\$HOME/.local/share\"\nexec /app/qso-log/bin/QSO-LOG --cli \"\$@\"\n' > \$F/bin/qso-log-cli
    chmod 755 \$F/bin/*
    cp flatpak/icon.png \$F/share/icons/hicolor/512x512/apps/$APPID.png
    cat > \$F/share/applications/$APPID.desktop <<EOF
[Desktop Entry]
Type=Application
Name=QSO-LOG
Comment=Ham radio logbook
Comment[ru]=Аппаратный журнал радиолюбителя
Exec=qso-log
Icon=$APPID
Terminal=false
Categories=HamRadio;Network;
Keywords=ham;radio;log;QSO;CAT;ADIF;
EOF
    cat > \$F/share/metainfo/$APPID.metainfo.xml <<EOF
<?xml version=\"1.0\" encoding=\"UTF-8\"?>
<component type=\"desktop-application\">
  <id>$APPID</id>
  <name>QSO-LOG</name>
  <summary>Ham radio logbook with CAT, DX cluster and callbook lookup</summary>
  <summary xml:lang=\"ru\">Аппаратный журнал радиолюбителя</summary>
  <metadata_license>CC0-1.0</metadata_license>
  <project_license>MIT</project_license>
  <url type=\"homepage\">https://qso-log.ru/</url>
  <launchable type=\"desktop-id\">$APPID.desktop</launchable>
  <description><p>QSO-LOG is a free ham radio logbook: CAT and TCI, CW, DX cluster, contests, ADIF, LoTW, eQSL, Club Log, QRZ.com and HAMLOG.</p></description>
  <releases><release version=\"$VERSION\" date=\"$DATE\"/></releases>
  <content_rating type=\"oars-1.1\"/>
</component>
EOF
    # What build-finish would write; it needs the runtime installed, the file does not.
    # devices=all: serial and USB ports of the transceiver, sound cards. filesystems=home: export, import, backups.
    cat > \$B/metadata <<EOF
[Application]
name=$APPID
runtime=org.freedesktop.Platform/$FARCH/$RUNTIME
sdk=org.freedesktop.Sdk/$FARCH/$RUNTIME
command=qso-log

[Context]
shared=network;ipc;
sockets=x11;pulseaudio;
devices=all;
filesystems=home;
EOF
    mkdir -p \$B/export/share/applications \$B/export/share/icons/hicolor/512x512/apps
    cp \$F/share/applications/$APPID.desktop \$B/export/share/applications/
    cp \$F/share/icons/hicolor/512x512/apps/$APPID.png \$B/export/share/icons/hicolor/512x512/apps/
    flatpak build-export --arch=$FARCH --disable-sandbox repo \$B > /dev/null
    flatpak build-bundle --arch=$FARCH --runtime-repo=https://dl.flathub.org/repo/flathub.flatpakrepo repo flatpak/qso-log.flatpak $APPID
    ls -la flatpak/qso-log.flatpak
"
cp "$OUT/flatpak/qso-log.flatpak" "$ROOT/dist/QSO-LOG-$VERSION-linux-$ARCH.flatpak"
ls -la "$ROOT/dist/QSO-LOG-$VERSION-linux-$ARCH.flatpak"
