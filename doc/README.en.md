# JokerBox

> **Language / 语言 / 語言**: [简体中文](../README.md) | **English** | [繁體中文（台灣）](./README.zh-TW.md)

An all-in-one, multi-module Android debugging, QA, and device utility toolbox built with Kotlin and Jetpack Compose (Material 3).

## Module Overview

This repository follows a **`app` host + `core` shared library + 11 independent `feature/*` libraries + `build-logic` convention plugins** architecture. All feature modules remain cohesive and decoupled, and `:app` aggregates them into a single unified **JokerBox** APK (`com.jerryteam.jokerbox`) with built-in localization for English (default), Simplified Chinese (`zh-rCN`), and Traditional Chinese (`zh-rTW`).

```text
Joker/
├── app/           # Unified application host (dashboard, settings, about, FileProvider, adaptive icon)
├── core/          # Shared Material 3 navigation controls & base resources
├── feature/       # 11 standalone Android Library feature modules
├── build-logic/   # Shared Gradle convention plugins (SDK versions & Compose baselines)
└── doc/           # Multilingual documentation (English & Traditional Chinese)
```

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

---

## Module Details

### 1. DisplayJ (`:feature:displayj`)

A lightweight utility for labeling Android test devices. Enter any identifier text to render a centered wallpaper and pin an ongoing notification, making test-farm devices instantly distinguishable at a glance.

#### Features

- **Text-to-Wallpaper**: Automatically wraps and scales text to fit the device's physical screen resolution (`visibleCropHint` applied to avoid launcher parallax cropping).
- **Ongoing Notification**: Displays the same label persistently in the notification shade / lock screen for quick identification. Requests notification permission on Android 13+.
- **Boot Auto-Restore**: `BootCompletedReceiver` automatically restores the saved wallpaper and notification after device reboot.
- **GAID Reader**: Appends the device's Google Advertising ID (GAID) to the input field when Google Play Services is installed (returns empty/zeros if ad tracking is restricted).

#### Permissions

| Permission | Purpose |
|---|---|
| `SET_WALLPAPER` | Apply the generated label bitmap as the system wallpaper |
| `POST_NOTIFICATIONS` | Show the ongoing notification on Android 13+ |
| `RECEIVE_BOOT_COMPLETED` | Automatically restore wallpaper and notification after reboot |
| `com.google.android.gms.permission.AD_ID` | Read the Google Advertising ID (GAID) |

#### Directory Structure

```text
feature/displayj/src/main/java/com/jerryteam/displayj/
├── ui/
│   └── DisplayJScreen.kt        # Compose UI: label input, GAID button, apply action
└── label/
    ├── LabelImageGenerator.kt   # Text -> centered bitmap renderer
    ├── WallpaperApplier.kt      # Wallpaper setter with visibleCropHint
    ├── LabelNotifier.kt         # Ongoing notification creation & updates
    ├── LabelStore.kt            # SharedPreferences persistence for last label
    ├── LabelApplier.kt          # Orchestrates render -> wallpaper -> store -> notify
    ├── BootCompletedReceiver.kt # Re-applies label after device boot
    └── GaidProvider.kt          # Google Advertising ID (GAID) reader
```

---

### 2. DeviceInfo (`:feature:deviceinfo`)

A zero-runtime-permission device specification viewer and exporter built in Kotlin + Jetpack Compose (Material 3).

#### Features

- **System & Hardware**: Brand, manufacturer, model, device codename, product, hardware/board, Android version & API level, security patch level, build ID, kernel version, CPU cores, supported ABIs, SoC (Android 12+), physical/logical resolution, DPI & density scale, refresh rate, uptime, and build fingerprint.
- **Memory, Storage & Battery**: Available/used/total RAM and low-memory state; internal storage breakdown; battery level, charging state, power source (AC/USB/Wireless), temperature, voltage, and health.
- **Network & Locale**: Active transport (Wi-Fi / Cellular / Ethernet / VPN / Bluetooth), internet validation status, local IPv4/IPv6 addresses, carrier, system language/locale, and time zone with UTC offset.
- **Device Identifiers**: Android ID, GAID & limit-ad-tracking status, Google Play Services availability and version.
- **Fast Interaction**: Real-time keyword filtering, tap-to-copy individual items, copy section, copy full plain-text report, and manual refresh.

