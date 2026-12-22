"""Renders the WaveDeck intro video (1920x1080, 30 fps) by piping frames to ffmpeg."""
import functools, json, math, random, subprocess, sys, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

REPO, SCR, OUT, FFMPEG = sys.argv[1:5]
W, H, FPS = 1920, 1080, 30
BG = (11, 14, 20)
GOLD = (242, 181, 68)
CYAN = (90, 208, 234)
WHITE = (240, 243, 248)
GREY = (150, 160, 178)
F = 'C:/Windows/Fonts/'


@functools.lru_cache(maxsize=None)
def font(name, size):
    return ImageFont.truetype(F + name, size)


BOLD, SEMI, REG = 'segoeuib.ttf', 'seguisb.ttf', 'segoeui.ttf'


def ease(x):
    x = max(0.0, min(1.0, x))
    return 1 - (1 - x) ** 3


@functools.lru_cache(maxsize=None)
def text_layer(text, fnt, fill, glow=None):
    l, t, r, b = fnt.getbbox(text)
    pad = 30 if glow else 4
    im = Image.new('RGBA', (r - l + pad * 2, b - t + pad * 2), (0, 0, 0, 0))
    if glow:
        g = Image.new('RGBA', im.size, (0, 0, 0, 0))
        ImageDraw.Draw(g).text((pad - l, pad - t), text, font=fnt, fill=glow + (170,))
        im = Image.alpha_composite(im, g.filter(ImageFilter.GaussianBlur(14)))
    ImageDraw.Draw(im).text((pad - l, pad - t), text, font=fnt, fill=fill)
    return im, pad


def put(frame, layer, x, y, alpha=1.0, center=False):
    if alpha <= 0.01:
        return
    if alpha < 0.99:
        layer = layer.copy()
        layer.putalpha(layer.getchannel('A').point(lambda v: int(v * alpha)))
    if center:
        x -= layer.width // 2
    frame.alpha_composite(layer, (int(x), int(y)))


def back(x):
    x = max(0.0, min(1.0, x)); c = 1.70158
    return 1 + (c + 1) * (x - 1) ** 3 + c * (x - 1) ** 2


def put_wipe(frame, layer, x, y, r, alpha=1.0, center=False):
    """Mask reveal from left to right (r = 0..1)."""
    r = max(0.0, min(1.0, r))
    if r <= 0.01:
        return
    if center:
        x -= layer.width // 2
    if r < 0.999:
        layer = layer.crop((0, 0, max(1, int(layer.width * r)), layer.height))
    put(frame, layer, x, y, alpha)


def sweep(layer, pos, width=70, strength=0.55):
    """Diagonal light sweep over a layer; pos runs 0..1 across it."""
    a = np.asarray(layer.getchannel('A'), np.float32)
    h, w = a.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    centre = -0.4 * h + pos * (w + 0.8 * h)
    band = np.exp(-(((xx + yy * 0.4) - centre) / width) ** 2) * strength
    hi = Image.new('RGBA', (w, h), (255, 255, 255, 0))
    hi.putalpha(Image.fromarray((band * a).clip(0, 255).astype(np.uint8)))
    out = layer.copy(); out.alpha_composite(hi)
    return out


random.seed(7)
PARTS = [dict(x=random.uniform(0, W), y=random.uniform(0, H), vx=random.uniform(-14, 14), vy=random.uniform(-22, -6),
              r=random.choice([3, 4, 5, 7, 10, 14]), c=random.choice([CYAN, CYAN, GOLD]), a=random.uniform(0.25, 0.7),
              ph=random.uniform(0, 6.28)) for _ in range(46)]


@functools.lru_cache(maxsize=None)
def dot_sprite(r, c):
    size = r * 6
    im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(im).ellipse((size / 2 - r, size / 2 - r, size / 2 + r, size / 2 + r), fill=c + (255,))
    return im.filter(ImageFilter.GaussianBlur(r * 0.9))


