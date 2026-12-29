# P35.18 · Compiler review for dead consequences

Use `DeadConsequence.inspectCompiler(episodes, meters, contexts)` on one complete validated season
in the compiler. Supply the parsed trees, corresponding manifest meters and the compiler's resolved
context map from that same invocation. Keep the returned sheet and its warning count in the writer's
private build. Do not include them in packs or runtime output.

P35.02 supplies exact assignments and reads. A choice contributes all options including those with
no flags. The option ordinal distinguishes shared lines. A control token never becomes a flag.
P04.22 supplies inclusive body ranges before P05.14 drops non-emitting items. The check preserves
item and option order, folds text field by field, and compares the original sender, time, direction,
identifiers, option effects and resolved contexts. Source references locate findings and do not
participate in text identity. Notes and switches occupy slots but do not present cues. Messages and
notifications use the original nonblank text for visibility. Other authored items count as cues.
All four findings remain warnings. Resolve malformed compiler inputs before requesting this review.

## Reproduce

Run from the repository root with P35.02 and P35.18 at ac1af84679b1751d9525a78dbb7bd26fb1e4b3b3
and this proposal overlaid. Use JDK 21, Bash and LIB set to the absolute existing jar directory.
The focused compile extracts the parse enums and the Appearance, Context and MeterDef declarations.
It uses the complete compiler AST, flag registry, branch ranges, decision report and kernel Fold.

```bash
set -euo pipefail
k=kernel/src/main/kotlin/studio/kernel
c=script/compiler/src/main/kotlin/studio/script/compiler
m=script/model/src/main/kotlin/studio/script/model
p=proposals/book2/A
mkdir -p build
out=$(mktemp -d build/consequences.XXXXXXXX)
sed -n '/^package /p; /^public enum class Option/p' "$c/parse/OptionParser.kt" > "$out/Options.kt"
sed -n '/^package /p; /^import studio.kernel.SourceRef$/p; /^public data class Appearance(/,/^)/p' \
  "$c/resolve/ThreadResolver.kt" > "$out/Appearance.kt"
sed -n '/^package /p; /^import studio.kernel.\(AppId\|ThreadId\)$/p; /^public sealed interface Context /,/^}/p' \
  "$c/resolve/ContextResolver.kt" > "$out/Context.kt"
sed -n '/^package /p; /^import studio.kernel.MeterId$/p; /^public data class MeterDef(/,/^}/p' \
  "$m/Rules.kt" > "$out/Meter.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -Xmx380m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData \
  -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k"/{FlagExpr,Fold,Ids,SourceRef,StoryTime,Outcome,Problem}.kt \
  "$c"/{ast/Ast,resolve/BranchBlocks,resolve/FlagRegistry}.kt "$out"/*.kt \
  "$p"/{P35.02/src,P35.18/src,P35.18/compiler/src}/{main,test}/kotlin -d "$out/test.jar"
echo compile_exit=0
for test in CompilerConsequencesTest DeadConsequenceTest DecisionLedgerTest; do
  java -Djava.io.tmpdir="$PWD/$out" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "studio.script.compiler.$test"
  echo "$test exit=0"
done
```

Synthetic JVM evidence only. Context fixtures use resolved types. Actual compiler wiring, lowered
effects including suppressed messages or binding overrides, P05.14 execution, full module checks,
the authorized six-episode count and private review sheet remain open. Preserve the ledger hold,
P25.25, owner GO, approved immutable P26.01, chapter reviews, CAST-01 and level-zero 2D fallback.
