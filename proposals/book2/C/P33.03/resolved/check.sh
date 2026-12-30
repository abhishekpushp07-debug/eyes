#!/usr/bin/env bash
# Arguments are a technical checkout, the F P29.10 directory and the Kotlin/JUnit classpath directory.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$1" && pwd)
deadline=$(cd "$2" && pwd)
lib=$(cd "$3" && pwd)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
ln -s "$root" "$out/tech"
ln -s "$deadline" "$out/deadline"
ln -s "$here/../.." "$out/span"
(cd "$out" && sha256sum --quiet -c "$here/sources.sha256")
model="$root/script/model/src/main/kotlin/studio/script/model"
# Bare JVM fixture uses original IR declarations without wire annotations or the unrelated claim target.
for name in Body Target Interaction Op; do
    sed -n '/^package /,$p' "$model/ir/$name.kt" |
        sed -e '/import kotlinx.serialization/d' -e '/^import .*Serializer/d' \
            -e '/public data class Against(/,/^    ) : Target/d' \
            -e 's/@Serializable public/public/' -e '/^[ ]*@Serializable/d' \
            -e '/^[ ]*@\(OptIn\|SerialName\|EncodeDefault\|IntroducedAt\)/d' > "$out/$name.kt"
done
sed -n -e '/^package /p' -e '/^internal fun /p' "$model/FrozenCollections.kt" > "$out/Frozen.kt"
compiler="$root/script/compiler/src/main/kotlin/studio/script/compiler"
# Compile the resolver with its classifier argument, excluding title-specific grammar construction.
sed '/import studio.script.compiler.sem.missedCallRule/d; /    public fun resolve(/,+1d' \
    "$compiler/resolve/TimeResolver.kt" > "$out/TimeResolver.kt"
{
    sed -n '1,/^public class EventGrammar/{ /^public class EventGrammar/!p; }' "$compiler/sem/EventGrammar.kt" |
        sed '/import studio.script.model.TitleManifest/d'
    sed -n '/^public object EventKinds {/,/^}/p' "$compiler/sem/DefaultGrammar.kt"
} > "$out/EventTypes.kt"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -Xmx360m
    -XX:-UsePerfData -Djava.awt.headless=true -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{EpisodeClock,StoryTime,FlagExpr,Ids,Outcome,Problem,SourceRef}.kt \
    "$compiler"/{ast/Ast,lex/RawLine,parse/HeaderParser,parse/OptionParser}.kt "$out"/*.kt \
    "$deadline/script/compiler/src/main/kotlin/studio/script/compiler/bind/DeadlineBinding.kt" \
    "$here"/../../P33.02/{PacingProfile,RealtimeSpan}.kt "$here"/../{RealtimeBinding,RealtimeBindingTest}.kt \
    "$here"/{ResolvedRealtime,ResolvedRealtimeTest}.kt
"${jvm[@]}" -cp "$out/classes:$cp" studio.script.compiler.bind.RealtimeBindingTestKt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.bind.RealtimeBindingTest \
    | tee "$out/junit.log"
grep -Fxq 'OK (7 tests)' "$out/junit.log"
