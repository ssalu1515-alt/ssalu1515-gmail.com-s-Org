# API Documentation — WaveDeck

## 1. Worldwide Radio Directory (Radio Browser API)
- **Mirrors:** `https://de1.api.radio-browser.info`, `https://fr1.api.radio-browser.info`, `https://nl1.api.radio-browser.info`, `https://at1.api.radio-browser.info`
- **Endpoints Used:**
  - `GET /json/stations/topclick/50` — Trending global live stations
  - `GET /json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=50&...` — Filtered by `name`, `countrycode`, `tag`, and optional `bitrateMax=96` (low-bandwidth mode)
  - `GET /json/url/{stationuuid}` — Click counter registration when user tunes in

## 2. Personal 24/7 Broadcasting (AzuraCast / Icecast)
- **AzuraCast Now Playing:** `GET <user_configured_https_endpoint>` (optional `X-API-Key` header decrypted via Android Keystore) — parses `listeners.current`, `is_online`, `now_playing.song.text`.
- **Icecast Server Status:** `GET <server>/status-json.xsl` — parses `icestats.source` (`listeners`, `bitrate`, `title`).

## 3. App Update Check Feed (Optional)
- `GET <https_json_feed_url>` — expects JSON:
  ```json
  {
    "versionCode": 2,
    "versionName": "1.1.0",
    "notes": "Release summary",
    "downloadUrl": "https://example.com/release"
  }
  ```
