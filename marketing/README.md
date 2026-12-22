# WaveDeck marketing assets

## play-store/
- `icon-512.png`: Play Store icon (512×512)
- `feature-graphic-1024x500.png`: Play Store feature graphic
- `storeart.py`: regenerates both: `python storeart.py <repo> <out-dir>`
- Listing text: `docs/store-listing.md`; publishing steps: `docs/PLAY_STORE.md`

## video/
The narrated guide video (1920×1080, about 3m49s). The rendered `.mp4` is not kept in git.
- `intro.py`: renders the motion-graphics video with Pillow and ffmpeg:
  `python intro.py <repo> <screenshots-dir> <out.mp4> <ffmpeg> [voice-dir] [narration.json]`
  (`WAVEDECK_AUDIO_ONLY=1` writes only the soundtrack)
- `music.py`: the original synthwave background track (generated, no copyright issues)
- `narration.json`: the narrator's script, one line per scene
- `vo_eleven.py`: makes the voice clips with ElevenLabs (voice "Sarah"); reads the API key
  from the `ELEVENLABS_API_KEY` environment variable, never from a file.
  The ElevenLabs free plan is not for commercial use: upgrade before using the voice in ads.
- `WaveDeck-Guide-Female-Voice.srt`: English captions
