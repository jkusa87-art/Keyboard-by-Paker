#!/bin/sh
# Te same przykłady co w teście wspólnego filtra, ocenione przez oszustwa.js i przez Scam.kt
cd "$(dirname "$0")/.."; D=${1:-../jkusa87-art.github.io/wspolne/ochrona}
node -e "
const fs=require('fs'),p=require('path').resolve('$D'),S=require(p+'/oszustwa.js'),A=require(p+'/adresy.js');const src=fs.readFileSync(p+'/oszustwa.test.cjs','utf8');const T=new Function(src.slice(src.indexOf('const BAD'),src.indexOf('let bad'))+';return [...BAD.map(x=>x[1]),...GOOD]')();
const tr=h=>{const a=A.address('https://'+h);return !!(a&&a.official)};console.log(T.map(t=>((S.check(t,{trusted:tr})||{}).kind||'-')+'\t'+t.replace(/\n/g,'\\\\n')).join('\n'))" > /tmp/ochrona.txt
tests/kt.sh tests/Ochrona.kt android/app/src/main/assets/ochrona.tsv /tmp/ochrona.txt
