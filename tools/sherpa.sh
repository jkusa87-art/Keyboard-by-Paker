#!/bin/sh
# Biblioteka rozpoznawania mowy sherpa-onnx (Apache 2.0) do android/app/libs, z kontrolą sumy
set -e; cd "$(dirname "$0")/.."; V=1.13.8; S="${SHERPA_SHA:-}"; mkdir -p android/app/libs; F=android/app/libs/sherpa-onnx.aar
[ -s "$F" ] || curl -fsSL -o "$F" "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$V/sherpa-onnx-$V.aar"
G=$(sha256sum "$F" | cut -d' ' -f1); echo "sherpa-onnx $V $G"; W=$(cat tools/sherpa.sha256 2>/dev/null || true); [ -z "$W" ] || [ "$W" = "$G" ] || { echo "zła suma"; rm -f "$F"; exit 1; }
