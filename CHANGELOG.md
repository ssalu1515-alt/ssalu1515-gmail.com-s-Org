# Changelog — WaveDeck

## Unreleased / Current Update
- **Equalizer rebuilt**: drag-to-adjust curve with six bands (60 Hz to 15 kHz) processed inside the player, so it is the same on every phone; 12 more presets; saved curves from the old 5-band equalizer are converted. No sign-in needed.
- **Equalizer and 8D for Cloud apps**: the same EQ, bass boost and 8D now also work in YouTube, Spotify, SoundCloud, Apple Music and added web apps in the Cloud hub.
- **Cloud hub stays in WaveDeck**: new Tidal tile, and Video Lite now works inside WaveDeck: search or enter a website, YouTube, Twitch, TikTok, Rumble, Dailymotion and Vimeo, with bookmarks and history kept on the phone. "Open app" buttons on the services' pages no longer lead to a store or error page.
- **Cloud playback no longer pauses when you open EQ** or another tab: the hidden web player keeps its full size, because YouTube stops its player when the page shrinks.
- **Cleaner loud bass**: the limiter no longer distorts deep notes when bass is boosted (5-7% distortion on loud 60 Hz tones, now under 1%).
- **SoundCloud play/pause**: WaveDeck's own button now follows and controls SoundCloud, also from EQ.
- **Launch ad**: requested earlier and given 6 seconds instead of 4, so it is no longer missed on slow starts; never shown over something already playing; failures are written to the log.
- **Easier to read**: text no longer shows through the bottom bar and mini player; the music seek bar is no longer full while radio plays; "AMOLED Black" fits on one line.
- **Play bundle keeps every language**, so the in-app language switch works for Play installs.
- **No ads in the GitHub version**: only the Google Play version, which has no Cloud apps, shows the launch ad.
- **8D Audio**: sound circles around the listener, with adjustable speed and distance, for radio, music and video.
- Added **Worldwide Live Radio Explorer** (`RadioExplorerScreen`) powered by Radio Browser API mirrors with Trending, Saudi Arabia, News, Music, Sports, Quran/Faith, Favorites, Recent, low-bandwidth mode (`<=96 kbps`), ICY metadata, sharing, broken-stream reporting, and automatic reconnection while keeping the **250 ms low-latency** ExoPlayer pipeline and Car Anti-Whine DSP.
- Added **Media3 MediaSessionService** (`WaveDeckMediaService`) + HLS support for background playback, lock-screen controls, and Bluetooth car controls.
- Added **Personal 24/7 Internet Radio Station** (`PersonalBroadcastScreen`) with AzuraCast/Icecast status monitoring, Keystore AES-256-GCM credential protection, AutoDJ queue selection, and opt-in Live Mic Check.
- Added **Car Connect Wizard**, **Hardware Compatibility Matrix**, and oversized-target **Driving Mode**.
- Added **AMOLED Pure Black** theme, **9-language localization** (including Arabic & Urdu RTL), adjustable text scaling, reduced-motion/low-RAM modes, and one-tap data deletion.
- Preserved `WaveDeck` app name, `applicationId`, Saudi Arabia FM presets, Car Anti-Whine (`CAR_CLEAN`, `82%` clean headroom, `0 dB` loudness lock), Audio & Video built-in decks, and App Updates.
