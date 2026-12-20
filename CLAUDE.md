# Agent & Developer Guidelines (CLAUDE.md / AGENTS.md)

- **App Identity:** Keep `app_name = "WaveDeck"`, `metadata.json` `"name": "WaveDeck"`, and `applicationId = "com.aistudio.wavedeck.fmxrqt"` unchanged.
- **Audio & Car Safety:** Preserve `PersistedSettings` defaults (`eqPreset = EqPreset.CAR_CLEAN`, `antiWhineEnabled = true`, `lowLatencyMode = true`, `loudnessGainMb = 0`, `bassBoostStrength = 200`). Never enable `LoudnessEnhancer` when `antiWhineEnabled` is active.
- **Low-Latency Worldwide Radio:** Keep `DefaultLoadControl` `bufferForPlaybackMs = 250` shared across radio streams, built-in music, and video.
- **Play Compliance:** Never add `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, or `REQUEST_INSTALL_PACKAGES`. `READ_MEDIA_AUDIO` is allowed (owner's decision): WaveDeck is a music player that lists the user's local songs; keep it declared and declare it in Play Console. Play builds (`.aab`, `BuildConfig.PLAY_STORE_BUILD`) must not self-update outside Google Play. Keep `WaveDeckMediaService` declared with `foregroundServiceType="mediaPlayback"`.
- **Verification:** Run `./gradlew :app:testDebugUnitTest` and `compile_applet` after edits.
