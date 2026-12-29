#!/usr/bin/env bash
# Makes one cloud computer ready to build the Android app: Java 17, the Android SDK, and proof that the sites it needs answer.
# Safe to run again. It also serves as the setup script of a cloud environment, where there is no repository yet.
# The last line is the answer: "machine: READY" or "machine: BLOCKED <sites>" or "machine: FAILED <why>".
set -u
SDK=${STUDIO_SDK:-/opt/android-sdk}
answers() { curl -sS -L -o /dev/null --max-time 40 "$1" 2>/dev/null; }      # any answer counts, even "not found"; a closed door does not

if ! ls -d /usr/lib/jvm/*17* >/dev/null 2>&1; then
  (apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq openjdk-17-jdk-headless unzip) >/tmp/machine-java.log 2>&1 \
    || echo "machine: note: Java 17 could not be installed; see /tmp/machine-java.log"
fi

blocked=""
for u in https://dl.google.com/android/repository/repository2-3.xml https://repo.maven.apache.org/maven2/ \
         https://plugins.gradle.org/m2/ https://services.gradle.org/versions/current; do
  answers "$u" || answers "$u" || blocked="$blocked $(echo "$u" | cut -d/ -f3)"
done
if [ -n "$blocked" ]; then
  echo "machine: the seven pure modules build all the same: tools/book3/g.sh leaves Android out until this computer has the SDK"
  echo "machine: BLOCKED$blocked"; exit 0
fi

if [ ! -x $SDK/cmdline-tools/latest/bin/sdkmanager ]; then
  mkdir -p $SDK/cmdline-tools
  for v in 14742923 13114758 11076708; do        # the newest known first; the current name is on developer.android.com/studio
    curl -fsSL --max-time 200 -o /tmp/tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-${v}_latest.zip" \
      && rm -rf /tmp/cmdline-tools && unzip -q /tmp/tools.zip -d /tmp && rm -rf $SDK/cmdline-tools/latest && mv /tmp/cmdline-tools $SDK/cmdline-tools/latest && break
  done
fi
if [ ! -x $SDK/cmdline-tools/latest/bin/sdkmanager ]; then
  echo "machine: FAILED no Android command line tools. Find the current file name for Linux on developer.android.com/studio and put its number into this script"; exit 0
fi

api=$(grep -rhoE "compileSdk[A-Za-z]* *=? *\"?[0-9]{2}" --include=*.kts --include=*.toml --include=*.kt . 2>/dev/null | grep -oE "[0-9]{2}$" | sort -n | tail -1)
api=${api:-37}
minor=$(grep -hoE '^compileSdkMinor *= *"[0-9]+' gradle/libs.versions.toml 2>/dev/null | grep -oE "[0-9]+$")   # since 37 a platform is named with it
yes 2>/dev/null | $SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK --licenses >/dev/null 2>&1
$SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK "platform-tools" "platforms;android-$api.${minor:-2}" "build-tools;$api.0.0" >/tmp/machine-sdk.log 2>&1 \
  || echo "machine: note: the build itself will fetch what is missing for Android $api"

if [ -f settings.gradle.kts ] && ! grep -qs "^sdk.dir=" local.properties; then
  echo "sdk.dir=$SDK" >> local.properties
  git check-ignore -q local.properties || echo "local.properties" >> "$(git rev-parse --git-path info/exclude)"
fi
grep -qs ANDROID_HOME /etc/profile.d/android.sh || echo "export ANDROID_HOME=$SDK" > /etc/profile.d/android.sh 2>/dev/null
echo "machine: READY"
exit 0
