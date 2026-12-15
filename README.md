# WaveDeck

WaveDeck (`com.aistudio.wavedeck.fmxrqt`) is a native Android (Kotlin + Jetpack Compose + Media3) car audio/video deck, worldwide live internet radio explorer, personal 24/7 Icecast/AzuraCast station manager, 5-band hardware DSP equalizer, and FM frequency companion.

## Key Capabilities
- **FM Tuner Companion & Regional Presets:** Interactive haptic FM dial (`87.5–108.0 MHz`, US, EU/Global, Saudi Arabia, Japan) with 6 persistent car presets and one-tap **Load KSA FM** presets.
- **Worldwide Live Radio Explorer:** Real-time search and discovery via open-source **Radio Browser API** HTTPS mirrors (Trending, Saudi Arabia, News, Music, Sports, Quran/Faith, Favorites, Recent), automatic stream reconnection, ICY metadata display, low-bandwidth (`<=96 kbps`) mode, sharing, and broken-stream reporting — routed through the same **250 ms low-latency** ExoPlayer pipeline and Car Anti-Whine DSP.
- **Car Anti-Whine DSP & Clean Headroom:** Default `CAR_CLEAN` 5-band EQ, 3–14 kHz whine notch filter, `0 dB` loudness cap, and `82%` clean output headroom to prevent AUX/FM alternator whine and preamp clipping.
- **Built-in Audio & Video Deck:** 7 offline stereo tracks and 6 offline H.264/AAC MP4 videos with Shuffle, Repeat (`ALL`/`ONE`/`OFF`), Playback Speed (`0.75x–1.5x`), Sleep Timer, Fit/Fill/Zoom video modes, and fullscreen playback.
- **Car Connect Wizard & Driving Mode:** Vehicle stereo compatibility matching, step-by-step setup (Bluetooth, AUX, USB-C, Cabin Boost, external FM modulator), and oversized-target distraction-free Driving Mode.
- **Personal 24/7 Radio Station:** AzuraCast & Icecast live server monitor, listener stats, Android Keystore AES-256-GCM encrypted API keys, AutoDJ playlist selection, and explicit-consent live microphone check.
- **Global Accessibility & Updates:** Dark Cockpit, Daylight Light, and AMOLED Black themes; 9 languages including Arabic & Urdu RTL; adjustable text size; reduced-motion/low-performance options; Play Store & optional HTTPS JSON update checking.

## Build & Test
```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```