#### Permissions

| Permission | Purpose |
|---|---|
| `ACCESS_NETWORK_STATE` | Read active network transport and capabilities (normal permission) |
| `com.google.android.gms.permission.AD_ID` | Read GAID on Android 13+ |

#### Directory Structure

```text
feature/deviceinfo/src/main/
├── java/com/jerryteam/deviceinfo/
│   ├── model/
│   │   └── DeviceInfoModels.kt                  # Models, search filter, formatters & text export
│   ├── collector/
│   │   ├── SystemHardwareCollector.kt           # System, hardware, CPU, display & uptime
│   │   ├── MemoryStorageBatteryCollector.kt     # RAM, internal storage & battery metrics
│   │   ├── NetworkLocaleCollector.kt            # Network, local IPs, carrier, locale & timezone
│   │   ├── IdentifierCollector.kt               # Android ID, GAID & Play Services status
│   │   └── DeviceInfoRepository.kt              # Aggregates all collectors on Dispatchers.IO
│   └── ui/
│       └── DeviceInfoScreen.kt                  # Compose UI: search, cards, refresh & copy
└── res/
    ├── values/strings.xml                       # Default English strings
    ├── values-zh-rCN/strings.xml                # Simplified Chinese strings
    └── values-zh-rTW/strings.xml                # Traditional Chinese strings
```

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

#### Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Run Ping, TCP, HTTP(S), DNS, public IP, and download speed tests |
| `ACCESS_NETWORK_STATE` | Inspect current network type, interface, DNS, gateway, proxy, and link capabilities |

#### Directory Structure

```text
feature/nettest/src/main/
├── java/com/jerryteam/nettest/
│   ├── engine/
│   │   ├── NetworkEnvironmentCollector.kt       # Active network, IPs, DNS, gateway & proxy
│   │   ├── ConnectivityProber.kt                # ICMP Ping, TCP port & HTTP(S) probe engine
│   │   ├── DnsAndPublicIpProber.kt              # DNS lookup & public egress IP detection
│   │   ├── DownloadSpeedTester.kt               # Streaming download throughput engine
│   │   └── NetTestFormatters.kt                 # Host/URL validation, speed/latency & Ping parser
│   └── ui/
│       └── NetTestScreen.kt                     # 4-tab Compose UI with one-tap copy
└── res/
    ├── values/strings.xml                       # Default English strings
    ├── values-zh-rCN/strings.xml                # Simplified Chinese strings
    └── values-zh-rTW/strings.xml                # Traditional Chinese strings
```

---

### 4. AppInspector (`:feature:appinspector`)

Installed package and signing certificate analyzer (localized in `en`, `zh-rCN`, `zh-rTW`).

- **Features**: Search all / user / system apps by name or package ID; inspect version, SDK levels, APK size, and install path; one-tap copy **MD5 / SHA-1 / SHA-256** signing fingerprints; review declared/requested permissions and exported components; open system app settings, launch the app, or share/export its APK via `FileProvider`.
- **Permissions**: `QUERY_ALL_PACKAGES` (required to enumerate installed packages).

---

### 5. IntentLab (`:feature:intentlab`)

On-device DeepLink and Intent debugging workbench.

- **Features**: Visual builder for `Action` (including `VIEW`, `SEND`, `DIAL`, `SETTINGS`, `APP_DETAILS` presets), `Data URI`, `MIME Type`, target package/component, and dynamic `Extras` (String/Int/Boolean); resolve matching handler apps, launch directly, track history & favorites, and copy equivalent `adb shell am start` commands.
- **Permissions**: No dangerous runtime permissions.

---

### 6. ScreenTest (`:feature:screentest`)

Zero-permission display, refresh-rate, and multi-touch verification suite.

