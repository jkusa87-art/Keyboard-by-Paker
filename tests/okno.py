#!/usr/bin/env python3
"""Zrzuty i kontrola okna ustawień w przeglądarce (atrapa Androida): 14 języków, jasny i ciemny motyw. python3 tests/okno.py folder [pc]"""
import sys, json, threading, http.server, functools
from playwright.sync_api import sync_playwright
O = sys.argv[1]; H = http.server.ThreadingHTTPServer(('127.0.0.1', 0), functools.partial(type('Q', (http.server.SimpleHTTPRequestHandler,), {'log_message': lambda *a: None}), directory='shared')); threading.Thread(target=H.serve_forever, daemon=True).start()
ALL = [['pl', 'Polski'], ['en', 'English'], ['de', 'Deutsch'], ['fr', 'Français'], ['tr', 'Türkçe']]
S = {'enabled': True, 'chosen': False, 'mic': False, 'p': {'glide': True, 'suggest': True, 'caps': True, 'dots': True, 'learn': True, 'scam': True, 'both': True, 'clip': True, 'numbers': False, 'split': False, 'haptic': True, 'sound': False, 'preview': True, 'hints': False, 'fix': 1, 'size': 3, 'hand': 0}, 'voice': 'offline', 'langs': ['pl', 'en'], 'active': 'pl', 'wide': True, 'all': ALL, 'voiceLangs': ['pl', 'en'], 'model': {'s': 'load', 'got': 210000000, 'size': 671607090, 'strong': False}, 'short': [{'k': 'adr', 't': 'ul. Długa 5, 30-001 Kraków'}, {'k': 'pozdr', 't': 'Pozdrawiam serdecznie'}, {'k': 'fv', 't': 'Dane do faktury…'}, {'k': 'x', 't': 'y'}]}
PC = 'pc' in sys.argv
if PC: S['p'].update(pc=True, touch=True, dock=False, autostart=True); S['wide'] = False; S['mic'] = True
bad = 0
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/usr/bin/google-chrome')
    for lang in ['pl', 'en', 'de', 'fr', 'es', 'it', 'pt', 'nl', 'cs', 'sk', 'uk', 'ru', 'tr', 'zh']:
        for w, h in (((620, 720), (400, 480)) if PC else ((390, 780), (820, 390))):
            c = b.new_context(viewport={'width': w, 'height': h}, color_scheme='dark' if lang == 'de' else 'light', device_scale_factor=1.5); g = c.new_page(); err = []; g.on('pageerror', lambda e: err.append(str(e)))
            g.add_init_script(f"localStorage.setItem('paker-lang','{lang}');localStorage.setItem('keys-intro','1');window.PakerPC={json.dumps(PC)};window.PakerAndroid={{state:()=>{json.dumps(json.dumps(S))},setLang(){{}},setTheme(){{}},cmd(){{}},openUrl(){{}},version:()=>'0.9.0',learned:()=>JSON.stringify(['Małgosia','BitLocker','Zgemma'])}}")
            g.goto(f'http://127.0.0.1:{H.server_port}/index.html'); g.wait_for_timeout(500)
            for t in ('start', 'pisanie', 'wyglad', 'dyktowanie', 'skroty'):
                g.evaluate(f"PakerKeys.tab('{t}')"); g.wait_for_timeout(60)
                r = g.evaluate("()=>{const o=[];if(document.documentElement.scrollWidth>innerWidth)o.push('szerokość '+document.documentElement.scrollWidth);for(const e of document.querySelectorAll('main *,nav button')){if(e.scrollWidth>e.clientWidth+2&&e.clientWidth>0&&getComputedStyle(e).overflowX!=='visible'&&!e.matches('.nm *,input,textarea,select'))o.push(e.className+':'+e.textContent.slice(0,30));const b=e.getBoundingClientRect();if(b.width&&b.right>innerWidth+1&&!e.closest('nav'))o.push('poza: '+e.textContent.slice(0,30))}return [...new Set(o)].slice(0,4)}")
                if r or err: bad += 1; print(lang, w, t, r, err[:2])
                if lang in ('pl', 'de') and w in (390, 620) or (lang == 'pl' and t in ('start', 'wyglad')): g.screenshot(path=f'{O}/{lang}-{w}-{t}.png')
            c.close()
    b.close()
print('błędy:', bad); sys.exit(1 if bad else 0)
