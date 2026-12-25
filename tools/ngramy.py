#!/usr/bin/env python3
"""Liczy częstość słów (z wielkością liter) i par słów z otwartego korpusu napisów OPUS OpenSubtitles.
   python3 tools/ngramy.py pl wynik/   → wynik/pl.words.tsv (słowo, liczba), wynik/pl.pairs.tsv (słowo, następne, liczba)"""
import sys, re, gzip, urllib.request, collections, subprocess, os
import numpy as np
L, OUT = sys.argv[1], sys.argv[2]; os.makedirs(OUT, exist_ok=True)
CAP = int(os.environ.get('CAP', 1_600_000_000)); MAXW = {'pl': 260000, 'ru': 180000, 'uk': 160000, 'cs': 180000, 'sk': 140000, 'tr': 180000, 'de': 160000}.get(L, 110000)
LET = {'uk': "а-яґєіїА-ЯҐЄІЇ’'", 'ru': 'а-яёА-ЯЁ'}.get(L, "a-zA-ZÀ-ÖØ-öø-ÿĀ-ſ’'")
TOK = re.compile(rf"[{LET}]+(?:-[{LET}]+)*|[.,!?;:…\"()\n0-9]")
low = (lambda s: s.replace('I', 'ı').replace('İ', 'i').lower()) if L == 'tr' else str.lower
def stream():
    for v in ('v2018', 'v2024'):
        try: r = urllib.request.urlopen(f'https://object.pouta.csc.fi/OPUS-OpenSubtitles/{v}/mono/{L}.txt.gz', timeout=60); print(v, r.headers.get('Content-Length'), flush=True); break
        except Exception as e: print(v, e, flush=True)
    g = gzip.GzipFile(fileobj=r); n = 0; rest = b''
    while n < CAP:
        b = g.read(40_000_000)
        if not b: break
        n += len(b); b = rest + b; i = b.rfind(b'\n') + 1; rest = b[i:]; yield b[:i].decode('utf8', 'ignore').replace('’', "'")
def pobierz(u, p):
    import time
    for k in range(8):
        try: urllib.request.urlretrieve(u, p); return
        except Exception as e: print(u, e, flush=True); time.sleep(10 * (k + 1))
    sys.exit('nie pobrano ' + u)
if L == 'pl':
    for x in ('pl_PL.aff', 'pl_PL.dic'): pobierz('https://raw.githubusercontent.com/LibreOffice/dictionaries/master/pl_PL/' + x, x)
surf = collections.Counter(); start = collections.Counter(); ids = {}; pairs = np.zeros(0, np.int64); cnt = np.zeros(0, np.int64); buf = []
def merge():
    global pairs, cnt, buf
    if not buf: return
    a = np.concatenate(buf); buf = []; u, c = np.unique(a, return_counts=True)
    p = np.concatenate([pairs, u]); q = np.concatenate([cnt, c]); o = np.argsort(p, kind='stable'); p, q = p[o], q[o]
    s = np.flatnonzero(np.r_[True, p[1:] != p[:-1]]); pairs, cnt = p[s], np.add.reduceat(q, s)
    if len(pairs) > 60_000_000: k = cnt > 1; pairs, cnt = pairs[k], cnt[k]
V = 1 << 24
for part, t in enumerate(stream()):
    toks = TOK.findall(t); prev = 0; first = True; out = []
    for w in toks:
        if len(w) == 1 and not w.isalpha(): 
            if w in ',;:"()' or w.isdigit(): prev = -1
            else: prev = 0; first = True
            continue
        w = w.strip("'-")
        if not w: continue
        lw = low(w)
        (start if first else surf)[w if not first else lw] += 1
        i = ids.get(lw)
        if i is None: i = ids[lw] = len(ids) + 1
        if prev >= 0 and i < V: out.append(prev * V + i)
        prev = i; first = False
    buf.append(np.array(out, np.int64))
    if part % 3 == 2: merge()
    if part % 5 == 0: print(part, len(ids), len(pairs), flush=True)
merge()
tot = collections.Counter(start); forms = {}
for w, c in surf.items():
    if len(w) > 2 and w.isupper(): lw = low(w); tot[lw] += c; continue
    lw = low(w); tot[lw] += c; f = forms.setdefault(lw, {}); f[w] = f.get(w, 0) + c
def case(lw):
    f = forms.get(lw)
    if not f: return lw
    b = max(f, key=f.get); return b if b != lw and f[b] > 2 * f.get(lw, 0) else lw
words = [w for w, c in tot.most_common(1_500_000) if len(w) <= 28 and (c >= 4 if L == 'pl' else c >= 12)]
print('słów', len(words), flush=True)
if L == 'pl': # polska lista sprawdzona słownikiem sjp.pl (Apache 2.0)
    def ok(ws): return set(subprocess.run(['hunspell', '-i', 'utf-8', '-d', './pl_PL', '-G'], input='\n'.join(ws), stdout=subprocess.PIPE, text=True).stdout.split('\n'))
    a = ok(words); cap = ok([w.capitalize() for w in words]); keep = []
    for w in words:
        if w in a: keep.append((w, case(w) if case(w) in cap and tot[w] > 0 and w not in a else w))
        elif w.capitalize() in cap: keep.append((w, w.capitalize()))
    words = keep[:MAXW]
else:
    import unicodedata
    base = lambda w: ''.join(c for c in unicodedata.normalize('NFD', w) if not unicodedata.combining(c)).replace('ı', 'i')
    best = {}
    for w in words: k = base(w); best[k] = max(best.get(k, 0), tot[w])
    top = set(words[:40000]); res = []
    ABC = {'ru': 'абвгдеёжзийклмнопрстуфхцчшщъыьэюя', 'uk': "абвгґдеєжзиіїйклмнопрстуфхцчшщьюя'"}.get(L, 'abcdefghijklmnopqrstuvwxyz')
    for r, w in enumerate(words):
        if best[base(w)] > 25 * tot[w] and w == base(w): continue # zapis bez znaków diakrytycznych
        if len(w) == 1 and r > 60: continue
        if r > 30000 and len(w) >= 5: # literówka częstego słowa
            c = tot[w] * 400; bad = False
            for i in range(len(w)):
                a, b = w[:i], w[i+1:]
                if tot.get(a + b, 0) > c or (i + 1 < len(w) and tot.get(a + w[i+1] + w[i] + w[i+2:], 0) > c) or any(tot.get(a + x + b, 0) > c or tot.get(a + x + w[i:], 0) > c for x in ABC): bad = True; break
            if bad: continue
        res.append((w, case(w)))
        if len(res) >= MAXW: break
    words = res
inv = {ids[w]: s for w, s in words if w in ids}
with open(f'{OUT}/{L}.words.tsv', 'w') as f:
    for w, s in words: f.write(f'{s}\t{tot[w]}\n')
k = cnt >= 6; pairs, cnt = pairs[k], cnt[k]; o = np.argsort(-cnt, kind='stable'); per = collections.Counter(); n = 0
with open(f'{OUT}/{L}.pairs.tsv', 'w') as f:
    for i in o:
        a, b = divmod(int(pairs[i]), V)
        if b not in inv or (a and a not in inv): continue
        if per[a] >= (400 if a == 0 else 60): continue
        per[a] += 1; f.write(f"{inv[a] if a else '^'}\t{inv[b]}\t{cnt[i]}\n"); n += 1
        if n >= 420000: break
print('gotowe', len(words), n)
