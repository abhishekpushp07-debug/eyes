#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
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
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{EpisodeClock,StoryTime,FlagExpr,Ids,Outcome,Problem,SourceRef}.kt \
    "$compiler"/{ast/Ast,lex/RawLine,parse/HeaderParser,parse/OptionParser}.kt \
    "$out"/*.kt "$here/script/compiler/src" "$here/../P29.10/script/compiler/src/main"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.ReceiptBindingTest
