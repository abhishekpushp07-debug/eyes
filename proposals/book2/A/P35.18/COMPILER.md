# P35.18 · Compiler review for dead consequences

For a writer review, use the parsed season, manifest meters, resolved contexts and resolved thread table
from the same successful compiler invocation. Keep this sheet and count in the private build only.

```kotlin
val sheet = DeadConsequence.inspectCompiler(episodes, meters, season.resolved.contexts, season.resolved.threads)
```

The earlier three-argument call still inspects the AST. It cannot detect archive suppression.
In the technical compiler, `Lowering.message` looks up the message's resolved thread ID and emits
nothing for `ThreadKind.ARCHIVE`. The four-argument call therefore counts that message as an authored
item for body matching and emptiness, but gives it no weight for visibility. It leaves notifications,
events and other non-message cues alone. A missing thread definition can be an inferred direct chat.
As in lowering, that alone does not suppress the message. Thread errors or mismatched table keys
invalidate the review. The table cannot prove it belongs to this invocation.

P35.02 provides the assignments and reads, including ordinals for options sharing one line.
P04.22 provides inclusive body ranges before non-emitting items drop out. Text folds field by field.
The check preserves item order, option effects, sender, time, direction, identifiers and contexts.
The four patterns remain warnings. No body text appears in the sheet.

## Reproduce

Use technical revision `5318a2bce38e7d2a08aaed51390d89613e977155` with P35.02 and P35.18 from
`c795651dc830d05d0da7665f5ebda2645a1c4e37` and these changes overlaid. Run from the repository root
with Bash, Java 21 and LIB pointing to the absolute directory of the nine pinned Kotlin 2.5.0 cache JARs.
The focused JVM build extracts the actual declarations listed below. It leaves out serialization
annotations and serializers. The AST, flag registry, branch ranges, ledger and kernel Fold run intact.

```bash
set -euo pipefail
k=kernel/src/main/kotlin/studio/kernel
c=script/compiler/src/main/kotlin/studio/script/compiler
m=script/model/src/main/kotlin/studio/script/model
p=proposals/book2/A
mkdir -p build
out=$(mktemp -d build/consequences.XXXXXXXX)
sed -n '/^package /p; /^public enum class Option/p' "$c/parse/OptionParser.kt" > "$out/Options.kt"
sed -n '/^package /p; /^import studio.kernel.\(Problem\|SourceRef\|ThreadId\)$/p; /^import studio.script.model.ThreadDef$/p; /^public data class \(Appearance\|ThreadTable\)(/,/^)/p' "$c/resolve/ThreadResolver.kt" > "$out/Threads.kt"
sed -n '/^package /p; /^import studio.kernel.\(AppId\|ThreadId\)$/p; /^public sealed interface Context /,/^}/p' "$c/resolve/ContextResolver.kt" > "$out/Context.kt"
sed -n '/^package /p; /^import studio.kernel.MeterId$/p; /^public data class MeterDef(/,/^}/p' "$m/Rules.kt" > "$out/Meter.kt"
sed -n '/^package /p; /^import studio.kernel.\(AppId\|ContactId\|ThreadId\)$/p; /^@ConsistentCopyVisibility/,/^}/p; /^public enum class ThreadKind /,/^}/p' "$m/Threads.kt" | sed '/@Serializable/d' > "$out/ThreadDef.kt"
sed -n '/^package /p; /fun <T> Collection<T>.frozenList()/p' "$m/FrozenCollections.kt" > "$out/Frozen.kt"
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

The archive fixture sets A at E1/L2/O1 and reads it at E2/L1. Under the previous three-argument call
the same branch returns zero warnings. With an archive table the result is one IMPERCEPTIBLE warning
naming both sites. Changing just the thread kind to CHAT returns zero. A visible notification or event
also returns zero, even in the archive branch.

These fixtures supply synthetic resolved inputs. The suite does not execute Lowering, compile the entire
module or validate a real title. Compiler wiring, binding overrides, other suppressed items and the
authorized six-episode writer count remain open. No ledger or acceptance credit.
