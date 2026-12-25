#!/usr/bin/env python3
"""Buduje shared/i18n.js, assets/teksty.json (napisy na klawiaturze) i res/values*/strings.xml ze słownika i18n/ (pl|en|de|fr|es|it|pt|nl|cs|sk|uk|ru|tr|zh) i sprawdza komplet tłumaczeń."""
import json, re, sys, glob, os
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); os.chdir(ROOT)
CODES = ["en", "de", "fr", "es", "it", "pt", "nl", "cs", "sk", "uk", "ru", "tr", "zh"]
NAMES = {"pl": "Polski", "en": "English", "de": "Deutsch", "fr": "Français", "es": "Español", "it": "Italiano", "pt": "Português", "nl": "Nederlands", "cs": "Čeština", "sk": "Slovenčina", "uk": "Українська", "ru": "Русский", "tr": "Türkçe", "zh": "中文"}
APP = json.load(open("i18n/names.json", encoding="utf-8")); D = {}
for f in sorted(glob.glob("i18n/strings*.txt")):
    for n, line in enumerate(open(f, encoding="utf-8"), 1):
        line = line.rstrip("\n")
        if not line.strip() or line.startswith("#"): continue
        p = line.split("|")
        if len(p) != 14: sys.exit(f"{f}:{n}: {len(p)} kolumn zamiast 14")
        D[p[0]] = p[1:]
D[APP["pl"]] = [APP[c] for c in CODES]
keys = set(m.group(1) for m in re.finditer(r"T\('((?:[^'\\]|\\.)*)'", open("shared/app.js", encoding="utf-8").read())); nat = set()
for f in glob.glob("android/app/src/main/java/**/*.kt", recursive=True):
    t = open(f, encoding="utf-8").read()
    for r in (r'Tx\.t\("([^"$]+)"\)', r'(?:img|icon|button)\("\w+", "([^"]+)"', r'"more" else "less", "([^"]+)"', r'Triple\("\w+", "([^"]+)"'): nat |= set(re.findall(r, t))
for f in glob.glob("desktop/src/*.cs"):
    for a in re.findall(r'Tx\.T\(([^)]*)\)', open(f, encoding="utf-8").read()):
        nat |= set(re.findall(r'"([^"]+)"', a))
nat = {k for k in nat if not k.startswith("ochrona:")}
miss = sorted(k for k in keys | nat if k not in D)
if miss: sys.exit("Brak tłumaczeń:\n" + "\n".join(miss))
if set(D) - keys - nat: print("nieużywane:", sorted(set(D) - keys - nat))
for k, v in D.items():
    want = sorted(set(re.findall(r"\{\w+\}", k)))
    for c, t in zip(CODES, v):
        if sorted(set(re.findall(r"\{\w+\}", t))) != want: sys.exit(f"Zmienne nie pasują ({c}): {k}")
tpl = open("tools/i18n.tpl.js", encoding="utf-8").read(); j = lambda x, **k: json.dumps(x, ensure_ascii=False, **k)
open("shared/i18n.js", "w", encoding="utf-8").write(tpl % (j(NAMES), j(APP), j(CODES), j({k: D[k] for k in D if k in keys}, indent=0)))
o = {k: [k] + D[k] for k in sorted(nat)}; o.update({"ochrona:" + k: v for k, v in json.load(open("i18n/ochrona.json", encoding="utf-8")).items()})
json.dump(o, open("android/app/src/main/assets/teksty.json", "w", encoding="utf-8"), ensure_ascii=False)
esc = lambda s: s.replace("&", "&amp;").replace("'", "\\'")
for l, n in APP.items():
    d = "android/app/src/main/res/values" + ("" if l == "en" else "-" + l); os.makedirs(d, exist_ok=True)
    open(d + "/strings.xml", "w", encoding="utf-8").write(f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <string name="app_name">{esc(n)}</string>\n</resources>\n')
print(f"{len(keys)} tekstów w oknie i {len(nat)} na klawiaturze × 14 języków")
