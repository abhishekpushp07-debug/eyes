# P35.16 · Observe entry to a compiled branch

Construct one CampaignObserver with A28’s independently supplied compiler pairs, validated meters,
campaign plan and six matching LoweredEpisode values. Use the independently verified content hashes
as IDs. Pass observer.packs to SeasonCampaign.measure. In Campaign.observe use the exact pack instance
given to VmRun and the individual completed trace.ops to compute observer.hits(pack, trace.ops).
Use that set as Episode.hits. Preserve each failed stop separately. Never combine the bitsets across runs.

Lowering emits a JumpUnless at the opening reference and resolves its target after the body. The
observer checks that order against the complete source map, including items producing zero or multiple
operations. A visited guard followed by its in-body successor counts once. A skipped body or an empty
lowering remains unhit. The opening line distinguishes repeated expressions within an episode.
Compiler output can expose a branch that both the supplied tree and the campaign inventory omitted.

## Focused reproduction

Use Bash at the repository root with this proposal over e9845b6e5d3f71db7a5c5640d5a9c25ff2dbcf51.
Use JDK 21 and set LIB to the absolute directory of existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest jars.
Extract only the used declarations and pack fields to avoid serialization. The scratch test calls the
compiler’s internal Branches resolver in its own compilation. The simulator code uses public compiler APIs.

```bash
set -euo pipefail
p=proposals/book2/A/P35.16
k=kernel/src/main/kotlin/studio/kernel
c=script/compiler/src/main/kotlin/studio/script/compiler
m=script/model/src/main/kotlin/studio/script/model
mkdir -p build
out=$(mktemp -d build/observer.XXXXXXXX)
sed -n '/^package /p; /^public enum class Option/p' "$c/parse/OptionParser.kt" > "$out/Options.kt"
sed -n '/^package /p; /^import studio.kernel.SourceRef$/p; /^public data class Appearance(/,/^)/p' \
  "$c/resolve/ThreadResolver.kt" > "$out/Appearance.kt"
sed -n '/^package /p; /^import studio.kernel.MeterId$/p; /^public data class MeterDef(/,/^}/p' \
  "$m/Rules.kt" > "$out/Meter.kt"
sed -n '/^package /p; /^import studio.kernel.SourceRef$/p; /^import studio.script.model.ir.EpisodePack$/p;
  /^public data class OpSourceMap(/,/^)/p; /^public data class LoweredEpisode(/,/^)/p' \
  "$c/lower/LoweredEpisode.kt" > "$out/Lowered.kt"
awk '/^package |^import studio.kernel.FlagExpr$|^public sealed interface Op / {print}
     /public data class (Ask|Hold|Jump|JumpUnless)\(/,/^    \) : Op$/ {print}
     END {print "}"}' "$m/ir/Op.kt" > "$out/Op.kt"
awk '/^package |^import studio.kernel.(TitleId|SeasonId|StoryDate)$/ {print}
     /^public data class PackHeader\(/,/^    val logline:/ {print}
     /^    val contentHash:/ {print; print ")"}
     /^public data class EpisodePack private constructor\(/,/^    val ops:/ {
       if (!/@/) {sub(/ private constructor/, ""); print}
     } END {print ")"}' "$m/ir/EpisodePack.kt" > "$out/Pack.kt"
cat > "$out/CompilerProbe.kt" <<'KT'
package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.script.compiler.lower.Branches
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.util.BitSet

class CompilerProbe {
    @Test fun resolvesAndObservesCompilerTargets() {
        val fixture = CampaignObserverTest()
        val branches = Branches()
        for ((open, after) in listOf(1 to 4, 4 to 6, 6 to 7)) {
            branches.open(open)
            branches.close(after)
        }
        val resolved = branches.resolve(fixture.ops.mapIndexed { pc, op ->
            if (op is Op.JumpUnless) op.copy(to = pc) else op
        })
        assertEquals(fixture.ops, resolved)
        val pack = EpisodePack(fixture.pack.header, resolved)
        val visited = BitSet().apply { listOf(0, 1, 4, 5, 6, 7).forEach { set(it) } }
        assertEquals(setOf("7"), fixture.observer(pack).hits(pack, visited))
    }
}
KT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -Xmx380m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData \
  -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -jvm-target 17 -classpath "$cp" "$k"/{FlagExpr,Ids,SourceRef,StoryTime,Outcome,Problem}.kt \
  "$c"/{ast/Ast,resolve/BranchBlocks,resolve/FlagRegistry,lower/Branches}.kt "$out"/*.kt \
  "$p"/{src,coverage/src,observer/src}/{main,test}/kotlin -d "$out/test.jar"
echo compile_exit=0
for test in CampaignObserverTest CompilerProbe CampaignBranchesTest SeasonCampaignBoundTest; do
  java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "studio.sim.$test"
  echo "$test exit=0"
done
```

Synthetic JVM controls only. The mixed visit bits isolate site indexing and do not certify a playable
route. Require an independent pack and source authority, complete validated compiler output, actual
VM and policy execution and a timed 24,000-season CI run before reporting SIM or DOC. A copied header,
shared omission across every input or forged trace cannot be authenticated here. Keep P35.03, P34.21,
P11.05, P25.04, P35.17, CAST-01, level-zero 2D fallback, independent reviews and owner gates unchanged.
