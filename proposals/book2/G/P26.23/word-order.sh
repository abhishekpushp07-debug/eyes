#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
base=$(realpath "${2:?technical reference root}")
cd "$(dirname "$0")"
out=${OUT:-$PWD/build/word-order}
mkdir -p "$out/model"
model=script/model/src/main/kotlin/studio/script/model/ir
kernel=$base/kernel/src/main/kotlin/studio/kernel
pick=src/main/kotlin/studio/ui/phone/pick
surface=src/main/kotlin/studio/surfaces

# These declarations need no serializer. Reject any drift in the selected source.
sed -n '9p;17p;20p;28p;37,40p;71,74p;$p' "$base/$model/Target.kt" > "$out/model/Target.kt"
sed -n '1p;6p;13,16p;18,23p' "../P26.05/$model/ReadingTargets.kt" > "$out/model/ReadingTargets.kt"
sed -E '/^[[:space:]]*(@|import kotlinx.serialization\.|import studio.script.model.AssetIdSerializer)/d' \
    "$base/$model/LogRowTarget.kt" > "$out/model/LogRowTarget.kt"
(cd "$out/model" && sha256sum --quiet -c -) <<'PINS'
a548ea1133fa2a044db5681449aef04c97788d2b112fd8cba508eb53a7532de4  Target.kt
cfb5257d490fd523e9259a94c46cac1ee8ae8483d9f00a98c5966fa8a52c6803  ReadingTargets.kt
02e3e95852c91cb27940fcc053a6197aa6eb0eadefd0f04419fd71fd1e6e550a  LogRowTarget.kt
PINS

java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sources=("$out/model"/{Target,ReadingTargets,LogRowTarget}.kt "$kernel"/{Ids,Fold,Outcome,Problem,SourceRef}.kt
    "../P26.07/host/$pick/WordConfirmation.kt" "../P26.07/$pick/WordPickerState.kt"
    "$surface/ReadingSemantics.kt" "host/$surface/WordReading.kt"
    host/src/test/kotlin/studio/surfaces/WordOrderTest.kt)
sha256sum "${sources[@]}" > "$out/source.sha256"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -classpath "$cp" -d "$out/test.jar" "${sources[@]}"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.surfaces.WordOrderTest
sha256sum --quiet -c "$out/source.sha256"