- **Features**: Full-screen immersive solid color / gradient / color-bar dead-pixel & burn-in check (tap to cycle, long-press or back to exit); multi-touch pointer canvas with max simultaneous touch counter; `Choreographer`-based live FPS / frame-time / jank monitor and supported display modes; status bar, navigation bar, and `DisplayCutout` pixel/dp safe-area visualization with copyable report.
- **Permissions**: Zero permissions.

---

### 7. StressTest (`:feature:stresstest`)

Zero-permission stability and resource pressure simulator.

- **Features**: Keep-awake mode (adjustable brightness, auto-stop timer, and OLED burn-in drift dimmer); OOM-safe memory pressure blocks (`+16 / +64 / +128 MB`, manual release, and automatic cleanup on exit); controlled private-cache file filler (`+50 / +200 / +500 MB`, preserving a 100 MB safety floor, one-tap cleanup).
- **Permissions**: Zero permissions.

---

### 8. SensorLab (`:feature:sensorlab`)

Hardware sensor monitor, compass/level, and on-demand GNSS status panel.

- **Features**: Lists all hardware sensors with expandable live readings and scrolling waveform charts; accelerometer + magnetometer Canvas compass and dual-axis bubble spirit level; on-demand GPS/GNSS coordinates, accuracy, speed, TTFF, and visible/used satellite counts.
- **Permissions**: `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (requested only when the user manually starts GNSS monitoring).

---

### 9. LanBridge (`:feature:lanbridge`)

Built-in pure-Kotlin/Java `ServerSocket` LAN clipboard and file transfer bridge.

- **Features**: One-tap local HTTP server displaying the LAN URL (with optional 4-digit PIN protection); access from any desktop browser for bidirectional clipboard sync and drag-and-drop streaming file upload/download/delete; share local phone files, open received files, and inspect live transfer logs.
- **Permissions**: `INTERNET`, `ACCESS_NETWORK_STATE`.

---

### 10. NotifLog (`:feature:notiflog`)

Notification history recorder and push-notification debugger.

- **Features**: Captures and persists the latest 300 notifications via `NotificationListenerService` (package name, app label, title, text, Channel ID, category, and timestamp); displays listener permission status with a one-tap jump to system settings; supports per-app filtering, keyword search, single-item copy, and full export (plain text / JSON).
- **Permissions**: System Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`).

---

### 11. DevCodec (`:feature:devcodec`)

Fully offline developer encoding, hashing, and formatting toolbox.

- **Features**: Base64 (standard / URL-Safe) and URL encode/decode; MD5 / SHA-1 / SHA-256 / SHA-512 hashing; JWT Header/Payload plain decoding with `iat` / `exp` / `nbf` validity checks; live Unix timestamp converter and batch UUID v4 generator; pure-Kotlin JSON pretty-printer, minifier, and line/column error validator.
- **Permissions**: Zero permissions, 100% offline.

---

### 12. App (`:app`) — Unified JokerBox Entry

The application host module (`com.jerryteam.jokerbox`) integrating all 11 feature libraries:

- **Modern Icon-Matched UI**: Indigo-to-Royal-Blue Material 3 theme with Cyan, Gold, and Coral accents derived directly from the JokerBox adaptive icon (light & dark modes, plus optional Material You dynamic color in Settings).
- **Fast Discovery**: Pill search bar, one-tap 2-column grid / 1-column list toggle in the top bar, horizontal category chips (`All` / `Device` / `Network` / `Dev & Debug`), and a persistent **Recent** quick-launch strip.
- **Settings & About**: Theme mode, brand palette preview, dynamic color toggle, dashboard layout, in-app 3-locale switcher (`en` / `zh-rCN` / `zh-rTW`), cache size & one-tap clear, system permission shortcuts, and a branded About screen displaying package info, SDK versions, signing `SHA-256`, install/update timestamps, license, and repository link.
- **Unified Infrastructure**: Central `FileProvider` (covering both `:feature:appinspector` APK sharing and `:feature:lanbridge` file sharing), `locales_config.xml`, and automatic cleanup of memory pressure blocks and the LAN server on exit.

---

## Build & Test

```bash
# Build the unified JokerBox APK (includes all 11 feature modules)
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
