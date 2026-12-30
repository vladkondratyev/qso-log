<h1>
<picture>
<source media="(prefers-color-scheme: dark)" srcset="docs/logo-dark.png">
<img src="docs/logo-light.png" alt="QSO-LOG" width="340">
</picture>
</h1>

[Русский](README.md) · **English**

QSO-LOG is a logbook for radio amateurs. It runs on Android, macOS, Windows and Linux, and does the same things
on the phone and on the computer.

A QSO takes a few taps: callsign, frequency, RST. The frequency, band and mode can come from the transceiver over CAT
(ICOM CI-V — by cable and over the network, Kenwood, Elecraft, Yaesu, Hamlib rigctld, OmniRig), and the app tunes it from its own panel with meters and a band scale; CW messages — CQ,
callsigns, exchange numbers — go out from the F1–F8 keys, and from the keyboard any text, or the keyboard works as a key; FT8 and FT4 QSOs come in by themselves from WSJT-X, JTDX
and MSHV. The app looks up the other station's name and city on QRZ.ru,
QRZ.com, HamQTH or QRZCQ, works out the distance and draws the path on a map. You can attach a voice note to a QSO. Contest mode
gives fast entry with exchange numbers, and the log exports to Cabrillo and to ЕРМАК, the Russian contest format.
A dashboard shows the log in charts. The log exports to ADIF and CSV and uploads to LoTW (directly, without TQSL), eQSL, Club Log, QRZ.com and HAMLOG, and several devices can keep one log through
your own Google Sheet. Buttons and text are large, so you can log on the air; with an external keyboard you can log
without touching the screen at all.

The app is free and open source. The interface is in Russian and English.

<p align="center">
<img src="docs/screenshots/00-platforms.png" width="820" alt="QSO-LOG: the log and the QSO form on the computer, the transceiver over CAT and TCI, the log and FT8 on Android, the remote station, the DX cluster, the terminal, the widget">
</p>

## Download

| System | Version | File |
|---|---|---|
| Android 8.0 or newer | 3.8.4 | [QSO-LOG-3.8.4.apk](../../releases/tag/v3.8.4) |
| Wear OS watch (Galaxy Watch 4 and newer, Pixel Watch, TicWatch) | 3.8.1 | [QSO-LOG-3.8.1-watch.apk](../../releases/tag/watch-v3.8.1) |
| macOS 11 or newer, Apple silicon (M1 and newer) | 3.8.4 | [QSO-LOG-3.8.4-macos-arm64.dmg](../../releases/tag/desktop-v3.8.4) |
| macOS 11 or newer, Intel | 3.8.4 | [QSO-LOG-3.8.4-macos-x64.dmg](../../releases/tag/desktop-v3.8.4) |
| Windows 10 and 11, 64-bit | 3.8.4 | [installer](../../releases/tag/desktop-v3.8.4) `-setup.exe` or [QSO-LOG-3.8.4-windows-x64.zip](../../releases/tag/desktop-v3.8.4) |
| Linux: Ubuntu 22.04+, Debian 12, Mint | 3.8.4 | [QSO-LOG-3.8.4-linux-amd64.deb](../../releases/tag/desktop-v3.8.4) |
| Linux: ALT Linux, Fedora, openSUSE | 3.8.4 | [QSO-LOG-3.8.4-linux-amd64.rpm](../../releases/tag/desktop-v3.8.4) |
| Raspberry Pi 3/4/5 and other ARM, 64-bit Linux | 3.8.4 | [QSO-LOG-3.8.4-linux-arm64.deb](../../releases/tag/desktop-v3.8.4), [QSO-LOG-3.8.4-linux-arm64.rpm](../../releases/tag/desktop-v3.8.4) |
| Linux with Flatpak: any distribution, Steam Deck, Fedora Silverblue | 3.8.4 | [QSO-LOG-3.8.4-linux-amd64.flatpak](../../releases/tag/desktop-v3.8.4), on ARM `-linux-arm64.flatpak` |

