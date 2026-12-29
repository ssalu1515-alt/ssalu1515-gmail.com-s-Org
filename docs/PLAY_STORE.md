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

Turn on **Play App Signing** when you create the app. Google then re-signs the app with its own key.
Google sign-in runs in the browser through Supabase, so it needs no signing fingerprints and keeps
working for Play installs.

## Ads (AdMob)

WaveDeck shows one AdMob **App Open** ad per launch (not on the first launch, not on rotation or
language change), **only in the Play version**. The GitHub version has the Cloud apps, so it shows no
ads, to protect the AdMob account. Code: `app/src/main/java/com/example/ads/LaunchAd.kt`.

1. Done: AdMob app **WaveDeck** (`ca-app-pub-5828938737282458~6397701892`) with the App open ad
   unit **Launch** (`ca-app-pub-5828938737282458/3190597392`). Both are set in `app/build.gradle.kts`.
2. New AdMob accounts are reviewed (up to a few days); until then few or no real ads are served,
   and the app simply skips the ad.
3. The developer's phone is a test device in `LaunchAd.kt` (`TEST_DEVICE_IDS`), so it always gets
   test ads.
4. AdMob → Privacy & messaging → create a **European regulations (GDPR)** message for WaveDeck.
5. After the app is live on Play, link it in AdMob (App settings → Add app store details) and
   add `app-ads.txt` to the developer website listed in Play Console.
   Until then `https://<developer website>/app-ads.txt` is missing and ads may be limited.
6. Never tap live ads on your own phone: AdMob bans accounts for self-clicks. Add your phone as a
   test device in AdMob (Settings → Test devices).

## What's already done in the app

- [x] No self-updating in the Play build
- [x] In-app account deletion (Account → Delete account) removes the Supabase account and its EQ backup
- [x] Release bundle signed with the upload key
- [x] Developer credit: SA Brothers
- [x] Cloud apps hub (third-party streaming sites) hidden in the Play build: no Cloud tab, no launches

## Still to do before submitting

1. **Developer account**: play.google.com/console, $25 one-time, identity verification.
2. **Closed test**: new personal accounts need at least 12 testers opted in for 14 days in a row
   before production access.
3. **Privacy policy URL** (done): https://ssalu1515-alt.github.io/wavedeck-releases/privacy-policy/
4. **Account deletion URL** (done):
   https://ssalu1515-alt.github.io/wavedeck-releases/privacy-policy/#delete-account
   Set a developer contact email in Play Console: the page points users to it.
5. **Data safety form**: declare:
   - Personal info: name, email address (account management; collected when signing in with Google)
   - App activity / other user content: EQ presets (app functionality, backed up to the account)
   - Audio: microphone is used only on-device for the Live Mic Check and is not collected
   - Data is encrypted in transit; users can request deletion
6. **`READ_MEDIA_AUDIO` declaration**: WaveDeck keeps this permission to list the phone's music.
   Play Console will ask why; answer that WaveDeck is a music player that plays the user's local
   audio files.
7. **Content rating questionnaire**, target audience (18+ or 13+, not children), ads declaration:
   **Yes, the app contains ads**. Advertising ID declaration: **Yes, for advertising**.
   In the Data safety form also declare, collected by the AdMob SDK and shared with Google for
   advertising: Device or other IDs (advertising ID), Approximate location, App interactions,
   Diagnostics.
8. **Store listing**: icon 512×512, feature graphic 1024×500, at least 2 phone screenshots, short
   description (≤80 chars), full description (≤4000 chars).
9. **Foreground service declaration**: type **media playback**; WaveDeck keeps playing radio and
   music with the screen off. Play Console may ask for a short video showing it.
10. **Payments profile**, if WaveDeck will sell a Pro upgrade (Google Play Billing).
