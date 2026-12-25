#!/usr/bin/env python3
"""Ikona i animacja (5 klatek): jasna klawiatura, ślad palca po literach i mikrofon. Rysuje SVG, zapisuje art/ikona-N.webp i wszystkie pliki pochodne."""
import io, subprocess
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
R = Path(__file__).resolve().parents[1]
KX = [[74 + i * 73 for i in range(6)], [110 + i * 73 for i in range(5)]]
PTS = [(74, 262), (183, 336), (293, 262), (402, 336), (439, 262)]
def svg(n, mic, wave):
    keys = ''.join(f'<rect x="{x-29}" y="{y}" width="58" height="58" rx="13" fill="url(#k)" stroke="#8fa3bf" stroke-width="5"/>' for x, y in [(x, 233 + r * 74) for r in range(2) for x in KX[r]] if x < 480)
    p = PTS[:n]; d = 'M' + ' L'.join(f'{x} {y}' for x, y in p) if n > 1 else ''
    trail = f'<path d="{d}" fill="none" stroke="#fff" stroke-width="38" stroke-linecap="round" stroke-linejoin="round" opacity=".85"/><path d="{d}" fill="none" stroke="#f08a24" stroke-width="24" stroke-linecap="round" stroke-linejoin="round"/>' if d else ''
    x, y = p[-1]; dot = f'<circle cx="{x}" cy="{y}" r="27" fill="#fff"/><circle cx="{x}" cy="{y}" r="20" fill="#f08a24"/>'
    w = ''.join(f'<path d="M{324+i*36} {70-i*14}a{60+i*34} {60+i*34} 0 0 1 0 {78+i*28}M{188-i*36} {70-i*14}a{60+i*34} {60+i*34} 0 0 0 0 {78+i*28}" fill="none" stroke="#1c6fd1" stroke-width="15" stroke-linecap="round" opacity="{1 if i < wave else .18}"/>' for i in range(2))
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><defs><linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="1" stop-color="#cfd9e8"/></linearGradient>
<linearGradient id="k" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="1" stop-color="#e6edf7"/></linearGradient><linearGradient id="s" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5db4ff"/><stop offset="1" stop-color="#1c6fd1"/></linearGradient></defs>
{w}<g transform="translate(256 104) scale({mic}) translate(-256 -104)"><rect x="224" y="18" width="64" height="112" rx="32" fill="url(#s)" stroke="#33425a" stroke-width="10"/><path d="M198 96a58 58 0 0 0 116 0M256 154v28" fill="none" stroke="#33425a" stroke-width="13" stroke-linecap="round"/></g>
<rect x="26" y="204" width="460" height="282" rx="40" fill="url(#a)" stroke="#33425a" stroke-width="13"/>{keys}<rect x="150" y="390" width="212" height="58" rx="15" fill="url(#k)" stroke="#8fa3bf" stroke-width="5"/><rect x="81" y="390" width="56" height="58" rx="13" fill="#c3cfe0" stroke="#8fa3bf" stroke-width="5"/><rect x="375" y="390" width="56" height="58" rx="13" fill="url(#s)" stroke="#33425a" stroke-width="5"/>{trail}{dot}</svg>'''
F = []
for i, a in enumerate([(5, 1, 2), (1, .94, 0), (3, .97, 1), (4, 1.03, 2), (5, 1, 2)], 1):
    png = subprocess.run(['rsvg-convert', '-w', '1024', '-h', '1024'], input=svg(*a).encode(), stdout=subprocess.PIPE, check=True).stdout
    im = Image.open(io.BytesIO(png)).convert('RGBA').resize((512, 512), Image.LANCZOS); im.save(R / f'art/ikona-{i}.webp', lossless=True); F.append(im)
at = lambda i, n: F[i].resize((n, n), Image.LANCZOS)
def out(im, p, **k): p = R / p; p.parent.mkdir(parents=True, exist_ok=True); im.save(p, **k)
out(at(0, 128), 'shared/icon.png'); out(F[0], 'art/keyboard.png'); sm = [at(i, 384) for i in range(5)]
for p in ('shared/anim.webp', 'art/keyboard-anim.webp'): out(sm[0], p, save_all=True, append_images=sm[1:], duration=[320, 260, 260, 260, 900], loop=0, quality=84, method=6)
fg = Image.new('RGBA', (432, 432)); q = at(0, 250); fg.paste(q, (91, 91), q); out(fg, 'android/app/src/main/res/drawable-nodpi/ic_fg.png')
bg = Image.new('RGBA', (192, 192)); d = ImageDraw.Draw(bg); d.rounded_rectangle((4, 4, 187, 187), 42, fill='#eaf1fb'); q = at(0, 150); bg.paste(q, (21, 21), q); out(bg, 'android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png')
# Windows: ikona programu i obrazki instalatora
S = (16, 20, 24, 32, 40, 48, 64, 128, 256); big = [at(0, n) for n in S]; out(big[-1], 'desktop/icon.ico', sizes=[(n, n) for n in S], append_images=big[:-1])
def panel(icon):
    o = Image.new('RGB', (328, 628)); d = ImageDraw.Draw(o); t, b = (62, 75, 93), (16, 21, 30)
    for y in range(628): d.line([(0, y), (328, y)], fill=tuple(round(t[i] + (b[i] - t[i]) * y / 628) for i in range(3)))
    i = icon.resize((272, 272), Image.LANCZOS); o.paste(i, (28, 60), i); f = lambda n, x='': ImageFont.truetype(f'/usr/share/fonts/truetype/dejavu/DejaVuSans{x}.ttf', n)
    d.text((164, 384), 'Swipe · Voice · Fix', font=f(28, '-Bold'), fill='white', anchor='mm'); d.text((164, 430), 'by Paker', font=f(25), fill=(255, 138, 74), anchor='mm'); d.rectangle((124, 474, 204, 476), fill=(242, 101, 34)); d.text((164, 516), 'typing', font=f(20), fill='white', anchor='mm'); d.text((164, 544), 'made easy', font=f(20), fill='white', anchor='mm'); return o
for k, i in enumerate((0, 1, 2, 4), 1): out(panel(F[i]), f'desktop/installer/welcome-{k}.bmp')
out(panel(F[0]), 'desktop/installer/welcome.bmp'); h = Image.new('RGB', (300, 114), 'white'); i = at(0, 104); h.paste(i, (186, 5), i); out(h, 'desktop/installer/header.bmp')
prev = Image.new('RGB', (5 * 260, 260), '#dfe6f0')
for n in range(5): q = at(n, 256); prev.paste(q, (n * 260, 2), q)
prev.save('/tmp/icon.png')
