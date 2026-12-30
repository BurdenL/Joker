# JokerBox

> **Language / 语言 / 語言**: [简体中文](../README.md) | **English** | [繁體中文（台灣）](./README.zh-TW.md)

An all-in-one, multi-module Android debugging, QA, and device utility toolbox built with Kotlin and Jetpack Compose (Material 3).

## Application Introduction

**JokerBox (`com.jerryteam.jokerbox`)** brings 19 everyday testing and debugging utilities together in a single lightweight app:

- **Icon-Matched Modern UI**: Indigo-to-Royal-Blue Material 3 theme accented with Cyan, Gold, and Coral colors extracted from the JokerBox adaptive icon, supporting Light/Dark modes and optional Material You dynamic color.
- **Fast Discovery & Quick Launch**: Pill search bar, one-tap 2-column grid / 1-column list toggle in the top bar, category filter chips (`All` / `Device` / `Network` / `Dev & Debug`), and a persistent **Recent** quick-launch strip.
- **Multilingual & Self-Contained Settings**: Built-in English (default), Simplified Chinese (`zh-rCN`), and Traditional Chinese (`zh-rTW`) switching, cache inspection & one-tap cleanup, system permission shortcuts, and one-tap app info export.

### Permissions

The app declares only the permissions needed by specific modules (`IntentLab`, `ScreenTest`, `StressTest`, `DevCodec`, `MediaLab`, `RegexDiff`, `FileHash`, `TestData`, and `QrBox` require zero permissions):

| Permission | Used By | Purpose |
|---|---|---|
| `INTERNET` | `NetTest`, `LanBridge`, `LanScan`, `WebViewLab` | Network probes, LAN scanning, H5 debugging, speed tests, and local LAN HTTP server (normal permission) |
| `ACCESS_NETWORK_STATE` | `DeviceInfo`, `NetTest`, `LanBridge`, `LanScan` | Read active network type, interface, DNS, gateway, proxy, and link capabilities (normal permission) |
| `SET_WALLPAPER` | `DisplayJ` | Apply the generated device-label bitmap as system wallpaper (normal permission) |
| `RECEIVE_BOOT_COMPLETED` | `DisplayJ` | Automatically restore the saved wallpaper and ongoing notification after reboot (normal permission) |
| `VIBRATE` | `AudioTest` | Trigger vibration motor patterns and haptic amplitude checks (normal permission) |
| `com.google.android.gms.permission.AD_ID` | `DisplayJ`, `DeviceInfo` | Read Google Advertising ID (GAID) on Android 13+ (normal permission) |
| `QUERY_ALL_PACKAGES` | `AppInspector` | Enumerate installed packages to inspect metadata, signing certs, and permissions |
| `POST_NOTIFICATIONS` | `DisplayJ` | Display the ongoing device-label notification on Android 13+ (requested on demand) |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | `SensorLab` | Read live GPS/GNSS coordinates and satellite status (requested only when manually starting GNSS monitoring) |
| `RECORD_AUDIO` | `AudioTest` | Live microphone dBFS meter and 3-second loopback test (requested only when manually starting mic tests) |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | `NotifLog` | Capture notification history (manually granted by the user in system Notification Access settings) |

---

## Module Overview

This repository follows an **`app` host + `core` shared library + 19 independent `feature/*` libraries + `build-logic` convention plugins** architecture. All feature modules remain cohesive and decoupled, and `:app` packages them into a single unified APK.

