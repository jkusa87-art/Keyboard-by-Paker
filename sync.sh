#!/bin/sh
# Kopiuje okno ustawień do aplikacji na Androida
cd "$(dirname "$0")"; d=android/app/src/main/assets/ui; mkdir -p "$d"; cp shared/* "$d/"
