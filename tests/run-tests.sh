#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
if command -v javac >/dev/null; then
  javac -source 17 -target 17 -d "$tmp" app/src/main/java/com/example/wallpaperapp/RegionGeometry.java tests/GeometryTest.java
else
  java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -d "$tmp" app/src/main/java/com/example/wallpaperapp/RegionGeometry.java tests/GeometryTest.java
fi
java -cp "$tmp" GeometryTest
sha256sum -c tests/original-assets.sha256
python3 - <<'PY'
from pathlib import Path
import json,xml.etree.ElementTree as ET
for p in Path('app/src/main').rglob('*.xml'): ET.parse(p)
manifest=ET.parse('app/src/main/AndroidManifest.xml').getroot()
ns='{http://schemas.android.com/apk/res/android}'
app=manifest.find('application')
assert app.get(ns+'icon')=='@mipmap/ic_launcher'
assert app.get(ns+'roundIcon')=='@mipmap/ic_launcher_round'
assert app.find('service').get(ns+'permission')=='android.permission.BIND_WALLPAPER'
assert ET.parse('app/src/main/res/values/strings.xml').find("string[@name='app_name']").text=='GLASSIFY'
assert 'applicationId = "com.example.wallpaperapp"' in Path('app/build.gradle.kts').read_text()
assert len(json.loads(Path('app/src/main/assets/phones.json').read_text()))>0
assert not Path('build.gradle').exists() and not Path('settings.gradle').exists() and not Path('app/build.gradle').exists()
print('PASS manifest, resources, package identity, phone database and clean Gradle layout')
PY
