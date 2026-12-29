# P35.02 · The decision ledger

Run this compiler report only on a complete list of parsed episode trees and the matching, validated meter definitions for one title. `DecisionLedger.build` keeps the P04.21 and P04.22 diagnostics. A read without any setter is an orphan. When a setter exists but the first read precedes it the row stays unclassified with an error. Resolve all errors before using the rows for binding. Repeated mentions in one expression or one option count once. Distinct setting options keep their one-based ordinal within a prompt. A later read than the earliest setting episode takes precedence over local reads.

The optional writer takes a trusted, existing build directory. Keep the two files in a dedicated private compiler build and out of every pack, asset tree and APK. Each file is replaced atomically on its own. Read either file only after that same invocation succeeds, as a failed run can leave a mixed pair. Both exports contain the same ordered rows. Setters identify the prompt line and option line. Reads name the polarity. Near names differ by exactly one insertion, deletion or substitution. Meter rows sum all authored occurrences by episode and token, before route selection or clamping. Removed units are negative. No story text, labels or paths are included.

## Reproduce

From the repository root with the proposal present, set LIB to the absolute path containing the existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21 and Bash. Compiler inputs match `b5af3568e9d13512ad17e397b5fe29705c487f9c`. The scratch build extracts the two parse enums, Appearance and MeterDef from the indicated files. It includes the full AST, FlagRegistry, BranchBlocks and six kernel files.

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
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k"/{FlagExpr,Ids,SourceRef,StoryTime,Outcome,Problem}.kt \
  "$c"/{ast/Ast,resolve/BranchBlocks,resolve/FlagRegistry}.kt "$out"/*.kt \
  "$p"/src/{main,test}/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.DecisionLedgerTest
```

Synthetic evidence only. The authorized whole-title check for 69 set, 18 carried, 31 promises, zero orphans and the two Episode 4 setters on line 152 remains open. Require P35.01, P11.11, production compiler wiring, full JVM checks and packaging exclusion verification. Retain P25.25, Book 1 GO, approved immutable P26.01, independent Chapter I review, CAST-01 and the 2D fallback.