| Module | Type / Namespace | Description |
|---|---|---|
| `:app` | Application (`com.jerryteam.jokerbox`) | **JokerBox unified host app**: icon-matched Material 3 theme, 2-column grid / 1-column list toggle, real-time search, category filters, recent tools strip, Settings & About screens, unified `FileProvider`, and 3-locale support |
| `:core` | Library (`com.jerryteam.jokerbox.core`) | Shared navigation components (Material 3 vector back, clear, and overflow menu buttons) |
| `:feature:displayj` | Library (`com.jerryteam.displayj`) | Device identity labeler: text-to-wallpaper generator, ongoing notification, boot auto-restore, and GAID reader |
| `:feature:deviceinfo` | Library (`com.jerryteam.deviceinfo`) | Device information viewer: system & hardware, RAM/storage/battery, network/locale, and device IDs with search & one-tap copy |
| `:feature:nettest` | Library (`com.jerryteam.nettest`) | Network diagnostics & speed test: network environment panel, ICMP Ping / TCP / HTTP(S) probes, DNS & public IP lookup, and streaming download throughput test |
| `:feature:appinspector` | Library (`com.jerryteam.appinspector`) | Installed app & signing inspector: package search, MD5/SHA-1/SHA-256 certificate fingerprints, permissions/exported components, and APK export/share |
| `:feature:intentlab` | Library (`com.jerryteam.intentlab`) | DeepLink & Intent tester: custom Action/URI/Extras launcher, matching app resolver, `adb shell am start` command generator, history & favorites |
| `:feature:screentest` | Library (`com.jerryteam.screentest`) | Zero-permission screen & touch tester: full-screen solid/gradient/color-bar dead-pixel check, multi-touch canvas, live FPS/refresh rate monitor, and cutout/WindowInsets visualizer |
| `:feature:stresstest` | Library (`com.jerryteam.stresstest`) | Zero-permission stability & stress tool: keep-awake (with OLED burn-in shift & timer), OOM-safe memory pressure simulation, and cache storage filler/cleaner |
| `:feature:sensorlab` | Library (`com.jerryteam.sensorlab`) | Hardware sensor & GNSS lab: live sensor readings & waveforms, compass & dual-axis bubble level, and on-demand GPS/GNSS satellite status & TTFF |
| `:feature:lanbridge` | Library (`com.jerryteam.lanbridge`) | LAN text & file transfer: embedded pure-Java `ServerSocket` HTTP server for browser-based bidirectional clipboard sync and file upload/download (with optional PIN) |
| `:feature:notiflog` | Library (`com.jerryteam.notiflog`) | Notification logger & push debugger: `NotificationListenerService`-based history capture with search, per-app filter, and plain-text/JSON export |
| `:feature:devcodec` | Library (`com.jerryteam.devcodec`) | Offline developer codec toolbox: Base64/URL encode & decode, MD5/SHA hashes, JWT payload inspector, Unix timestamp/UUID generator, and JSON formatter/validator |
| `:feature:medialab` | Library (`com.jerryteam.medialab`) | Media & camera capabilities inspector: HW/SW codecs, Widevine DRM security level, display HDR capabilities, and Camera2 lens specs |
| `:feature:audiotest` | Library (`com.jerryteam.audiotest`) | Audio & haptics verifier: stereo L/R/sweep speaker & earpiece synth, vibration patterns/amplitudes, and on-demand mic dBFS meter & loopback |
| `:feature:lanscan` | Library (`com.jerryteam.lanscan`) | LAN host scanner & discovery: concurrent `/24` subnet host scan, dev port probe (highlighting `5555 ADB`), and `NsdManager` mDNS service discovery |
| `:feature:webviewlab` | Library (`com.jerryteam.webviewlab`) | Embedded WebView / H5 debugger: URL navigation, UA presets, cookie/storage wipe, live console capture, and JS REPL |
| `:feature:regexdiff` | Library (`com.jerryteam.regexdiff`) | Regex tester & text diff: live highlighted matches, capture groups, presets, and LCS line-by-line text/JSON diff |
| `:feature:filehash` | Library (`com.jerryteam.filehash`) | File & uninstalled APK verifier: zero-permission SAF streaming MD5/SHA checksums, uninstalled `.apk` cert/manifest analysis, and text/hex preview |
| `:feature:testdata` | Library (`com.jerryteam.testdata`) | QA test data & snippets vault: exact-length boundary strings, edge-case payloads, mock generators, and persistent quick-paste snippets |
| `:feature:qrbox` | Library (`com.jerryteam.qrbox`) | Offline QR workbench: ISO QR generator (L/M/Q/H) with templates, 1024px PNG share, structured payload parser, and history |

---

## Module Details

### 1. DisplayJ (`:feature:displayj`)

A utility for labeling and batch-managing Android test devices. Compose structured device labels with a live wallpaper preview (including an optional locally generated QR code) and pin a lock-screen-visible ongoing notification so test-farm devices stay identifiable and copy-ready at a glance.

#### Features

