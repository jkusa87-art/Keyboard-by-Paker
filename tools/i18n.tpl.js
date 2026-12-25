/* Tłumaczenia interfejsu (plik generowany: tools/gen-i18n.py z i18n/*.txt). Kluczem jest tekst polski.
   Język: wybrany ręcznie, inaczej systemowy, a gdy go nie ma na liście – angielski. */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.PakerI18n = factory();
})(typeof self !== 'undefined' ? self : this, function () {
  const NAMES = %s;
  const APP_NAMES = %s;
  const CODES = %s;
  const D = %s;
  function pick(saved, system) {
    if (NAMES[saved]) return saved;
    for (const tag of [].concat(system || [])) {
      const c = String(tag).toLowerCase().split(/[-_]/)[0];
      if (NAMES[c]) return c;
    }
    return 'en';
  }
  function translator(lang) {
    const i = CODES.indexOf(lang);
    return function (key, vars) {
      let s = i < 0 || !D[key] ? (lang === 'pl' ? key : (D[key] ? D[key][0] : key)) : D[key][i];
      if (vars) s = s.replace(/\{(\w+)\}/g, (m, k) => (k in vars ? vars[k] : m));
      return s;
    };
  }
  return { NAMES, CODES, D, APP_NAMES, pick, translator };
});
