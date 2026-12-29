# P35.11 · Decisions at a season transition

Under the session writer use one DecisionTransition per validated P35.07 SeasonBoundary checkpoint.
Provide the checked roster and a current selection lookup. Return null from that lookup on withdrawal,
uncertain writes or pending removal. Call retire() before replacing player, revision, pack or vocabulary,
even during callbacks or rollback. Require fresh selection and clear old rows. Never resume a retired handle.

Replay receives the exact stored result including its seed and the opening carry and facts. Obtain original
authenticated P10.16 replay, clocks, deadlines and listed indexes as in README.md. Include the director's
episode-local thread history and revealed sequences from that run. Bind Evidence.source to the exact
checkpoint used by the replay. Return null on failure. Exceptions propagate to the session owner. The query checks
the resulting P35.03 facts against the committed row, uses the existing P35.11 projection and rechecks
selection before publishing. Only Decision values reach the caller. Automatic answers use decision.timeout.

## Reproduce

Run Bash from this P35.11 directory. BASE points to the technical tree at
5318a2bce38e7d2a08aaed51390d89613e977155 with proposals/book2/A at
92eacb2ce5a07264bd36857546ad8eab456760d8. LIB points to existing Kotlin 2.5.0 compiler and runtime jars,
JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21. The isolated compilation omits serialization, aliases
persistent collections, reduces World and interaction constructors, and adapts Journal for older fixture tests.

```bash
set -euo pipefail
mkdir -p build
o=$(mktemp -d build/transition.XXXXXXXX)
k="$BASE/kernel/src/main/kotlin/studio"
e="$BASE/engine/src/main/kotlin/studio/engine"
w="$e/world"
ir="$BASE/script/model/src/main/kotlin/studio/script/model/ir"
p="$BASE/proposals/book2/A"
f="$p/P35.07"
cat > "$o/Collections.kt" <<'KT'
package kotlinx.collections.immutable
typealias PersistentList<T> = List<T>
typealias PersistentSet<T> = Set<T>
typealias PersistentMap<K, V> = Map<K, V>
fun <T> persistentListOf(vararg items: T) = items.toList()
fun <T> persistentSetOf(vararg items: T) = items.toSet()
fun <K, V> persistentMapOf(vararg pairs: Pair<K, V>) = pairs.toMap()
fun <T> List<T>.toPersistentList() = toList()
KT
{
  echo 'package studio.script.model.ir'
  sed -nE '/enum class (Presentation|Resolution|ChoiceResult) /s/@Serializable //p' "$ir/Interaction.kt"
  echo 'class InteractionDef(val present: Presentation, val tool: String?, val resolve: Resolution,
    val prompt: String, val anchor: Nothing?, val options: List<OptionDef>)
class OptionDef(val label: String, val say: String? = null, val result: ChoiceResult = ChoiceResult.RIGHT,
    val flags: List<studio.kernel.FlagId> = emptyList())'
} > "$o/IR.kt"
{
  echo 'package studio.engine.world
import kotlinx.collections.immutable.*
import studio.kernel.*
import studio.script.model.ir.*'
  grep '^public enum class AttemptState ' "$w/Pending.kt"
  grep '^internal data class World(' "$f/fixture/World.kt"
  awk '/^(public|internal) data class (EpisodeKey|CardKey|PinUse|PlayerPin|PinState|Inventory|Stats|Carry|EpisodeResult|InteractionRecord|Replay)( |\()/,/^\)/ {
    if (/^public data class PinState /) print "@ConsistentCopyVisibility"
    if (/^\)/) print ")"; else if (!/@Serializable/) print
  }' "$w"/{World,Replay,Attempts}.kt
} > "$o/World.kt"
{
  echo 'package studio.engine.vm
import kotlinx.collections.immutable.*
import studio.kernel.PinId
sealed interface Input {'
  awk '/data object Send /; /data class (Timeout|Choose|PinIt)\(/,/^    \)/' "$e/vm/Input.kt"
  echo '}'
  awk '/^public data class Journal\(/,/^\)/ { if (!/@Serializable/) print }' "$e/vm/Journal.kt"
  echo 'constructor(events: Int) : this(List(events) { Input.Send })
val events get() = inputs.size
}'
} > "$o/VM.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
     -Djava.io.tmpdir="$PWD/$o")
sources=("$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime,Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt
         "$p"/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt
         "$p"/P35.03/src/test/kotlin/studio/engine/SeasonFactsTest.kt
         "$f"/src/main/kotlin/studio/engine/session/SeasonFlow.kt
         "$f"/handover/src/main/kotlin/studio/engine/session/EpisodeHandover.kt
         "$f"/boundary/src/main/kotlin/studio/engine/session/SeasonBoundary.kt
         "$f"/boundary/src/test/kotlin/studio/engine/SeasonBoundaryTest.kt
         "$p"/P35.11/src/main/kotlin/studio/engine/query/Decisions.kt
         "$p"/P35.11/src/test/kotlin/studio/engine/DecisionsTest.kt
         transition/src/main/kotlin/studio/engine/query/DecisionTransition.kt
         transition/src/test/kotlin/studio/engine/DecisionTransitionTest.kt "$o"/*.kt)
sha256sum TRANSITION.md "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt "$ir/Interaction.kt" \
    "$e"/vm/{Input,Journal}.kt "$f/fixture/World.kt"
"${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" "${sources[@]}" -d "$o/test.jar"
echo compile_exit=0
runner=("${jvm[@]}" -cp "$o/test.jar:$cp" org.junit.runner.JUnitCore)
"${runner[@]}" studio.engine.DecisionTransitionTest
echo focused_exit=0
"${runner[@]}" studio.engine.DecisionsTest studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
echo regression_exit=0
```

Synthetic JVM only. Replay authentication, original pack and vocabulary provenance, compiler listing,
actual VM and director evidence, real Episode 4 route, integrated reflection and official checks remain open.
Keep P25.25, owner GO, approved immutable P26.01, P26.25, chapter and owner gates, independent P35 and P42
review, CAST-01, LOG_ROW and 2D fallback. No ledger or integration.
