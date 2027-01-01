#!/bin/sh
# 打出可旁加载的 release APK。权重从 models/ 打进 assets。
# COACH_API_KEY 与 COACH_BASE_URL 同时留空时安装包没有在线推理；需要在线推理时两者都必填。
set -eu
root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
. "$root/scripts/release-env.sh"
check_coach_keys
version=$(release_version)

"$root/scripts/fetch-on-device-models.sh"

store="$root/dist/release.keystore"
mkdir -p "$root/dist"
rm -f "$store"
if [ -z "${ANDROID_KEYSTORE_BASE64:-}" ]; then
  echo "ANDROID_KEYSTORE_BASE64 is required" >&2
  exit 1
fi
: "${ANDROID_KEYSTORE_PASSWORD:?ANDROID_KEYSTORE_PASSWORD is required}"
: "${ANDROID_KEY_ALIAS:?ANDROID_KEY_ALIAS is required}"
if [ -z "${ANDROID_KEY_PASSWORD:-}" ]; then
  ANDROID_KEY_PASSWORD=$ANDROID_KEYSTORE_PASSWORD
fi
tmp="$store.b64"
printf '%s' "$ANDROID_KEYSTORE_BASE64" > "$tmp"
# Secret 里常见折行。不先去掉空白，base64 会报 invalid input，APK 不会生成。
tr -d '[:space:]' < "$tmp" > "$tmp.clean"
rm -f "$tmp"
if base64 -d < "$tmp.clean" > "$store" 2>/dev/null; then
  :
elif base64 -D < "$tmp.clean" > "$store" 2>/dev/null; then
  :
else
  rm -f "$tmp.clean" "$store"
  echo "ANDROID_KEYSTORE_BASE64 is not valid base64 of the keystore file" >&2
  exit 1
fi
rm -f "$tmp.clean"
if ! keytool -list -keystore "$store" -storepass "$ANDROID_KEYSTORE_PASSWORD" -alias "$ANDROID_KEY_ALIAS" >/dev/null 2>&1; then
  rm -f "$store"
  echo "keystore does not open with ANDROID_KEYSTORE_PASSWORD and ANDROID_KEY_ALIAS" >&2
  exit 1
fi

export ANDROID_KEYSTORE_FILE="$store"
export ANDROID_KEY_ALIAS ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD
export COACH_API_KEY="${COACH_API_KEY:-}"
export COACH_BASE_URL="${COACH_BASE_URL:-}"
export RELEASE_VERSION="$version"
export RELEASE_CODE="${RELEASE_CODE:-1}"

cd "$root"
./gradlew :androidApp:assembleRelease --stacktrace

apk=""
for candidate in androidApp/build/outputs/apk/release/*.apk; do
  case "$candidate" in
    *unsigned*) continue ;;
  esac
  if [ -f "$candidate" ]; then
    apk=$candidate
    break
  fi
done
if [ -z "$apk" ]; then
  echo "signed release apk not found" >&2
  exit 1
fi
for name in gemma3-1b-it-int4.litertlm mobile-actions_q8_ekv1024.litertlm; do
  if ! unzip -l "$apk" | grep -q "$name"; then
    echo "apk is missing $name" >&2
    exit 1
  fi
done

out="$root/dist/edgeclab-${version}-android.apk"
cp "$apk" "$out"
echo "android release: $out"
