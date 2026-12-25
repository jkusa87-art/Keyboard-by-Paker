#!/bin/sh
# Szybkie sprawdzenie typów bez Android SDK: tests/typy.sh android.jar folder-z-atrapami-bibliotek
cd "$(dirname "$0")/.."; O=/tmp/typy; rm -rf $O; mkdir -p $O
{ echo 'package io.github.jkusa87art.keyboard'; echo 'object BuildConfig { const val DEBUG = true }'; echo 'object R { object drawable {'; ls android/app/src/main/res/drawable | sed 's/\.xml//;s/.*/const val & = 1/'; echo '} }'; } > "$2/r.kt"
L=$(dirname "$(readlink -f "$(command -v gradle)")")/../lib
java -cp "$L/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler android/app/src/main/java "$2" -no-stdlib -no-reflect -no-jdk -cp "$(ls $L/kotlin-stdlib-2*.jar | head -1):$1" -d $O 2>&1 | grep -E "error" 
