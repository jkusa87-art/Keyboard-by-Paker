#!/bin/bash
# Przygotowanie modelu mowy na emulatorze i test klawiatury
A=android/app/build/outputs/apk/debug/app-debug.apk; D=/sdcard/Android/data/io.github.jkusa87art.keyboard/files
adb shell settings put global hide_error_dialogs 1 # okienko „Pixel Launcher nie odpowiada” zasłaniało program
adb shell wm size; adb shell cat /proc/meminfo | head -1; adb install -r $A; M=
adb shell mkdir -p $D/mowa && for f in mowa/*; do adb push $f $D/mowa/ > /dev/null || M=nie; done; adb push test.pcm $D/test.pcm; adb shell "touch $D/mowa/gotowe; ls -la $D/mowa; chmod -R 777 $D"
node tests/android.test.js $A $( [ -z "$M" ] && echo mowa ) || exit 1
bash tests/silnik.sh io.github.jkusa87art.keyboard io.github.jkusa87art.keyboard.MainActivity