How to install: [Android](#android) · [watch](#wear-os-watch) · [macOS](#macos) · [Windows](#windows) · [Linux](#linux).
Nothing to install: [QSO-LOG Web](https://qso-log.ru/app/) is a light version in the browser (the log, country and distance, dupes, ADIF and CSV, statistics, CAT in Chrome and Edge); it works offline and installs to the home screen. The log stays in the browser only.
The [project page](https://vladkondratyev.github.io/qso-log/?lang=en) offers the right file for your system.

Release notes on GitHub are written in Russian. Most screenshots below show the Russian interface; the language
is switched in Settings and changes at once.

## Contents

- [First start](#first-start)
- [New QSO](#new-qso)
- [CAT — transceiver](#cat--transceiver)
- [CW from the F1–F8 keys](#cw-from-the-f1f8-keys)
- [Digital modes — WSJT-X, JTDX, MSHV](#digital-modes--wsjt-x-jtdx-mshv)
- [RTTY and PSK31 from fldigi](#rtty-and-psk31-from-fldigi)
- [FT8 and FT4 on the phone](#ft8-and-ft4-on-the-phone)
- [Remote station](#remote-station)
- [Watch and widget](#watch-and-widget)
- [DX cluster](#dx-cluster)
- [Satellites](#satellites)
- [Contest mode](#contest-mode)
- [Keyboard only](#keyboard-only)
- [My stations](#my-stations)
- [Log](#log)
- [Dashboard](#dashboard)
- [Search history](#search-history)
- [Station data](#station-data)
- [Voice notes](#voice-notes)
- [Distance and maps](#distance-and-maps)
- [Export and import](#export-and-import)
- [Online logbooks: LoTW, eQSL, Club Log, QRZ.com, HAMLOG](#online-logbooks-lotw-eqsl-club-log-qrzcom-hamlog)
- [Log exchange over Wi-Fi](#log-exchange-over-wi-fi)
- [Sync through a Google Sheet](#sync-through-a-google-sheet)
- [Reference and calculators](#reference-and-calculators)
- [Settings](#settings)
- [On the computer](#on-the-computer)
- [Installation](#installation)
- [Where the data is kept](#where-the-data-is-kept)
- [Known issues](#known-issues)
- [For developers](#for-developers)

## First start

The app asks two things: your callsign and where you are. Instead of a QTH locator you can type
a city, and the locator is found for you. Every step can be skipped and filled in later in Settings. QRZ.ru and QRZ.com
accounts (for the other station's name and town) are added later in Settings — the QSO card reminds you.

After an update the app shows once what is new in that version.

After that the "Add QSO" button appears at the bottom of the screen. Every QSO starts there.

<p>
<img src="docs/screenshots/en-01-log.png" width="200" alt="Log">
<img src="docs/screenshots/en-02-new-qso.png" width="200" alt="New QSO">
<img src="docs/screenshots/en-03-language.png" width="200" alt="Language">
</p>

## New QSO

The card opens with the cursor in the callsign field. The UTC date and time are set for you. Mode, band and frequency
come from the previous QSO, so usually only the callsign and RST are left.

What helps while typing:

- The date and time can be typed as bare digits (since 2.9.6): `1234` → 12:34, `931` → 09:31, `1411` → 14.11 of this
  year, `141126` → 14.11.2026 — the dots and the colon come by themselves. ↑ and ↓ in the field step a minute or a day.
  On Android the date can be chosen in a calendar and the time on a clock face (since 3.8.3): a long press on the field or
  the buttons under it.
- The mode is not among the buttons — press "+" in the same row (since 3.8.3): the modes switched off in the settings.
- From the second letter, callsigns from your log appear under the field. Pick one instead of typing it all.
- From the fourth letter, the app looks the station up on QRZ.ru (and QRZ.com) and fills in name, city and locator.
- A yellow box shows how many times you have worked this callsign and when last. If you worked it on several bands,
  small marks like "40m 25.09.26 · 20m 07.10.26" show the last QSO on each band.
- A red "Dupe" box appears if you already worked the station today on the same band and mode. Handy in contests.
- Frequency can be typed in kHz: 14195 becomes 14.195 MHz, and the band is picked from it.
- For RST the digit keyboard opens, with buttons for common reports under the field: 59, 57, 599, −10 and so on.
- "+ Next" saves the QSO and opens a new card on the same frequency. Useful in a pile-up.
- **A callsign queue** (since 3.8): hear another station while working the first one, and type its callsign in the same
  field after a comma or a space (a dot on the app's own keypad on the phone): "R1DEMO, R2DEMO R3DEMO". The card works
  the first one; once it is saved, the card of the next station opens on the same band and mode. Contest mode too.
- **The whole history with a station** (since 3.8): tap the yellow "Worked before" box to list all the contacts with it: date,
  band, mode, reports, comment. What is typed in the card stays.

The other ADIF fields are in collapsible groups: station worked, QSO, my station, propagation. The QSO time can be
taken when the card opens or when it is saved; this is a setting. On the phone, with "Take the QSO time when the card
is saved" on, a clock with seconds runs in the new card, so the time does not freeze while a station is called in a
pile-up; a saved QSO always keeps its time from the log. ⌫ at the right of the callsign field (and of the log search)
clears it whole.

A saved QSO has three buttons at the bottom: delete, share (as text, with the voice note, to a messenger or e-mail)
and save.

<p>
<img src="docs/screenshots/22-call-suggest.png" width="200" alt="Callsign suggestions from the log">
<img src="docs/screenshots/23-dupe.png" width="200" alt="Dupe and worked before">
<img src="docs/screenshots/02-card.png" width="200" alt="Saved QSO">
<img src="docs/screenshots/55-keypad-compact.png" width="200" alt="Built-in compact keyboard in the card">
</p>

**Dupes (since 2.9.3).** The callsign field is coloured as you type: red — this station is in the log on this band in
this mode group (CW / phone / digital), orange — the same band, another mode, green — worked, but only on other bands.
A line under the field says which, and "Worked before" shows a bands × CW / PH / DIGI grid with the counts, like N1MM's
Previous QSOs. The key left of 1 (Ё on the Russian layout, `~` with Shift) wipes the callsign. The station's **IOTA**
field is under "All ADIF fields → Station", filled from QRZ.com, HamQTH and QRZCQ.

### Built-in keyboard

Instead of the system keyboard you can use the app's own, as in contest loggers: big keys with digits and Latin
letters, "/", "-", "." for the frequency, and ⌫. It types the callsign, frequency and RST, and the button under the
keys moves to the next field: callsign → frequency → RST sent → RST received. Name, city and comment still use the
system keyboard; the built-in one hides meanwhile.

There is a normal and a compact version; the compact one is a third lower and leaves more room for the card.
Choose in Settings → "QSO entry": System, Built-in, Built-in, compact. The choice is remembered and applies to the
normal card and to contest mode.

Gestures: swipe left across the keypad and, without lifting the finger, back right to clear the field with the cursor. Press and hold — the keys fade and
the keypad becomes a trackpad: slide sideways to move the cursor between the letters, as when holding the space bar on
an iPhone; the next key inserts there. The hold time (0.2–1.5 s) is set in "QSO entry" too.

With [CW](#cw-from-the-f1f8-keys) on and the card in CW, one more row appears above the digits (since 2.7.0):
**F1–F8** — the messages and **■** — stop sending; Stop takes two places, so all keys of the row are of one size, and
the speed is changed in the card (− 26 WPM +). **On-screen key** (since 2.7.1): choose "Straight key" or "Iambic A/B"
under "On-screen key" in the CW settings, and key buttons appear under the F1–F8 row — **·** and **—** or one **KEY**.
The key is closed while the finger is on the button; on the iambic key both buttons can be held at once. As with an
external key, a tape of the characters sent appears under the message buttons.

<p>
<img src="docs/screenshots/84-cw-keypad-row.png" width="200" alt="The built-in keypad in a QSO card in CW: F1–F8 and Stop, the on-screen key under them">
</p>

## CAT — transceiver

QSO-LOG talks to the transceiver the way N1MM, Log4OM, WSJT-X or FT8CN do: a few times a second it asks for the
frequency, mode and S-meter. While a new card is open, its frequency, band and mode follow the dial; optionally the
S digit of the RST sent follows the S-meter (59 → 57). A field changed by hand is left alone in that card, saved QSOs
never change. The card and the log show a line "TRX 14 195.000 · USB · S8".

**The link holds in the background** (since 3.8, Android). While QSO-LOG is in the background or the screen is locked, it
keeps Android from putting the app and Wi-Fi to sleep ("Transceiver connected" in the notifications, if allowed), so the frequency keeps
coming (to the QSOs from WSJT-X, to the watch). If the radio answered and then stays silent for 10 seconds (a dropped
network session, Bluetooth asleep), the program connects to it again by itself, on the phone and on the computer.

**TCI** (since 3.3) for SDRs: ExpertSDR2/3 (SunSDR, MB1), Thetis, SparkSDR. Pick «TCI (ExpertSDR / SunSDR /
Thetis)» in the radio list, give the address of the computer running the SDR program and port 40001 (ExpertSDR:
Options → TCI → Enable). The program takes the frequency, mode, transmit and S-meter, tunes the SDR, keys CW (choose
«TCI» in the CW settings: the SDR keys itself from the text) and puts the DX cluster's spots on the panorama; a click
on a spot there opens a card for that station.

**SDR panorama over TCI** (on the computer, Settings → CAT): the transceiver stays on CAT and an SDR (SDRoxide,
ExpertSDR, Thetis) on TCI serves as its panorama — both keep one frequency and mode both ways: the radio's dial moves
the waterfall, a click on the waterfall tunes the radio. Since 3.4 a Kenwood's frequency (TS-590S and others) reaches
the SDR without jerks: while the dial turns the program asks the radio only for the frequency, with almost no pause.

**The transceiver panel** (since 2.2.0) opens with a tap on that line, from the ⋮ menu or with **Ctrl+T**, the same on
the phone and the computer. It has a large frequency you drag left or right like a tuning knob (a finger or the mouse),
turn with the mouse wheel or step with ± by 10 Hz, 100 Hz, 1 or 10 kHz; a field for a frequency ("14195" or "7.074");
band and mode buttons. Since 2.9.5 on the computer a click on a digit of the frequency goes up by that digit, a
right-click goes down, the wheel over a digit tunes by it; the panel shows the frequency the radio actually went to (at
the edge of its range the number stays), and outside the amateur bands the scale turns grey instead of disappearing.
A band takes the transceiver back to where it last was on it (the first time — to the CW, SSB
or FT8 calling frequency). SSB becomes LSB below 10 MHz and USB above; FT8 and FT4 switch data mode (USB-D) on and
move to the mode's frequency. The band and mode buttons of a new QSO card, and a frequency typed as the callsign
("14025", then Enter), tune the transceiver too — this can be switched off in the CAT settings.

**Scales** (since 2.3.0). Under the frequency the panel has the S-meter on receive, and power, SWR and ALC on transmit
(ICOM and Hamlib rigctld; Kenwood and Yaesu only show that they transmit). Below it is the band scale: the CW,
narrow-band digital, beacon and SSB parts of the IARU plan in colour, the FT8 and FT4 frequencies, and a red needle
where the transceiver is. Tap the scale or drag along it, and the transceiver goes there.

The app never transmits by itself and keeps the CAT port's DTR and RTS lines low. A transceiver cannot tell digital
modes apart, so in DATA (USB-D) the card keeps FT8, FT4 or whatever digital mode it has.

Settings → "Equipment and programs" → **"CAT — transceiver"** (or a long press on the TRX badge): the model, the connection, the port speed and the CI-V address (if the radio does
not answer at the set address, the app tries the factory ones), and what the card takes. The status line shows what
the transceiver answers right now.

| Transceivers | Protocol |
|---|---|
| ICOM: IC-705, IC-7300, IC-7610, IC-9700, IC-905, IC-7100, IC-7851, IC-7800, IC-7700, IC-7600, IC-7410, IC-7200, IC-9100, IC-7000, IC-756PRO, IC-746PRO, IC-910H, IC-718, IC-706MKIIG, IC-703, IC-R8600 and others | CI-V (the address can be set by hand) |
| ICOM IC-736 and other older ICOM radios (since 3.8.4, 1200 baud; not tested on a real one) | CI-V: speed 1200, the address typed by hand (40 for the IC-736) |
| Xiegu X6100, X6200, G90, X5105, X108G | CI-V compatible; X6200 over Wi-Fi — "Icom network (LAN, Wi-Fi)", start WFSERVER in the radio (port 50001, the name and password from its screen) |
| Kenwood TS-590, TS-890, TS-990, TS-480, TS-2000; Elecraft K3, K4, KX2, KX3; FlexRadio (SmartSDR CAT); Lab599 TX-500, TX-500MP (set the TS-2000 protocol in the radio's menu) | Kenwood |
| Yaesu FT-991, FT-891, FT-710, FTDX10, FTDX101, FTDX3000, FT-950, FT-450 | Yaesu, new CAT |
| Yaesu FT-817, FT-818, FT-857, FT-897 | Yaesu, old 5-byte CAT |
| Yaesu FT-840, FT-890, FT-900, FT-990 (since 2.9.1, 4800 baud, not tried on a radio) | Yaesu FT-840 / 890 / 900 / 990 (old CAT) |
| any transceiver Hamlib knows | rigctld over the network (also wfview, SDR++, flrig) |
| any transceiver connected to DXLab Commander (Windows) | Commander directives over the network, port 52002 |
| networked ICOM: IC-705, IC-7610, IC-7760, IC-9700, IC-905 and others | Icom network (as RS-BA1 and wfview), UDP 50001 |
| any transceiver set up in OmniRig (Windows) | OmniRig, Rig 1 or Rig 2 |

Connection:

- **Phone** — the transceiver's USB cable through an OTG adapter (ICOM with a USB socket directly, others with a CI-V/CAT
  cable on a CP210x, FTDI, CH340 or PL2303 adapter; Android asks for USB permission), **Bluetooth** (a transceiver or an
  adapter paired in the Android settings, SPP profile — an IC-705, for one) or the **network** (rigctld, DXLab
  Commander, a network CAT adapter, ser2net).
- **Computer** — a **COM port** (the transceiver's USB cable or a CAT/CI-V interface; some need a CP210x, FTDI or CH340
  driver) or the **network**.

**JTDX, WSJT-X and QSO-LOG with one transceiver** (since 2.4.0). Only one program can open a COM port, so CAT used to
be switched off in the log. Now QSO-LOG shares the transceiver: switch on "Share the transceiver: a Hamlib rigctld
server" in the CAT settings. QSO-LOG keeps the port, and JTDX, WSJT-X, MSHV, GridTracker connect to it as to rigctld:
in JTDX — Settings → Radio → Rig "Hamlib NET rigctl", Network Server `127.0.0.1:4532`, PTT Method "CAT", Split
Operation "None" or "Fake It". The program sets the frequency and mode and keys the radio, while QSO-LOG still shows
the frequency, the panel and the meters. If the program closes while transmitting, QSO-LOG puts the radio back to
receive. With "Let in programs from other computers of the network", JTDX on a computer can use a transceiver
connected to the phone. A separate Hamlib rigctld (Settings → "Equipment and programs" → "Start together with QSO-LOG" → "Add Hamlib rigctld") is only
needed when JTDX must work without QSO-LOG.

**DXLab Commander** (since 2.6.0) is an addition to Hamlib for those whose transceiver is already connected to DXLab
Suite on Windows. Choose "DXLab Commander" in the list of transceivers; the address is the computer with Commander
(`127.0.0.1` on that computer), port 52002 (in Commander: Configuration → Radio → Net Serv, base 52000 + 2). QSO-LOG
takes the frequency, mode and transmit state from Commander, and the panel, the card's buttons and the band scale tune
the radio through it — together with DXKeeper, WinWarbler and the other DXLab programs. There is no S-meter or power
meter through Commander. Hamlib rigctld and the built-in drivers stay as they were.

**ICOM over the network** (since 2.7.0). IC-705, IC-7610, IC-7760, IC-9700, IC-905 and other ICOMs with a network socket
or Wi-Fi connect directly, with no computer by the radio — by the same protocol as RS-BA1, wfview and SDR-Control (UDP,
ports 50001–50003). In the radio's menu: Network → **Network Control — ON**, **Network User1** — a name and password
(Administrator rights), Control Port — 50001. In QSO-LOG: an ICOM model, connection "Network" → "Icom network (LAN,
Wi-Fi)", the radio's address, port 50001 and the same name and password. It works on a home network, on the IC-705's
own access point; no network discovery is needed. When the login fails the app says why: no answer, wrong name or
password, the radio is busy with another program. "TCP adapter" remains for CI-V through ser2net or a Wi-Fi adapter.

**Kenwood TS-590S/SG, TS-890S, TS-990S** (since 2.7.0) answer CAT only while the computer holds the RTS line on (RTS/CTS
hardware flow control); for these models QSO-LOG turns it on itself, for others there is "Keep the RTS line on" in the
CAT settings. When a Kenwood or Yaesu stays silent, the app tries the other port speeds and keeps the one it answered at.

**OmniRig** (since 2.7.0, Windows). If the transceiver is already set up in OmniRig, choose "OmniRig" and Rig 1 or Rig 2:
QSO-LOG takes the frequency, mode and transmit state from OmniRig and tunes the radio through it, together with MixW,
JTDX and other programs working through OmniRig. Since 2.9.0 the frequency is also set on radios whose OmniRig
description changes only VFO A / VFO B (before, the frequency went only from the radio to the log there).

<p>
<img src="docs/screenshots/73-rig-panel.png" width="200" alt="The transceiver panel on the phone: S-meter and band scale">
<img src="docs/screenshots/78-rig-tx.png" width="200" alt="The panel on transmit: power, SWR, ALC">
<img src="docs/screenshots/69-cat-card.png" width="200" alt="New QSO: frequency and mode from the transceiver">
<img src="docs/screenshots/70-cat-settings.png" width="200" alt="CAT settings on the phone">
<img src="docs/screenshots/71-cat-rigs.png" width="200" alt="Choosing the transceiver">
<img src="docs/screenshots/desktop-24-cat.png" width="440" alt="CAT settings on the computer">
<img src="docs/screenshots/desktop-27-rig-panel.png" width="440" alt="The transceiver panel on the computer">
<img src="docs/screenshots/desktop-29-rig-tx.png" width="440" alt="The panel on transmit on the computer">
</p>

**My transceivers** (since 3.8.4). With two radios, say HF and VHF, press "Add a transceiver" in the CAT settings. Each has
its own model, port, speed, address, keying port and PTT. Switch with the buttons in the panel, the menu item "Next
transceiver" or Ctrl+Shift+G. Only one is connected at a time.

### Transverters

Since 2.9.3: "CAT → Transverters". Set the radio's range and the frequency on the air it starts at: 28–30 MHz → 432 MHz
or 144–146 MHz → 1296 MHz. A radio in transverter mode reports the IF; the log, the scale and the cluster get the
frequency on the air (28.150 → 432.150, the 70cm band), and a spot's frequency goes to the radio converted back.

## CW from the F1–F8 keys

As in N1MM, QSO-LOG sends stored CW messages by keying the transmitter with the DTR or RTS line of a USB adapter
(CP2102, CH340, FTDI). Eight messages on **F1–F8** — CQ, exchange, "TU", my and his callsign, repeat, "?", "AGN?" —
take the card's fields: `{MYCALL}`, `{CALL}`, `{RST}`, `{NR}` (serial number sent), `{NAME}`, `{MYLOC}`. The keys work
while the QSO card (the usual or the contest one) is in CW; on a phone without a keyboard the same messages are
buttons under the frequency. **Esc** stops sending, **PageUp / PageDown** (or **Alt+↑ / Alt+↓**) change the speed
(10–50 WPM). The keys can be reassigned.

**Live keying** (since 3.2, like N1MM's Ctrl+K window): for a ragchew and anything not in F1–F8. The keyboard button
at the right of the card's CW row (or **Alt+K**) opens a line: what is typed on the screen or an external keyboard
goes on the air at once at the current speed, letter by letter, a space being the pause between words. The sent part
fades, **Backspace** takes back a letter not sent yet, **Esc** stops sending and closes the line. PTT holds between the
letters as after keying by hand. Russian letters go out in Russian Morse.

<img src="docs/screenshots/93-cw-live.png" width="200" alt="The live CW line under the messages: the typed CQ 5NN goes on the air">

**Key on an external keyboard** (since 2.7.0) — no need to carry a CW key. Choose "Straight key" or "Iambic A/B" in the
CW settings, and while the QSO card is in CW, keys of an external keyboard work as the key: left Ctrl or `[` — dot,
right Ctrl or `]` — dash (as USB paddle adapters such as Vail send them); as a straight key, the key is closed while a key
is held. The keys of the iambic and the straight key are reassigned in the CW settings too: "Assign", then press the key. The speed is that of the messages.
The card does not change: only once the key is worked in it, a tape appears under the message buttons — the characters
sent, each with its dots and dashes. "Sidetone from the speaker" in the CW settings makes the phone or the computer beep
with the key when the radio's own sidetone is not heard. cwdaemon takes only text: it gets the finished letters.
On Windows the keying is now crisp: dot and dash lengths no longer depend on the system's coarse timer.

Settings → "Equipment and programs" → **"Telegraph (CW) — DTR/RTS or cwdaemon"**: the adapter (through OTG on the phone), the key line, the speed, the
message texts, "The other line is PTT" for radios without break-in, and "Test: send VVV". If CAT uses the same
adapter (one CP2102 cable for both CI-V and the key), choose it here too — the port is shared.

**Xiegu G90** and other radios keyed by shorting to ground: the DTR and RTS pins of a CP2102 go to 0 V while sending.
Wire the pin to the dot (or straight key) contact of the KEY jack through a transistor or an optocoupler (PC817),
ground to ground, and choose the straight key in the radio's menu. If the key is closed when nothing is sent, switch
on "Invert the key line".

**CW over the network — cwdaemon** (since 2.6.0). When the transceiver is wired to another computer (Linux, Raspberry
Pi), [cwdaemon](https://github.com/acerion/cwdaemon) runs there (`sudo apt install cwdaemon`, started e.g. as
`cwdaemon -d ttyUSB0 -p 6789`), and QSO-LOG on a laptop or a phone sends it the F1–F8 messages and the speed over the
network (UDP, port 6789), as tlf and other loggers do. In the CW settings choose "cwdaemon over the network" and enter
the computer's address (`192.168.1.20` or `name:port`). Esc stops sending, Alt+↑ / Alt+↓ change the speed; cwdaemon
reports when a message is over, and the card's "sending" line goes off. cwdaemon takes "+", "-" and "~" as speed and
pause commands, so they are left out of the messages.

<p>
<img src="docs/screenshots/74-cw-card.png" width="200" alt="The card in CW: messages F1–F8">
<img src="docs/screenshots/75-cw-settings.png" width="200" alt="CW settings">
<img src="docs/screenshots/desktop-28-cw.png" width="440" alt="Messages F1–F8 on the computer">
</p>

Since 2.9.3 the computer has a **PTT lead** and a **PTT tail** (30 ms by default; PTT used to stay on for 0.7 s after a
message), and PTT can go to a **COM port of its own** and its DTR/RTS line. F1–F8 have two sets: **Everyday** and
**Contest**; the contest set works in the contest mode, they switch by themselves.

**Names of the buttons** (since 3.8.4): next to each message in the settings there is a "Name" field, shown on the button
instead of the first word of the message. The everyday and the contest sets have names of their own.

## Digital modes — WSJT-X, JTDX, MSHV

FT8, FT4 and the other digital modes are worked in WSJT-X, JTDX or MSHV. After each QSO these programs send it over
the network (UDP, port 2237), and QSO-LOG puts it into the log by itself: callsign, start and end time, frequency, mode
(FT8, FT4, JT65, Q65, MSK144…), dB reports, both locators. Name and QTH then come from QRZ.ru, as for any QSO.
Duplicates are not saved: WSJT-X reports a QSO twice (as fields and as an ADIF line), and it goes into the log once.
Plain ADIF over UDP is taken as well.

Settings → "Equipment and programs" → **“Digital modes — WSJT-X, JTDX, MSHV”** → “Take QSOs”. The status line shows whether the program is heard
(“port 2237 · hearing WSJT-X v2.7.0”).

- **Computer.** In WSJT-X: Settings → Reporting → UDP Server — `127.0.0.1`, port `2237`. A QSO is saved when you
  press OK in the “Log QSO” window. JTDX and MSHV have the same fields in their settings.
- **Phone.** WSJT-X on a computer in the same Wi-Fi network sends QSOs to the phone's address, shown in the same
  settings block. QSOs are taken while QSO-LOG is running.
- If another program (JTAlert, GridTracker) already listens on port 2237, set a multicast group in WSJT-X, `224.0.0.1`
  for one, and the same group in QSO-LOG: every program gets the QSOs.
- **Frequency and mode from JTDX** (since 2.2.0). Without CAT in QSO-LOG, while JTDX or WSJT-X controls the
  transceiver, the app takes the frequency and mode from their messages on the same UDP port: the card and the log
  show "JTDX 14 074.000 · FT8", and a new card follows it. Only JTDX can tune the transceiver then; to tune it from
  QSO-LOG too, connect both programs to Hamlib rigctld (see [CAT](#cat--transceiver)). With CAT connected the program names the card's mode only while the transceiver is on its
  frequency: once you leave FT8 for SSB, a new card opens in SSB (since 3.6.1).
- **The card on a double click** (since 2.7.1). The switch "Open the QSO card when a station is picked": a double click
  on a callsign in WSJT-X or JTDX opens the new QSO card at once — name and QTH, map, distance, "Worked before". Another
  station picked — the callsign in the card changes. When OK is pressed in WSJT-X's "Log QSO" window, the time, reports
  and locator are added to this card and it is saved with what you typed meanwhile (a note, a name). If the contact was
  not logged and the callsign was cleared in WSJT-X, the card closes. A card you are filling in yourself is left alone;
  on the computer the QSO-LOG window does not take the keyboard from WSJT-X.

<p>
<img src="docs/screenshots/72-wsjtx.png" width="200" alt="QSOs from WSJT-X on the phone">
<img src="docs/screenshots/desktop-25-wsjtx.png" width="440" alt="QSOs from WSJT-X on the computer">
</p>

## RTTY and PSK31 from fldigi

Since 3.8.4, on the computer. Settings → "Equipment and programs" → **"fldigi — RTTY, PSK31, Olivia"** → "Take contacts from
fldigi". Nothing to set up in fldigi itself: QSO-LOG asks it on port 7362. Log a contact in fldigi and it appears in the log
at once, with the frequency, mode, reports and name. Contacts logged before that are not taken: load them from fldigi's
ADIF file. "Open the QSO card for the callsign in fldigi" shows the QTH and earlier contacts as soon as you pick a callsign.
One transceiver for both: turn on "Share the transceiver" in CAT, and in fldigi choose Hamlib, NET rigctl, `127.0.0.1:4532`.
Tested with fldigi 4.2.13 on macOS.

## FT8 and FT4 on the phone

Since 3.6: menu ⋮ → **“FT8 / FT4”**. The phone decodes the band by itself, with no WSJT-X and no computer. The sound comes
from the transceiver's USB cable, from the microphone near the speaker or from the “Remote station”.

- The **waterfall** and the stations of every period: the level in dB, the message and a mark against your log — a new
  country, region, band or mode, or ✓ when worked.
- Tap a station → **“To a card”**: a new QSO with the callsign, frequency, mode and report.
- The **bands** at the top tune the transceiver to the FT8 or FT4 frequency (needs CAT).
- When the phone's clock is off the air, a hint appears with an “Adjust” button.

**Transmit is experimental.** It has not been tried on real transceivers yet, so it is switched on by hand every time and
says so. It needs CAT on the phone and the transceiver's USB sound. Then it works as in WSJT-X: “Call” or CQ, the exchange
goes by itself and a finished QSO is logged. With no answer it stops by itself: after 6 calls of a station or 15 CQs.
“Stop”, leaving the screen, a sound failure or a lost CAT link return the transceiver to receive. Start with low power on a
dummy load and switch on the transceiver's time-out timer (TOT).

<p>
<img src="docs/screenshots/95-ft8.png" width="200" alt="FT8 on the phone: the waterfall and the stations marked against the log">
</p>

## FT8 and FT4 on the computer

Since 3.7: menu Transceiver → **“Receive FT8 / FT4”**. A waterfall, the stations of every period marked against the log (new
country, region, band, mode or already worked), a button that opens a contact card. The sound comes from the same input as
the “Remote station”. With CAT on, the band buttons set the FT8 or FT4 frequency. The section **only receives**: it cannot
switch the transmitter on. Works on Windows, macOS and Linux, the Raspberry Pi included; without a window — `qso-log-cli ft8`.

**Read about the risks.** The program shows this list before the first start and does not receive until you accept it.

- A speaker output, mixed-up pins, a voltage between the cases and RF from the antenna can damage the sound card, the USB
  port, the computer or the transceiver. Take the sound from USB or a line output and connect with the power off.
- Some transceivers and cables start transmitting when a program opens the COM port (RTS and DTR) or when VOX is on. Connect
  for the first time at low power into a dummy load and set the transceiver's time-out timer.
- If the transceiver's sound card is the system's output, computer sounds may go on the air.
- WSJT-X, JTDX and SDR programs use the same port and sound card and disturb each other when run together.
- The decoder misses some stations and now and then gets a callsign wrong; the computer's clock must be right.
- The feature is new and comes “as is”, with no warranty: the station's owner answers for the connection and the operation.

<img src="docs/screenshots/desktop-60-ft8.png" width="440" alt="FT8 on the computer: the waterfall and stations marked against the log">

## Remote station

Since 3.6. The transceiver is wired to the computer at home, and you listen to it and tune it from the phone. Receive only
and in the home network only: the phone cannot transmit, and there is no connecting over the internet.

1. On the computer: Settings → “Equipment and programs” → **“Remote station”**, switch it on and choose the input the
   transceiver's sound comes to (“USB Audio CODEC” of transceivers with USB). The level bar should move with the air.
2. On the phone: ⋮ → **“Remote station”**, enter the address and the code from the computer's screen, press “Listen”.

The phone shows the frequency, mode and S-meter; the panel changes the frequency, band and mode (CAT must be on at the
computer). The sound goes on in the QSO card, in other apps and with the screen off. The frequency and mode go into a new
QSO, and the sound can be decoded in “FT8 / FT4”. The sound and commands are encrypted; “New code” lets go of every phone
with the old one.

### How to connect the sound and not mix up the jacks

**USB** is best: when the transceiver is joined to the computer by USB and sends its sound over it, no other wires are
needed. For a transceiver with no USB sound use an external USB sound interface for digital modes. The line input works too,
but before its first use the program asks you to check the jacks: a mistake can burn the sound card's input.

| | Transceiver | Computer |
|---|---|---|
| **Right** | the receiver's line output: ACC, DATA, LINE OUT, AF OUT (see the transceiver's manual for the pin) | the LINE IN jack, usually the blue one |
| **Never** | the speaker and headphones: EXT SP, SPEAKER, PHONES; the transmit and power pins: MIC, MOD IN, PTT, 13.8 V | the MIC jack (pink), a laptop's combined headset jack |

1. Switch off the transceiver and the computer, disconnect the antenna.
2. Connect the cases of the transceiver and the computer to the earth.
3. Connect the cable, better through a 1:1 600 ohm isolating transformer: it separates the grounds and removes the hum.
4. Switch everything on, set a low input volume in the system and raise it until the level bar moves with the air without
   reaching the end.

Disconnect the antenna in a thunderstorm. The same goes for the phone: for FT8 feed the transceiver's sound by USB, not into
the 3.5 mm headset jack, which is made for the weak signal of a microphone.

<p>
<img src="docs/screenshots/96-remote.png" width="200" alt="Remote station on the phone: frequency, S-meter, volume">
<img src="docs/screenshots/desktop-44-remote.png" width="440" alt="Remote station on the computer: address, code and sound input">
</p>

## Watch and widget

**Wear OS watch**: a separate app ([how to install](#wear-os-watch)). Five pages, swiped sideways:

- UTC time, SFI, A and K, conditions by band by day and night, today's QSOs;
- **the last QSOs and logging by voice** (since 3.8). Tap "By voice" and spell the callsign: Alpha, Bravo… or the Russian
  words, digits as numbers, "stroke P". The phone checks it against the log and the watch shows the callsign, the name,
  the frequency from the radio and the date of the last QSO. "Log" saves it with the exact time, "Again" listens once
  more, "ABC" types it. Not understood — "To the phone": a notification opens a card with the time you heard the station.
  Handy portable or in the car: hands busy, the phone in a pocket;
- the last spot the phone's DX cluster alerted about;
- the transceiver: frequency, mode, S-meter (while QSO-LOG is open on the phone). Since 3.7 the watch controls it too: the crown
  or bezel changes the frequency by the chosen step, − and + the frequency or the band, a tap on the mode switches it;
- the “Say the callsign” timer: the watch vibrates every 5, 10 or 30 minutes.

There is a tile too. The time, the conditions and the timer work without the phone.

**The home screen widget**: UTC time, conditions, today's QSOs and a “+ QSO” button. Since 3.8 a taller widget also
shows the last three QSOs; a tap opens one. A long press on the QSO-LOG icon opens
shortcuts: a new QSO, the DX cluster, the callsign search.

<p>
<img src="docs/screenshots/97-watch.png" width="440" alt="QSO-LOG on the watch: conditions, the last spot, the timer">
<img src="docs/screenshots/98-widget.png" width="300" alt="The widget on the phone's home screen">
</p>

## DX cluster

Since 2.8.0. ⋮ menu → **"DX cluster"** (on the computer also the "File" menu). The cluster is a network of servers where
hams report stations on the air. The app logs in to a server with your callsign (no password) and shows the spots,
newest first: frequency and mode, callsign, country, distance, comment, who spotted it and how long ago. The connection
stays while the cluster screen is open and for a few minutes after, so that after a QSO with a station from the list
you come back without reconnecting.

Since 3.3 **«By the radio»** shows the spots of the band and mode the radio is on (CAT), and the chain-link button
disconnects the cluster from the server and connects it again.
Since 3.4 the **«By frequency»** button orders the spots by frequency (low to high) instead of arrival; the choice is kept.
Since 3.5 **«One line»** shows each spot in a single line, and the distance to Russian stations is counted to the centre
of their region.

**The bandmap** (on the computer, the Service menu) shows the band as a scale: spots at their frequencies and the
transceiver's line. Since 3.8 it has **your own marks** ◆ too: you typed a callsign and moved off the frequency without
logging — the station stays on the scale (10 minutes, set in the cluster settings). A click takes the radio back to it
with that callsign. No mark is left once you typed the received number, report or a comment; it goes when the QSO is logged.

Every spot is checked against the log:

- **new country** (yellow) — no QSO with this DXCC entity yet;
- **new on 17m** — the country is worked, but not on this band;
- **new mode** — not in this mode: CW, phone or data;
- **✓ in log** (pale) — this callsign is already worked on this band.

On top are chips of the bands that have spots, of the modes (CW, SSB, DIGI) and "New only". **A tap on a spot** opens
the usual "New QSO" card with the callsign, frequency, band and mode, and with CAT connected tunes the radio ("Radio:
14023.5 CW"). A long press opens only the card. After the card is saved or closed the app comes back to the list.

At the bottom are **"Post a spot"** (the callsign, the frequency — from the radio when connected — and a comment go to
the cluster) and **"Command"**: what the server sent and a line for commands (`sh/dx 50`, `set/filter` and others).
The gear on top holds the cluster settings: a server from the list (DB0SUE, GB7DXC, NC7J, Reverse Beacon Network) or
your own `address:port`, the login callsign (yours by default), whether to tune the radio and how long to keep spots.
The same settings are in "Callbooks and online logs" → "DX cluster".

<p>
<img src="docs/screenshots/85-dx-cluster.png" width="200" alt="DX cluster: spots marked against the log">
<img src="docs/screenshots/86-dx-settings.png" width="200" alt="Cluster settings">
<img src="docs/screenshots/desktop-34-dx-cluster.png" width="440" alt="DX cluster on the computer">
</p>

**Notifications** (since 2.9.1, the cluster's gear → "Spot notifications"): callsigns on the watch list (`3Y0J VP8*`),
a new country, a new region of Russia, a new band for a country. The spot list also marks "new region". The phone can
keep the cluster in the background; on the computer the system shows the notification. Since 3.8.3 you can
choose the bands and modes and set quiet hours, and on Android "Tune to it" in the notification tunes the transceiver.
**The QSO map** shows spots
(at the country's centre) and the **grey line**, the night side of the Earth now.

## Propagation

Since 2.9.2: Statistics → Propagation (the button on the dashboard, the ⋮ menu; on the computer View → Propagation or the
indices in the status bar). Everything is seen **from the QTH locator of the station in use**: day or night and when
the sun rises or sets; the MUF of the nearest ionosonde (prop.kc2g.com) and up to which band long paths are open;
D-RAP absorption and aurora probability near you; fresh M/X flares by day. Also the N0NBH band ratings (hamqsl.com)
by day and night, SFI, sunspots, K and A, the Kp forecast for 3 days, the F10.7 flux for 30 days and the day's flares
(NOAA SWPC); **what is heard at your place** — receivers of your grid square for 15 minutes on PSK Reporter by band and
by eight directions from your QTH; **who hears you** — your callsign for an hour (since 3.8.4 your WSPR too, from WSPRnet through wspr.live); the **NCDXF/IARU beacons** on air now
with distance and bearing (a tap tunes the radio); VHF aurora and sporadic E. The **QSO map** gets the layers "Hears
me", "MUF", "Absorption" and "Aurora". PSK Reporter and wspr.live are asked at most every 5 minutes; they get only your
callsign, and PSK Reporter also the two letters of your locator.

## Satellites

Since 3.8.4. Menu ⋮ → "On the air" → **"Satellites"**; on the computer View → Satellites or Ctrl+Shift+S. The passes of the
amateur satellites over the QTH locator of the station in use for a day ahead, in UTC.

- **The list**: when the pass is, how long until it, where the satellite comes from and goes to, how high it rises.
  "Workable" are those people make contacts through now, "All" is the whole amateur list; "above 20°" hides low passes.
- **A pass**: the path in the sky, the time and azimuth of rise and set, the uplink and downlink, the Doppler shift on receive.
- **"New QSO via …"** opens the usual card with `PROP_MODE`, `SAT_NAME` (as LoTW lists it), the uplink band and frequency,
  `BAND_RX` and `FREQ_RX` filled in. The frequencies are the middle of the transponder, correct them to yours. CAT does not
  change such a card: the radio shows only one of the two frequencies.
- **"Show on the map"**: the track on the QSO map for an hour and a half ahead and where the satellite is now.

The app computes the passes itself; the internet is needed once a day for the orbits (CelesTrak) and once a week for a
satellite's frequencies (SatNOGS DB, CC BY-SA 4.0). Neither gets your callsign or locator. Doppler is only shown: the app
does not retune the radio.

<p>
<img src="docs/screenshots/desktop-62-satellites.png" width="640" alt="Satellites: the passes, the path in the sky, the frequencies and the track on the map">
</p>


## Contest mode

Contests need speed, so there is a separate mode. Switch it on in the ⋮ menu (below "Reference and calculators") — **CONTEST MODE**
(also in Settings → "Contests", or Ctrl+K on a keyboard).
It turns off every time the app starts, so you don't keep your everyday log in it by accident.

Under the switch you choose what to send:

- **Serial number**: sent as 001, 002… and incremented after every logged QSO.
- **Fixed code**: the same every time: district, region, zone (MO69, EU, 16).

- **Exchange QTH locators** (VHF contests, since 2.4.0): the card gets "My locator" and "Their locator". Yours
  comes from "My station"; working portable, type it in the card and it stays for the next QSOs. The other station's
  locator is filled in when you have worked it before (in an earlier tour or anywhere in the log), and QRZ.ru does not
  overwrite it. The distance to the station shows under the fields. The ЕРМАК / Cabrillo report puts the locators
  after the serial numbers: `… 59 005 LO65FR RA9DEMO 59 017 MO06HU`.

<p>
<img src="docs/screenshots/80-contest-grids.png" width="200" alt="Contest card with locators">
<img src="docs/screenshots/desktop-30-contest-grids.png" width="440" alt="Contest card with locators on the computer">
</p>

In this mode "Add QSO" opens a simplified card: callsign, exchange sent and received, RST. The received exchange can
be anything: 015, MO69, EU, ABCD, 20. RST is filled in (59 or 599) and can be folded into one line. Band and mode are
in the header and change with a tap.

At the bottom is the built-in keyboard. The fastest way:

1. Type the callsign and press "→ Exch".
2. Type the received exchange and press "Log". The QSO is logged with the UTC time of that moment, and the next card
   opens with a new serial.

While you type the callsign, matching calls from the log appear. After logging, "✓ CALL logged" shows briefly, and the
QSO appears in "Latest QSOs" under the card; a tap opens it for correction. The header shows QSOs so far and in the
last hour. A dupe on the same band and mode turns the button red on the first press and is logged only on the second.
Without a received exchange the QSO is not logged: the contest robot would not count it anyway.

Swipe right to left = "Log". Swipe left to right goes back through the contest QSOs to fix one; a card you started is
kept and comes back when you swipe forward. Contest QSOs are flagged in the log, and the exchanges are stored in the
standard ADIF fields `STX_STRING` and `SRX_STRING`, which the Cabrillo and ЕРМАК reports use.

<p>
<img src="docs/screenshots/46-contest-card.png" width="200" alt="Contest card">
<img src="docs/screenshots/53-contest-keypad.png" width="200" alt="Contest card with the built-in keyboard, dark theme">
<img src="docs/screenshots/47-contest-log.png" width="200" alt="Contest QSOs in the log">
</p>

### Contest book

While CONTEST MODE is on, the ⋮ menu has **"Contest book"**. Add each contest you work there: its **name** and
CONTEST **code** (goes into the ЕРМАК/Cabrillo header), **start and end** in UTC, and **tours** for minitests — tour
length in minutes and how many (e.g. 12 tours of 10 minutes; the end then follows from the last tour). With **"Reset
dupes with each new tour"** the same station can be worked again in every tour.

Every QSO from the contest card gets the chosen contest, its code (ADIF `CONTEST_ID`) and the tour number. The log
header and the card show the contest, the current tour and the time left; the QSO count and rate are for that contest
only. Dupes count over the whole contest, or within the current tour when they reset. The ЕРМАК/Cabrillo export with
"Contest-mode QSOs only" lets you pick the contest: only its QSOs go into the file, with its CONTEST code.

<p>
<img src="docs/screenshots/64-contests.png" width="200" alt="Contest book">
<img src="docs/screenshots/65-contest-edit.png" width="200" alt="New contest: minitest tours">
<img src="docs/screenshots/66-contest-tour.png" width="200" alt="Tour and timer in the log header">
</p>

## Keyboard only

A whole outing or contest can be done without touching the screen: on the computer with its keyboard, on a phone or
tablet with an external one (Bluetooth or USB OTG). Handy in the field: phone on a stand, small keyboard on your lap.
With an external keyboard attached, the built-in on-screen keyboard hides and the cursor is in the callsign.

All the keys below are the defaults: any of them can be replaced in Settings → "Interface" → "Assign keys"
(since 2.2.0), and the key list (F1) then shows yours.

It works as in classic loggers (on the phone since 0.40.0, on the computer since 2.0.0): **Space** goes round the fields: callsign → RST sent →
RST received → callsign again (in a contest RST is skipped: callsign ↔ received exchange). **Enter** in any field,
the callsign included, logs the QSO and opens a new card. **Alt+W** or **Ctrl+Esc** wipes the card when the station
fades into QSB: callsign, data and reports are cleared, the cursor is in the callsign. **Esc** closes the card (if
something is typed it asks; Enter closes). **Ctrl+D** on a saved QSO or a log record deletes it, Enter confirms. With
a keyboard attached, the "Add QSO" button shows "Ctrl+N · F9". **Delete** on a log record deletes it too. Made a
typo? **↑** in an empty callsign opens the QSO you just logged; Enter saves it and brings you back to a new card.

Keys by screen. On macOS use ⌘ instead of Ctrl.

**Everywhere**

| Key | Action |
|---|---|
| Ctrl+N or F9 | new QSO |
| Ctrl+E | fix the QSO just logged |
| Ctrl+F | search the log; Enter in the search — new QSO with the station found, ↓ — to the list |
| Ctrl+H | search history |
| Ctrl+D · Ctrl+M · Ctrl+, | dashboard (Ctrl+D on a selected record deletes it) · QSO map · settings |
| Ctrl+K | CONTEST MODE on or off |
| Ctrl+R | sync with the Google Sheet |
| Ctrl+Shift+E | export the log to ADIF |
| F1 (on Android also Ctrl+/) | list of all keys |

**Sections and tools** (since 2.9.6; not from an open card — save or close it first)

| Key | What it does |
|---|---|
| Ctrl+Shift+C | DX cluster |
| Ctrl+Shift+P | propagation |
| Ctrl+Shift+S | satellites |
| Ctrl+Shift+A | awards |
| Ctrl+Shift+R | reference and calculators |
| Ctrl+U | online logbooks: LoTW, eQSL, Club Log, QRZ.com, HAMLOG |
| Ctrl+Shift+L | LoTW confirmations |
| Ctrl+O | import the log from ADIF |
| Ctrl+Shift+F | select part of the log |
| Ctrl+B | back up the log |
| Ctrl+Shift+T | the log as a table or a list (computer) |
| Ctrl+Shift+N | next own station (round) |
| Ctrl+Shift+G | next transceiver (round) |
| Ctrl+K on Windows and Linux, ⌘K on a Mac | all commands by name, with their keys on the right (computer; on a phone Ctrl+K is CONTEST MODE) |

**DX cluster** (since 2.9.6)

| Key | What it does |
|---|---|
| ↑ ↓ | through the spots (the chosen one outlined) |
| Enter | tune the radio and open the card |
| Shift+Enter | the card without tuning the radio |
| S | own spot |
| 1…9 · 0 | band (the n-th of those with spots) · all |
| F5 in Propagation | refresh |

**Log**

| Key | Action |
|---|---|
| ↑ ↓ | through the rows (the current one is outlined) |
| PgUp · PgDn · Home · End | 10 rows, first, last |
| Enter | open the row |
| Space · Ctrl+A | select the row · select all (for export) |
| Delete · Ctrl+D | delete the row or the selected ones: a dialog asks, Enter deletes (undo is offered after) |
| Esc | clear the selection; on the computer with nothing selected — the compact two-line log, again — the usual rows (since 2.7.3) |

**QSO card**

| Key | Action |
|---|---|
| Space | round the fields: callsign → RST sent → RST received → callsign (a contest QSO: callsign ↔ received exchange) |
| Enter | from any field — log; in a new card — log and open the next one |
| Tab · Shift+Tab | next and previous field |
| ↑ | in an empty callsign — fix the last QSO |
| Alt+W · Ctrl+Esc | wipe a new card (band, mode and frequency stay), the cursor goes to the callsign |
| Esc | close the card (with changes it asks, Enter closes) |
| Ctrl+D | delete the saved QSO (Enter confirms) |
| F2 · F3 · F4 · F5 | to callsign, frequency, RST sent, RST received |
| F6 | current UTC time |
| F7 | voice note: start or stop |
| F8 (on a Mac also ⇧⌘S) | save and open the next |
| F12 (on a Mac also ⌘S) | save |
| Alt+1…9 · Alt+Shift+1…9 | band · mode (the n-th switched on) |
| Shift+Enter | new line in the comment |

**Contest mode**

| Key | Action |
|---|---|
| Space | callsign ↔ received exchange (RST is skipped) |
| Enter · F12 | log the QSO from any field |
| ↑ · PgUp | previous QSO (↑ in an empty callsign) |
| PgDn | next QSO |
| Alt+W · Ctrl+Esc | wipe the card |
| Esc | close the card |

**Search history**

| Key | Action |
|---|---|
| ↑ ↓ · Enter | through the rows · open with the map |
| Space · Ctrl+A | select the row · select all |
| F | add to or remove from favourites |
| E | edit (the selected ones at once) |
| N | new QSO with this station |
| M | all on the map or as a list |
| Delete | delete from the history |
| Esc | back |

**Dashboard**: 1 · 2 · 3 · 4 — 7 days, 30 days, year, all time; Esc — back.

On small keyboards without F keys, commands typed in the callsign field help. Type a command instead of a callsign and
press Enter or Space; the app switches band, mode or frequency and clears the field:

| Type | Result |
|---|---|
| `20m` or `20`, `70cm` or `70` | band |
| `CW`, `SSB`, `FT8`, `FM`… (`USB` and `LSB` mean SSB) | mode |
| `14195` or `14.195`, `7074` | frequency in kHz or MHz, the band follows |

A command can't be mistaken for a callsign: a callsign always has both letters and digits.

The whole list is the first reference tab, **"Keys"**, and the **"Key list"** button in Settings → "QSO entry"; on a
phone both open without a keyboard attached. The ⋮ menu has a "Keys" item (on a phone when a keyboard is attached),
and the shortcuts are shown in the menu items. On a Mac press the F keys with fn unless "Use F1, F2, etc. keys as standard function keys" is
on in the keyboard settings.

<p>
<img src="docs/screenshots/56-keyboard-keys.png" width="200" alt="Key list on the phone">
<img src="docs/screenshots/desktop-18-keys.png" width="440" alt="Key list on the computer">
</p>

## My stations

Since 2.8.0. Home, portable, club — each station has its own callsign, QTH locator, town, power and station fields
(OPERATOR, MY_RIG and others). Settings → **"My stations"** → "Add a station": the new one takes the callsign and fields
of the station in use and goes into use at once — fill in its fields below and give it a name ("Home", "Portable").
A tap on a station in the list puts it into use; "Delete station" is at the bottom, its QSOs stay in the log.

The station in use goes into every new QSO. Its callsign is under the logo with an arrow ▾. Since 2.9.0 a tap shows
the settings of the station in use — QTH locator, QTH, power, radio, antenna and other fields (a tap on it opens the
settings) — the other stations to switch to, and "Set up stations…". With two or more callsigns among the stations a
**"Station: …"** chip appears under the sorting — the log with only the QSOs made under the chosen callsign, with their
count. Since 2.9.0 the log follows the station: pick another one and the log shows its QSOs, after a restart too;
"Station: all" in the chip shows every QSO again.

**Locator from the location** (Android only). Under the QTH locator field is "Take the locator from the location".
The first time Android asks for the permission. The locator comes from the phone's location at start, when the station
is chosen and when a QSO card opens (at most every 10 minutes), and is shown next to the callsign under the logo:
"UA3DEMO/P · KO96bh ▾". A card opened before the coordinates came gets the new locator too.

Online logbooks with several callsigns: LoTW gets only the QSOs of the callsign in the `.p12` certificate (each place
with its own locator), eQSL — of the eQSL account's callsign, Club Log and QRZ.com — of the station in use. The other
QSOs are skipped and the app says how many.

<p>
<img src="docs/screenshots/87-station-picker.png" width="200" alt="Choosing the station under the logo and the Station filter">
<img src="docs/screenshots/88-stations.png" width="200" alt="My stations: the locator from the location">
<img src="docs/screenshots/desktop-35-stations.png" width="440" alt="Two stations on the computer">
</p>

### Listener (SWL)

Since 2.9.5. The "Listener (SWL)" switch in "My station": the callsign field takes the listener number (`R3A-1234`) and
the station's QSOs are logged as reports. In the card, "Heard (callsign)" is the station heard, "Worked" (in place of
"RST rcvd") is whom it was working, "My RST" is your report; the card layout stays the same. The log shows
"SWL 59 · with R0DEMO", ADIF gets `SWL=Y` and `APP_QSOLOG_SWL_WITH`. Reports do not go to LoTW, eQSL, Club Log, QRZ.com
and HAMLOG; QSL labels print as SWL reports. Keep two stations, your own and the listener's, and switch under the logo.

To add a listener number next to your callsign: click your callsign under the logo (on a computer also in the status bar,
the table view included) → "Add a station (callsign, club, SWL)…" → switch on "Listener (SWL)" and enter the number.
Switch there or with Ctrl+Shift+N (⌘⇧N), round. While the listener's station is in use, **SWL** shows next to the
callsign (since 2.9.6).

## Log

QSOs are grouped by day, newest first. A row shows callsign, time, frequency, mode, RST, distance, name and city.
A microphone icon means the QSO has a voice note.

- QSOs logged without internet are filled in from the callbooks by themselves, every two minutes, once the internet
  is back (the «Fill in» item was removed in 3.3).
- **Deleting several QSOs** (since 2.9.5): select them with a long press (on a computer ⌘/Ctrl-click, in the table also
  Shift-click for a range) and press the bin or Delete; the message after it offers to undo.
- QSOs uploaded to HAMLOG have a purple dot next to the ADIF and CSV export dots (since 2.9.6, a stripe before; the colour is in "Custom theme"). On a computer, hover over the dots to see where and when a QSO went.
- **Search** looks in callsign, name, city, locator and comment. If the callsign is not in your log, the app looks it up
  on QRZ.ru and opens a new card with what it found.
- If the search narrows to one station you know, the bands you worked it on are shown under the search, with the last
  QSO on each. "Add QSO" then opens a card with its name and city.
- **Sorting**: by date, distance, callsign or band. A second tap on the same button reverses the order.
- A QSO saved without internet has a ⟳ button. Tap it when you are online and the QRZ.ru data is filled in.
- Select several QSOs with a long press (on the computer also Ctrl-click or ⌘-click) and export them with "Export".
  The filter button next to it selects the QSOs of a period, bands and modes (since 2.5.0).
- A QSO is deleted only from its card. The app asks first, and after deleting you can still tap "Undo".
- The ⋮ button in the top right opens the menu: awards, search history, export and import, reference, settings.
- **Your own menu and buttons** (since 3.8): Settings → "Interface" → "Menu setup" (or a long press on ⋮). Remove
  items with ⊖, drag them into your order, rename the sections; everything removed is listed under "Not in the menu"
  with a note and comes back with one tap. A long press on the bottom bar changes its buttons: up to six, any function
  of the menu. On the computer the same buttons sit in the bottom line of the window.
- **"Features"** (since 3.8) in the menu: what the program can do, described, with a search and a way to open each function.
- **The QSO map's buttons** (since 3.8): the setup icon in the map's header chooses which stand above the map and their order.
- **Propagation sources** (since 3.8): each block names the site its data comes from; a tap opens it.
- **The bottom bar on the phone** (since 2.9.1): Log · Cluster · Map · Statistics. On the computer — the File · Edit ·
  View · Radio · Tools · Help menus, **⌘K / Ctrl+K** to find any command by name, and a **status bar** at the bottom:
  radio, cluster, activation, conditions, today's QSOs, callsign.
- **Filter** (since 2.9.1), the chip next to "Station": QSOs not yet sent to LoTW, eQSL, Club Log or QRZ.com; the paper
  QSL queue (to send, received); band and mode. "Save as My filter" keeps the search, station and filter by name.
- **QSL labels** (since 2.9.1): pick QSOs → Export → "Print QSL labels" (A4, 3 × 8 labels of 70 × 37 mm) and "Mark: QSL
  sent". The phone prints through Android's print service, the computer opens the page in the browser.

## Portable and activation

Since 2.9.1. Settings → "Portable and activation": the program (POTA, WWFF, SOTA, IOTA, RDA or your own), the
reference and "Start activation". Every new QSO gets MY_SIG, MY_SIG_INFO and its program's field (MY_POTA_REF,
MY_WWFF_REF, MY_SOTA_REF, MY_IOTA, MY_CNTY). The log shows "Activation POTA RU-0001 · QSOs: 12" with "Finish", which can
pick the activation's QSOs and open the ADIF export.

## Awards

Since 2.9.1: Statistics → Awards. DXCC, WAZ, WAS, regions of Russia and RDA — worked and confirmed (paper QSL, LoTW or
eQSL), by band, and what is missing; counted from the log, offline.

**RDA** (since 3.6) follows the rules of 01.01.2026: the HF bands, confirmed by a paper QSL or a HAMLOG HQSL (tick “QSL received”
in the QSO); LoTW and eQSL do not count. The district goes into the “District” field: the app shows its name, and for an abolished
one suggests the new code. In the DX cluster stations in districts not yet worked are marked “new RDA” when the spot's comment
has the district. The award page has a table of districts by bands and modes and an ADIF file for rdaward.ru.

<img src="docs/screenshots/desktop-41-awards.png" width="440" alt="The RDA award: districts by bands and modes">

The dashboard shows the band **conditions** (SFI,
sunspots, A and K from hamqsl.com, hourly).

## Dashboard

The log in charts: ⋮ menu → "Dashboard". Everything is counted on the device, without internet.

One row of filters at the top applies to all charts: period (7 days, 30 days, year, all time), band and mode
(all or one), and "Contest" — only contest-mode QSOs.

| Block | What it shows | Forms |
|---|---|---|
| Summary | QSOs, callsigns, DXCC entities and continents, active days and per-day average, best day, longest QSO | numbers |
| QSOs over time | per day, week or month (picked for you or by hand), empty days shown | columns, line, running total, columns split by band |
| Bands | QSOs per band, in frequency order | bars or ring |
| Modes | SSB, CW, FT8… | bars or ring |
| When you are on the air | heat map: weekday × UTC hour | — |
| Most worked | the 10 callsigns with the most QSOs | bars |
| Countries | every DXCC entity in the log: QSOs, callsigns, continent, bands, last QSO; by QSOs, A–Z or recent | list with bars |
| Continents | by callsign prefix, from cty.dat | bars |
| Distance | QSOs up to 100 km, 100–500 km and so on to 10,000 km and beyond | bars |

A tap on a column, point or cell shows the exact number. The charts use the app's colours: QSO-LOG blue first, then
amber, green, violet and rose. A band keeps its colour whatever the filter. The palette was checked for colour-vision
deficiencies in the light and dark themes.

<p>
<img src="docs/screenshots/50-dashboard.png" width="200" alt="Dashboard: summary and QSOs over time">
<img src="docs/screenshots/52-dashboard-share.png" width="200" alt="Mode shares and heat map">
<img src="docs/screenshots/60-dashboard-countries.png" width="200" alt="Countries">
</p>

## Search history

⋮ menu → "Search history". Every callsign you look up — in the log search or in the "New QSO" card — lands here by
itself. It is a lookup cache: no QSOs come from it, and it is not counted. If you already have QSOs with the station,
the row says "in the log: N QSO". Each entry shows where the data came from (QRZ.ru, the QRZ.ru site, QRZ.com or
HamQTH) and when.

Switch the history on on its screen (⋮ menu → "Search history"); the app explains first what it is for. The main use is working
without internet: when QRZ.ru or QRZ.com don't answer, the new QSO card is filled from the history (marked "From the
search history"). The entries stay on the device.

What you can do:

- open an entry: map with the path from you to the station, distance, bearing and back bearing, name, QTH, locator,
  RDA, zones; "New QSO" creates a QSO with this data;
- star it — favourites are always at the top;
- sort (newest, by callsign, nearest, by country) and filter: favourites only, by source, only with a position, text search;
- see all entries on one map, favourites in amber; a tap on a label opens the entry;
- edit one entry or several at once (long press or the select button): filled fields change in all selected entries,
  empty ones stay as they are; delete one or several.

<p>
<img src="docs/screenshots/57-history.png" width="200" alt="Search history">
<img src="docs/screenshots/58-history-map.png" width="200" alt="Search history on the map">
<img src="docs/screenshots/59-history-entry.png" width="200" alt="History entry with map and distance">
</p>

## Station data

The app looks for the other station's name, city and position in seven places. All of them are set up
in Settings → "Callbooks and online logs" → "Station data sources".

**Latin letters** (since 3.3): «In Latin letters (as in a passport)» writes the callbooks' name, QTH and region in
Latin letters by the Russian passport rules (Щукин → Shchukin), the country by the DXCC list. Saved contacts stay as
they are.

1. **QRZ.ru XML API.** The main way, meant by QRZ.ru for logging programs. QRZ.ru issues a separate API login:
   on qrz.ru open your personal data, section "XML API", "Create account"
   ([direct link](https://www.qrz.ru/personal/settings/apiuser)); give your callsign and the program name, QSO-LOG.
   The API gives no RDA district, so for a Russian callsign the app also reads it from the public callsign page.
2. **QRZ.ru site account.** A fallback without API access: your qrz.ru e-mail and password; the app reads the
   callsign page. It breaks if the site changes its layout.
3. **QRZ.com XML API** (since 2.7.2). The QRZ.com callbook through its interface for programs (xmldata.qrz.com),
   with the same username and password as on qrz.com. The full record — name, city, locator, position, CQ/ITU zones —
   comes with the QRZ.com "XML Logbook Data" subscription; without it only the name and the country come and the next
   callbooks, the QRZ.com site for one, add the rest. "Check login" shows until when the subscription runs.
4. **QRZ.com site.** For callsigns QRZ.ru doesn't know. Your QRZ.com login (callsign or e-mail) and password; a free
   account is enough. Gives name, address, country, locator, position and CQ/ITU zones. Two-factor login is not supported.
5. **HamQTH callbook** (since 2.7.0) — a free hamqth.com account: name, QTH, locator and position.
6. **QRZCQ** (since 2.7.0) — the qrzcq.com callbook; it answers programs only for premium members.

Since 2.7.2 every callbook with an account is asked at once, so the card fills in as fast as the slowest of them, not
the sum. The answers are used strictly in the order of the list, whoever answers first: the data come from the first
callbook in the list that knows the callsign, and a missing QTH or position is added from the next ones (QRZ.com,
HamQTH, QRZCQ). The QRZ.ru site is the same database as its API: it is asked only when the API is not set or failed.

7. **HamQTH by prefix.** Asked together with the rest, used when no callbook knows the callsign. No account needed, but only country, region and CQ/ITU zones. The distance is then to the centre of the
   region and marked "≈". Can be switched off.

Without internet the QSO is saved anyway; fill in the data later with ⟳.

**Data from the previous QSO** (since 2.7.3). The switch "Take the data from the previous QSO" at the top of
"Station data sources", off by default. When the station was worked before, the name, QTH, country, locator, region and
zones come from the latest QSO with it that has them, and the callbooks are not asked: the card fills at once, offline
and with your earlier corrections. The callsign must match exactly: UA3DEMO and UA3DEMO/P are different stations. When
the callsign was not worked, the callbooks are searched as usual. The card says "From the log: QSO of 25.09.2026", and
"From callbooks" asks them: their answer replaces the log's data, and what they do not know stays from the log.

<img src="docs/screenshots/89-card-from-log.png" width="200" alt="The card filled from the previous QSO">

**First name only** (since 2.9.0). The switch "Record the first name only" in the same section: only the first name
goes into the card, without the patronymic and the surname — "Ivan", not "Ivan Petrovich Demonstrov".

**The station's photo** (since 2.9.0). When the station has a photo on QRZ.ru or QRZ.com, the card shows it next to the
name while the card is open; a tap enlarges it. The photo is saved nowhere — neither in the log nor in the history.
Since 3.8 an old QSO without a photo has a **"Find photo"** button: it looks on this device first (the search history,
other QSOs with the station), then in the callbooks if you are logged in to QRZ.ru, QRZ.com or HamQTH.

**QTH on the map** (since 2.9.0). When the callbooks gave no QTH, the "Station" card offers "Find the QTH on the map"
(always while editing with ✎). Type the town's name — the search uses OpenStreetMap, only the typed name is sent — pick
it in the list or click the map: the name goes into QTH and the point's 6-character locator into the card; distance and
bearing are recalculated.

## Voice notes

Sometimes it is easier to say than to type. Recording starts in three ways: hold "Add QSO" (release — the card opens
with the note); tap the microphone on that button and tap again to stop; or tap the microphone in the header of a new
card (F7 on a keyboard). Play the note with ▶ next to the callsign; share or delete it from its ⋮ menu.

## Distance and maps

Distance and bearing are counted from your QTH locator. The card shows the great-circle path; "Map" opens it full
screen. On an expedition you can change the locator in the QSO itself. "QSO map" in the ⋮ menu shows all stations you
worked on OpenStreetMap; a tap on a point opens the last QSO with that station. The
**“Contacts”** button (since 3.7) hides and shows them, its arrow opens a filter by band, mode and period.

<p>
<img src="docs/screenshots/03-card-map.png" width="200" alt="Distance, bearing and path">
<img src="docs/screenshots/04-map.png" width="200" alt="QSO map">
</p>

## Export and import

All formats are in one window: ⋮ menu → **"Export and import…"** (on the computer, the "File" menu; Settings → "Logbook" has a button for the same window).

- The offered file name is like `UA3DEMO_2026-11-15_164059.adi`: the callsign, the date and the time of the export (since 2.9.7), so files sort in order in a folder.
- **ADIF** (.adi) for LogHX, UR5EQF, HamLog, N1MM, QRZ.com and others, and for moving the log between phone and
  computer. Choose UTF-8 or Windows-1251 when exporting. On import (since 2.7.0) the encoding is chosen in a window —
  UTF-8 by default, Windows-1251, KOI8-R, CP866 (DOS), Windows-1252, ISO-8859-1 — with the file's first records shown
  in it: garbage instead of letters means another encoding. All fields are kept, even unknown ones.
- **CSV** for Excel, separated by semicolons.
- **Cabrillo 3.0** for international contests and **ЕРМАК** ([ermak.srr.ru](https://ermak.srr.ru/)) for Russian
  ones. The app asks for the contest code and category first.

To export part of the log (since 2.5.0), press **"Part of the log…"** in the "Export and import" window (on the computer,
"File" → "Select part of the log…"): a period (today, 7 days, 30 days, this year or your own UTC dates), bands and
modes. The matching QSOs become selected in the log — tap to add or remove — and "Export" saves just them. QSOs can
also be picked by hand with a long press. Selected QSOs are all exported: "All selected" is the default, and the
ЕРМАК / Cabrillo dialog does not switch on "Only contest-mode QSOs" for them.

<p>
<img src="docs/screenshots/82-select-dialog.png" width="200" alt="Selecting part of the log: period, bands, modes">
</p>

Before saving you choose whether to take only QSOs not yet exported in this format (the default for the whole log),
and whether to mark them as exported. The marks are shown
at the bottom of the card, and coloured dots next to the time in the log: blue ADIF, green CSV, orange contest report.
Every QSO has a permanent GUID (ADIF `APP_QSOLOG_UID`), so duplicates are skipped on import.

## Online logbooks: LoTW, eQSL, Club Log, QRZ.com, HAMLOG

Since 2.3.0 QSOs go to LoTW (ARRL), Club Log and the QRZ.com logbook, since 2.6.0 to eQSL too: ⋮ → "Export and import" → "Online logbooks",
or "Export" on picked records. The dialog asks which logbook, only new QSOs (the default) or all, and whether to mark
them. The mark with date and time shows in the QSO card; take it off and the QSO goes again.

- **QRZ.com Logbook** needs the logbook's API key: qrz.com → My Logbook → Settings → "API Access Key" (logbook API
  access comes with a QRZ.com subscription). Duplicates count as "already there".
- **Club Log** needs a personal key (since 3.7): create it in your account's settings at clublog.org and paste it in. It
  begins with `cl_`. The e-mail, password and old application key are no longer needed. The callsign comes from "My station".
- **eQSL** needs the eQSL login (callsign) and password, and the QTH Nickname if the callsign has several profiles.
  Duplicates count as "already there".
- **HAMLOG** (since 2.9.4) — the cloud log and awards of [hamlog.online](https://hamlog.online). No passwords: Settings →
  "Online logbooks" → **"Connect HAMLOG"** — the app shows a code, "Open the HAMLOG page" opens the site with the code
  filled in; sign in with WWPass, pick the callsigns and confirm, and the app connects by itself. QSOs go under the
  callsign of the card ("My callsign", `/P` included) if it is allowed on the site. **"Send each new QSO right away"**
  sends a QSO as soon as it is saved; without internet it waits and goes with the next one. QSOs HAMLOG already has are
  not duplicated. Each device is connected separately, and the connection is not part of the settings sync.
  "Disconnect HAMLOG" revokes the app's access.
- **LoTW without TQSL** (since 2.7.0) — as in RUMlog and SDR-Control: load your `.p12` certificate file in the settings
  (in TQSL on a computer: Callsign Certificates → your callsign → "Save the callsign certificate"), and the QSOs are
  signed right in QSO-LOG and go to LoTW at a tap — from the phone and the computer. The callsign and country come from
  the certificate, the locator from "My station", the CQ and ITU zones can be entered. QSOs with another station
  callsign (`/P`, say, which needs its own certificate) or outside the certificate's dates are not signed; the app says so.
  A file saved in TQSL without a password loads on Android since 3.8.3.
- **LoTW confirmations** (since 2.7.0): with the LoTW website login and password, ⋮ → "Export and import" → **"LoTW
  confirmations"** downloads the confirmations since the last time. Confirmed QSOs are marked (`LOTW_QSL_RCVD`, the date
  shows in the card) and **turn green in the log** with a ✓.
- **LoTW through TQSL** — without a `.p12` file it works as before: on the computer QSO-LOG runs TQSL itself (enter the
  Station Location), on the phone it saves an ADIF file for TQSL.

**eQSL cards** (since 2.6.0): ⋮ → "Export and import" → **"eQSL cards"** downloads the eQSL inbox — the cards sent to
you. When the log has a QSO with the same station (a callsign with /P counts as the same), on the same band and mode
and no more than 30 minutes apart, it gets the "eQSL received" mark with the card's date (shown in the QSO card, in the
"Export" block, and exported to ADIF as `EQSL_QSL_RCVD`). Cards with no QSO in the log are listed: tick the ones you
want and press "Add to the log" — they become new QSOs (the received RST taken from the card). Downloading again
duplicates nothing.

The accounts are in Settings → "Callbooks and online logs" → **"Online logbooks: LoTW, eQSL, Club Log, QRZ.com, HAMLOG"**. The password and keys are stored
encrypted (Android's keystore on the phone, the system keychain on the computer).

<p>
<img src="docs/screenshots/79-upload.png" width="200" alt="Upload to an online logbook">
</p>

## Log exchange over Wi-Fi

The phone and the computer exchange contacts on their own while they are in one home network: ⋮ → **«Wi-Fi sync…»** (on
the computer — the «Service» menu). No Google, no internet. Off by default.

**Setting it up (once):**

1. Open this window on both devices and confirm that the network is yours.
2. On one press «Add: show the address», on the other «Add: type the address», and type it there.
3. Compare the 6-digit code on the two screens and press «The codes match» on both. If the digits differ, press «No».
4. Switch «Exchange automatically» on on both.

The exchange then runs a few seconds after a new contact and every 5 minutes, while QSO-LOG is open on both devices. On a
phone, an app in the background does not exchange and closes its port.

**What access you give:**

| | |
|---|---|
| Who is let in | only the devices you added, by their keys; knowing the Wi-Fi password, the address and the port is not enough |
| Within reach | contacts: read, add, change, delete; can be limited to receiving only or sending only |
| Out of reach | passwords, settings, voice notes, control of the transceiver |
| TCP, port 7373 | the exchange itself, encrypted (TLS); open only on the device's address in the home network and only when needed |
| UDP, port 7373 | the «I am here» signal when a device's address has changed; no callsign or contacts in it, can be switched off |
| IP addresses | only your network's; everything else is refused, and the router's settings are not changed |

**The network is not scanned.** The app calls the device's last known address. If nobody is there, it sends one common
signal, at most once in 5 minutes; only your devices answer it.

**What happens to the log.** Missing contacts are added, a later change replaces the earlier one (the devices' clocks must
be right), deletions are passed on, the same contact is not doubled. If the other device asks to delete 20 contacts or
more, the app asks first. Clearing the whole log is not passed on: the contacts come back from the other device. A copy
of the log is saved before the first exchange with a new device. With a Google Sheet set up, the contacts received go to
it at its next sync.

In a new network the port stays closed until you say the network is yours. If a device is lost, press «Withdraw access» on
the one you still have. The same window shows who has connected and who was refused, and has a «How it works» section.

Both devices need version 3.6.1 or newer: the earlier Wi-Fi exchange (3.3–3.5 and the first 3.6 files) does
not connect to the new sync.

## Sync through a Google Sheet

One log on two or three devices. QSOs are collected in your own Google Sheet, and the app exchanges them when you press
"Sync" — nothing is sent in the background. The app writes through a small Apps Script in the sheet, so no Google
sign-in is needed in the app:

1. Open a Google Sheet (a new empty one is fine) → Extensions → Apps Script; replace the code with the script from the
   app's settings or [qsolog-sheet-sync.gs](shared/src/main/resources/qsolog-sheet-sync.gs).
2. Deploy → New deployment → Web app, "Execute as: me", "Who has access: anyone"; allow access.
3. Copy the web app URL (ending in `/exec`) into "Script address" on every device and press "Sync".

The first sync merges the logs; the same QSO from two devices becomes one row. Later edits win, rows edited in the sheet
come back to the devices, and a deletion on one device deletes on the others. The script address works like a password.

### Settings sync

Since 2.9.3: "Log → Program settings sync". It needs a **second address**: a script of its own in a table of its own;
the log's script stays as it is. Create a new Google Table, paste the settings script ("Copy the settings script") into
"Extensions → Apps Script", deploy it as a web app ("Execute as: me", "Who has access: anyone") and paste its …/exec
address on every device. Ports, file paths and the scale stay on each device. "Also sync the accounts of outside services"
adds the logins, passwords and keys — **they are then kept in your Google Table in the cloud**, not only on your devices.
Received settings work after a restart.

## Reference and calculators

⋮ menu → "Reference and calculators", offline: Russian band plan, IARU Region 1 plan and activity frequencies, Morse (tap a sign to hear it; Russian letters show the Latin letter with the same signal, W/В, and the Russian chant used to learn them; digits and signs have chants too),
phonetic alphabets, Q-codes, power levels and EIRP, cable loss, antenna sizes, prefixes (country, zones, distance; RDA
for Russia), propagation indices and Russian time zones.

### Morse trainer

The Morse tab has modes at the top: Table, Text (on the phone), Sending and Receiving.

- **Text.** Paste or type any text — Latin, Cyrillic or mixed — and press Play: it sounds in Morse at 5–40 words per
  minute (the speed can change on the fly). The sounding character is highlighted, the text scrolls along, and a tape
  below shows each character with its code. Tap a character on the tape to play from it.

- **Sending.** The app shows a group of characters, you key it, and what the app "heard" appears below: right
  characters in green, mistakes in red. The key is on the screen (one pad for a straight key, two — "·" and "−" — for
  paddles) or a real one. For paddles the app works as an electronic keyer, iambic mode A or B; for a straight key it
  follows your timing and shows your speed. A 700 Hz sidetone sounds.
- **Receiving** by the Koch method. The app plays a group of five, you type what you heard (any keyboard layout: K counts
  as К). Two characters first; a new one is added when the last five groups are 90% right. Mistakes are shown with their
  signal and chant. Characters sound at full speed, the gaps between them can be longer (Farnsworth).
- Speed, key type, alphabet (Cyrillic or Latin) and the number of learned characters are remembered.

To connect a real key or paddle (for example a Xiegu with a 3.5 mm plug). The Sending mode has a "Connect a key" button
with the same instructions, the adapters the phone sees, a live check (press the key and see what arrives and how it is
understood), and assignment: press "Assign" and then the key, so an adapter sending any keys works.

- **A USB or Bluetooth adapter that sends key presses like a keyboard** (ready-made, such as the Vail Adapter, or home-made
  on a Seeed XIAO, Arduino Pro Micro or ESP32): dot — left Ctrl or "[", dash — right Ctrl or "]", a straight key — any of
  them or Space. Phone via USB OTG, computer via any USB port.
- **On a phone, as a headset button** through a 3.5 mm jack or a USB-C → 3.5 mm adapter with a microphone. In the Android
  headset standard, shorting the microphone contact to ground is the headset button (straight key), through 240 Ω
  volume + (dot), through 470 Ω volume − (dash). Latency is higher, and not every phone passes these buttons to the app.

<p>
<img src="docs/screenshots/61-morse-send.png" width="200" alt="Morse trainer: sending">
<img src="docs/screenshots/62-morse-receive.png" width="200" alt="Morse trainer: receiving by the Koch method">
<img src="docs/screenshots/63-morse-connect.png" width="200" alt="Connecting a key: ways, check, assigning keys">
</p>

## Settings

Since 2.9.1 a **search field** on top finds a settings block ("scale", "lotw", "omnirig") and unfolds it; a block that needs attention (a refused login, a silent radio) has a red dot. Several **LoTW certificates** can be loaded, one per callsign.

Since 2.5.0 the settings are two levels deep; each block header says briefly what is chosen. The main page: My station;
QSO entry (time, keyboard and its hold time); Contests (CONTEST MODE, what is sent, locator exchange); bands and modes
shown in the card; **Equipment and programs ›** — a page with CAT, digital modes, CW and "Start together with QSO-LOG"
(on the phone, apps such as FT8CN or an SDR app that open with QSO-LOG and keep running in the background while QSO-LOG
comes back in front — or stay in front, with "Come back to QSO-LOG at once" off; Xiaomi, Redmi and Poco need "Display
pop-up windows while running in the background" for QSO-LOG, and since 2.6.0 the page says so and opens that screen; on the computer, any programs with their arguments, such as JTDX, WSJT-X or Hamlib rigctld, not
opened twice and optionally closed with QSO-LOG; the page also opens with a long press on the TRX badge on the phone,
and from "File" → "Equipment and programs…" on the computer); **Callbooks and online logs ›** — a page with the station
data sources and the LoTW, eQSL, Club Log and QRZ.com accounts; logbook (**automatic backup** since 2.9.1 — the whole log as ADIF daily or weekly, the last 10 copies kept; since 3.8 also to a folder of your own, with a warning when a copy failed and "Restore from a backup…"; "Export and import…", "Select part of the log…",
sync — its header says whether Google sync is on, delete all); interface (language: system, Russian, English — changes
at once; theme; **interface scale** since 2.9.0, from 2.9.5 50 to 150% in steps of 10% (− / + or the slider): below
100% smaller buttons, fields and gaps, the text shrinks less, at 50–60% the phone's QSO card takes two columns; above
100% everything is larger, the table and the card too; keys ⌘+ / ⌘− / ⌘0 on the Mac, Ctrl + / Ctrl − / Ctrl 0 on
Windows, Linux and with a keyboard on the phone, on the computer also Ctrl with the mouse wheel and the "View" menu; keep the screen on (phone); "Assign keys" — any key of an external keyboard can be replaced, added or
taken off). At the bottom: version, "What's new", "Report a problem" and
"Check for updates", with "Check for a new version when the app starts" under it (on since 2.7.0): at start the app
quietly asks GitHub and, when a new version is out, shows its new features once with an "Update" button; a closed window
does not come back for that version, and with the switch off nothing is checked. "Report a problem" opens a new GitHub issue in the browser with a template, the app version and
the device model — no log, callsign or passwords; you send it yourself (a GitHub account is needed).

<p>
<img src="docs/screenshots/en-03-language.png" width="200" alt="Language">
<img src="docs/screenshots/11-dark.png" width="200" alt="Dark theme">
<img src="docs/screenshots/81-settings-hardware.png" width="200" alt="Equipment and programs">
<img src="docs/screenshots/77-keys-editor.png" width="200" alt="Assigning keys">
</p>

All `*DEMO` callsigns in the screenshots are made up.

**Custom theme (since 2.9.3).** "Interface → Theme → Custom": a light or dark base, five main colours and eleven more under
"More". Since 3.6.1 it also has the **S-meter colours**: the signal up to S9, over S9 and the pointer, and on a computer the face,
figures and needle of the analog meter; the sample above them changes at once. Separately, a **contrast outline of the active input field** in any theme. **«Maximum contrast»** (next to the
theme choice, on the phone and the computer): pure black on white or white on black, no grey captions, clear borders.

The callsign in the card is always typed in Latin letters: letters of the Russian layout become the Latin ones on the
same keys (ЙЦУКЕН → QWERTY), no need to switch the layout.

## On the computer

The desktop version does everything the Android one does, CAT included (a COM port or Hamlib rigctld). Since 2.0.0
the phone and the computer share version numbers. The window has two parts: the log on the left, the card,
map, dashboard, history or settings on the right. Every key is in [Keyboard only](#keyboard-only); F1 shows them in the app.
Since 2.7.3 Esc on the "Ready to log" screen switches to the compact log: QSOs in two lines, twice as many on the screen;
Esc again brings the usual rows back.

The «View» menu has **«Separate window: QSO card»** and **«Separate window: DX cluster»**, each on its own (say, only
the cluster on the second monitor while the card stays in place; the log stays in the main window). Each window has its
own scale: ⌘+ / ⌘− (Ctrl on Windows and Linux) or the wheel with ⌘/Ctrl in that window, or «View → Window scale». There
is also **«Analog S-meter»** for the transceiver panel. Cluster spots are kept for any time from 1 minute to a week
(cluster settings, «Own time»). The cluster connects to **several servers at once** — say, an ordinary node and your
own CW Skimmer: tick the servers in the cluster settings; your own addresses are added to the list and stay there; the
spots merge into one list, and «Newest spots always in view» keeps the new ones on top. The log — as a list and as a
table — shows the contact just saved whatever the sort. The panel has a 500 Hz step. The CW sidetone has its own volume and pitch in the CW settings, apart from the
system mixer.

<p>
<img src="docs/screenshots/desktop-en-01-log.png" width="440" alt="Log on the computer">
<img src="docs/screenshots/desktop-en-02-new-qso.png" width="440" alt="New QSO on the computer">
</p>

Differences from the phone: voice notes are WAV (M4A on the phone); "Share" copies the QSO to the clipboard; export,
import and the reference are also in the File menu.

### Log as a table

Since 2.9.3: "View → Log as a table". The whole log as a compact table over the window: pick the columns, click a header
to sort, search, filter and group by band, mode, date, station, country or region above it. A new QSO opens as a
card. The Cabrillo report writes the full header (CATEGORY-POWER, -ASSISTED, -TRANSMITTER, GRID-LOCATOR,
CLUB, OPERATORS, NAME, ADDRESS, EMAIL). Since 2.9.6 drag a header's edge to change a column's width, double-click the edge to fit
the contents; the export dots (ADIF, CSV, Cabrillo, HAMLOG) sit next to the number.
Since 3.5 the rows are lower: the margin around the text goes from zero to half a letter (Settings → Interface). The QSO
card in this mode is a blank of cells above the table: the callsign, frequency and reports, the modes and bands, every ADIF
field, the station's photo, the past contacts and the map are in sight at once, and the log below stays open. With "Separate window: QSO card" on,
the same blank opens in a window of its own. The "Compact QSO card" switch there brings the ordinary card back.
Since 3.8 there is an **"Upload"** column: L E C Q H — sent to LoTW, eQSL, Club Log, QRZ.com, HAMLOG; a dot — the
logbook is connected but the QSO has not gone there yet; a small "l" — in the file for TQSL, not signed. Hover for the dates.
Since 3.6 the table with the blank above it is what a first start shows; if you chose the view yourself, it stays. Without a photo
the app looks for one by itself, and a click on its place asks the callbooks again. “+ Notes” opens the notes: the comment goes to
ADIF and all the online logbooks, the notes to all but HAMLOG. A scale stands beside the digital S-meter of a new QSO.

<img src="docs/screenshots/desktop-39-table-card.png" width="440" alt="The new QSO form above the table log: a new band">
<img src="docs/screenshots/desktop-40-table-dupe.png" width="440" alt="The new QSO form: a dupe in red">

As a callsign is typed the card shows at once, without the internet, the country or region, the distance, the short and
long path bearings, the CQ and ITU zones and the local time.

## Installation

Install a new version over the old one; the log and settings are kept.

### Android

Download `QSO-LOG-3.8.4.apk` from the [release page](../../releases/tag/v3.8.4) and open it on the phone; allow
installing from this source if Android asks.

### Wear OS watch

Any Wear OS watch will do: Galaxy Watch 4 and newer, Pixel Watch, TicWatch and others. Huawei, Amazfit, Mi Band and Apple
Watch will not. The app is not in Google Play; the file is installed over Wi-Fi. The easiest way is from the phone:

1. Install a free watch installer on the phone, such as **Wear Installer 2** (or **Bugjaeger**).
2. Download `QSO-LOG-3.8.1-watch.apk` to the phone from the [release page](../../releases/tag/watch-v3.8.1).
3. On the watch: Settings → About → Software, tap “Build number” seven times to get “Developer options”. Switch on
   “ADB debugging” and “Wireless debugging” there. The watch and the phone are in the same Wi-Fi network.
4. Press “Pair new device”: the watch shows an address and a code. Enter them in the installer, choose the file, install.
5. Switch debugging off again to save the battery.

From a computer it takes three commands (with [platform-tools](https://developer.android.com/tools/releases/platform-tools)):

```
adb pair ADDRESS:PAIRING_PORT       # asks for the code on the watch
adb connect ADDRESS:PORT            # the port on the “Wireless debugging” screen, a different one
adb install -r QSO-LOG-3.8.1-watch.apk
```

The phone needs QSO-LOG 3.6. The spot, the transceiver and the number of QSOs come from it through Google services; without
them the watch keeps the time, the conditions and the timer.

### macOS

Download `QSO-LOG-3.8.4-macos-arm64.dmg` (Apple silicon) or `-macos-x64.dmg` (Intel) from the
[release page](../../releases/tag/desktop-v3.8.4), open it and drag QSO-LOG to Applications. The app is not signed by
Apple: on the first start go to System Settings → Privacy & Security and click "Open Anyway".

### Windows

Download `QSO-LOG-3.8.4-windows-x64.zip` from the [release page](../../releases/tag/desktop-v3.8.4), unpack the
whole archive and run `QSO-LOG.exe` (Java is included). Or take the installer, `QSO-LOG-3.8.4-windows-x64-setup.exe` (since
3.7): no administrator rights, a Start menu entry, updates over the previous version; the log always stays. If SmartScreen warns, click "More info" → "Run anyway".

**Windows 7** is not officially supported. A user reports that the program starts and works on 64-bit Windows 7, but it
has not been tested there, so problems are possible.

### Linux

**Ubuntu, Debian, Mint (DEB).** Download `QSO-LOG-3.8.4-linux-amd64.deb` from the [release page](../../releases/tag/desktop-v3.8.4) and install it:

```bash
sudo apt install ./QSO-LOG-3.8.4-linux-amd64.deb
```

**ALT Linux, Fedora, openSUSE (RPM).** Download `QSO-LOG-3.8.4-linux-amd64.rpm` from the same page:

```bash
apt-get update && apt-get install /full/path/QSO-LOG-3.8.4-linux-amd64.rpm   # ALT Linux, as root
sudo dnf install ./QSO-LOG-3.8.4-linux-amd64.rpm                             # Fedora
sudo zypper install --allow-unsigned-rpm ./QSO-LOG-3.8.4-linux-amd64.rpm      # openSUSE
```

**Any Linux with Flatpak** (since 3.8): Steam Deck, Fedora Silverblue, Mint, Ubuntu and others. Download
`QSO-LOG-3.8.4-linux-amd64.flatpak` (on ARM `-linux-arm64.flatpak`) and install it:

```bash
flatpak install --user QSO-LOG-3.8.4-linux-amd64.flatpak
flatpak run ru.qso_log.QSOLOG              # or from the applications menu
```

The runtime it needs (org.freedesktop.Platform) comes from Flathub by itself. The log is in the same folder the DEB and
RPM packages use, `~/.local/share/qso-log`, so it stays when you switch. Inside Flatpak the program cannot start other
programs with the log (TQSL, "Start programs"): they live outside it. Remove: `flatpak uninstall ru.qso_log.QSOLOG`.

The Update button in the program downloads the same kind of package it was installed from, DEB, RPM or Flatpak.

**Raspberry Pi** (since 3.4): a Pi 3, 4 or 5 with 64-bit Raspberry Pi OS (or another 64-bit ARM Linux). Download
`QSO-LOG-3.8.4-linux-arm64.deb` and install it the same way: `sudo apt install ./QSO-LOG-3.8.4-linux-arm64.deb`.
For ALT Linux and Fedora on ARM there is `QSO-LOG-3.8.4-linux-arm64.rpm`.
There is no 32-bit package: Compose's graphics library exists for 64-bit only.

### Terminal mode

Since 3.4 the program also works without a window — on a Pi over SSH, in scripts, from cron. The log and settings are
the window's own (settings are changed in the window). On Linux the command is `qso-log-cli`, on Windows
`qso-log-cli.bat` in the program folder, on a Mac `/Applications/QSO-LOG.app/Contents/MacOS/QSO-LOG --cli`, and since 3.8
just `qso-log-cli` once the "Install the qso-log-cli command for Terminal" button in the settings has put it in place.

```bash
qso-log-cli help
qso-log-cli add UA9DEMO --rig            # frequency and mode from the radio, name and QTH from the callbooks
qso-log-cli add R3DEMO --band 40m --mode CW --rst 599 --rcvd 579 --time "2026-12-06 18:30"
qso-log-cli list --last 10              # or --call, --band, --mode, --csv, --tsv
qso-log-cli find UA9DEMO                 # worked before, on which bands and modes
qso-log-cli lookup UA9DEMO               # callbooks and DXCC: country, zones, bearing
qso-log-cli import old.adi              # ADIF or CSV, repeats skipped
qso-log-cli export new.adi --new        # only those not exported yet, marked
qso-log-cli stats ; qso-log-cli backup ; qso-log-cli rig
qso-log-cli daemon                      # until Ctrl+C: CAT, rigctld for JTDX/WSJT-X, the SDR bridge over TCI, cluster spots
qso-log-cli daemon --wsjtx              # since 3.8: QSOs from WSJT-X, JTDX and MSHV go to the log without the window
qso-log-cli ft8                         # receive FT8 from the sound input, --ft4 for FT4
qso-log-cli tui                         # the log, card, cluster and transceiver right in the terminal
```

**`qso-log-cli tui`** (since 3.7) is the log on the whole terminal: the same table, the QSO card with callbook lookup, DX
cluster spots, the transceiver and statistics, with the window's keys where the terminal passes them (F1 lists them). An
80×24 terminal is enough; it works over SSH too.

![qso-log-cli tui: the log and the QSO card in a terminal](docs/screenshots/desktop-61-tui.png)

**Log a contact:** `N` → the callsign → `Ctrl+L` (name and QTH from the callbooks) → `Enter`. `Enter` logs it and opens
the next card, `F12` saves and closes, Space goes between the callsign and RST, `Tab` through every field.

| Key | What it does |
|---|---|
| `↑` `↓` `PgUp` `PgDn` `Home` `End` | move through the log |
| `Enter` / `N` / `D` | open / new contact / delete |
| `/` | search, `Esc` clears it |
| `C` | DX cluster, `Enter` on a spot opens a card |
| `T` | transceiver: `←` `→` frequency, `S` step, `↑` `↓` band, `M` mode |
| `S` | statistics |
| `I` / `X` / `B` / `R` | import / export / copy of the log / read the log again |
| `?` or `F1` / `Q` | all the keys / quit |

On a Mac: `/Applications/QSO-LOG.app/Contents/MacOS/QSO-LOG --cli tui`. Only one program can open a COM port: if the
transceiver does not answer, close the QSO-LOG window or WSJT-X. Full guide: https://qso-log.ru/en/guides/terminal/

Exit codes: 0 — done, 1 — failed, 2 — a wrong command line.

![Terminal mode: the radio's frequency, logging a QSO, the log, statistics](docs/screenshots/desktop-en-50-cli.png)

![qso-log-cli daemon: CAT, rigctld for JTDX/WSJT-X, cluster spots](docs/screenshots/desktop-en-51-cli-daemon.png)

## Where the data is kept

Only on your device:

| System | Log folder | QRZ passwords |
|---|---|---|
| Android | inside the app | Android encrypted storage |
| macOS | `~/Library/Application Support/QSO Log` | Keychain |
| Windows | `%APPDATA%\QSO Log` | Credential Manager |
| Linux | `~/.local/share/qso-log` | GNOME Keyring or KWallet, else the settings file |

The app goes online only for station data (api.qrz.ru, www.qrz.ru, www.qrz.com, hamqth.com), OpenStreetMap tiles,
GitHub when checking for updates, and your Google Sheet (script.google.com) when you press "Sync".

## Known issues

- FT8/FT4 transmit from the phone has not been tried on real transceivers. Receiving was tried on recordings of the band:
  it finds about 80% of what WSJT-X finds.
- FT8/FT4 receiving on the computer was tried on an artificial signal in noise on macOS, Linux and Windows, not on a live
  transceiver.
- Uploading to Club Log the new way was tried against an imitation of the server, not the real one.
- The “Remote station” was tried with an imitation of a transceiver, not a live one.
- The watch app was tried on the Wear OS emulator; the link between a real watch and the phone has not been tried yet.
- The Android app is installed by hand; it is not on Google Play.
- The macOS and Windows builds are not signed, so the system warns on the first start.
- The Windows build is made on a Mac; installing, starting and FT8 receiving were tried on GitHub's Windows Server, not on
  home computers. Please report problems in
  [issues](../../issues) — in English or Russian.
- On Linux "system" theme is always light; switch to dark by hand.
- On the phone, QSOs from WSJT-X are taken only while QSO-LOG is running: Android may stop an app left in the
  background for long. Missed QSOs move over with the ADIF file from WSJT-X.
- Tuning the transceiver and CW have been tested on protocol simulators, not on live radios of every model. Old Yaesu
  radios with their own 5-byte CAT (FT-840, FT-890, FT-990, FT-1000) are not supported yet; they can be reached through
  Hamlib rigctld on a computer.
- DXLab Commander has been tested on a simulator of its network protocol, cwdaemon on a real cwdaemon 0.10 without a
  radio. The eQSL download has been tested on eQSL's test account.

## For developers

Kotlin. The shared part (log, formats, calculations, QRZ.ru, QRZ.com, HamQTH, sheet sync, reference, the CAT protocols
in `shared/…/cat/`, WSJT-X reception in `shared/…/digi/`) is the same for all systems; the transceiver's port is usb-serial-for-android and Bluetooth SPP on
Android, jSerialComm on the computer; Android uses Jetpack Compose, the desktop Compose Multiplatform. `shared/` — common code, `app/` — Android,
`desktop/` — macOS, Windows, Linux. Needs JDK 17 (Temurin) and Android SDK 34.

```bash
./gradlew :app:assembleRelease         # Android APK (R8, signed with the debug key)
./gradlew :shared:test :desktop:test   # tests
./gradlew :desktop:run                 # run the desktop version
./gradlew :desktop:packageReleaseDmg   # DMG for your Mac
./desktop/windows/build-windows.sh     # Windows ZIP (built on a Mac)
./desktop/linux/build-linux.sh         # Linux DEB and RPM (built on a Mac with Docker)
```

## License

[MIT](LICENSE). Licenses of fonts, libraries and reference data are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