- **Structured Fields & Quick-Fill Chips**: Separates a prominent large-font headline from multi-line details, with one-tap chips to append **Device Model, Android Version/API, LAN IP, Android ID, and GAID** without tedious on-device typing.
- **Live Preview, Styling & Local QR Code**: Real-time WYSIWYG phone preview supporting 6 high-contrast status background colors (Charcoal, Indigo, Emerald, Amber, Coral, Slate), Top/Center/Bottom alignment (to avoid lock-screen clocks or home docks), and an optional offline **QR Code** embedded directly on the wallpaper for quick scanning.
- **Flexible Delivery Targets**: Independently toggle **Update Wallpaper** and **Pin Ongoing Notification**, and choose whether the wallpaper applies to **Home & Lock, Lock Screen only, or Home Screen only** (rendered at physical screen resolution to prevent parallax cropping).
- **Lock-Screen Notification & Quick Copy**: Ongoing notifications stay publicly visible on the lock screen with built-in **Copy Label** and **Copy GAID** action buttons, and automatically restore the ongoing notification after reboot while the system preserves the wallpaper.
- **ADB Batch Provisioning**: Exposes an opt-in ADB broadcast hook (`com.jerryteam.jokerbox.ACTION_SET_LABEL` / `ACTION_CLEAR_LABEL`, disabled by default until explicitly enabled in DisplayJ) and generates a live copyable `adb shell am broadcast` command supporting `--ez append_model / append_os / append_ip / append_gaid true` for scripting dozens of test phones at once.

---

### 2. DeviceInfo (`:feature:deviceinfo`)

A zero-runtime-permission device specification viewer and exporter built in Kotlin + Jetpack Compose (Material 3).

#### Features

- **System & Hardware**: Brand, manufacturer, model, device codename, product, hardware/board, Android version & API level, security patch level, build ID, kernel version, CPU cores, supported ABIs, SoC (Android 12+), physical/logical resolution, DPI & density scale, refresh rate, uptime, and build fingerprint.
- **Memory, Storage & Battery**: Available/used/total RAM and low-memory state; internal storage breakdown; battery level, charging state, power source (AC/USB/Wireless), temperature, voltage, and health.
- **Network & Locale**: Active transport (Wi-Fi / Cellular / Ethernet / VPN / Bluetooth), internet validation status, local IPv4/IPv6 addresses, carrier, system language/locale, and time zone with UTC offset.
- **Device Identifiers**: Android ID, GAID & limit-ad-tracking status, Google Play Services availability and version.
- **Fast Interaction**: Real-time keyword filtering, tap-to-copy individual items, copy section, copy full plain-text report, and manual refresh.

---

### 3. NetTest (`:feature:nettest`)

A mobile network diagnostics and download speed test utility with no dangerous runtime permissions required.

#### Features

- **Network Environment Panel**: Active transport type, internet validation, metered & VPN flags, interface name, reported upstream/downstream bandwidth, local IPv4/IPv6, DNS servers, default gateway, and HTTP proxy with one-tap copy.
- **Connectivity Probes**:
  - **ICMP Ping**: Configurable host/IP and packet count (with strict host validation against command injection), displaying transmitted/received/loss stats, `min / avg / max` latency, raw output, and instant cancel.
  - **TCP Port Probe**: Measures TCP handshake latency and reachability for any host and port.
  - **HTTP(S) Probe**: Reports HTTP status code, Time-to-First-Byte (TTFB), total duration, final redirected URL, `Content-Type`, and `Content-Length`.
- **DNS & Public IP**: Resolves IPv4 (`A`) and IPv6 (`AAAA`) records with lookup timing, plus multi-endpoint fallback public IP & latency detection.
- **Streaming Download Speed Test**: Streams response bytes in memory without writing to storage, offering built-in Cloudflare 10 MB / 25 MB presets or custom URLs with live current/average/peak speed (`Mbps` & `MB/s`), progress, transferred bytes, elapsed time, and cancel support.

---

### 4. AppInspector (`:feature:appinspector`)

A utility for inspecting installed packages and signing certificates on the device, making it effortless to verify package IDs, certificate fingerprints, exported components, and share APK files.

#### Features

- **App Search & Filtering**: Filter installed packages in real time by app name or package ID, and switch between All, User, and System apps.
- **Package Metadata & Signing Fingerprints**: Displays version name/code, Target/Min SDK, APK size, and install path, with one-tap copy for **MD5 / SHA-1 / SHA-256** signing certificate fingerprints.
- **Permissions & Exported Components**: Inspects declared/requested permissions alongside exported Activity, Service, Receiver, and Provider components.
- **Quick Actions & APK Export**: Jump straight to system app settings, launch the target app, or export and share the local APK via `FileProvider`.

---

### 5. IntentLab (`:feature:intentlab`)

An on-device DeepLink and Android Intent debugging workbench for rapidly verifying URI schemes, navigation routing, and intent extras.

#### Features

