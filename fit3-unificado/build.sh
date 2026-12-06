#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 5 ]]; then
    echo "Uso: $0 MAPS.apk FLASH.apk APPS.apk assinatura.p12 saída.apk" >&2
    exit 2
fi

: "${ANDROID_JAR:?Informe o android.jar do SDK}"
: "${BUILD_TOOLS:?Informe a pasta Android SDK Build Tools}"
: "${APKTOOL_JAR:?Informe o .jar do Apktool}"
: "${FIT3_KEYSTORE_PASSWORD:?Informe a senha do arquivo de assinatura}"
export FIT3_KEYSTORE_PASSWORD

project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
mkdir "$work/classes" "$work/dex"
mapfile -d '' sources < <(find "$project/src" "$project/stubs" -name '*.java' -print0)
if [[ -n "${ECJ_JAR:-}" ]]; then
    compiler=(java -jar "$ECJ_JAR")
else
    compiler=(javac)
fi
"${compiler[@]}" -source 8 -target 8 -cp "$ANDROID_JAR" -d "$work/classes" "${sources[@]}"
rm "$work/classes/io/github/musicalista/fit3mapas/"{MainActivity,L}.class
mapfile -d '' classes < <(find "$work/classes" -name '*.class' -print0)
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$work/dex" "${classes[@]}"
"$BUILD_TOOLS/aapt2" compile --dir "$project/res" -o "$work/res.zip"
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest "$project/AndroidManifest.xml" \
    -A "$project/assets" -o "$work/resources.apk" "$work/res.zip"
java -jar "$APKTOOL_JAR" d -r -o "$work/apps" "$3"
python3 "$project/localization/translate-apps.py" "$project/localization/apps-en.json" \
    "$work/apps/smali/org/fit3/manager/MainActivity.smali"
java -jar "$APKTOOL_JAR" b -o "$work/apps-en.apk" "$work/apps"
python3 - "$work" "$1" "$2" "$work/apps-en.apk" <<'PY'
from pathlib import Path
from sys import argv
from zipfile import ZIP_DEFLATED, ZipFile

work = Path(argv[1])
with ZipFile(work / "resources.apk", "a", compression=ZIP_DEFLATED) as output:
    output.write(work / "dex/classes.dex", "classes.dex")
    for index, apk in enumerate(argv[2:], start=2):
        with ZipFile(apk) as module:
            output.writestr(f"classes{index}.dex", module.read("classes.dex"))
            for name in module.namelist():
                if name.startswith("assets/") and not name.endswith("/"):
                    output.writestr(name, module.read(name))
PY
"$BUILD_TOOLS/zipalign" -f 4 "$work/resources.apk" "$work/aligned.apk"
"$BUILD_TOOLS/apksigner" sign --ks "$4" --ks-pass env:FIT3_KEYSTORE_PASSWORD \
    --out "$5" "$work/aligned.apk"
"$BUILD_TOOLS/apksigner" verify "$5"
rm -f -- "$5.idsig"
