# Publishing WaveDeck on Google Play

## Build the Play bundle

Play needs an Android App Bundle (`.aab`). Any bundle build is automatically a **Play build**
(`BuildConfig.PLAY_STORE_BUILD = true`), which removes the GitHub APK update feed: Play policy
forbids apps that update themselves outside Play.

```bash
# Windows Git Bash, from the project folder; passwords are in C:\Users\ssalu\WaveDeck-signing
export KEYSTORE_PATH=C:/Users/ssalu/WaveDeck-signing/my-upload-key.jks
export STORE_PASSWORD=...   KEY_PASSWORD=...
export WAVEDECK_VERSION_CODE=2  WAVEDECK_VERSION_NAME=1.0.1   # must go up for every upload
./gradlew :app:bundleRelease
# -> app/build/outputs/bundle/release/app-release.aab
```

APK builds (phone installs, GitHub releases) stay GitHub builds and keep the update popup.
Force either with `-Pwavedeck.distribution=play` or `-Pwavedeck.distribution=github`.

Turn on **Play App Signing** when you create the app. Google then re-signs the app with its own
key, and you add Google's **app signing key SHA-1/SHA-256** (Play Console → Test and release →
App integrity) to the Google Cloud Android OAuth client and to Clerk, or Google sign-in will fail
for Play installs. The upload key's SHA-1 is
`0D:76:4A:D4:7F:F7:DA:D3:52:7F:90:CA:1A:84:A7:31:A9:73:EE:5B`.

## What's already done in the app

- [x] No self-updating in the Play build
- [x] In-app account deletion (Account → Delete account) removes the Convex data and the Clerk account
- [x] Release bundle signed with the upload key
- [x] Developer credit: SA Brothers

## Still to do before submitting

1. **Developer account**: play.google.com/console, $25 one-time, identity verification.
2. **Closed test**: new personal accounts need at least 12 testers opted in for 14 days in a row
   before production access.
3. **Privacy policy URL**: host `docs/privacy-policy.md` publicly (e.g. GitHub Pages on the public
   releases repo) and fill in the contact email.
4. **Account deletion URL**: Play also requires a web link where users can request deletion
   (the "Deleting your account" section of the privacy policy page can serve as that link).
5. **Data safety form**: declare:
   - Personal info: name, email address (account management; collected when signing in with Google)
   - App activity / other user content: EQ presets (app functionality, backed up to the account)
   - Audio: microphone is used only on-device for the Live Mic Check and is not collected
   - Data is encrypted in transit; users can request deletion
6. **`READ_MEDIA_AUDIO` declaration**: WaveDeck keeps this permission to list the phone's music.
   Play Console will ask why; answer that WaveDeck is a music player that plays the user's local
   audio files.
7. **Cloud apps hub**: shows third-party streaming sites in a WebView. Listing those services by
   name/logo risks rejection for impersonation or intellectual property. Decide before submitting.
8. **Content rating questionnaire**, target audience (not children), ads declaration (no ads).
9. **Store listing**: icon 512×512, feature graphic 1024×500, at least 2 phone screenshots, short
   description (≤80 chars), full description (≤4000 chars).
10. **Payments profile**, if WaveDeck will sell a Pro upgrade (Google Play Billing).