- **Visual Intent Builder**: Configure `Action` (with built-in presets such as `VIEW`, `SEND`, `DIAL`, `SETTINGS`, and `APP_DETAILS`), `Data URI`, `MIME Type`, target package/component class, and dynamic `String / Int / Boolean` extras.
- **Activity Resolution & Launch**: Query matching apps capable of handling the intent before launching, or fire the intent directly with one tap.
- **History & Favorites**: Automatically keeps recent test intents for one-tap reload and lets you star frequently used DeepLinks.
- **ADB Command Generator**: Generates the equivalent `adb shell am start` command from the current form for easy copying to your desktop terminal.

---

### 6. ScreenTest (`:feature:screentest`)

A zero-permission display, refresh-rate, and multi-touch verification suite for device acceptance checks, display diagnostics, and cutout adaptation testing.

#### Features

- **Dead-Pixel & Burn-In Check**: Immersive full-screen solid colors (red/green/blue/black/white/gray), gradients, and color bars — tap to cycle and long-press or press Back to exit.
- **Multi-Touch Canvas**: Draws live touch coordinates and pointer trails while tracking the maximum simultaneous touch count to spot touch drop-outs.
- **FPS & Refresh-Rate Monitor**: Uses `Choreographer` to display real-time FPS, frame time, and jank ratio, plus a list of all supported display resolutions and refresh rates.
- **Safe Area & Cutout Visualizer**: Highlights status bar, navigation bar, and `DisplayCutout` insets in both pixels and `dp`, with a one-tap copyable report.

---

### 7. StressTest (`:feature:stresstest`)

A zero-permission stability and resource pressure simulator built for burn-in soak tests, low-memory recovery checks, and low-storage edge-case testing.

#### Features

- **Keep-Awake & Burn-In Protection**: Keeps the screen awake with adjustable brightness, an auto-stop countdown timer, and an OLED burn-in drift dimmer mode.
- **Memory Pressure Simulation**: Allocates OOM-safe memory blocks (`+16 MB / +64 MB / +128 MB`) while displaying live heap and system RAM stats, with manual release and automatic cleanup on exit.
- **Cache Storage Filler**: Writes controllable placeholder files (`+50 MB / +200 MB / +500 MB`) inside the app's private cache directory while enforcing a 100 MB free-space safety floor, plus one-tap full cleanup.

---

### 8. SensorLab (`:feature:sensorlab`)

A hardware sensor, compass/level, and GNSS satellite diagnostics panel for verifying on-device sensor accuracy and positioning performance.

#### Features

- **Full Sensor List & Live Waveforms**: Enumerates every hardware sensor (accelerometer, gyroscope, magnetometer, light, barometer, proximity, etc.) with expandable real-time readouts and scrolling waveform graphs.
- **Compass & Bubble Spirit Level**: Computes live azimuth, pitch, and roll from the accelerometer and magnetometer to render a smooth compass dial and dual-axis bubble level.
- **On-Demand GNSS Monitor**: Manually start GPS/GNSS monitoring to view live coordinates, altitude, accuracy, speed, Time-to-First-Fix (TTFF), and visible/used satellite counts.

---

### 9. LanBridge (`:feature:lanbridge`)

A lightweight LAN clipboard and file transfer utility powered by an embedded HTTP server — exchange text and files between phone and desktop over Wi-Fi without cables or extra desktop software.

#### Features

- **One-Tap Local HTTP Server**: Detects the device's LAN IP and starts an embedded HTTP server with optional 4-digit PIN protection for secure ad-hoc transfers.
- **Bidirectional Clipboard Sync**: Open the LAN URL in any desktop browser to send and receive text snippets, links, or debug logs with one-tap copy on both sides.
- **Streaming File Transfer & Management**: Drag-and-drop streaming file uploads, downloads, and deletions from the web UI; pick local files on the phone to share, open received files, and inspect transfer logs.

---

### 10. NotifLog (`:feature:notiflog`)

A notification history recorder and push-notification debugger for verifying message delivery, notification channels, and copy formatting.

#### Features

- **Real-Time Capture & Persistence**: Quietly records the latest 300 notifications including package ID, app label, title, body text, Channel ID, category, and timestamp.
- **Permission Guidance**: Shows live system Notification Access status with a one-tap shortcut to the system settings page.
- **Filtering, Search & Export**: Filter by app or search by keyword, copy individual notification entries, or export the full log as plain text or JSON.

---

### 11. DevCodec (`:feature:devcodec`)

A completely offline, zero-permission developer encoding, hashing, and formatting toolbox for everyday integration and debugging tasks.

