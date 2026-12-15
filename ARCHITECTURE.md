# Architecture — WaveDeck (Android Native)

## Pattern
MVVM with unidirectional `StateFlow<WaveDeckUiState>` (`WaveDeckViewModel`) and clean separation across UI (`ui/screens`, `ui/components`, `ui/theme`, `ui/localization`), Domain/Models (`model/FmModels.kt`), Audio/Hardware (`audio/`), and Repositories (`data/`).

## Key Modules
- **`audio/WaveDeckPlayerController.kt`**: Single shared `ExoPlayer` (Media3 1.5.1 + HLS) with `DefaultLoadControl` (250 ms playback buffer), `C.WAKE_MODE_NETWORK`, audio focus handling, ICY metadata listener, 82% clean headroom, and automatic 3-attempt stream reconnection.
- **`audio/WaveDeckMediaService.kt`**: `MediaSessionService` (`foregroundServiceType="mediaPlayback"`) exposing lock-screen and Bluetooth AVRCP controls.
- **`audio/EqualizerEngine.kt`**: Android `Equalizer`, `BassBoost`, and `LoudnessEnhancer` attached to the active `audioSessionId`, with Car Anti-Whine notch filtering (`>= 2.5 kHz`).
- **`audio/HardwareDiagnosticsHelper.kt`**: Real `AudioManager.AudioDeviceCallback`, `PackageManager` feature inspection, and `DeviceCompatibilityReport` matrix builder.
- **`data/RadioBrowserRepository.kt`**: HTTPS mirror-failover client for Radio Browser API (`de1`, `fr1`, `nl1`, `at1`).
- **`data/PersonalBroadcastRepository.kt`**: Live JSON status monitor for AzuraCast & Icecast servers.
- **`data/SecureCredentialStore.kt`**: Android Keystore AES-256-GCM encryption for API keys + strict `http`/`https` stream URL validator.
- **`data/WaveDeckPreferencesRepository.kt`**: Jetpack DataStore persistence for tuner, EQ, anti-whine, themes, languages, favorites, recents, and personal station config.
