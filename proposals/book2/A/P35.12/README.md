# P35.12 · Which decisions are listed

Call `RecordBinding.build` with one complete parsed season, its checked meter manifest and one final binding for every choice in source order. Each binding supplies the original AST object, its zero-based pack interaction index, resolved presentation and mode, and the optional boolean from the matching choice binding. The compiler recomputes P35.02 from those same trees. Any ledger error, out-of-order source, replacement choice, missing or extra binding, negative or repeated interaction index rejects the whole result.

A commit card, reply or dialog is listed by default if any option sets a carried or promise flag. A carried flag takes precedence in the explanation. Explicit false removes an entry. True includes an eligible choice even without such a flag. P35.11 excludes retries, optional or patience interactions, proofs, tools and actions under either override. Each compiler-only listing has a report with reasons, source lines and a warning at zero or above eight entries. Give only the validated indexes to the replay adapter.

For a bare Reply or another prompt identified by the binder as shorthand, preserve the prompt and resolve context at replay. Pass only the line numbers of incoming messages already revealed in this conversation and edition when the decision occurred. Use the returned source line to recover the exact displayed text. Missing context stays absent. Never assume that all branches were seen. The report contains no message or option text.

## Reproduce

Use the JDK, LIB and repository root described in the P35.02 README. This repeats its scratch extraction and includes the two real enums from the same baseline.

```bash
set -euo pipefail
k=kernel/src/main/kotlin/studio/kernel
c=script/compiler/src/main/kotlin/studio/script/compiler
m=script/model/src/main/kotlin/studio/script/model
p=proposals/book2/A/P35.02
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
sed -n '/^package /p; /^public enum class Option/p' "$c/parse/OptionParser.kt" > "$out/Options.kt"
sed -n '/^package /p; /^import studio.kernel.SourceRef$/p; /^public data class Appearance(/,/^)/p' \
  "$c/resolve/ThreadResolver.kt" > "$out/Appearance.kt"
sed -n '/^package /p; /^import studio.kernel.MeterId$/p; /^public data class MeterDef(/,/^}/p' \
  "$m/Rules.kt" > "$out/Meter.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
sed -nE '/^package /p; /enum class (Presentation|Resolution) /s/@Serializable //p' \
  "$m/ir/Interaction.kt" > "$out/Enums.kt"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k"/{FlagExpr,Ids,SourceRef,StoryTime,Outcome,Problem}.kt \
  "$c"/{ast/Ast,resolve/BranchBlocks,resolve/FlagRegistry}.kt "$out"/*.kt \
  "$p"/src/main/kotlin proposals/book2/A/P35.12/src/{main,test}/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.RecordBindingTest
```

Synthetic JVM checks only. Still open are the actual P06.02 parser and schema, pack index and edition verification, report task, P35.11 replay visibility and context adapter, and the authorized Episode 2 listing and override checks. Keep P25.25, Book 1 GO, approved immutable P26.01, independent Chapter I review, CAST-01 and the 2D fallback.
