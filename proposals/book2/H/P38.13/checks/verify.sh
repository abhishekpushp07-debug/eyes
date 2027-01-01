#!/usr/bin/env bash
set -euo pipefail
: "${LIB:?Set LIB to the existing Kotlin and JUnit jars}"
: "${D53:?Set D53 to the D53 checkout}"
: "${D55:?Set D55 to the D55 checkout}"
checks=$(cd "$(dirname "$0")" && pwd)
p=$(cd "$checks/../.." && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
marks="$p/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt"
if (( $# == 0 )); then
  sed '/^@/d; /^import kotlinx.serialization/d; /^import studio.script.model.AssetIdSerializer/d' \
    "$marks" > "$out/SpokenMarks.kt"
  model=("$p/P37.02/checks/AssetId.kt" "$out/SpokenMarks.kt")
elif [[ $# == 1 && $1 == --full ]]; then
  : "${BASE:?Set BASE to the pinned kernel and script checkout}"
  kernel="$BASE/kernel/src/main/kotlin/studio/kernel"
  ids="$BASE/script/model/src/main/kotlin/studio/script/model/IdSerializers.kt"
  plugin="$LIB/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar"
  cp="$cp:$LIB/kotlinx-serialization-core-jvm-1.13.0.jar:$LIB/kotlinx-serialization-json-jvm-1.13.0.jar"
  sha256sum --quiet -c - <<EOF
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  $kernel/Ids.kt
7fac6f2cea8decf7ae6848251f360b58755e479e63323e0d1fbaff1eb9dc91a7  $kernel/Outcome.kt
99fea44febe540ad564fb0349f22781b38785b2964006164ba3611f74d9feb21  $kernel/Problem.kt
c3ae4de84cbc7df5240c337ac0d1f077a4ecf6812c35ccc200489aac8e0d45b4  $kernel/SourceRef.kt
6bf35b1ba0562a5ba4c04776ce2cad72fdb07a7c02160015a41e7254609b9764  $ids
a76e55c4de083beb206c234483695d55d474fbf9f44da2c260aca22b0613b218  $marks
EOF
  cat > "$out/CheckMarks.kt" <<'EOF'
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.script.model.ir.SpokenMarks

fun main() {
    val codec = SpokenMarks.serializer()
    val marks = SpokenMarks(AssetId("clip"), listOf(0, 100, 200, 300, 400))
    val wire = Json.encodeToString(codec, marks)
    check(Json.decodeFromString(codec, wire) == marks)
    val invalid = wire.replace("clip", "bad id")
    val error = runCatching { Json.decodeFromString(codec, invalid) }.exceptionOrNull()
    check(error is SerializationException && error.message == "Invalid AssetId")
    println("SpokenMarks round trip and invalid AssetId rejection passed")
}
EOF
  model=("-Xplugin=$plugin" "$kernel"/{Ids,Outcome,Problem,SourceRef}.kt "$ids" "$marks" "$out/CheckMarks.kt")
else
  echo "Usage: bash verify.sh [--full]" >&2
  exit 2
fi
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
    -classpath "$cp" -d "$out/$revision" "${model[@]}" \
    "${sources[@]}" "$p/P38.13/src" "$checks"
  if (( $# )); then
    java -cp "$out/$revision:$cp" CheckMarksKt
  fi
  java -cp "$out/$revision:$cp" org.junit.runner.JUnitCore "${tests[@]}"
  if [[ $# == 1 && $revision == D53 ]]; then
    status=0
    java -cp "$out/$revision:$cp" org.junit.runner.JUnitCore studio.apps.calls.RetainedVisitTest \
      > "$out/control" 2>&1 || status=$?
    reason='A copied selection queued the cached line expected:<1> but was:<2>'
    if [[ $status != 1 ]] || ! grep -Fxq 'Tests run: 1,  Failures: 1' "$out/control" ||
       ! grep -Fxq "java.lang.AssertionError: $reason" "$out/control"; then
      cat "$out/control" >&2
      exit 1
    fi
    echo "D53 negative control reproduced the extra cached play (2 instead of 1)"
  fi
done
