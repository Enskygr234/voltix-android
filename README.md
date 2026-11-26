# ⚡ Voltix

![Android CI](https://github.com/Enskygr234/voltix-android/actions/workflows/android.yml/badge.svg)

Open source battery and charge monitoring app for Android. Built with Kotlin and Jetpack Compose.

## Features

- Live battery level, current (mA), power (W), voltage and temperature
- **Automatic current unit detection:** some devices (e.g. Samsung) report current in mA instead of the standard µA, and some with a flipped sign. Voltix detects this and corrects it.
- **Honest estimates:** time to full or empty is calculated with linear regression over the last 30 minutes. When there is not enough data it shows "Calculating…" instead of a made-up number.
- Material 3 with dynamic colors, light and dark theme

## Roadmap

- [ ] Charge limit alert (e.g. at 80%)
- [ ] 24-hour / 7-day history charts (Room)
- [ ] Charger and cable speed test
- [ ] Battery health estimate (real vs. design capacity)
- [ ] Notification bar and home screen widget
- [ ] Temperature alarm

## Build

Requirements: Android Studio (Ladybug or newer), JDK 17

```bash
git clone https://github.com/Enskygr234/voltix-android.git
```

Open the project in Android Studio and press **Run**. On first open, Android Studio downloads the Gradle wrapper and dependencies automatically.

Run the tests:

```bash
./gradlew testDebugUnitTest
```

## Architecture

```
app/src/main/java/com/voltix/app/
├── data/
│   ├── BatteryReader.kt       # Reads data from BatteryManager
│   ├── CurrentNormalizer.kt   # Corrects µA/mA and sign differences
│   └── BatterySnapshot.kt
├── domain/
│   └── ChargeEstimator.kt     # Time-remaining estimate
└── ui/
    ├── BatteryViewModel.kt    # StateFlow, refreshes every 2 s
    └── BatteryScreen.kt       # Compose UI
```

## License

MIT
