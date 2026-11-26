# ⚡ Voltix

![Android CI](https://github.com/Enskygr234/voltix-android/actions/workflows/android.yml/badge.svg)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-26-green)
![License](https://img.shields.io/badge/license-MIT-blue)

Open source battery and charging monitor for Android, built with Kotlin, Jetpack Compose and Room.

**[⬇️ Download the latest APK](https://github.com/Enskygr234/voltix-android/releases/latest)**

## Features

### Live monitoring
- Battery level, current (mA), power (W), voltage, temperature, health and technology
- **Automatic current unit detection.** Some devices (e.g. Samsung) report current in mA instead of the standard µA, and some flip the sign. Voltix learns the device's convention and corrects it.
- **Honest time estimates.** Time to full/empty (and to your charge limit) uses linear regression over the last 30 minutes, falling back to a current-based estimate. When there isn't enough data it says *"Calculating…"* instead of showing a fake number.

### Background service & alerts
- Foreground service with a live status-bar notification (mA, W, °C, time remaining)
- **Charge limit alert** (e.g. 80%) to extend battery lifespan
- Full charge, **high temperature** (with hysteresis) and **low battery** alerts
- Adaptive sampling: every 2 s while the app is open, every 15 s in the background
- Restarts automatically after reboot

### History & statistics
- Level, temperature and current charts for 6 h / 24 h / 7 days
- **Charging sessions** log: start → end level, duration, mAh added, average current, max temperature
- **Screen on vs. screen off drain** (%/hour and average mA) for the last 24 hours
- 30 days of data stored locally (Room), auto-pruned

### Tools
- **Battery health estimate:** real capacity calculated from mAh added during charging sessions, compared with design capacity
- **Charger / cable speed test:** 60-second measurement, ranked leaderboard of your chargers
- Home screen **widget**

### Settings
- Configurable alert thresholds, manual capacity override, battery optimization shortcut, data reset
- Material 3 with dynamic colors (Android 12+), light and dark theme, adaptive icon

## Architecture

```
app/src/main/java/com/voltix/app/
├── VoltixApp.kt                 # Application + manual DI container
├── MainActivity.kt              # Bottom navigation, permission request
├── data/
│   ├── BatteryReader.kt         # BatteryManager + sticky intent
│   ├── CurrentNormalizer.kt     # µA/mA and sign auto-detection
│   ├── SettingsStore.kt         # SharedPreferences → StateFlow
│   └── db/                      # Room: readings, charge sessions, charger tests
├── domain/                      # Pure Kotlin, fully unit-tested
│   ├── ChargeEstimator.kt       # Time-remaining (regression + current-based)
│   ├── SessionTracker.kt        # Charging session detection, mAh integration
│   ├── AlertEvaluator.kt        # Fire-once alerts with hysteresis
│   └── BatteryStats.kt          # Health estimator, screen on/off drain
├── service/
│   ├── BatteryMonitor.kt        # Sampling loop: record, track, alert, widget
│   ├── MonitorService.kt        # Foreground service
│   ├── Notifications.kt
│   └── BootReceiver.kt
├── widget/BatteryWidget.kt
└── ui/
    ├── VoltixViewModel.kt
    ├── components/              # Level ring, line chart, cards
    └── screens/                 # Home, History, Tools, Settings
```

## Build

Requirements: Android Studio (Ladybug or newer), JDK 17

```bash
git clone https://github.com/Enskygr234/voltix-android.git
cd voltix-android
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests
```

Every push runs tests and builds an APK in GitHub Actions. Pushing a `v*` tag publishes the APK to [Releases](https://github.com/Enskygr234/voltix-android/releases).

## Permissions

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | Live status notification and alerts |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Monitoring while the app is closed |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring after reboot |

No internet permission: all data stays on the device.

## License

MIT
