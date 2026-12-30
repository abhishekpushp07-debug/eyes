#!/usr/bin/env bash
set -euo pipefail
: "${LIB:?Set LIB to the existing Kotlin and JUnit jars}"
: "${D53:?Set D53 to the D53 checkout}"
: "${D55:?Set D55 to the D55 checkout}"
checks=$(cd "$(dirname "$0")" && pwd)
p=$(cd "$checks/../.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
sed '/^@/d; /^import kotlinx.serialization/d; /^import studio.script.model.AssetIdSerializer/d' \
  "$p/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt" > "$out/SpokenMarks.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
for revision in D53 D55; do
  peer="${!revision}/proposals/book2/D"
  pins="$checks/d51.sha256"
  tests=(studio.media.SpokenLinePlayerTest studio.apps.calls.CachedVisitTest)
  if [[ $revision == D55 ]]; then
    pins="$checks/d55.sha256"
    tests+=(studio.apps.calls.RetainedVisitTest)
  fi
  printf '%s using %s\n' "$revision" "${pins##*/}"
  (cd "$peer" && sha256sum --quiet -c "$pins")
  sources=()
  while read -r digest file; do sources+=("$peer/$file"); done < "$pins"
  java -Xmx450m -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -classpath "$cp" -d "$out/$revision" "$p/P37.02/checks/AssetId.kt" "$out/SpokenMarks.kt" \
    "${sources[@]}" "$p/P38.13/src" "$checks"
  java -cp "$out/$revision:$cp" org.junit.runner.JUnitCore "${tests[@]}"
done
