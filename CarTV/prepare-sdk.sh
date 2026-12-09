#!/usr/bin/env bash
# Baixa o SDK de projeção do Android Auto (usado pelo CarStream) e corrige o ids.xml, que o aapt2 atual rejeita.
set -euo pipefail
cd "$(dirname "$0")/app"
mkdir -p libs build/sdk-tmp
rm -rf build/sdk-tmp/*
curl -fsSL -o build/sdk-tmp/sdk.aar "https://jitpack.io/com/github/martoreto/aauto-sdk/v4.5/aauto-sdk-v4.5.aar"
unzip -q build/sdk-tmp/sdk.aar -d build/sdk-tmp/x
python3 - <<'PY'
import re, pathlib
p = pathlib.Path("build/sdk-tmp/x/res/values/ids.xml")
if p.exists():
    t = p.read_text()
    t = re.sub(r"<item\s+([^>]*?)>.*?</item>", r"<item \1/>", t, flags=re.S)
    p.write_text(t)
PY
(cd build/sdk-tmp/x && zip -q -r ../../../libs/aauto-sdk.aar .)
ls -la libs/aauto-sdk.aar
