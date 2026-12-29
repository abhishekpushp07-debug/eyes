# P35.16 · Check campaign input against the compiler

In the private simulator test, pass the result of `verifiedPacks(compiled, meters, campaign)` directly to
`SeasonCampaign.measure` as its pack plan. Supply six immutable compiler pairs ordered by episode number.
Each pairs the independently verified bound pack ID with the complete parsed tree from that compilation.
Use validated meter definitions from the same build. Keep the candidate campaign maps independent of hits.

Each block key is its one-based opening line in decimal, local to its episode. The value is the exact
`FlagExpr.toString()` with term order and polarity preserved. Repeated conditions at distinct sites count
separately. Unknown flags, missing or added sites, ambiguous lines and changed conditions stop the check.
The reducer receives fresh maps from the compiler. A hit means the observer saw the body entered.
Evaluating a conditional jump alone does not establish that hit.

## Reproduce

From the repository root at `05f16c573b69388039a0bdaee5cf996981b47d4d` with this proposal present,
use Bash and JDK 21. Set LIB to the existing absolute Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest directory.
The test compiles the actual AST, resolver and reducer. Three unrelated files supply only their required
declarations to keep this check independent of serialization.

```bash
set -euo pipefail
p=proposals/book2/A/P35.16
k=kernel/src/main/kotlin/studio/kernel
c=script/compiler/src/main/kotlin/studio/script/compiler
m=script/model/src/main/kotlin/studio/script/model
mkdir -p build
out=$(mktemp -d build/branches.XXXXXXXX)
sed -n '/^package /p; /^public enum class Option/p' "$c/parse/OptionParser.kt" > "$out/Options.kt"
sed -n '/^package /p; /^import studio.kernel.SourceRef$/p; /^public data class Appearance(/,/^)/p' \
  "$c/resolve/ThreadResolver.kt" > "$out/Appearance.kt"
sed -n '/^package /p; /^import studio.kernel.MeterId$/p; /^public data class MeterDef(/,/^}/p' \
  "$m/Rules.kt" > "$out/Meter.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k"/{FlagExpr,Ids,SourceRef,StoryTime,Outcome,Problem}.kt \
  "$c"/{ast/Ast,resolve/BranchBlocks,resolve/FlagRegistry}.kt "$out"/*.kt \
  "$p"/{src,coverage/src}/{main,test}/kotlin -d "$out/test.jar"
echo compile_exit=0
for test in studio.sim.CampaignBranchesTest studio.sim.SeasonCampaignBoundTest; do
  java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "$test"
  echo "$test exit=0"
done
```

The fixture uses synthetic trees, observations and a controlled clock. It cannot authenticate the pairing,
detect omissions already present in the supplied trees, or prove coverage on bound packs. Keep SIM and DOC
open until a real observer ties all six packs and their source maps to the same compilation and the full
24,000-season run with all policies meets the 120-second CI limit. Require P35.03, P34.21, P11.05 and P25.04.
Do not publish campaign shares, carry counts or missed conditions from these controls. Keep P35.17,
independent reviews, CAST-01, level-zero 2D fallback and owner gates unchanged.
