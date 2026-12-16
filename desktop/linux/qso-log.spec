# The RPM package of QSO-LOG: ALT Linux, Fedora, openSUSE. Built by build-linux.sh from the tree jpackage made.
# %%{appversion} and %%{tree} (the finished file tree) come from the command line.
%global debug_package %{nil}
%global __os_install_post %{nil}
%global _build_id_links none
# Older rpm (ALT has 4.13) cannot unpack zstd.
%global _binary_payload w6.xzdio

Name: qso-log
Version: %{appversion}
Release: 1
Summary: Ham radio logbook with CAT, DX cluster and callbook lookup
Summary(ru_RU.UTF-8): Аппаратный журнал радиолюбителя
License: MIT
Group: Communications
URL: https://qso-log.ru/
Vendor: R3XED
Packager: R3XED <13299424+vladkondratyev@users.noreply.github.com>

# Java and the graphics library are bundled: they must neither be offered to other packages nor searched for.
AutoReqProv: no
# Package names differ between distributions (libalsa, alsa-lib, libasound2), library names do not.
Requires: xdg-utils
Requires: libc.so.6()(64bit)
# ALT keeps these parts of glibc in separate packages (glibc-pthread and others); without them Java does not start.
Requires: libpthread.so.0()(64bit)
Requires: libdl.so.2()(64bit)
Requires: librt.so.1()(64bit)
Requires: libm.so.6()(64bit)
Requires: libasound.so.2()(64bit)
Requires: libX11.so.6()(64bit)
Requires: libXext.so.6()(64bit)
Requires: libXrender.so.1()(64bit)
Requires: libXtst.so.6()(64bit)
Requires: libXi.so.6()(64bit)
Requires: libfreetype.so.6()(64bit)
Requires: libfontconfig.so.1()(64bit)
Requires: libGL.so.1()(64bit)

%description
QSO-LOG is a free ham radio logbook: CAT and TCI, CW, DX cluster, contests,
ADIF, LoTW, eQSL, Club Log, QRZ.com and HAMLOG. Java is included.

%description -l ru_RU.UTF-8
QSO-LOG — бесплатный аппаратный журнал радиолюбителя: CAT и TCI, телеграф,
DX-кластер, соревнования, ADIF, LoTW, eQSL, Club Log, QRZ.com и HAMLOG.
Java уже внутри.

%install
mkdir -p %{buildroot}
cp -a %{tree}/. %{buildroot}/

%files
%defattr(-,root,root,-)
/opt/qso-log
/usr/bin/qso-log-cli
/usr/share/applications/qso-log-QSO-LOG.desktop
