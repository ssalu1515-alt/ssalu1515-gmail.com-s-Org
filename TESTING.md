# Testing & Verification — WaveDeck

## Automated Test Suites
Run all JVM unit and Robolectric tests:
```bash
./gradlew :app:testDebugUnitTest
```

### Verified Automated Coverage (`app/src/test/java/com/example/`)
- `ExampleUnitTest.kt`: Equalizer band scaling & arithmetic sanity checks.
- `ExampleRobolectricTest.kt`: Android resource integrity (`WaveDeck` app name preserved).
- `WaveDeckFeatureTests.kt`:
  - Radio Browser API search URL builder, JSON parsing, duplicate/invalid URL filtering, and low-bandwidth bitrate sorting.
  - AzuraCast & Icecast JSON status parsing.
  - Strict stream URL validation & Android Keystore fallback secret storage.
  - Hardware capability matrix never assuming FM RX implies FM TX, and Car Connect zero-hardware prioritization.
  - Preservation of existing `PersistedSettings` defaults (`CAR_CLEAN`, `antiWhineEnabled = true`, `lowLatencyMode = true`, `loudnessGainMb = 0`, `bassBoostStrength = 200`).

## Physical Hardware / Vehicle Testing Matrix
- **Simulated / Automated:** JVM + Robolectric SDK 36 tests; debug APK build compilation (`compile_applet` / `./gradlew assembleDebug`).
- **Requires On-Device / In-Car Verification:** Physical vehicle Bluetooth steering-wheel AVRCP, 3.5mm AUX ground-loop noise behavior, USB-C DAC audio routing, lock-screen media controls, and device-specific OEM battery optimizations across HONOR, Samsung, Xiaomi, Pixel, and Motorola.
