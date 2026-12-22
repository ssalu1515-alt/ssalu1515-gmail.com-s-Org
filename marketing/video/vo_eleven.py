"""Voices each narration line with ElevenLabs. The API key is read from the Windows user
environment (ELEVENLABS_API_KEY) and is never printed."""
import json, os, subprocess, sys, urllib.request, urllib.error, winreg
narr, outdir, ffmpeg, voice = sys.argv[1:5]
key = os.environ.get('ELEVENLABS_API_KEY')
if not key:
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, 'Environment') as k:
        try: key = winreg.QueryValueEx(k, 'ELEVENLABS_API_KEY')[0]
        except FileNotFoundError: sys.exit('ELEVENLABS_API_KEY is not set')
lines = json.load(open(narr, encoding='utf-8'))
for i, text in enumerate(lines):
    body = json.dumps({'text': text, 'model_id': 'eleven_multilingual_v2',
                       'previous_text': lines[i - 1] if i else None,
                       'next_text': lines[i + 1] if i + 1 < len(lines) else None,
                       'voice_settings': {'stability': 0.5, 'similarity_boost': 0.8, 'style': 0.25, 'use_speaker_boost': True}}).encode()
    req = urllib.request.Request(f'https://api.elevenlabs.io/v1/text-to-speech/{voice}?output_format=mp3_44100_128', body,
                                 {'xi-api-key': key, 'Content-Type': 'application/json', 'Accept': 'audio/mpeg'})
    try:
        mp3 = urllib.request.urlopen(req, timeout=120).read()
    except urllib.error.HTTPError as e:
        sys.exit(f'line {i}: HTTP {e.code} {e.read()[:300].decode(errors="replace")}')
    mp = f'{outdir}/{i:02d}.mp3'
    open(mp, 'wb').write(mp3)
    subprocess.run([ffmpeg, '-y', '-loglevel', 'error', '-i', mp, '-ar', '44100', '-ac', '1', f'{outdir}/{i:02d}.wav'], check=True)
    print('voiced', i, flush=True)
