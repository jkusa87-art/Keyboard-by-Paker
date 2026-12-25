#!/usr/bin/env python3
"""Porządkuje dane z ngramy.py: usuwa sklejone słowa („respectthe”) i spycha wulgaryzmy na koniec, żeby klawiatura sama ich nie podsuwała.
   python3 tools/czysc.py <folder z tsv>"""
import sys, re, os
D = sys.argv[1]
BRZYDKIE = {
 'pl': r'kurw|kurew|jeb[aiłn]|.*jeb(a|i|n)|pierd|.*pierd(o|a)l|chuj|huj|.*chuj|cip[aęyko]|pizd|.*kurwi|skurw|dziwk|sukinsyn|gówn|szmat[aoy]$|ciot[aęy]$|pedał|pedzi|cwel|zasran|dup[aęiy]|dupk|suk[aięo]$|ruch(a|ał|ać|am)$',
 'en': r'.*fuck|shit|.*shit|bitch|cunt|dick(s|head)?$|cock(s|sucker.*)?$|puss(y|ies)|asshole|nigg|fag|whore|slut|bastard|wank|twat',
 'de': r'fick|.*fick(en|t)|scheiß|scheiss|arschl|fotze|hure|schlampe|wichs|schwuchtel|nutte|muschi|neger', 'fr': r'putain|pute|merd|encul|salop|connard|connass|bite$|couill|chatte$|nique|pédé|bordel$|nègre',
 'es': r'put[ao]s?$|mierd|joder|jodid|coño|cabr[oó]n|pollas?$|gilipoll|maric|verga|culo|chinga|pendej', 'it': r'cazz|merd|stronz|puttan|troi[ae]$|vaffan|fottut|figa$|coglion|culo$|froci|negr[oi]',
 'pt': r'put[ao]|merda|foda|foder|fod[ei]|caralh|cona$|cu$|porra|viado|buceta|cabr[ãa]o', 'nl': r'kut$|kutje|kutwijf|neuk|klootz|lul$|hoer(en)?$|kanker|teef|tering|flikker|neger',
 'cs': r'kurv|píč|pič|.*jeb|mrd|hovno|kokot|čurák|děvk|buzerant|sr[aá]|zasran|prdel', 'sk': r'kurv|pič|.*jeb|hovno|kokot|čurák|buzerant|zasran|riť$|šľapk',
 'uk': r'(за|ви|на|у|від|до|по|пере|роз)?[єї]б(а|у|и|л)|хуй|хує|хуї|пизд|бля|сук[аи]$|гівн|лайн|курв|шлюх|підар', 'ru': r'(за|вы|на|у|от|до|по|пере|разъ?|съ?|въ?|объ)?[её]б(а|у|и|л|н)|хуй|хуе|хуё|хуя|пизд|бля|сук[аи]$|говн|дерьм|шлюх|пидор|пидар|мудак|жоп', 'tr': r'sik|amk|am[ıi]na|orospu|piç|göt|yarrak|ibne|bok$',
}
KEEP = re.compile(r'(cocky|dickens|scunthorpe|sikke|götür|goto|suki|culot|kutu|gotik|piçe$|putat|rozjebi)')
for f in sorted(os.listdir(D)):
    if not f.endswith('.words.tsv'): continue
    L = f[:2]; w = [l.rstrip('\n').split('\t') for l in open(f'{D}/{f}')]; w = [(a, int(b)) for a, b in w]; tot = sum(c for _, c in w); bad = re.compile(BRZYDKIE[L])
    top = {a.lower() for a, _ in w[:2500] if len(a) >= 2}; big = {a.lower() for a, _ in w[:300]}; out = []; sk = nas = 0; drop = set(); low = set()
    for r, (a, c) in enumerate(w):
        la = a.lower()
        if L == 'en' and c < tot * 3e-7 and r > 20000 and len(a) >= 6 and any((la[:i] in big and la[i:] in top) or (la[:i] in top and la[i:] in big) for i in range(2, len(a) - 1)): sk += 1; drop.add(a); continue
        if c < tot * 6e-8 and L != 'pl': drop.add(a); continue
        if bad.match(la) and not KEEP.match(la): nas += 1; low.add(a); c = max(1, min(c, int(tot * 5e-8)))
        out.append((a, c))
    open(f'{D}/{f}', 'w').writelines(f'{a}\t{c}\n' for a, c in out)
    p = [l for l in open(f'{D}/{L}.pairs.tsv') if not (set(l.split('\t')[:2]) & (drop | low))]; open(f'{D}/{L}.pairs.tsv', 'w').writelines(p)
    print(L, 'słów', len(out), 'sklejonych', sk, 'wulgarnych', nas, 'np.', sorted(low, key=len)[:12], sorted(drop & set(a for a, _ in w[20000:60000]), key=lambda x: -len(x))[:6])
