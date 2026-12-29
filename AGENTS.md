# AGENTS.md

Guidelines and project rules for AI coding agents working in the **Joker** repository.

---

## 1. Repository & Module Overview

This is a multi-module Android project (`AGP 9.5.0`, `compileSdk 37`, `minSdk 24`):

| Module | Type / Namespace | Tech Stack & Constraints |
|---|---|---|
| `:app` | Application (`com.jerryteam.jokerbox`) | Unified **Joker** all-in-one app in Kotlin + Jetpack Compose (Material 3). Aggregates all 11 `:feature:*` library modules behind a searchable card-grid dashboard (`en`, `zh-rCN`, `zh-rTW`), hosts the single launcher `MainActivity`, settings/about screens, unified `FileProvider` (`joker_file_paths.xml`), `locales_config.xml`, and app-level versioning/signing/R8. |
| `:core` | Library (`com.jerryteam.jokerbox.core`) | Shared UI navigation components (`JokerBackButton`, `JokerMoreButton`) and base resources automatically wired into `:app` and all `:feature:*` modules via `build-logic`. |
| `:feature:displayj` | Library (`com.jerryteam.displayj`) | Kotlin + Jetpack Compose (Material 3). Device-label wallpaper, ongoing notification, boot restore, and GAID reader (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:deviceinfo` | Library (`com.jerryteam.deviceinfo`) | Kotlin + Jetpack Compose (Material 3). Device info viewer with localization (`en` default, `zh-rCN`, `zh-rTW`). All user-facing strings (UI and collectors) must live in `strings.xml` and stay 100% key-synchronized across all 3 locales. |
| `:feature:nettest` | Library (`com.jerryteam.nettest`) | Kotlin + Jetpack Compose (Material 3). Network diagnostics & download speed test tool (`en` default, `zh-rCN`, `zh-rTW`). All user-facing strings (UI and network collectors) must live in `strings.xml` and stay 100% key-synchronized across all 3 locales. |
| `:feature:appinspector` | Library (`com.jerryteam.appinspector`) | Kotlin + Jetpack Compose (Material 3). Installed app & signing certificate inspector (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). Shares `:app`'s unified `FileProvider` (`shared_apks/`). |
| `:feature:intentlab` | Library (`com.jerryteam.intentlab`) | Kotlin + Jetpack Compose (Material 3). DeepLink & Intent builder/launcher with history & ADB command generator (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:screentest` | Library (`com.jerryteam.screentest`) | Kotlin + Jetpack Compose (Material 3). Zero-permission dead-pixel, multi-touch, FPS/refresh-rate, and WindowInsets/cutout tester (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:stresstest` | Library (`com.jerryteam.stresstest`) | Kotlin + Jetpack Compose (Material 3). Zero-permission keep-awake, memory pressure, and cache storage filler tool (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:sensorlab` | Library (`com.jerryteam.sensorlab`) | Kotlin + Jetpack Compose (Material 3). Hardware sensor monitor, compass/spirit level, and on-demand GNSS monitor (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:lanbridge` | Library (`com.jerryteam.lanbridge`) | Kotlin + Jetpack Compose (Material 3). Built-in pure-Java `ServerSocket` LAN clipboard & file transfer tool (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). Shares `:app`'s unified `FileProvider` (`lanbridge_files/`). |
| `:feature:notiflog` | Library (`com.jerryteam.notiflog`) | Kotlin + Jetpack Compose (Material 3). `NotificationListenerService`-based notification history logger & exporter (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |
| `:feature:devcodec` | Library (`com.jerryteam.devcodec`) | Kotlin + Jetpack Compose (Material 3). Zero-permission offline Base64/URL, Hash, JWT, Timestamp/UUID, and JSON formatter (`en`, `zh-rCN`, `zh-rTW` 100% key-synchronized). |

> **Build & Resource Hygiene**: Common Android/Compose settings and baseline dependencies are managed centrally in `build-logic/` (`joker.android.application.compose` and `joker.android.library.compose`). Because `:core` and all 11 `:feature:*` libraries merge into `:app`, never reuse conflicting string keys (prefix common keys with `<module>_`), never declare duplicate launcher activities or `FileProvider` authorities inside feature libraries, and keep each library's tool icon named `drawable/ic_<module>.xml`.

---

## 2. Android Application Versioning Rules

Whenever creating a new app module, bumping versions, or preparing a release, strictly follow these rules.

### 2.1 `versionName` (Semantic Versioning)

Format: `MAJOR.MINOR.PATCH[-<stage>.<num>]`

- **`MAJOR` (`0..99`)**: Breaking changes, major architectural rewrites, or major UX redesigns.
- **`MINOR` (`0..99`)**: Backward-compatible new features or capabilities.
- **`PATCH` (`0..99`)**: Bug fixes, copy/localization updates, or minor optimizations.
- **Pre-release suffix (optional)**:
  - `-alpha.<N>`: Internal testing builds (`N >= 1`)
  - `-beta.<N>`: Public/external beta builds (`N >= 1`)
  - `-rc.<N>`: Release candidate builds (`N >= 1`)
  - Release builds must **not** carry a pre-release suffix.
- **Debug suffix**: Configure `versionNameSuffix = "-debug"` under `buildTypes.debug` when distinguishing debug builds from release builds.
- **Pre-1.0 development**: Use `0.x.y` before the first stable release (`1.0.0`).

### 2.2 `versionCode` (Deterministic Monotonic Integer)

`versionCode` must be a strictly increasing 32-bit positive integer (Google Play limit: `2,100,000,000`).

Compute `versionCode` using:

```text
versionCode = MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + STAGE
```

**`STAGE` ranges (`00..99`):**

| Stage | Range | `versionName` Example | `versionCode` Example |
|---|---|---|---|
| `alpha` | `01..49` | `1.0.0-alpha.1` | `1000001` |
| `beta` | `50..79` | `1.0.0-beta.1` | `1000050` |
| `rc` | `80..89` | `1.0.0-rc.1` | `1000080` |
| `release` | `90` | `1.0.0` | `1000090` |
| Emergency re-spin | `91..99` | `1.0.0` (rebuild) | `1000091` |

**Examples across versions:**
- `1.0.0-alpha.1` → `1000001`
- `1.0.0-beta.1` → `1000050`
- `1.0.0-rc.1` → `1000080`
- `1.0.0` → `1000090`
- `1.0.1` → `1000190`
- `1.2.0` → `1020090`
- `2.0.0` → `2000090`

> If ABI APK splits are ever introduced (instead of AAB), reserve a leading ABI digit (e.g., `armeabi-v7a = 1`, `arm64-v8a = 2`, `x86_64 = 3`) or rely on AAB auto-splitting.

### 2.3 Multi-Module Versioning & Tagging

1. **Application module versions**: `:app` (and any future `com.android.application` module) maintains its own `versionName` and `versionCode` values. Feature library modules do not define `versionCode` / `versionName`.
2. **Git Tag format**: Always prefix tags with the application module name:
   - `<module>/v<versionName>` (e.g., `app/v1.0.0`)
3. **Recommended APK artifact naming** (when renaming outputs):
   - `<module>-v<versionName>(<versionCode>)-<buildType>.apk`
   - Example: `deviceinfo-v1.0.0(1000090)-release.apk`

### 2.4 Gradle Kotlin DSL Template

When configuring or updating a module's version in `<module>/build.gradle.kts`, prefer explicit numeric components so `versionCode` stays consistent with `versionName`:

```kotlin
val vMajor = 1
val vMinor = 0
val vPatch = 0
val vStage = 90 // alpha: 1..49, beta: 50..79, rc: 80..89, release: 90, respin: 91..99

android {
    defaultConfig {
        versionCode = vMajor * 1_000_000 + vMinor * 10_000 + vPatch * 100 + vStage
        versionName = "$vMajor.$vMinor.$vPatch"
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
    }
}
```

### 2.5 Mandatory Agent Checklist for Version Changes

1. **Never decrease or reuse `versionCode`** for a module that has already been distributed or released.
2. **Keep `versionCode` and `versionName` strictly aligned** via the formula above; never update one without checking the other.
3. **Ensure upward install compatibility** when promoting pre-releases to release (e.g., `1.2.0-rc.1` `1020080` → `1.2.0` `1020090`).
4. **Never re-ship a broken release with the same `versionCode`**: either increment `STAGE` (`90` → `91`) for an emergency rebuild or bump `PATCH`.
5. **Verify before finishing**: Run `./gradlew :<module>:assembleDebug :<module>:assembleRelease` (and unit tests if present) after any version or build script change.
6. **Release hygiene**: When cutting an official release, update version numbers, update `README.md` / changelog if applicable, and create the `<module>/v<versionName>` Git tag only when requested by the user.
