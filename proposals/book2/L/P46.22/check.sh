#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to the absolute path of existing Kotlin and JUnit jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx224m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData -Djava.io.tmpdir="$out")
compile() {
  java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P46.04/fixtures P46.{02,04,05,06,11,18,20}/services/core/src/main P46.{13,14}/platform/src/main \
  P46.22/build-logic -d "$out/core.jar"
cp="$out/core.jar:$cp"
compile P46.{08,15}/services/net/src/main P46.03/ui/hub/src/main -d "$out/adapters.jar"
cp="$out/adapters.jar:$cp"
compile P46.22/services/core/src/test -d "$out/tests.jar"
java "${vm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.services.core.PrivacyGateTest
scan() {
  java "${vm[@]}" -cp "$cp" CheckNoIdentifiersTask "$@"
}
scan P46.04/fixtures P46.*/services/*/src P46.*/platform/src P46.*/ui/*/src
for api in 'Settings.Secure.getString(resolver, Settings.Secure.ANDROID_ID)' \
  'AdvertisingIdClient.getAdvertisingIdInfo(context)' 'AccountManager.get(context).accounts' \
  'Build.SERIAL' 'phone.get\u0049mei()'; do
  printf 'val value = %s\n' "$api" > "$out/Scratch.kt"
  if scan "$out/Scratch.kt" > "$out/failure" 2>&1; then exit 1; fi
  grep -Fq 'Scratch.kt:1 contains a restricted identifier API' "$out/failure"
done
echo 'Five scratch identifier sources rejected'
