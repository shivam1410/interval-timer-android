#!/usr/bin/env bash
# Signs an APK that GitHub built, on this computer. The key never leaves it.
# Usage: sign-apk.sh ~/Downloads/interval-timer-v1.2.3.apk.unsigned
# The key: ~/.android/debug.keystore, or KEYSTORE=/path/to/file. Needs only Java 17+.
# Keep your own copy of this script and read it before replacing it: it handles your key.
set -euo pipefail

IN=${1:?usage: sign-apk.sh <file.apk.unsigned>}
KEYSTORE=${KEYSTORE:-$HOME/.android/debug.keystore}
OUT=${IN%.unsigned}
# The certificate installed copies were signed with (public). Any other key and the phone refuses the update.
CERT=f05f094dde83c7d83f3a7798add827ba114203b2bbcdc0f0c092ec81781a47be
JAR=$HOME/.apk-signing/apksigner.jar
JAR_SHA=00ef9948f843fe395d2440ae3ef41405b8040a6d5d46493bd1902ac0ee6deae7

die() { echo "Error: $*" >&2; exit 1; }
sha() { shasum -a 256 "$1" | cut -d' ' -f1; }

[ -f "$IN" ] || die "no such file: $IN"
[ "$OUT" != "$IN" ] || die "expected a file ending in .apk.unsigned"
[ ! -e "$OUT" ] || die "$OUT already exists"
[ -f "$KEYSTORE" ] || die "no key at $KEYSTORE"
java -version >/dev/null 2>&1 || die "Java is missing: install Java 17 or newer from https://adoptium.net"

if [ ! -f "$JAR" ]; then
  echo "Getting Google's signing tool (once)..."
  mkdir -p "$(dirname "$JAR")"
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  curl -fsSL -o "$TMP/tools.zip" https://dl.google.com/android/repository/build-tools_r35_macosx.zip
  unzip -qp "$TMP/tools.zip" '*/lib/apksigner.jar' > "$TMP/apksigner.jar"
  mv "$TMP/apksigner.jar" "$JAR"
fi
[ "$(sha "$JAR")" = "$JAR_SHA" ] || die "$JAR is not the expected file; delete it and try again"

SIGNED=$OUT.partial
java -jar "$JAR" sign --ks "$KEYSTORE" --ks-pass pass:android --v4-signing-enabled false --out "$SIGNED" "$IN"
CERTS=$(java -jar "$JAR" verify --print-certs "$SIGNED")
if [[ $CERTS != *"certificate SHA-256 digest: $CERT"* ]]; then
  rm -f "$SIGNED"
  die "that key is not the one the app was signed with; nothing was signed"
fi
mv "$SIGNED" "$OUT"
echo "Signed: $OUT"
