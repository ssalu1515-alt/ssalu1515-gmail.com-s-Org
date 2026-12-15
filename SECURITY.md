# Security Posture — WaveDeck

WaveDeck follows OWASP Mobile Application Security (MASVS) best practices within Android platform capabilities. No application can guarantee complete immunity to compromise; the following controls minimize risk:

1. **Keystore Credential Protection:** Personal AzuraCast/Icecast API keys are encrypted via `AndroidKeyStore` (`AES/GCM/NoPadding`, 256-bit key) in `SecureCredentialStore`.
2. **Input & Stream URL Validation:** All user-supplied radio, audio, video, and broadcast URLs are validated for `http`/`https` schemes, valid hostnames, length bounds, and absence of whitespace or dangerous schemes (`file://`, `javascript:`).
3. **API Transport:** Radio Browser directory queries, AzuraCast endpoints, and update feed requests use HTTPS endpoints with timeouts (`7–8 s`) and strict status code validation. (Cleartext HTTP is permitted at the network layer strictly because legacy Shoutcast/Icecast live radio streams still broadcast on `http://`).
4. **Minimal Play-Compliant Permissions:** Zero broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`) and zero `REQUEST_INSTALL_PACKAGES`. `RECORD_AUDIO` is requested only upon explicit user consent during Live Mic Check.
5. **No Secret Logging:** API keys and tokens are never logged.
6. **User Data Deletion:** One-tap deletion in **Settings & Support** clears DataStore preferences and Keystore-encrypted credentials.