#### Features

- **Base64 & URL Codec**: Real-time encoding and decoding for standard Base64, URL-Safe Base64, and URL percent-encoding.
- **Multi-Algorithm Hashing**: Instant **MD5 / SHA-1 / SHA-256 / SHA-512** digest calculation with uppercase/lowercase toggle and one-tap copy.
- **JWT Inspector**: Decodes JWT Header and Payload JSON completely offline while checking `iat`, `exp`, and `nbf` claims for token validity.
- **Timestamp & UUID Tools**: Live clock, bidirectional Unix second/millisecond timestamp conversion, and batch UUID v4 generation.
- **JSON Formatter & Validator**: Pure-local JSON pretty-printing, minification, and syntax validation with exact line and column error reporting.

---

### 12. MediaLab (`:feature:medialab`)

A zero-permission media codec, DRM, HDR, and Camera2 hardware capability inspector for playback compatibility checks and camera specification audits.

#### Features

- **Hardware & Software Codec Catalog**: Enumerates all audio and video encoders/decoders (H.264, HEVC, AV1, VP9, AAC, etc.) with HW/SW/Video/Audio filter chips, real-time search, and max supported video resolution and frame rate.
- **Widevine DRM & Display HDR**: Inspects Widevine security level (`L1 / L3`), system ID, algorithms, and HDCP levels alongside display HDR capabilities (HDR10, HDR10+, HLG, Dolby Vision) and luminance bounds.
- **Zero-Permission Camera2 Specs**: Reads every front, back, and external camera's hardware level (`LEGACY / LIMITED / FULL / LEVEL_3`), physical sensor size, max JPEG resolution, focal lengths, apertures, and OIS support with one-tap full report copy.

---

### 13. AudioTest (`:feature:audiotest`)

A hardware verification tool for testing speakers, earpieces, vibration motors, and microphones to complement display testing during device QA.

#### Features

- **Speaker & Earpiece Synthesizer**: Pure-local sine-wave PCM generator supporting Left, Right, and Stereo isolation, fixed tones (`250 Hz`–`8000 Hz`), continuous `200→4000 Hz` frequency sweeps, and Speaker vs Earpiece output routing.
- **Vibration & Haptics Suite**: Reports vibrator and amplitude-control capabilities and provides one-tap tests for short taps, double pulses, SOS patterns, Strong/Medium/Light intensities, and system haptic constants (`CLOCK_TICK / CONFIRM / REJECT / LONG_PRESS`).
- **On-Demand Mic Meter & Loopback**: Requests `RECORD_AUDIO` only when manually started to display live RMS/peak dBFS meters with a scrolling waveform chart, plus a 3-second in-memory record-and-playback loopback check.

---

### 14. LanScan (`:feature:lanscan`)

A local-network discovery tool combining subnet host scanning, TCP port probing, and mDNS/Bonjour service browsing for lab and QA environments.

#### Features

- **Concurrent `/24` Subnet Scan**: Detects the active LAN subnet and scans online hosts using both reachability probes and fast TCP checks (catching ICMP-blocking devices), displaying latency, hostnames, and open-port chips (highlighting `5555 ADB`).
- **Bounded TCP Port Probe**: Pre-fills targets directly from LAN scan results, offers a 16-port common developer preset and custom port ranges (capped at 500), and lists open ports with latency and service labels.
- **mDNS / NSD Service Discovery**: Uses Android's `NsdManager` to discover and resolve live LAN services including HTTP, wireless ADB (`_adb-tls-connect._tcp.` / `_adb-tls-pairing._tcp.`), printers, cast devices, and SSH.

---

### 15. WebViewLab (`:feature:webviewlab`)

An embedded H5 and Hybrid web debugging browser for verifying web campaigns, User-Agent rendering, storage state, and script errors right on the test device.

#### Features

- **Controlled Embedded Browser**: Supports URL navigation (auto-prepending `https://` while blocking unsafe local schemes), back/forward/reload controls, loading progress, and a toggle for Chrome remote debugging (`chrome://inspect`).
- **User-Agent Switcher & Data Wipe**: Quickly switch between Default, Android Mobile, iOS Safari, Desktop Chrome, and custom User-Agents, or wipe Cookies, WebStorage, and WebView cache in one tap.
- **Live Console & JS REPL**: Expandable split console capturing `console.log / warn / error` and page errors in real time, paired with a live `evaluateJavascript` REPL and quick inspection presets (`document.title`, `navigator.userAgent`, `document.cookie`, `localStorage`).

