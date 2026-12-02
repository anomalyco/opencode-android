#!/usr/bin/env bash
# sign-apk.sh <unsigned.apk> <signed.apk>: signs the APK that goes on the
# GitHub release with the sideload key and checks the signature. Play App
# Signing holds the key Play installs carry, so this is a key of our own: an
# install from GitHub and one from Play can't update each other.
#
# Environment: ANDROID_SIDELOAD_KEYSTORE_BASE64 (a PKCS12 keystore holding one
# key), ANDROID_SIDELOAD_KEYSTORE_PASSWORD (store and key), ANDROID_HOME.
. "$(dirname "$0")/lib.sh"

[ $# -eq 2 ] || die "Usage: sign-apk.sh <unsigned.apk> <signed.apk>"
: "${ANDROID_SIDELOAD_KEYSTORE_BASE64:?}" "${ANDROID_SIDELOAD_KEYSTORE_PASSWORD:?}" "${ANDROID_HOME:?}"
apksigner=$(find "$ANDROID_HOME/build-tools" -maxdepth 2 -name apksigner | sort -V | tail -1)
[ -n "$apksigner" ] || die "No apksigner under $ANDROID_HOME/build-tools."

keystore=$(umask 077 && mktemp)
trap 'rm -f "$keystore"' EXIT
base64 -d <<< "$ANDROID_SIDELOAD_KEYSTORE_BASE64" > "$keystore"
unset ANDROID_SIDELOAD_KEYSTORE_BASE64

"$apksigner" sign --ks "$keystore" --ks-type PKCS12 \
  --ks-pass env:ANDROID_SIDELOAD_KEYSTORE_PASSWORD --key-pass env:ANDROID_SIDELOAD_KEYSTORE_PASSWORD \
  --out "$2" "$1"
"$apksigner" verify "$2" || die "The signed APK doesn't verify."
echo "Signed $2 with the sideload key."
