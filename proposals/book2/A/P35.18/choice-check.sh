#!/usr/bin/env bash
# Focused JVM projection. Full compiler adapter checks remain in COMPILER.md.
# Set BASE to technical 5318a2bce38e7d2a08aaed51390d89613e977155 with A
# fa5e6ff8bbdd25a686800b3d5207dfea63007a1a proposals. LIB and RUN are absolute jar and output directories.
set -euo pipefail
cd "$(dirname "$0")"
main=compiler/src/main/kotlin/studio/script/compiler/check/CompilerConsequences.kt
k="${BASE:?}/kernel/src/main/kotlin/studio/kernel"
out=$(mktemp -d "${RUN:?}/symbols.XXXXXX")
printf '%s\n' 'package studio.script.compiler.check' 'import org.junit.Test' 'import org.junit.Assert.assertEquals' 'import studio.kernel.Fold' > "$out/SymbolTest.kt"
sed -n '/^private fun choiceField(/p' "$main" >> "$out/SymbolTest.kt"
cat >> "$out/SymbolTest.kt" <<'KT'
class SymbolTest {
    private fun pair(a: String, b: String, field: (String) -> String): Int {
        fun block(line: Int, other: Boolean, symbol: String) = DeadConsequence.Block(
            DeadConsequence.Site(1, line), line + 2, "context", mapOf("A" to other),
            listOf(DeadConsequence.Item(DeadConsequence.Kind.CUE, field(symbol))),
        )
        return DeadConsequence.inspect(listOf(block(3, false, a), block(6, true, b)), emptyList(), Fold::normalize).count
    }
    @Test fun originalKeyLosesBothSymbols() = assertEquals(1, pair("+", "-", Fold::normalize))
    @Test fun retainDistinctSymbols() = assertEquals(0, pair("+", "-", ::choiceField))
    @Test fun identicalSymbolsStillMatch() = assertEquals(1, pair("+", "+", ::choiceField))
    @Test fun ordinaryFoldStillMatches() = assertEquals(1, pair("LABEL!", "label", ::choiceField))
}
KT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -Xmx380m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData \
  -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k/Fold.kt" "$BASE/proposals/book2/A/P35.18/src" "$out/SymbolTest.kt" -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.check.SymbolTest studio.script.compiler.DeadConsequenceTest
