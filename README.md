# X5 Lite Launcher

[![License: MIT](https://img.shields.io/badge/License-MIT-D4EE79.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-FAD865.svg)](#setup)
[![Internet](https://img.shields.io/badge/Internet%20Permission-None-FA6957.svg)](#permissions--privacy)

A lightweight, open-source Android app that maps your **GameSir X5 Lite** controller's **GameSir (`G`) button**—or custom button combos—to launch any app on your phone (Daijisho, ES-DE, Beacon, Moonlight, Steam Link, etc.).

- **Website / Landing Page:** [thymesoni.github.io/X5LiteLauncher](https://thymesoni.github.io/X5LiteLauncher/)
- **Downloads:** [Latest Release APK](https://github.com/Thymesoni/X5LiteLauncher/releases/latest)

## Features
- **Interactive X5 Lite Blueprint & List Picker:** Tap buttons directly on a visual GameSir X5 Lite controller layout or pick from a grouped list (plus optional live press detection).
- **Multiple Mappings & Smart Combos:** Supports single press, double press, long press, and 2-button combos (`G + A`, `G + B`, `G + X`, `G + Y`, `LB + RB`, `L3 + R3`).
  - Smart coexistence allows **`G` (single press)** and **`G + A` / `G + B`** to work together without blocking normal `A`/`B` gameplay.
  - Built-in guardrail avoids GameSir's hardware-reserved `View + Menu` mode-switch shortcut.
  - Double-tap waits for the 2nd key release + a short settle delay so Android's Home transition doesn't close the launched app.
- **Per-Mapping USB Auto-Launch:** Automatically open a chosen app the moment your GameSir X5 Lite plugs into USB-C.
- **Live Controller Status on Home:** Automatically reflects when your X5 Lite connects or disconnects.
- **Ultra-Lean Background Footprint:**
  - Runs the Accessibility Service in an isolated `:listener` process with **zero Jetpack Compose / UI libraries in RAM** when the app is closed.
  - Uses an **O(1) zero-allocation fast-path** for unbound gameplay keys.
  - Subscribes to **zero window/view accessibility events** (hardware key filtering only).

## Setup
1. Download and install the latest APK from [Releases](https://github.com/Thymesoni/X5LiteLauncher/releases/latest).
2. Open **X5 Lite Launcher**, tap a mapping card (or **+ Add Mapping**), pick your target app, and choose your button/combo on the blueprint.
3. Tap **Enable Button Listener Service** → **Installed / Downloaded apps** → enable **X5 Lite Button Launcher**.
   - *Android 13+ note:* If Android displays *"Restricted setting"*, open **App Info** for X5 Lite Launcher → tap `⋮` (top-right) → **Allow restricted settings**, then enable it in Accessibility Settings.
4. Plug in your GameSir X5 Lite and press the **GameSir (`G`)** button!

> **Note on Google Play Protect:** Sideloaded APKs signed with a personal/indie key that declare an Accessibility Service routinely trigger Play Protect's "Unrecognized app" prompt. This project is 100% open source, requests **no internet permission**, and includes a [GitHub Actions workflow](.github/workflows/release.yml) that builds and hashes the APK directly from this repository.

## Permissions & Privacy
| Permission | Declared? | Reason |
|---|---|---|
| `INTERNET` | **No** | Zero network access; cannot transmit any data. |
| `BIND_ACCESSIBILITY_SERVICE` | Yes | Hardware key filtering (`flagRequestFilterKeyEvents`) only. Does not subscribe to window events or read screen content. |
| `SYSTEM_ALERT_WINDOW` | Optional | Optional toggle for Xiaomi/HyperOS, Samsung, and OnePlus background launch reliability. |
| Storage / Contacts / Location / Camera / Mic | **No** | Never requested. |

## Building from Source
Requirements: **JDK 17 or 21** and **Android SDK (API 35 / Build-Tools 35.0.0)**.

```bash
./gradlew testReleaseUnitTest assembleRelease
```

The minified APK is output to `app/build/outputs/apk/release/app-release.apk`.

## License
Licensed under the [MIT License](LICENSE).
