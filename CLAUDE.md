# Agent & Developer Guidelines (CLAUDE.md / AGENTS.md)

- **App Identity:** Keep `app_name = "WaveDeck"`, `metadata.json` `"name": "WaveDeck"`, and `applicationId = "com.aistudio.wavedeck.fmxrqt"` unchanged.
- **Audio & Car Safety:** Preserve `PersistedSettings` defaults (`eqPreset = EqPreset.CAR_CLEAN`, `antiWhineEnabled = true`, `lowLatencyMode = true`, `loudnessGainMb = 0`, `bassBoostStrength = 200`). Never enable `LoudnessEnhancer` when `antiWhineEnabled` is active.
- **Low-Latency Worldwide Radio:** Keep `DefaultLoadControl` `bufferForPlaybackMs = 250` shared across radio streams, built-in music, and video.
- **Play Compliance:** Never add `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, or `REQUEST_INSTALL_PACKAGES`. `READ_MEDIA_AUDIO` is allowed (owner's decision): WaveDeck is a music player that lists the user's local songs; keep it declared and declare it in Play Console. Play builds (`.aab`, `BuildConfig.PLAY_STORE_BUILD`) must not self-update outside Google Play. Keep `WaveDeckMediaService` declared with `foregroundServiceType="mediaPlayback"`.
- **Verification:** Run `./gradlew :app:testDebugUnitTest` and `compile_applet` after edits.

<!-- BEGIN:convex-agent-rules -->

## This is NOT the Convex you know

<!-- prettier-ignore -->
This version of Convex may differ from your training data: APIs, conventions and
recommended components may all have changed. Before writing any Convex code,
read `node_modules/convex/docs/what-to-use-when.md` first, then the relevant
guide in `node_modules/convex/docs/`. They match the installed version.

<!-- prettier-ignore -->
If your user has no Convex account, `npx convex dev` runs a backend on this
machine only. To put the app online without an account, follow
`node_modules/convex/docs/auth.md`.

`npx convex dev` adds this block back if it's removed, so commit it with your
work.

<!-- To turn this off, run npx convex ai-files disable. -->
<!-- END:convex-agent-rules -->
