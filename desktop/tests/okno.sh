#!/bin/bash
# Próba okna i pisania bez Windows: desktop/tests/okno.sh cs.sh stubw.cs folder-na-zrzuty
cd "$(dirname "$0")/../.."; T=/tmp/kbt; mkdir -p $T/dane/dict; cp android/app/src/main/assets/dict/{pl,en}.bin $T/dane/dict/; cp android/app/src/main/assets/{teksty.json,ochrona.tsv} $T/dane/
EXTRA="-target:exe -main:P" $1 $T/kb.exe desktop/src/*.cs desktop/src/Core/*.cs desktop/tests/Okno.cs $2 2>&1 | grep error; rm -rf $T/dom; PAKER_KLAWIATURA=$T/dom timeout 200 xvfb-run -a -s "-screen 0 1366x768x24" mono --debug $T/kb.exe $3 2>&1 | grep -v Gtk; cat $T/dom/dziennik.txt 2>/dev/null
