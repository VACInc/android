#!/usr/bin/env bash
# VAC HA release build: full flavor (UnifiedPush through VAC ntfy, no working FCM), phone + Wear OS,
# signed with the one fixed VAC HA key from 1Password. Fails on any identity, certificate or icon drift.
#   vac/build-release.sh OUTDIR
set -euo pipefail
cd "$(dirname "$0")/.."
out=${1:?usage: build-release.sh OUTDIR}
want_id=us.vacinc.ha
want_name="Home Assistant"
vac/check-identity.sh

# Firebase config is required by the build; FCM is unused, so the mock config with our package id is enough.
for m in app wear automotive; do
    sed "s/io\.homeassistant\.companion\.android/$want_id/g" .github/mock-google-services.json > "$m/google-services.json"
done

keydir=$(mktemp -d /dev/shm/vacha-key.XXXX); trap 'rm -rf "$keydir"' EXIT; chmod 700 "$keydir"
# shellcheck source=/dev/null
source /home/vac/tars/scripts/lib/op-connect-resolver.sh && op_connect_resolver_env
op_connect_read "op://TARS Write/VAC HA signing key/keystore_p12_base64" | base64 -d > "$keydir/k.p12"
printf -v KEYSTORE_PASSWORD %s "$(op_connect_read "op://TARS Write/VAC HA signing key/password")"
printf -v KEYSTORE_ALIAS_PASSWORD %s "$KEYSTORE_PASSWORD"
want_cert=$(op_connect_read "op://TARS Write/VAC HA signing key/cert_sha256")
[[ ${#want_cert} -eq 64 ]] || { echo "no fixed VAC HA certificate fingerprint in 1Password" >&2; exit 1; }
export KEYSTORE_PATH="$keydir/k.p12" KEYSTORE_PASSWORD KEYSTORE_ALIAS=vacha KEYSTORE_ALIAS_PASSWORD

export ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk}
# Monotonic install version (phone = N, watch = N + 1), so every build updates in place.
export VERSION_CODE=${VERSION_CODE:-$(( $(date -u +%y%m%d%H) * 10 ))}
./gradlew --no-daemon -q :app:assembleFullRelease :wear:assembleRelease -PnoStrictMode

bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -n 1)
check() { # apk label
    local apk=$1 cert badging
    [[ -f "$apk" ]] || { echo "no APK at $apk" >&2; exit 1; }
    cert=$("$bt/apksigner" verify --print-certs "$apk" | grep -m1 'certificate SHA-256 digest' | awk '{print $NF}')
    [[ "$cert" == "$want_cert" ]] || { echo "$apk signed with $cert, not the VAC HA key" >&2; exit 1; }
    badging=$("$bt/aapt2" dump badging "$apk")
    grep -q "package: name='$want_id'" <<<"$badging" || { echo "$apk applicationId drifted" >&2; exit 1; }
    grep -q "application-label:'$want_name'" <<<"$badging" || { echo "$apk app label drifted" >&2; exit 1; }
    grep -q "application-icon-" <<<"$badging" || { echo "$apk has no launcher icon" >&2; exit 1; }
    sed -n "s/.*versionName='\([^']*\)'.*/\1/p" <<<"$badging" | head -n 1
}
phone=$(ls app/build/outputs/apk/full/release/*.apk | head -n 1)
watch=$(ls wear/build/outputs/apk/release/*.apk | head -n 1)
ver=$(check "$phone"); check "$watch" >/dev/null
mkdir -p "$out"
cp "$phone" "$out/vacha-$ver.apk"
cp "$watch" "$out/vachawear-$ver.apk"
echo "built $out/vacha-$ver.apk and vachawear-$ver.apk ($want_id, cert $want_cert)"