---

### 16. RegexDiff (`:feature:regexdiff`)

A zero-permission offline regular expression workbench and line-by-line Text/JSON diff viewer for verifying response payloads and regex rules on the go.

#### Features

- **Live Regex Highlighting & Capture Groups**: Supports `IgnoreCase / Multiline / DotMatchesAll` flags and 8 built-in developer presets (Email, URL, IPv4, UUID, SemVer, CN Phone, Date, Hex Color) with highlighted matches, numbered capture groups, and replacement previews.
- **Line-by-Line Text & JSON Diff**: Pure-local LCS diff engine highlighting added and removed lines with line numbers and summary counts, featuring ignore-whitespace, one-tap JSON pretty-printing before diffing, and unified diff copy.

---

### 17. FileHash (`:feature:filehash`)

A zero-storage-permission file integrity verifier and uninstalled APK inspector powered by Android's system SAF file picker.

#### Features

- **Single-Pass Multi-Hash Verification**: Streams any picked file once to compute **MD5 / SHA-1 / SHA-256 / SHA-512** simultaneously with progress feedback, and compares pasted expected checksums with instant Match/Mismatch badges.
- **Uninstalled APK Analysis**: Automatically inspects selected `.apk` files for package ID, label, version, Min/Target SDK, requested permissions, and **MD5 / SHA-1 / SHA-256** signing fingerprints while cleaning up temporary cache files immediately.
- **Text & Hex Dump Preview**: Toggle between safe UTF-8 text preview (first 16 KB) and canonical Hex Dump view (first 4 KB).

---

### 18. TestData (`:feature:testdata`)

A zero-permission offline QA test data factory and quick-paste snippet vault designed to streamline form validation and regression testing.

#### Features

- **Exact-Length Boundary Strings**: Generates strings of preset (`16 / 64 / 255 / 1024 / 4096`) or custom lengths (up to 20,000 characters) across ASCII, CJK, Digits, Emoji/ZWJ, and Symbol sets with live character and UTF-8 byte counts.
- **Edge-Case Payloads & Mock Generators**: One-tap copy cards for RTL scripts, ZWJ emoji sequences, zero-width whitespace, quote/escape characters, sanitization probes, and numeric extremes, plus mock Email, Mobile, Strong Password, UUID, and JSON user generators.
- **Offline Snippets Vault**: Persists frequently pasted test accounts, domains, and commands with tags, search, pin-to-top sorting, and one-tap copy.

---

### 19. QrBox (`:feature:qrbox`)

A zero-permission offline QR code generator, PNG sharer, and structured payload parser for debugging, Wi-Fi sharing, and DeepLink inspection.

#### Features

- **Full-Level Offline QR Generator**: Pure-Kotlin ISO/IEC 18004 encoder supporting **L / M / Q / H** error correction (V1–V12) and 4 foreground colors, with templates for Text/URL, Wi-Fi, MECARD contacts, and DeepLinks plus 1024×1024 PNG export/share.
- **Structured Payload Inspector**: Paste any QR payload (or pull from clipboard) to automatically parse `WIFI:`, `MECARD / vCard`, `HTTP / DeepLink` (with query parameter table and direct launch), `mailto / tel / geo`, and JSON payloads.
- **Local History**: Stores up to 30 saved QR entries for instant reload, copy, or removal.

---

## Build & Test

```bash
# Build the unified JokerBox APK (includes all 19 feature modules)
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease

# Run unit tests across all modules
./gradlew testDebugUnitTest
```

- `compileSdk`: 37
- `targetSdk`: 36
- `minSdk`: 24

---

## License & Disclaimer

This project is licensed under the [Apache License 2.0](../LICENSE). See [NOTICE](../NOTICE) for copyright and third-party dependency attributions.

```text
Copyright 2026 BurdenL

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

### Disclaimer & Compliance

- **Provided "AS IS"**: This software and its source code are provided on an "AS IS" basis without warranties of any kind; the author is not liable for any direct or indirect damages arising from its use, modification, or inability to use.
- **Legitimate Use Only**: This project is intended strictly for legitimate device debugging, test-device management, and QA self-testing. When using features involving device identifiers (such as Android ID or GAID), users are responsible for complying with applicable local laws, regulations, and store/platform policies.
- **Third-Party Dependencies**: Third-party libraries referenced by this project (AndroidX, Jetpack Compose, Kotlin, Google Play Services, etc.) remain subject to their respective licenses and terms of service.
