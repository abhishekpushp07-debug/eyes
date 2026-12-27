#!/usr/bin/env bash
# Isolated QA only. No export. Keep both signed files, the key and Gradle state on the ephemeral runner.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]
[[ $(git rev-parse HEAD) == "$GITHUB_SHA" && -z $(git status --porcelain) ]]
work=$(mktemp -d "$RUNNER_TEMP/eyes-qa.XXXXXXXX")
mkdir "$work/media"
extra=app/src/release/assets/titles/mini/s1/e01.pack
[[ ! -e app/src/release/assets ]]
trap 'rm -f "$extra"; rm -rf "$work"' EXIT
export STUDIO_KEY_ALIAS=qa STUDIO_KEYSTORE="$work/qa.p12"
STUDIO_KEYSTORE_PASSWORD=$(openssl rand -hex 24)
export STUDIO_KEYSTORE_PASSWORD STUDIO_KEY_PASSWORD="$STUDIO_KEYSTORE_PASSWORD"
keytool -genkeypair -keyalg RSA -keysize 3072 -validity 2 -dname CN=QA -alias qa \
  -keystore "$STUDIO_KEYSTORE" -storepass:env STUDIO_KEYSTORE_PASSWORD >"$work/key" 2>&1
keytool -exportcert -alias qa -keystore "$STUDIO_KEYSTORE" -storepass:env STUDIO_KEYSTORE_PASSWORD \
  -file "$work/qa.der" >>"$work/key" 2>&1
cert=$(sha256sum "$work/qa.der" | cut -d" " -f1)
args=(--no-configuration-cache --no-build-cache --max-workers=2 --console=plain --continue
  -Porg.gradle.java.installations.fromEnv=JAVA_HOME_17_X64,JAVA_HOME_21_X64
  "-Pstudio.internalReviewMedia=$work/media" -Pstudio.applicationId=studio.eyes.review
  -Pstudio.titles=demo-two :app:checkReleaseContentsRelease :app:checkBundleContentsRelease)
for stage in clean injected restored; do
  if [[ $stage == injected ]]; then
    mkdir -p "$(dirname "$extra")"
    cp build/releaseTitles/demo-two/s1/e01.pack "$extra"
  elif [[ $stage == restored ]]; then
    rm "$extra"
  fi
  log="$work/$stage"
  status=0
  ./gradlew "${args[@]}" >"$log" 2>&1 || status=$?
  echo "$stage exit=$status"
  sed -nE '/^> Task :[a-zA-Z0-9_:-]+ FAILED$/p' "$log"
  if [[ $stage == injected ]]; then
    [[ $status != 0 && $(grep -c 'Release contains unrequested fixture' "$log") == 2 ]]
    [[ $(grep -cE "^> Task .* FAILED$" "$log") == 2 ]]
    for task in checkReleaseContentsRelease checkBundleContentsRelease; do
      grep -Fxq "> Task :app:$task FAILED" "$log"
    done
  else
    [[ $status == 0 ]]
    grep -Fxq 'Release APKs inspected=1, bundle inspected=false' "$log"
    grep -Fxq 'Release APKs inspected=0, bundle inspected=true' "$log"
  fi
  apk=(app/build/outputs/apk/release/*.apk)
  [[ ${#apk[@]} == 1 ]]
  aab=app/build/outputs/bundle/release/app-release.aab
  "$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --print-certs "${apk[0]}" >"$work/apk" 2>&1
  grep -Fixq "Signer #1 certificate SHA-256 digest: $cert" "$work/apk"
  jarsigner -verify -strict -keystore "$STUDIO_KEYSTORE" -storepass:env STUDIO_KEYSTORE_PASSWORD \
    "$aab" qa >"$work/bundle" 2>&1
  python3 -BI - "$work" "$stage" "${apk[0]}" "$aab" 2>"$work/inspection" <<'PY'
import hashlib, json, sys
from pathlib import Path
from zipfile import ZipFile
work, stage, apk, aab = sys.argv[1:]
for kind, file, prefix in (("apk", apk, ""), ("bundle", aab, "base/")):
    with ZipFile(file) as archive:
        payload = {n.removeprefix(prefix): hashlib.sha256(archive.read(n)).hexdigest()
                   for n in archive.namelist() if n.startswith(prefix + "assets/titles/") and not n.endswith("/")}
        assert "assets/titles/demo-two/s1/e01.pack" in payload
        baseline = Path(work, kind + ".json")
        if stage == "clean":
            baseline.write_text(json.dumps(payload))
        if stage == "injected":
            assert payload.pop("assets/titles/mini/s1/e01.pack") == payload["assets/titles/demo-two/s1/e01.pack"]
        assert payload == json.loads(baseline.read_text())
        fonts = sum(n.lower().endswith((".ttf", ".ttc", ".otf", ".woff", ".woff2")) for n in archive.namelist())
        print(f"{stage} {kind} signed=1 bytes={Path(file).stat().st_size} font_entries={fonts}")
PY
done
