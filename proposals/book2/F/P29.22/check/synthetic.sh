# Isolated shapes for VM inputs. Excluded from the sim source set.
ir="$root/script/model/src/main/kotlin/studio/script/model/ir"
vm="$root/engine/src/main/kotlin/studio/engine/vm"
for model in Interaction Target Page; do
    sed -e '/^package /,$!d' -e '/^internal class PageLinesSerializer/,$d' \
        -e '/^import kotlinx/d' -e '/^import .*Serializer/d' -e '/@OptIn/d' \
        -e '/@Serializable(with/d' -e '/@SerialName/d' -e '/@EncodeDefault/d' \
        -e 's/@Serializable *//g' -e '/@IntroducedAt/d' "$ir/$model.kt" > "$out/$model.kt"
done
sed -e '/^package /,$!d' -e '/^private object BankValues/,$d' \
    -e '/^import kotlinx/d' -e '/@Serializable/d' -e '/@SerialName/d' -e '/@ConsistentCopyVisibility/d' \
    -e 's/Fill private constructor(/Fill(/' -e 's/PersistentList<Int>/List<Int>/' \
    -e '/public constructor(page: Int/d' "$vm/Input.kt" > "$out/Input.kt"
cat > "$out/Model.kt" <<'KOTLIN'
package studio.script.model
class Vocab(val unknownToken: String?)
class Cast
class ProofRules
class MeterDef
fun <T> Collection<T>.frozenList() = toList()
KOTLIN
cat > "$out/Pack.kt" <<'KOTLIN'
package studio.script.model.ir
class ClaimId
sealed interface OpContext { data object InScene : OpContext }
sealed interface Op { class JumpUnless : Op }
class EpisodePack(
    val interactions: List<InteractionDef>,
    val pages: List<PageDef> = emptyList(),
    val ops: List<Op> = emptyList(),
)
KOTLIN
# Use the repository's Step, World and Pending shapes. Isolate the data declarations from startup,
# serializers and execution. The harness uses read-only Kotlin collections in place of persistent ones.
world="$root/engine/src/main/kotlin/studio/engine/world"
dataTypes() {
    sed -e '/^import kotlinx/d' -e '/^import studio.engine.save/d' -e '/^import .*pack.TitlePack/d' \
        -e '/^import .*ContactKind/d' -e '/^import .*Lexicons/d' -e '/@Serializable/d' \
        -e 's/PersistentList/List/g' -e 's/PersistentMap/Map/g' -e 's/PersistentSet/Set/g' \
        -e 's/persistentListOf/listOf/g' -e 's/persistentMapOf/mapOf/g' -e 's/persistentSetOf/setOf/g'
}
sed -n '/^package /,/^    internal val lastGood: World?/p' "$world/World.kt" | dataTypes > "$out/World.kt"
cat >> "$out/World.kt" <<'KOTLIN'
)
class Item
class InteractionRecord
class Replay
internal fun <K, V> Map<K, V>.putting(k: K, v: V) = this + (k to v)
KOTLIN
dataTypes < "$world/Pending.kt" > "$out/Pending.kt"
cat > "$out/Step.kt" <<'KOTLIN'
package studio.engine.vm
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.Target
class Emit
val PlayerPin.evidenceId: PinId get() = error("No saved evidence")
fun World.firstMessageSequence(target: Target.Message): Int? = error("No message targets")
KOTLIN
sed -n '/^public sealed interface Block {/,/^public object Vm {/ { /^public object Vm {/!p; }' "$vm/Vm.kt" |
    dataTypes >> "$out/Step.kt"
cat > "$out/Query.kt" <<'KOTLIN'
package studio.engine.query
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
class View(val present: Presentation, val dismissible: Boolean = false)
fun World.interactionView(pack: EpisodePack, index: Int): View? {
    if (pending.interaction != index && index !in pending.optional) return null
    return pack.interactions.getOrNull(index)?.let { View(it.present) }
}
KOTLIN
# Only the primary Coverage constructor is used. No compiler or lowering runs.
cat > "$out/Lowered.kt" <<'KOTLIN'
package studio.script.compiler.lower
import studio.kernel.SourceRef
import studio.script.model.ir.EpisodePack
class Sources(val refs: List<SourceRef>)
class LoweredEpisode(val pack: EpisodePack, val sources: Sources)
KOTLIN
