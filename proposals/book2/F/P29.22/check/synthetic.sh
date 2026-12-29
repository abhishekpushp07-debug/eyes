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
fun <T> Collection<T>.frozenList() = toList()
KOTLIN
cat > "$out/Pack.kt" <<'KOTLIN'
package studio.script.model.ir
class ClaimId
sealed interface Op { class JumpUnless : Op }
class EpisodePack(
    val interactions: List<InteractionDef>,
    val pages: List<PageDef> = emptyList(),
    val ops: List<Op> = emptyList(),
)
KOTLIN
cat > "$out/World.kt" <<'KOTLIN'
package studio.engine.world
import studio.kernel.PinId
import studio.kernel.ThreadId
enum class Status { RUNNING, ENDED, FAULTED }
class PlayerPin(val episode: Int, val thread: ThreadId, val seq: Int, val evidenceId: PinId)
class Inventory(val pins: Map<PinId, Unit> = emptyMap(), val playerPins: Set<PlayerPin> = emptySet())
class Attempt(val tried: Set<Int> = emptySet(), val pins: List<PinId> = emptyList())
class Pending(
    val interaction: Int?,
    val optional: Set<Int> = emptySet(),
    val offers: Map<PinId, Unit> = emptyMap(),
    val attempts: Map<Int, Attempt> = emptyMap(),
) {
    fun attempt(index: Int) = attempts[index] ?: Attempt()
}
class EpisodeKey(val episode: Int = 1)
class World(val pending: Pending, val status: Status = Status.RUNNING) {
    val episode = EpisodeKey()
    val inventory = Inventory()
}
KOTLIN
cat > "$out/Step.kt" <<'KOTLIN'
package studio.engine.vm
import studio.engine.world.World
import studio.script.model.ir.Target
class Step(val world: World, val block: Block)
fun World.firstMessageSequence(target: Target.Message): Int? = error("No message targets")
KOTLIN
sed -n '/^public sealed interface Block {/,/^}/p' "$vm/Vm.kt" >> "$out/Step.kt"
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
