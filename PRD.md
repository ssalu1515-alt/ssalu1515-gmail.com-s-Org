# Product Requirements Document (PRD) — WaveDeck

## 1. Product Vision
Provide a reliable, honest, globally accessible car audio, worldwide live radio, and media deck on Android without requiring proprietary smartphone hardware or external subscriptions.

## 2. Core User Personas & Goals
- **Drivers with Older FM-Only Cars:** Use Phone Speaker Cabin Mode ($0) or match an external 12V/AUX FM modulator to WaveDeck's FM tuner companion with Anti-Whine clean headroom.
- **Drivers with Bluetooth / AUX / USB Cars:** Stream worldwide live radio or built-in/URL audio and video at low latency (250 ms playback buffer) with distraction-free Driving Mode controls.
- **Independent Broadcasters:** Connect personal Icecast or AzuraCast 24/7 server streams, monitor live listener counts, and check microphone input levels.

## 3. Functional Scope Implemented
- FM Frequency Tuner (`TunerScreen`) with EU/Global, Saudi Arabia, US, and Japan band rules.
- Worldwide Live Radio (`RadioExplorerScreen`) backed by Radio Browser API mirrors.
- Offline & Stream Music Player (`MediaDeckScreen`) and Video Player (`VideoDeckScreen`).
- 5-Band Hardware Equalizer (`EqualizerScreen`) with Car Anti-Whine protection.
- Intelligent Hardware Matrix & Car Connect Wizard (`HardwareDiagnosticsHelper`, `CarConnectWizardScreen`).
- Personal 24/7 Station Studio (`PersonalBroadcastScreen`) & Driving Mode (`DrivingModeScreen`).
- Settings, 9-language localization (LTR/RTL), AMOLED Black mode, Privacy & Data deletion (`SettingsAndSupportScreen`), and App Updates (`AppUpdateSheet`).

## 4. Non-Goals & Honesty Guarantees
- WaveDeck never fabricates internal FM RF transmitter capabilities, radio stations, or live metadata.
- Physical FM RF transmission requires genuine vendor TX hardware/APIs (absent on standard Android phones) or an external FM modulator.
