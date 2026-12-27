# WaveDeck for iPhone

The iPhone and iPad version of WaveDeck, in Swift and SwiftUI (iOS 16 and newer). It is separate from
the Android app: changes here never trigger an Android release. Built-in songs, videos and fonts are
taken from `../app/src/main/res`, so there is one copy of each.

## Build

GitHub builds and tests it on every push that changes this folder (`.github/workflows/ios.yml`). The
result is the `ios-latest` pre-release: `WaveDeck-unsigned.ipa`, and a zip with screenshots and logs.

On a Mac: `brew install xcodegen`, set `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` (both public
values), run `xcodegen` in this folder and open `WaveDeck.xcodeproj`.

## Put it on an iPhone

Apple only lets signed apps run:

- **Free Apple ID:** sign and install `WaveDeck-unsigned.ipa` from a Windows PC or Mac with a tool such
  as Sideloadly or AltStore. Apple makes this expire after 7 days, then it has to be installed again.
- **Apple Developer Program (paid yearly):** TestFlight and the App Store, with normal updates.

## Differences from Android

- The equalizer and 8D audio work on radio, songs added from Files and built-in songs. They don't reach
  Cloud apps, videos, or radio stations that only offer HLS or Ogg streams.
- An iPhone app can't read the Music library's protected songs, so songs are added from Files.
- Car mode, the personal broadcast, the floating player and Arabic text are not in this version yet.
- The presets backup uses the same account as Android.