def particles(fr, T):
    for p in PARTS:
        x = (p['x'] + p['vx'] * T) % (W + 200) - 100
        y = (p['y'] + p['vy'] * T) % (H + 200) - 100
        a = p['a'] * (0.6 + 0.4 * math.sin(T * 1.3 + p['ph']))
        sp = dot_sprite(p['r'], p['c'])
        put(fr, sp, x - sp.width / 2, y - sp.height / 2, a)


def make_vignette():
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((xx - W / 2) / (W / 2)) ** 2 + ((yy - H / 2) / (H / 2)) ** 2)
    a = (np.clip((d - 0.6) / 0.8, 0, 1) ** 1.6 * 175).astype(np.uint8)
    v = Image.new('RGBA', (W, H), (0, 0, 0, 0)); v.putalpha(Image.fromarray(a))
    return v


VIGNETTE = make_vignette()


def make_leak():
    yy, xx = np.mgrid[0:H // 4, 0:W // 4].astype(np.float32) * 4
    g1 = np.exp(-(((xx - 250) / 520) ** 2 + ((yy - 300) / 420) ** 2))
    g2 = np.exp(-(((xx - 1700) / 520) ** 2 + ((yy - 800) / 420) ** 2))
    rgb = np.clip(g1[..., None] * np.array([255, 170, 70]) + g2[..., None] * np.array([90, 210, 240]), 0, 255)
    a = np.clip((g1 + g2) * 200, 0, 200)
    im = Image.fromarray(np.dstack([rgb, a]).astype(np.uint8), 'RGBA').resize((W, H), Image.BILINEAR)
    return im


LEAK = make_leak()


def ring(fr, cx, cy, radius, alpha, color=CYAN, width=6):
    if alpha <= 0.01:
        return
    size = int(radius * 2 + 40)
    lay = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(lay).ellipse((20, 20, size - 20, size - 20), outline=color + (int(255 * alpha),), width=width)
    lay = lay.filter(ImageFilter.GaussianBlur(2))
    fr.alpha_composite(lay, (int(cx - size / 2), int(cy - size / 2)))


ENV = None  # voice energy per frame, filled in after the audio is built


def waveform(fr, T):
    e = 0.15 if ENV is None else float(ENV[min(len(ENV) - 1, int(T * FPS))])
    hgt = 120
    lay = Image.new('RGBA', (W, hgt), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    xs = np.linspace(165, W - 165, 220)
    u = (xs - 165) / (W - 330)
    win = np.sin(np.pi * u) ** 1.5
    yv = hgt / 2 + win * (e * 34 + 3) * (np.sin(u * 38 + T * 7) * 0.7 + np.sin(u * 91 - T * 11) * 0.3)
    pts = list(zip(xs.tolist(), yv.tolist()))
    d.line(pts, fill=CYAN + (60,), width=9)
    lay = lay.filter(ImageFilter.GaussianBlur(4))
    ImageDraw.Draw(lay).line(pts, fill=CYAN + (210,), width=3)
    fr.alpha_composite(lay, (0, H - 70 - hgt // 2))


BW, BH = W + 320, H + 220


def background():
    y, x = np.mgrid[0:BH, 0:BW]
    d1 = np.exp(-(((x - 1500) / 900) ** 2 + ((y - 200) / 700) ** 2))
    d2 = np.exp(-(((x - 300) / 900) ** 2 + ((y - 1000) / 600) ** 2))
    arr = np.zeros((BH, BW, 3), np.float32) + BG
    arr += d1[..., None] * np.array([10, 40, 55]) + d2[..., None] * np.array([45, 30, 5])
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8)).convert('RGBA')


BGBIG = background()


def bg_at(T):
    ox = int(160 + 150 * math.sin(T / 9.0))
    oy = int(110 + 100 * math.cos(T / 11.0))
    return BGBIG.crop((ox, oy, ox + W, oy + H))

# ---------- assets ----------
icon = Image.open(REPO + '/app/src/main/res/drawable/ic_wavedeck_icon.png').convert('RGBA')
_m = Image.new('L', (icon.width * 4, icon.height * 4), 0)
ImageDraw.Draw(_m).ellipse((icon.width * 0.12, icon.height * 0.12, icon.width * 3.88, icon.height * 3.88), fill=255)
icon.putalpha(_m.resize(icon.size, Image.LANCZOS))
hero = Image.open(REPO + '/app/src/main/res/drawable/img_deck_hero.jpg').convert('RGB')
hs = max(W / hero.width, H / hero.height)
hero = hero.resize((round(hero.width * hs), round(hero.height * hs)), Image.LANCZOS)


def phone(path, top=130, bottom=0, h=900):
    shot = Image.open(path).convert('RGB')
    shot = shot.crop((0, top, shot.width, shot.height - bottom))
    w = round(shot.width * h / shot.height)
    shot = shot.resize((w, h), Image.LANCZOS)
    r, bz = 46, 12
    body = Image.new('RGBA', (w + bz * 2 + 120, h + bz * 2 + 120), (0, 0, 0, 0))
    glow = Image.new('RGBA', body.size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).rounded_rectangle((60, 60, 60 + w + bz * 2, 60 + h + bz * 2), r + bz, fill=CYAN + (90,))
    body = Image.alpha_composite(body, glow.filter(ImageFilter.GaussianBlur(38)))
    d = ImageDraw.Draw(body)
    d.rounded_rectangle((60, 60, 60 + w + bz * 2, 60 + h + bz * 2), r + bz, fill=(28, 33, 44, 255), outline=(70, 80, 100, 255), width=3)
    mask = Image.new('L', (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), r, fill=255)
    body.paste(shot, (60 + bz, 60 + bz), mask)
    return body


CHIP = Image.new('RGBA', (330, 64), (0, 0, 0, 0))
CHIP.alpha_composite(icon.resize((56, 56), Image.LANCZOS), (0, 4))
ImageDraw.Draw(CHIP).text((70, 32), 'WaveDeck', font=font(SEMI, 32), fill=(200, 208, 222), anchor='lm')


def chrome(fr, T):
    put(fr, CHIP, 165, 40, 0.9)
    d = ImageDraw.Draw(fr)
    d.rectangle((0, H - 6, W, H), fill=(30, 38, 52, 255))
    d.rectangle((0, H - 6, int(W * T / TOTAL), H), fill=CYAN + (255,))


def put_phone(fr, ph, cx, t, entry=0.2):
    k = ease((t - entry) / 1.1)
    bob = 9 * math.sin(t * 1.6)
    lay = ph
    ts = t - entry - 0.7
    if 0 < ts < 1.1:
        lay = sweep(ph, ts / 1.1, width=90, strength=0.35)
    put(fr, lay, cx, (H - ph.height) // 2 + 90 * (1 - k) + bob, k, center=True)


PH_TUNER = phone(SCR + '/play2.png', bottom=420)
PH_EQ = phone(SCR + '/eq1.png', bottom=380)
PH_PRESET = phone(SCR + '/eq3.png', bottom=420)
PH_HOME = phone(SCR + '/home.png', bottom=380)
PH_EDIT = phone(SCR + '/eq5.png', bottom=420)
PH_SIGNIN = phone(SCR + '/s2.png', bottom=1100, h=700)


def wrap(text, fnt, width):
    out, line = [], ''
    for w in text.split():
        t = (line + ' ' + w).strip()
        if fnt.getlength(t) <= width:
            line = t
        else:
            out.append(line); line = w
    return out + [line]


def steps(label, title, items, ph=None):
    def draw(fr, t, dur):
        x0 = 170
        width = 880 if ph else 1560
        lab, _ = text_layer(label, font(BOLD, 34), GOLD)
        put_wipe(fr, lab, x0 - 4, 140, ease(t / 0.7))
        tl, _ = text_layer(title, font(BOLD, 74), WHITE)
        k = ease((t - 0.15) / 0.8)
        put_wipe(fr, tl, x0 - 4 - 30 * (1 - k), 180, ease((t - 0.15) / 0.9), k)
        n = max(1, len(items))
        seg = max(0.9, (dur - 1.6 - 0.6) / n)
        active = min(n - 1, max(0, int((t - 0.6) / seg)))
        y = 330
        for i, (head, body) in enumerate(items):
            k = ease((t - 0.6 - seg * i) / 0.55)
            if k <= 0:
                break
            lines = wrap(body, font(REG, 34), width - 100)
            block_h = 70 + 46 * len(lines)
            is_active = (i == active)
            dim = 1.0 if is_active else 0.55
            if is_active:
                hb = Image.new('RGBA', (width + 40, block_h + 26), (0, 0, 0, 0))
                hd = ImageDraw.Draw(hb)
                hd.rounded_rectangle((0, 0, width + 39, block_h + 25), 22, fill=(90, 208, 234, 22), outline=(90, 208, 234, 70), width=2)
                hd.rounded_rectangle((0, 14, 6, block_h + 11), 3, fill=CYAN + (230,))
                put(fr, hb, x0 - 24, y - 14, k)
            num = Image.new('RGBA', (70, 70), (0, 0, 0, 0))
            dd = ImageDraw.Draw(num)
            dd.ellipse((0, 0, 69, 69), fill=GOLD if is_active else (120, 98, 52))
            dd.text((35, 35), str(i + 1), font=font(BOLD, 38), fill=BG, anchor='mm')
            if is_active:
                pulse = (t * 1.2) % 1.0
                ring(fr, x0 + 35, y + 35, 35 + 28 * pulse, 0.6 * (1 - pulse), GOLD, 4)
            put(fr, num, x0, y, k)
            hl, _ = text_layer(head, font(SEMI, 46), WHITE)
            put(fr, hl, x0 + 100 + 30 * (1 - k), y + 4, k * dim)
            yy = y + 70
            for line in lines:
                bl, _ = text_layer(line, font(REG, 34), GREY)
                put(fr, bl, x0 + 100 + 30 * (1 - k), yy, k * dim)
                yy += 46
            y = yy + 34
        if ph:
            put_phone(fr, ph, 1420, t)
    draw.chrome = True
    return draw


def statement(label, lines, sub_lines):
    def draw(fr, t, dur):
        lab, _ = text_layer(label, font(BOLD, 36), GOLD)
        put(fr, lab, W // 2, 250, ease(t / 0.6), center=True)
        y = 330
        for i, line in enumerate(lines):
            k = ease((t - 0.2 - 0.2 * i) / 0.8)
            tl, _ = text_layer(line, font(BOLD, 82), WHITE)
            put_wipe(fr, tl, W // 2, y + 30 * (1 - k), ease((t - 0.2 - 0.2 * i) / 1.0), k, center=True)
            y += 105
        y += 40
        for i, line in enumerate(sub_lines):
            k = ease((t - 1.0 - 0.2 * i) / 0.8)
            bl, _ = text_layer(line, font(REG, 42), GREY)
            put(fr, bl, W // 2, y, k, center=True)
            y += 62
    return draw

# ---------- scenes ----------


def scene_logo(fr, t, dur):
    a = ease(t / 1.2)
    size = int(300 + 40 * a)
    ic = icon.resize((size, size), Image.LANCZOS)
    put(fr, ic, W // 2, 250 - (size - 300) // 2, a, center=True)
    for j, d0 in enumerate((0.25, 0.55)):
        q = (t - d0) / 1.6
        if 0 < q < 1:
            ring(fr, W // 2, 250 + 170, 170 + 650 * ease(q), 0.7 * (1 - q), CYAN if j == 0 else GOLD, 5)
    title, _ = text_layer('WaveDeck', font(BOLD, 140), WHITE, glow=CYAN)
    if 1.7 < t < 2.7:
        title = sweep(title, (t - 1.7) / 1.0, width=60, strength=0.8)
    put(fr, title, W // 2, 610 + 30 * (1 - ease((t - 0.6) / 1.0)), ease((t - 0.6) / 1.0), center=True)
    tag, _ = text_layer('Radio  ·  Music  ·  Video  ·  Pro Equalizer', font(SEMI, 46), GOLD)
    put(fr, tag, W // 2, 800, ease((t - 1.4) / 1.0), center=True)


def scene_hero(fr, t, dur):
    z = 1.0 + 0.08 * (t / dur)
    im = hero.resize((round(hero.width * z), round(hero.height * z)), Image.BILINEAR)
    x, y = (im.width - W) // 2, (im.height - H) // 2
    fr.paste(im.crop((x, y, x + W, y + H)).convert('RGBA'), (0, 0))
    shade = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    g = np.linspace(0, 210, 420).astype(np.uint8)
    shade.putalpha(Image.fromarray(np.vstack([np.zeros((H - 420, W), np.uint8), np.repeat(g[:, None], W, 1)])))
    fr.alpha_composite(shade)
    l1, _ = text_layer("Your car's sound,", font(BOLD, 96), WHITE)
    l2, _ = text_layer('upgraded.', font(BOLD, 96), GOLD, glow=GOLD)
    put(fr, l1, W // 2, 700 + 40 * (1 - ease(t / 0.9)), ease(t / 0.9), center=True)
    put(fr, l2, W // 2, 815 + 40 * (1 - ease((t - 0.4) / 0.9)), ease((t - 0.4) / 0.9), center=True)


def feature(label, title_lines, bullets, ph):
    def draw(fr, t, dur):
        x0 = 170
        lab, _ = text_layer(label, font(BOLD, 34), GOLD)
        put(fr, lab, x0 - 4, 250, ease(t / 0.6))
        y = 310
        for i, line in enumerate(title_lines):
            tl, _ = text_layer(line, font(BOLD, 84), WHITE)
            k = ease((t - 0.15 - 0.12 * i) / 0.8)
            put_wipe(fr, tl, x0 - 4 - 30 * (1 - k), y, ease((t - 0.15 - 0.12 * i) / 0.9), k)
            y += 105
        y += 40
        for i, b in enumerate(bullets):
            k = ease((t - 0.7 - 0.25 * i) / 0.7)
            dot = Image.new('RGBA', (22, 22), (0, 0, 0, 0))
            ImageDraw.Draw(dot).ellipse((0, 0, 21, 21), fill=CYAN)
            put(fr, dot, x0, y + 22, k)
            bl, _ = text_layer(b, font(REG, 44), GREY)
            put(fr, bl, x0 + 40, y, k)
            y += 78
        put_phone(fr, ph, 1390, t)
    draw.chrome = True
    return draw


TILES = [('Tuner', 'Live FM & presets'), ('Worldwide Radio', 'Thousands of stations'), ('Music & Video', 'Your phone\'s library'),
         ('Cloud Apps', 'YouTube, Spotify & more'), ('Driving Mode', 'Big, simple buttons'), ('English & Arabic', 'Full app translation')]


def scene_grid(fr, t, dur):
    h, _ = text_layer('Everything for the drive', font(BOLD, 76), WHITE)
    put(fr, h, W // 2, 140, ease(t / 0.7), center=True)
    tw, th, gx, gy = 500, 230, 50, 50
    x0 = (W - (3 * tw + 2 * gx)) // 2
    for i, (a, b) in enumerate(TILES):
        k = ease((t - 0.4 - 0.15 * i) / 0.7)
        if k <= 0:
            continue
        tile = Image.new('RGBA', (tw, th), (0, 0, 0, 0))
        d = ImageDraw.Draw(tile)
        d.rounded_rectangle((0, 0, tw - 1, th - 1), 36, fill=(24, 30, 42, 235), outline=(60, 72, 92, 255), width=2)
        d.rounded_rectangle((40, 44, 100, 52), 4, fill=GOLD if i % 2 == 0 else CYAN)
        d.text((40, 78), a, font=font(BOLD, 48), fill=WHITE)
        d.text((40, 148), b, font=font(REG, 34), fill=GREY)
        x, y = x0 + (i % 3) * (tw + gx), 330 + (i // 3) * (th + gy)
        sc = 0.6 + 0.4 * back((t - 0.4 - 0.15 * i) / 0.6)
        if abs(sc - 1) > 0.005:
            tile = tile.resize((max(1, int(tw * sc)), max(1, int(th * sc))), Image.BILINEAR)
        put(fr, tile, x + (tw - tile.width) / 2, y + (th - tile.height) / 2, k)


def scene_outro(fr, t, dur):
    a = ease(t / 1.0)
    ic = icon.resize((260, 260), Image.LANCZOS)
    for j in range(3):
        q = ((t - 0.2) / 2.4 - j / 3) % 1.0 if t > 0.2 else 0
        ring(fr, W // 2, 360, 130 + 260 * q, 0.35 * (1 - q) * a, CYAN, 3)
    put(fr, ic, W // 2, 230, a, center=True)
    title, _ = text_layer('WaveDeck', font(BOLD, 120), WHITE, glow=CYAN)
    put(fr, title, W // 2, 520, ease((t - 0.3) / 0.9), center=True)
    tag, _ = text_layer('Plug in. Tune in. Enjoy the drive.', font(SEMI, 50), GOLD)
    put(fr, tag, W // 2, 700, ease((t - 0.8) / 0.9), center=True)
    by, _ = text_layer('Developed by SA Brothers', font(REG, 36), GREY)
    put(fr, by, W // 2, 860, ease((t - 1.4) / 0.9), center=True)


SCENES = [
    (scene_logo, 4.0),
    (scene_hero, 3.5),
    (statement('WHAT IS WAVEDECK?', ['One app for', 'all your car audio'],
               ['FM tuner, worldwide radio, your own music and videos,',
                'all shaped by a studio-grade equalizer',
                'that makes any car speaker sound better.']), 6.0),
    (steps('GETTING AROUND', 'Six tabs at the bottom', [
        ('Tuner & Radio', 'Live FM and thousands of stations from around the world.'),
        ('Audio & Video', 'Every song and video already on your phone.'),
        ('Cloud & EQ', 'Streaming apps inside WaveDeck, and the sound controls.'),
    ]), 7.0),
    (feature('STEP 1 · TUNER', ['Live radio,', 'one tap away'], ['FM tuner with station presets', 'Low-latency 250 ms playback', 'Works with any FM car stereo'], PH_TUNER), 5.0),
    (steps('HOW TO · TUNER', 'Play and save stations', [
        ('Tap Play FM Radio', 'Live radio starts straight away.'),
        ('Use the arrows to change station', 'Or drag the dial to any frequency.'),
        ('Long-press a preset to save', 'Your favourite frequencies, one tap away next time.'),
    ], PH_HOME), 8.0),
    (steps('STEP 2 · WORLDWIDE RADIO', 'Thousands of live stations', [
        ('Search anything', 'Type a station name, country, language or genre.'),
        ('Pick a category', 'Trending, News, Music, Sports, or filter by country.'),
        ('Tap the heart', 'Keep stations in Favorites for one-tap listening.'),
        ('Turn on Data Saver', 'Prefers light streams of 96 kbps or less to save mobile data.'),
    ]), 9.0),
    (steps('STEP 3 · YOUR MUSIC', 'Every song on your phone', [
        ('Tap Allow Mobile Audio', 'Only once: WaveDeck lists all the songs on your phone.'),
        ('Play All or Shuffle', 'Or filter by artist, album and favorites.'),
        ('Speed and Sleep Timer', 'Slow down a podcast, or stop playing at night automatically.'),
    ]), 8.0),
    (steps('STEP 4 · VIDEOS', 'Your videos, same great sound', [
        ('Link a folder or pick videos', 'Link Downloads or Movies once, or choose from your gallery.'),
        ('Skip 10 seconds, change speed', 'Simple controls built for one hand.'),
        ('Go fullscreen', 'The equalizer keeps working on every video.'),
    ]), 8.0),
    (feature('STEP 5 · EQUALIZER', ['Studio sound', 'for any speaker'], ['One-tap fixes for old speakers', 'Deep bass without distortion', 'Removes car AUX whine'], PH_EQ), 5.0),
    (steps('HOW TO · EQUALIZER', 'Make it sound right', [
        ('Choose your speaker type', 'Standard, Old / Low Speaker, or Hi-Fi / Good Speaker.'),
        ('Tap a one-tap booster', 'Deep Bass Clean, Hi-Fi Studio Crisp, Car Clean Safe and more.'),
        ('Fine-tune five bands', 'Drag from 60 Hz bass up to 14 kHz treble.'),
        ('Keep Anti-Whine on', 'Cuts the whistle you hear through AUX or FM while charging.'),
    ], PH_EQ), 9.0),
    (feature('STEP 6 · YOUR PRESETS', ['Save your sound,', 'keep it forever'], ['Unlimited custom presets', 'One for the highway, one for the city', 'Switch with a single tap'], PH_PRESET), 5.0),
    (steps('HOW TO · PRESETS', 'Save and edit presets', [
        ('Tap Save As', 'Give your sound a name, like Highway or City.'),
        ('Tap the pencil to edit', 'Rename it, or save the current sliders into it.'),
        ('Save Changes or a new copy', 'Keep the original and try something new.'),
    ], PH_EDIT), 7.5),
    (steps('STEP 7 · YOUR ACCOUNT', 'Never lose your sound', [
        ('Tap the profile icon', 'At the top of any screen.'),
        ('Continue with Google', 'Secure sign-in; WaveDeck never sees your password.'),
        ('Presets backed up', 'Sign in on a new phone and your EQ presets come back.'),
    ], PH_SIGNIN), 7.5),
    (steps('STEP 8 · CLOUD APPS', 'Streaming inside WaveDeck', [
        ('Sign in once', 'Unlocks YouTube, Spotify, SoundCloud, Apple Music and more.'),
        ('Tap Play on any app', 'It opens right inside WaveDeck, with your EQ applied.'),
        ('Keeps playing in the background', 'Lock the screen or switch apps: the music goes on.'),
    ]), 8.0),
    (steps('STEP 9 · IN THE CAR', 'Connect and drive', [
        ('Open Car Connect', 'From Settings: pick FM, AUX, Bluetooth or USB.'),
        ('Follow the steps', 'WaveDeck shows exactly how to connect your car stereo.'),
        ('Start Driving Mode', 'Big, simple buttons so your eyes stay on the road.'),
    ]), 8.0),
    (steps('STEP 10 · SETTINGS', 'Make it yours', [
        ('English or Arabic', 'The whole app switches, right-to-left included.'),
        ('Theme and text size', 'Dark or Daylight theme, and bigger text if you like.'),
    ]), 6.5),
    (scene_grid, 4.5),
    (scene_outro, 4.5),
]
VO = sys.argv[5] if len(sys.argv) > 5 else None
VO_START = 0.6
CLIPS = []
if VO:
    for i in range(len(SCENES)):
        with wave.open(f'{VO}/{i:02d}.wav') as w:
            CLIPS.append(np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(np.float64) / 32768)
    SCENES = [(fn, max(d, VO_START + len(c) / 44100 + 1.0)) for (fn, d), c in zip(SCENES, CLIPS)]
TOTAL = sum(d for _, d in SCENES)
FADE = 0.45

# ---------- music + voice ----------
import importlib.util, os
_spec = importlib.util.spec_from_file_location('music', SCR + '/video/music.py')
music = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(music)
SR = 44100
n = int(TOTAL * SR)
starts = np.cumsum([0] + [d for _, d in SCENES])
mus = music.make_music(TOTAL, float(starts[2]), float(starts[-3]))[:n]
if len(mus) < n:
    mus = np.vstack([mus, np.zeros((n - len(mus), 2))])
voice = np.zeros(n)
if VO:
    t0 = 0.0
    for (_, d), c in zip(SCENES, CLIPS):
        s0 = int((t0 + VO_START) * SR); voice[s0:s0 + len(c)] += c[:max(0, n - s0)]
        t0 += d
    voice *= 0.92 / np.abs(voice).max()
# sidechain ducking: music dips while she speaks, swells back in the gaps
hop = SR // 100
nh = n // hop
rms = np.sqrt(np.mean(voice[:nh * hop].reshape(nh, hop) ** 2, axis=1))
env = np.zeros(nh); g = 0.0
for i in range(nh):
    x = min(1.0, rms[i] / 0.04)
    g = g + (x - g) * (0.35 if x > g else 0.025)  # fast attack, slow release
    env[i] = g
env = np.repeat(env, hop)
env = np.concatenate([env, np.full(n - len(env), env[-1] if len(env) else 0)])
gain = 0.62 - 0.40 * env
audio = mus * gain[:, None] + voice[:, None] * 0.95
audio = np.tanh(audio * 1.05)
audio *= 0.95 / np.abs(audio).max()
src = voice if VO else mus[:, 0]
hopf = SR // FPS
nfr = len(src) // hopf
ENV = np.sqrt(np.mean(src[:nfr * hopf].reshape(nfr, hopf) ** 2, axis=1))
ENV = np.convolve(ENV, np.ones(3) / 3, mode='same')
ENV = np.clip(ENV / (np.percentile(ENV, 98) + 1e-9), 0, 1.2)
pcm = (np.clip(audio, -1, 1) * 32767).astype(np.int16)
wav = SCR + '/video/music.wav'
with wave.open(wav, 'wb') as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
if os.environ.get('WAVEDECK_AUDIO_ONLY'):
    print('audio written', wav, round(TOTAL, 2))
    sys.exit(0)

# ---------- render ----------
proc = subprocess.Popen([FFMPEG, '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-',
                         '-i', wav, '-c:v', 'libx264', '-preset', 'medium', '-crf', '18', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '256k',
                         '-shortest', '-movflags', '+faststart', OUT], stdin=subprocess.PIPE)
start = 0.0
for fn, dur in SCENES:
    for i in range(round(dur * FPS)):
        t = i / FPS
        T = start + t
        base = bg_at(T)
        particles(base, T)
        fr = base.copy()
        fn(fr, t, dur)
        k = min(1.0, t / FADE, (dur - t) / FADE)
        if k < 1:
            fr = Image.blend(base, fr, max(0.0, k))
        if getattr(fn, 'chrome', False):
            waveform(fr, T)
            chrome(fr, T)
        fr.alpha_composite(VIGNETTE)
        q = min(t, dur - t)
        if q < 0.5 and T > 0.5 and T < TOTAL - 0.5:
            put(fr, LEAK, 0, 0, 0.75 * (1 - q / 0.5) ** 2)
        rgb = fr.convert('RGB')
        proc.stdin.write(rgb.tobytes())
    start += dur
    print('scene done', round(start, 1), flush=True)
proc.stdin.close()
proc.wait()
if VO and len(sys.argv) > 6:
    import re
    lines = json.load(open(sys.argv[6], encoding='utf-8'))
    def ts(x):
        ms = int(round(x * 1000)); return f'{ms // 3600000:02d}:{ms // 60000 % 60:02d}:{ms // 1000 % 60:02d},{ms % 1000:03d}'
    out, idx, t0 = [], 1, 0.0
    for (_, d), c, text in zip(SCENES, CLIPS, lines):
        parts = [p for p in re.split(r'(?<=[.!?])\s+', text) if p]
        total_chars = sum(len(p) for p in parts); cl = len(c) / 44100; cur = t0 + VO_START
        for p_ in parts:
            ln = cl * len(p_) / total_chars
            out.append(f'{idx}\n{ts(cur)} --> {ts(cur + ln)}\n{p_}\n'); idx += 1; cur += ln
        t0 += d
    open(OUT.rsplit('.', 1)[0] + '.srt', 'w', encoding='utf-8').write('\n'.join(out))
print('total', TOTAL, 's ->', OUT)
