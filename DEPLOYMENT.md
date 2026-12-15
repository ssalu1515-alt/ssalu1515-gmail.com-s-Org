# Deployment Guide — WaveDeck

## 1. Debug APK (Direct Testing on Android Devices)
```bash
./gradlew assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## 2. Google Play Store Release Build (AAB)
1. Configure signing credentials via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) in a secure CI/CD or local release environment.
2. Build the signed Android App Bundle:
```bash
./gradlew bundleRelease
```
3. Upload `app/build/outputs/bundle/release/app-release.aab` in Google Play Console.
4. Ensure Google Play metadata lists `WaveDeck` (<=30 chars), declares `foregroundServiceType="mediaPlayback"` justification (background internet radio & car audio playback), and reflects optional `RECORD_AUDIO` consent for Live Host Mic Check.
