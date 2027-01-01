# FruityDisk

An Android storage cleanup, disk space analysis, RAM optimizer, and debloater app inspired by [MangoDisk](https://github.com/harry0703/MangoDisk).

![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.22-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)

## Features

### Storage & Cleanup
- **Storage Overview** — Multi-API disk space probe (`StorageStatsManager` → `StatFs` fallbacks → `File` space) with usage ring and MediaStore category treemap.
- **Deep Cleanup** — Scans app cache, thumbnails, Downloads, leftover APK installers, temp/log files, build artifacts (`node_modules`, `.gradle`, `__pycache__`), local AI model folders, and empty directories, with risk badges and live deletion progress bar.
- **Large Files** — Threshold filters (`10 MB+`, `25 MB+`, `50 MB+`, `100 MB+`) with batch delete and progress dialog.
- **Duplicate Finder** — 3-stage matcher (file size → 64 KB partial hash → full SHA-256) with **Smart** selection keeping the oldest original per group.
- **Space Analysis** — Interactive drill-down folder treemap with breadcrumbs and per-item deletion.

### System Optimization & Debloating
- **RAM Optimizer** — Closes background non-system apps with before/after memory stats. Uses `am force-stop` when Shizuku or Root is active (while protecting FruityDisk, Shizuku, the default launcher, and the default keyboard).
- **Debloater & Anti-Tracker** — Detects 50+ known OEM bloatware, carrier installer, and telemetry packages (Meta, Xiaomi, Samsung, Oppo/OnePlus/Realme, Huawei, Vivo, ByteDance, etc.).
  - **Shizuku Mode (No Root)** — Dedicated setup card; one-tap & batch **Disable**, **Remove (`--user 0`)**, and **Restore** right inside the app.
  - **Root Mode (`su`)** — Dedicated card for Magisk / KernelSU devices.
  - **Standard Mode** — Opens App Info directly or copies safe no-root ADB commands.
- **App Manager** — Installed app list with search, System toggle, `StorageStatsManager` APK/data/cache breakdown (requires Usage Access), and uninstall shortcuts.
- **Privacy Cleanup** — Clear clipboard, FruityDisk cache, operation history, plus quick links to Android Privacy / Advertising ID settings and Chrome site data.
- **System Monitor** — Live 2-second sampling of RAM, internal storage, battery percentage/temperature/voltage/status, and CPU cores.
- **Operation History** — Persisted log (`history.json`) tracking cleaned items and total reclaimed space.

### Customization
- **16 Themes** — 12 Fruit themes (Mango, Strawberry, Kiwi, Blueberry, Grape, Watermelon, Peach, Lemon, Avocado, Dragonfruit, Coconut, Plum) + 4 Classic themes (Ocean, Graphite, Midnight, Glacier).
- **Appearance Modes** — System, Light, and Dark.
- **Follow Wallpaper (Material You)** — Dynamic color palette on Android 12+.
- **Frosted Glass Mode** — macOS-inspired translucent cards over an ambient glow backdrop.

## Requirements

- **Android 7.0 (API 24)** or newer (`targetSdk 34`)
- **All Files Access** (optional, for scanning Downloads, large files, duplicates, and folders)
- **Usage Access** (optional, for per-app data & cache sizes)
- **Shizuku** (optional, no root) or **Root (`su`)** for in-app debloating and deep force-stop RAM optimization

## Building From Source

### Prerequisites
- JDK 17
- Android SDK Platform 34 & Build-Tools 34.0.0
- Android Studio (recommended) or command-line Gradle

### Build Debug APK
```bash
./gradlew assembleDebug
```
On Windows:
```powershell
.\gradlew.bat assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Build Signed Release APK
Create a `keystore.properties` file in the project root (never commit it):
```properties
storeFile=signing/your-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=your-alias
keyPassword=YOUR_KEY_PASSWORD
```
Then run:
```bash
./gradlew assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`

## Built With
- Kotlin & Android SDK (API 24–34)
- Jetpack Compose & Material Design 3
- Material Icons Extended
- Kotlin Coroutines
- [Shizuku API](https://github.com/RikkaApps/Shizuku-API) by Rikka (optional no-root ADB-shell bridge)

## Credits
- **Original Inspiration:** [MangoDisk](https://github.com/harry0703/MangoDisk) created by **harry0703** ([mangodisk.app](https://mangodisk.app)) — open-source disk cleanup and storage analysis for macOS, Windows, and Linux.
- **Shizuku:** [shizuku.rikka.app](https://shizuku.rikka.app) by Rikka.

## License
Licensed under the **GNU General Public License v3.0 (GPL-3.0-only)** — see [LICENSE](LICENSE) for full details.
