# Agent & Developer Guidelines (CLAUDE.md / AGENTS.md)

- **App Identity:** Keep `app_name = "WaveDeck"`, `metadata.json` `"name": "WaveDeck"`, and `applicationId = "com.aistudio.wavedeck.fmxrqt"` unchanged.
- **Audio & Car Safety:** Preserve `PersistedSettings` defaults (`eqPreset = EqPreset.CAR_CLEAN`, `antiWhineEnabled = true`, `lowLatencyMode = true`, `loudnessGainMb = 0`, `bassBoostStrength = 200`). Never enable `LoudnessEnhancer` when `antiWhineEnabled` is active.
- **Low-Latency Worldwide Radio:** Keep `DefaultLoadControl` `bufferForPlaybackMs = 250` shared across radio streams, built-in music, and video.
- **Play Compliance:** Never add `READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`, or `REQUEST_INSTALL_PACKAGES`. Keep `WaveDeckMediaService` declared with `foregroundServiceType="mediaPlayback"`.
- **Verification:** Run `./gradlew :app:testDebugUnitTest` and `compile_applet` after edits.
