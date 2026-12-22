import sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
REPO, OUT = sys.argv[1], sys.argv[2]
src = Image.open(REPO + '/app/src/main/res/drawable/ic_wavedeck_icon.png').convert('RGBA')
print('icon src', src.size)
# 512x512 Play icon: full square, no transparency (Play adds the rounded mask itself)
ic = src.resize((512, 512), Image.LANCZOS)
bg = Image.new('RGBA', (512, 512), ic.getpixel((4, 4))[:3] + (255,))
bg.alpha_composite(ic)
bg.convert('RGB').save(OUT + '/icon-512.png')
# 1024x500 feature graphic
W, H = 1024, 500
fg = Image.new('RGB', (W, H))
d = ImageDraw.Draw(fg)
for y in range(H):
    t = y / H
    d.line([(0, y), (W, y)], fill=(int(8 + 10 * t), int(12 + 14 * t), int(28 + 30 * t)))
glow = Image.new('L', (W, H), 0)
ImageDraw.Draw(glow).ellipse((90, 60, 470, 440), fill=140)
glow = glow.filter(ImageFilter.GaussianBlur(70))
fg = Image.composite(Image.new('RGB', (W, H), (40, 120, 255)), fg, glow)
m = Image.new('L', (1200, 1200), 0); ImageDraw.Draw(m).ellipse((40, 40, 1160, 1160), fill=255)
ic2 = src.resize((300, 300), Image.LANCZOS); ic2.putalpha(Image.composite(ic2.getchannel('A'), Image.new('L', (300, 300), 0), m.resize((300, 300), Image.LANCZOS)))
fg = fg.convert('RGBA'); fg.alpha_composite(ic2, (130, 100))
d = ImageDraw.Draw(fg)
F = 'C:/Windows/Fonts/'
d.text((490, 130), 'WaveDeck', font=ImageFont.truetype(F + 'segoeuib.ttf', 86), fill=(255, 255, 255))
d.text((494, 240), 'Car Radio · Music · Pro EQ', font=ImageFont.truetype(F + 'seguisb.ttf', 34), fill=(140, 200, 255))
d.text((494, 295), 'Fixes AUX hum and weak car speakers', font=ImageFont.truetype(F + 'segoeui.ttf', 27), fill=(200, 210, 230))
# simple waveform accent
import math
pts = [(494 + x, 380 + 18 * math.sin(x / 22) * math.sin(x / 140 + 0.3)) for x in range(0, 460, 3)]
d.line(pts, fill=(60, 170, 255), width=4)
fg.convert('RGB').save(OUT + '/feature-graphic-1024x500.png')
