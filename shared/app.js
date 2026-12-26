/* Klawiatura i Dyktowanie by Paker – okno ustawień (window.PakerAndroid). */
(function () {
  'use strict';
  var I = window.PakerI18n, PH = window.PakerAndroid, app = document.getElementById('app'), root = document.documentElement, PC = !!window.PakerPC;
  function ls(k, v) { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) { /* bez pamięci */ } return null; }
  /* ---- język: wybrany w ustawieniach, inaczej systemowy, inaczej angielski ---- */
  var sel = document.getElementById('lang'), lang = 'en', T = function (s) { return s; };
  ['system'].concat(Object.keys(I.NAMES)).forEach(function (c) { var o = document.createElement('option'); o.value = c; o.textContent = I.NAMES[c] || c; sel.appendChild(o); });
  sel.value = I.NAMES[ls('paker-lang')] ? ls('paker-lang') : 'system';
  function setLang() { lang = I.pick(sel.value, navigator.languages || [navigator.language]); T = I.translator(lang); root.lang = lang; document.title = I.APP_NAMES[lang]; if (PH) PH.setLang(lang); }
  sel.addEventListener('change', function () { ls('paker-lang', sel.value); setLang(); render(true); });
  function theme() { if (PH && PH.setTheme) PH.setTheme(root.dataset.themePref || ls('paker-theme') || 'system'); }
  new MutationObserver(theme).observe(root, { attributes: true, attributeFilter: ['data-theme', 'data-theme-pref'] });

  function el(tag, attr) {
    var e = document.createElement(tag); for (var k in attr || {}) { if (k === 'on') for (var n in attr.on) e.addEventListener(n, attr.on[n]); else if (k === 'text') e.textContent = attr.text; else if (attr[k] === true) e.setAttribute(k, ''); else if (attr[k] !== false && attr[k] != null) e.setAttribute(k, attr[k]); }
    for (var i = 2; i < arguments.length; i++) { var c = arguments[i]; if (Array.isArray(c)) c.forEach(function (x) { if (x) e.append(x); }); else if (c) e.append(c); } return e;
  }
  var btn = function (t, f, cls) { return el('button', { type: 'button', class: 'btn ' + (cls || ''), text: t, on: { click: f } }); };
  var sw = function (on, f, label) { return el('label', { class: 'sw' }, el('input', { type: 'checkbox', role: 'switch', 'aria-label': label, checked: !!on, on: { change: function () { f(this.checked); } } }), el('i')); };
  var cmd = function (n, a) { PH.cmd(n, a === undefined ? '' : String(a)); };
  var modal = null; function close() { if (modal) { modal.remove(); modal = null; } }
  function dialog(kids) { close(); var d = el('div', { class: 'dlg', role: 'dialog', 'aria-modal': 'true' }, el('button', { type: 'button', class: 'x', 'aria-label': T('Zamknij'), text: '✕', on: { click: close } }), kids); modal = el('div', { class: 'modal', on: { mousedown: function (e) { if (e.target === modal) close(); } } }, d); document.body.append(modal); }
  function ask(q, more, yes, f) { dialog([el('h3', { text: q }), more && el('p', { text: more }), el('div', { class: 'two' }, btn(T('Anuluj'), close), btn(yes, function () { close(); f(); }, 'pri'))]); }
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });

  var st = null, tab = 'start', shape = '', all = false;
  var opt = function (k, t, s) { return el('label', { class: 'opt' }, el('div', {}, el('span', { text: t }), s && el('small', { text: s })), sw(st.p[k], function (v) { cmd('bool', k + ':' + (v ? 1 : 0)); }, t)); };
  var seg = function (now, list, f) { return el('div', { class: 'seg', role: 'group' }, list.map(function (x) { var b = btn(x[1], function () { f(x[0]); }, x[0] === now ? 'on' : ''); b.setAttribute('aria-pressed', x[0] === now); return b; })); };
  var card = function () { return el.apply(null, ['section', { class: 'card' }].concat([].slice.call(arguments))); };
  var h = function (t) { return el('h2', { class: 'h', text: t }); };
  var note = function (t) { return el('p', { class: 'note', text: t }); };
  var mb = function (n) { return Math.round(n / 1e6) + ' MB'; };

  var TABS = {
    start: [function () { return T('Start'); }, function () {
      if (PC) return [el('div', { class: 'herok card', style: 'flex-direction:row' }, el('img', { src: 'anim.webp', alt: '' }), el('div', {}, el('h2', { text: T('Klawiatura jest gotowa') }), el('p', { text: T('Wpisany tekst nie wychodzi z komputera.') }), el('div', { class: 'row' }, btn(T('Pokaż klawiaturę'), function () { cmd('show'); }, 'pri')))),
        card(opt('autostart', T('Uruchamiaj razem z Windows')), opt('touch', T('Otwieraj po dotknięciu pola tekstowego'), T('Działa przy dotyku palcem, nie przy kliknięciu myszą.'))), try_(),
        tips([T('Ikona przy zegarze pokazuje i chowa klawiaturę.'), T('W programach uruchomionych jako administrator klawiatura nie zadziała.')])];
      var step = function (n, ok, t, s, b, f) { return el('div', { class: 'step' + (ok ? ' ok' : '') }, el('span', { class: 'no', text: ok ? '✓' : n }), el('div', {}, el('b', { text: t }), !ok && el('small', { text: s })), !ok && btn(b, f, 'pri')); };
      return [el('div', { class: 'herok card', style: 'flex-direction:row' }, el('img', { src: 'anim.webp', alt: '' }), el('div', {}, el('h2', { text: st.enabled && st.chosen ? T('Klawiatura jest włączona') : T('Włącz klawiaturę') }), el('p', { text: T('Wpisany tekst nie wychodzi z telefonu.') }))),
        card(step(1, st.enabled, T('Włącz klawiaturę w Androidzie'), T('Android ostrzeże, że klawiatura może zbierać tekst. Pokazuje to przy każdej doinstalowanej klawiaturze.'), T('Włącz'), function () { cmd('enable'); }), step(2, st.chosen, T('Wybierz ją jako używaną'), T('Możesz w każdej chwili wrócić do poprzedniej.'), T('Wybierz'), function () { cmd('choose'); })),
        card(h(T('Wypróbuj')), el('textarea', { id: 'proba', placeholder: T('Przesuń palcem po literach albo po prostu pisz…'), 'aria-label': T('Wypróbuj') })),
        tips([])]; }],
    pisanie: [function () { return T('Pisanie'); }, function () {
      var on = st.langs, rest = st.all.filter(function (l) { return on.indexOf(l[0]) < 0; }), name = {}; st.all.forEach(function (l) { name[l[0]] = l[1]; });
      return [card(h(T('Języki pisania')), el('div', { class: 'tags' }, on.map(function (l) { return el('span', { class: 'tag' }, el('span', { text: name[l] }), on.length > 1 && el('button', { type: 'button', 'aria-label': T('Usuń') + ' ' + name[l], text: '✕', on: { click: function () { cmd('langs', on.filter(function (x) { return x !== l; }).join()); } } })); })),
          el('select', { class: 's', 'aria-label': T('Dodaj język'), on: { change: function () { if (this.value) cmd('langs', on.concat(this.value).join()); } } }, el('option', { value: '', text: T('Dodaj język') + '…' }), rest.map(function (l) { return el('option', { value: l[0], text: l[1] }); })),
          on.length > 1 && note(T('Język zmienisz kulą ziemską na klawiaturze albo przytrzymując spację.')), on.length > 1 && opt('both', T('Podpowiadaj słowa z dwóch języków naraz'))),
        card(h(T('Autokorekta')), seg(st.p.fix, [[0, T('Wyłączona')], [1, T('Łagodna')], [2, T('Zwykła')]], function (v) { cmd('int', 'fix:' + v); }), note([T('Niczego nie zmienia sama, tylko podpowiada.'), T('Uzupełnia ą, ż i podobne znaki oraz poprawia oczywiste literówki. Imion i nazw nie rusza.'), T('Poprawia też mocniej pomylone słowa. Cofanie zaraz po poprawce przywraca to, co wpisano.')][st.p.fix])),
        card(opt('glide', T('Pisanie przesuwaniem palca')), opt('suggest', T('Podpowiedzi nad klawiaturą')), opt('caps', T('Wielka litera na początku zdania')), opt('dots', T('Dwie spacje wstawiają kropkę'))),
        card(opt('learn', T('Ucz się moich słów'), (PC ? T('Zostają tylko w tym komputerze. Haseł klawiatura nie zapamiętuje.') : T('Zostają tylko w tym telefonie. Haseł klawiatura nie zapamiętuje.'))), opt('clip', T('Historia schowka'), T('Znika po godzinie, przypięte zostają.')), opt('scam', T('Ostrzegaj przed oszustwami'), T('Przy wklejaniu podejrzanych wiadomości i linków oraz przy wpisywaniu kodu BLIK i numeru karty.')))]; }],
    wyglad: [function () { return T('Wygląd'); }, function () {
      return [card(h(T('Wielkość klawiszy')), seg(st.p.size, [[0, T('Mała')], [1, T('Zwykła')], [2, T('Duża')], [3, T('Bardzo duża')]], function (v) { cmd('int', 'size:' + v); }), st.p.size === 3 && note(T('Największe litery, dobre dla seniora i słabszego wzroku.'))),
        PC ? card(h(T('Położenie')), seg(+st.p.dock, [[0, T('Pływająca')], [1, T('Na dole ekranu')]], function (v) { cmd('bool', 'dock:' + v); })) : card(h(T('Jedna ręka')), seg(st.p.hand, [[0, T('Cała szerokość')], [1, T('Lewa')], [2, T('Prawa')]], function (v) { cmd('int', 'hand:' + v); })),
        card(PC && opt('pc', T('Klawisze komputera'), T('Esc, Tab, Ctrl, Win, Alt i strzałki nad literami.')), opt('numbers', T('Rząd cyfr nad literami')), st.wide && opt('split', T('Klawiatura dzielona na dwie części'), T('Na tablecie, do pisania kciukami.')), opt('preview', T('Powiększona litera nad palcem')), opt('hints', T('Małe cyfry i znaki w rogach klawiszy'), T('Przytrzymanie klawisza działa zawsze.'))),
        card(!PC && opt('haptic', T('Drganie')), opt('sound', T('Dźwięk klawiszy'))),
        card(note(T('Tryb jasny, ciemny i język programu wybierzesz pod kołem zębatym. Klawiatura używa tych samych.'))), try_()]; }],
    dyktowanie: [function () { return T('Dyktowanie'); }, function () {
      var m = st.model, got = m.got || 0, L = st.voiceLangs.indexOf(st.active) >= 0;
      var box = { ready: function () { return [el('p', { text: '✓ ' + (PC ? T('Model jest na komputerze ({n}).') : T('Model jest w telefonie ({n}).')).replace('{n}', mb(m.size)) }), el('div', { class: 'row' }, btn(T('Usuń model'), function () { ask(T('Usunąć model?'), T('Dyktowanie bez internetu przestanie działać, dopóki nie pobierzesz go ponownie.'), T('Usuń'), function () { cmd('model', 'remove'); }); }, 'danger'))]; },
        load: function () { return [el('p', { text: T('Pobieranie: {a} z {b}').replace('{a}', mb(got)).replace('{b}', mb(m.size)) }), el('div', { class: 'bar2' }, el('i', { style: 'width:' + (100 * got / m.size).toFixed(1) + '%' })), el('div', { class: 'row' }, btn(T('Przerwij'), function () { cmd('model', 'remove'); }))]; },
        check: function () { return [el('p', { text: T('Sprawdzam pobrany model…') })]; } };
      box.wait = function () { return box.load().concat(note((PC ? T('Czekam na internet.') : T('Czekam na Wi-Fi albo lepszy zasięg.')))); };
      var less = [el('div', { class: 'row' }, btn(T('Pobierz model ({n})').replace('{n}', mb(m.size)), PC ? function () { ask(T('Pobrać model ({n})?').replace('{n}', mb(m.size)), T('Przerwane pobieranie ruszy dalej od tego samego miejsca.'), T('Pobierz'), function () { cmd('model', 'get'); }); } : function () { ask(T('Pobrać model ({n})?').replace('{n}', mb(m.size)), T('Najlepiej przez Wi-Fi. Przez internet w telefonie zużyje pakiet danych.'), T('Tylko przez Wi-Fi'), function () { cmd('model', 'wifi'); }); var two = modal.querySelector('.two'); two.style.flexWrap = 'wrap'; two.append(btn(T('Teraz, dowolną siecią'), function () { close(); cmd('model', 'any'); })); }, 'pri'))];
      return [!st.mic && card(el('p', { text: T('Żeby dyktować, zezwól na mikrofon. Działa tylko wtedy, gdy na klawiaturze widać panel dyktowania.') }), el('div', { class: 'row' }, btn(T('Zezwól na mikrofon'), function () { cmd('mic'); }, 'pri'))),
        card(h(T('Jak rozpoznawać mowę')), seg(st.voice, [['system', (PC ? T('Przez Windows') : T('Przez telefon'))], ['offline', T('Bez internetu')]], function (v) { cmd('voice', v); }),
          note(st.voice === 'offline' ? (m.s === 'ready' ? (PC ? T('Nagranie nie wychodzi z komputera. Tekst pojawia się po każdej krótkiej przerwie.') : T('Nagranie nie wychodzi z telefonu. Tekst pojawia się po każdej krótkiej przerwie.')) : (PC ? T('Najpierw pobierz model poniżej. Do tego czasu działa dyktowanie z Windows.') : T('Najpierw pobierz model poniżej. Do tego czasu mowę rozpoznaje telefon.'))) : (PC ? T('Używa dyktowania z Windows (Win + H). Nagranie zwykle trafia na serwer Microsoftu.') : T('Używa rozpoznawania mowy z telefonu, zwykle Google. Nagranie może trafić na serwer jego dostawcy.'))), st.voice === 'offline' && !L && el('p', { class: 'warnb', text: (PC ? T('Tego języka model nie zna, więc zadziała dyktowanie z Windows.') : T('Tego języka model nie zna, więc mowę rozpozna telefon.')) })),
        card(h(T('Dyktowanie bez internetu')), !m.strong && el('p', { class: 'warnb', text: (PC ? T('Ten komputer może mieć za mało pamięci. Model potrzebuje co najmniej 8 GB RAM.') : T('Ten telefon może mieć za mało pamięci. Model potrzebuje co najmniej 6 GB RAM.')) }), m.s === 'error' && el('p', { class: 'warnb', text: { space: (PC ? T('Za mało wolnego miejsca na dysku.') : T('Za mało wolnego miejsca w telefonie.')), file: T('Pobrany plik był uszkodzony. Spróbuj jeszcze raz.'), net: T('Pobieranie się nie udało. Sprawdź internet i spróbuj jeszcze raz.') }[m.why] }), box[m.s] ? box[m.s]() : [note(T('Zna polski, angielski i 10 innych języków z listy, sam wstawia kropki i przecinki.'))].concat(less)), try_()]; }],
    skroty: [function () { return T('Skróty i słowa'); }, function () {
      var l = all ? st.short : st.short.slice(0, 3), k = el('input', { type: 'text', maxlength: 20, placeholder: T('Skrót, np. adr'), 'aria-label': T('Skrót'), autocapitalize: 'none', autocomplete: 'off' }), t = el('textarea', { placeholder: T('Cały tekst, np. adres albo numer konta firmy'), 'aria-label': T('Cały tekst'), maxlength: 2000 }), e = el('p', { class: 'warnb', hidden: true, text: T('Wpisz skrót bez odstępów i cały tekst.') });
      var words = JSON.parse(PH.learned(st.active)), name = st.all.filter(function (x) { return x[0] === st.active; })[0][1];
      return [card(h(T('Skróty')), note(T('Wpisz skrót i spację, a klawiatura wstawi cały tekst.')), l.length ? el('ul', { class: 'list' }, l.map(function (s) { return el('li', {}, el('div', { class: 'nm' }, el('b', { text: s.k }), el('small', { text: s.t })), btn(T('Usuń'), function () { cmd('short', JSON.stringify(st.short.filter(function (x) { return x.k !== s.k; }))); }, 'danger')); })) : null, st.short.length > 3 && el('button', { type: 'button', class: 'more', text: all ? T('Pokaż mniej') : T('Pokaż więcej'), on: { click: function () { all = !all; render(true); } } }), k, t, e,
          el('div', { class: 'row' }, btn(T('Dodaj skrót'), function () { var a = k.value.trim(), b = t.value.trim(); if (!a || /\s/.test(a) || !b) { e.hidden = false; return; } k.value = t.value = ''; k.blur(); t.blur(); cmd('short', JSON.stringify([{ k: a, t: b }].concat(st.short.filter(function (x) { return x.k.toLowerCase() !== a.toLowerCase(); })))); }, 'pri'))),
        card(h(T('Nauczone słowa') + ' · ' + name), words.length ? el('div', { class: 'tags' }, words.slice(0, all ? 500 : 12).map(function (w) { return el('span', { class: 'tag' }, el('span', { text: w }), el('button', { type: 'button', 'aria-label': T('Usuń') + ' ' + w, text: '✕', on: { click: function () { cmd('unlearn', st.active + ':' + w); setTimeout(function () { render(true); }, 200); } } })); })) : note(T('Tu pojawią się słowa, których nie ma w słowniku, a których używasz.')),
          words.length > 12 && el('button', { type: 'button', class: 'more', text: all ? T('Pokaż mniej') : T('Pokaż więcej'), on: { click: function () { all = !all; render(true); } } }), el('div', { class: 'row' }, btn(T('Wyczyść wszystko, czego się nauczyła'), function () { ask(T('Wyczyścić pamięć klawiatury?'), T('Znikną nauczone słowa i cofnięte poprawki. Skróty zostaną.'), T('Wyczyść'), function () { cmd('clear', st.active); setTimeout(function () { render(true); }, 200); }); }, 'danger')))]; }]
  };
  function tips(more) { return card(h(T('Warto wiedzieć')), el('ul', { style: 'margin:0;padding-left:20px;line-height:1.6' }, more.concat([T('Przesuń palcem po spacji, żeby przestawić kursor.'), T('Przesuń palcem w lewo z klawisza cofania, żeby kasować całe słowa.'), T('Cofnięta poprawka już nie wraca.'), T('Przytrzymaj podpowiedź, żeby klawiatura zapomniała słowo.'), T('Przytrzymaj literę, żeby wpisać ą, ż i inne znaki.')]).map(function (t) { return el('li', { text: t }); }))); }
  function try_() { return card(h(T('Wypróbuj')), el('textarea', { placeholder: T('Przesuń palcem po literach albo po prostu pisz…'), 'aria-label': T('Wypróbuj') })); }

  function render(force) {
    if (!st) return; var s = JSON.stringify([lang, tab, all, st]), a = document.activeElement, busy = a && /TEXTAREA|INPUT/.test(a.tagName) && a.type !== 'checkbox'; if (!force && s === shape) return;
    if (busy && !force) return later(); /* w trakcie pisania nie przebudowujemy pola */
    shape = s; var m = document.querySelector('main'), y = m ? m.scrollTop : 0;
    var body = el('main', { class: 'set' }, TABS[tab][1]().filter(Boolean));
    app.replaceChildren(el('header', {}, el('img', { class: 'logo', src: 'icon.png', alt: '' }), el('div', { class: 'ttl' }, el('h1', { text: I.APP_NAMES[lang] }), el('small', { text: T('przesuwanie palcem, podpowiedzi i dyktowanie') }))),
      el('nav', { class: 'tabs', role: 'tablist' }, Object.keys(TABS).map(function (k) { return el('button', { type: 'button', role: 'tab', 'aria-selected': k === tab ? 'true' : 'false', text: TABS[k][0](), on: { click: function () { tab = k; all = false; render(true); document.querySelector('main').scrollTop = 0; } } }); })), body);
    body.scrollTop = y; var t = document.querySelector('nav [aria-selected=true]'); if (t) t.scrollIntoView({ block: 'nearest', inline: 'nearest' });
  }
  var lt; function later() { shape = ''; clearTimeout(lt); lt = setTimeout(render, 1500); }

  /* pierwsze uruchomienie: animowana ikona i język */
  function intro() {
    if (ls('keys-intro')) return; var o = el('div', { class: 'intro' });
    (function fill() { var s = el('select', { class: 's', 'aria-label': 'Language', on: { change: function () { sel.value = s.value; sel.dispatchEvent(new Event('change')); fill(); } } }, Object.keys(I.NAMES).map(function (c) { return el('option', { value: c, text: I.NAMES[c], selected: c === lang }); }));
      o.replaceChildren(el('img', { src: 'anim.webp', alt: '' }), el('h2', { text: I.APP_NAMES[lang] }), el('p', { class: 'muted', text: T('przesuwanie palcem, podpowiedzi i dyktowanie') }), s, btn(T('Dalej'), function () { ls('keys-intro', '1'); o.remove(); }, 'pri')); })();
    document.body.append(o);
  }
  window.PakerKeys = {
    state: function (s) { st = s; render(); },
    tab: function (t) { if (TABS[t]) { tab = t; render(true); } },
    back: function () { if (modal) { close(); return true; } var g = document.getElementById('paker-set'); if (g) { document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })); return true; } if (tab !== 'start') { tab = 'start'; render(true); return true; } return false; }
  };
  setLang(); if (PH) { st = JSON.parse(PH.state()); render(); intro(); theme(); }
})();
