/* Wspólny filtr oszustw (jkusa87-art.github.io/wspolne/ochrona) → android/app/src/main/assets/ochrona.tsv: node tools/gen-ochrona.mjs <folder ochrona> */
import fs from 'fs'; import path from 'path'; import { createRequire } from 'module';
const dir = process.argv[2] || '../jkusa87-art.github.io/wspolne/ochrona', src = fs.readFileSync(path.join(dir, 'oszustwa.js'), 'utf8');
const N = 'PARCEL FEE HOLD ACCOUNT BLOCK VERIFY PRIZE JOB INVEST GAIN DAILY CODE ASKC BLIK LEND MONEY URGENT NEWNUM RELATIVE WRITE POLICE SAFE RAPP INSTALL WHYAPP RECEIVE CARD SHOPPAY TAX BILL SEED EXTORT PAYBTC SHAME VOTE N_ACC N_CODE'.split(' ');
const mod = { exports: {} }; const patched = src.replace('return { check, say,', `return { _rx: { ${N.join(', ')} }, check, say,`); if (patched === src) throw new Error('zmienił się oszustwa.js');
new Function('module', 'exports', patched)(mod, mod.exports); const S = mod.exports;
const no = src.match(/&& !(\/nigdy nie.+?\/u)\.test\(t\)/)[1].slice(1, -2);
const req = createRequire(import.meta.url); const A = req(path.resolve(dir, 'adresy.js'));
const out = N.map((n) => ['r', n, S._rx[n].source]); out.push(['r', 'NOSHARE', no]); for (const b of A.BRANDS) out.push(['b', b.w, b.name, b.ok.join(' '), b.common ? 1 : 0]);
for (const r of out) if (r.some((x) => /[\t\n]/.test(String(x)))) throw new Error('tabulator ' + r[1]);
fs.mkdirSync('android/app/src/main/assets', { recursive: true }); fs.writeFileSync('android/app/src/main/assets/ochrona.tsv', out.map((r) => r.join('\t')).join('\n') + '\n');
fs.writeFileSync('i18n/ochrona.json', JSON.stringify(Object.fromEntries([...S.KINDS.filter((k) => !['miracle', 'closing'].includes(k)), 'notice', 'link'].map((k) => [k, S.CODES.map((l) => S.say(l, k))])), null, 0));
console.log('ochrona.tsv:', out.length, 'wierszy');
