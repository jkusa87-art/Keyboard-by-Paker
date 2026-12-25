#!/bin/sh
# Kompiluje rdzeń klawiatury i podany plik Kotlin, potem go uruchamia: tests/kt.sh plik.kt [argumenty]
cd "$(dirname "$0")/.."; F="$1"; shift
O=/tmp/kt-$(basename "$F" .kt); rm -rf "$O"; mkdir -p "$O"
SRC="android/app/src/main/java/io/github/jkusa87art/keyboard/core $F $EXTRA"
if command -v kotlinc >/dev/null; then L=$(dirname "$(readlink -f "$(command -v kotlinc)")")/../lib; kotlinc $SRC -d "$O" 2>&1 | grep -E "error" ; STD="$L/kotlin-stdlib.jar"; else
  L=$(dirname "$(readlink -f "$(command -v gradle)")")/../lib; STD=$(ls $L/kotlin-stdlib-2*.jar | head -1)
  java -cp "$L/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler $SRC -no-stdlib -no-reflect -cp "$STD" -d "$O" 2>&1 | grep -E "error"
fi
M=$(basename "$F" .kt)Kt; exec java -Xmx3g -cp "$O:$STD" "$M" "$@"
