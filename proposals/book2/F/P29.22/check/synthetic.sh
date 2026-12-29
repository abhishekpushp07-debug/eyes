# Isolated shapes for VM inputs. Excluded from the sim source set.
ir="$root/script/model/src/main/kotlin/studio/script/model/ir"
vm="$root/engine/src/main/kotlin/studio/engine/vm"
for model in Interaction Target Page Op; do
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
class Contact(val id: studio.kernel.ContactId)
class Cast(val contacts: List<Contact> = emptyList())
class ProofRules(val resetEachEpisode: Boolean = false)
class MeterDef(val min: Int, val max: Int)
fun <K, V> Map<K, V>.frozenMap() = toMap()
fun <T> Collection<T>.frozenList() = toList()
KOTLIN
cat > "$out/Pack.kt" <<'KOTLIN'
package studio.script.model.ir
import kotlinx.serialization.json.JsonObject
class ClaimId
sealed interface Body { class Media : Body }
class Header(val contentHash: String = "")
class EpisodePack(
    val interactions: List<InteractionDef>,
    val pages: List<PageDef> = emptyList(),
    val ops: List<Op> = emptyList(),
    val direction: Map<String, JsonObject> = emptyMap(),
    val header: Header = Header(),
)
KOTLIN
# Use the real VM on a small op subset. Keep read-only Kotlin collections in this harness only.
cat > "$out/Json.kt" <<'KOTLIN'
package kotlinx.serialization.json
sealed interface JsonElement
class JsonPrimitive(val value: Int) : JsonElement
val JsonPrimitive.intOrNull: Int? get() = value
class JsonObject(fields: Map<String, JsonElement>) : JsonElement, Map<String, JsonElement> by fields
KOTLIN
cat > "$out/FlagExpr.kt" <<'KOTLIN'
package studio.kernel
class FlagExpr {
    fun holds(flags: Set<FlagId>): Boolean = throw AssertionError("No conditional jumps")
}
KOTLIN
world="$root/engine/src/main/kotlin/studio/engine/world"
dataTypes() {
    sed -e '/^import kotlinx/d' -e '/^import studio.engine.save/d' -e '/^import .*pack.TitlePack/d' \
        -e '/^import .*ContactKind/d' -e '/^import .*Lexicons/d' -e '/@Serializable/d' \
        -e 's/toPersistentList/toList/g; s/PersistentList/List/g' -e 's/PersistentMap/Map/g' -e 's/PersistentSet/Set/g' \
        -e 's/persistentListOf/listOf/g' -e 's/persistentMapOf/mapOf/g' -e 's/persistentSetOf/setOf/g'
}
sed -n '/^package /,/^    public companion object {/ { /public companion object/!p; }' "$world/World.kt" |
    dataTypes > "$out/World.kt"
cat >> "$out/World.kt" <<'KOTLIN'
}
class Replay
sealed interface Item {
    class Bubble(val seq: Int, val at: StoryInstant?, val from: ContactId, val body: Any, val meta: Any) : Item
    class PlayerAction(val seq: Int, val at: StoryInstant?, val label: String, val glyph: Any?) : Item
}
internal fun World.append(item: Item, cursor: Cursor): World = throw AssertionError("No messages")
internal fun <K, V> Map<K, V>.putting(k: K, v: V) = this + (k to v)
KOTLIN
dataTypes < "$world/Pending.kt" > "$out/Pending.kt"
sed -n '/^package /,$p' "$world/Attempts.kt" | dataTypes > "$out/Attempts.kt"
cp "$world"/{Cursor,Stats,Meters}.kt "$out"
cp "$vm"/{Apply,ApplyChoice,ResolveCommit,ResolveDialog,ResolveRetry,Execution,DecisionState,Effects,PlayerLine}.kt "$out"
cp "$vm"/{Dismiss,Emit,Expiry,Fault,Ops,OpsBlock,OpsFlow,OpsSend}.kt "$out"
dataTypes < "$vm/Vm.kt" > "$out/Vm.kt"
grep -E '^package |^internal const val MAX_OPS_PER_INPUT:' "$vm/../Engine.kt" > "$out/Engine.kt"
cat > "$out/Support.kt" <<'KOTLIN'
package studio.engine.vm
import kotlinx.serialization.json.JsonObject
import studio.engine.world.*
import studio.kernel.PinId
import studio.script.model.ir.*

internal fun <T> Set<T>.adding(value: T) = this + value
internal fun <T> List<T>.adding(value: T) = this + value
internal fun <T> Set<T>.removing(value: T) = this - value
internal fun <K, V> Map<K, V>.putting(k: K, v: V) = this + (k to v)
internal fun <K, V> Map<K, V>.removing(k: K) = this - k

// Exceptions from unsupported fixture paths must escape VM content fault handling.
private fun unused(): Nothing = throw AssertionError("Operation outside the synthetic VM route")
val PlayerPin.evidenceId: PinId get() = unused()
fun World.firstMessageSequence(target: Target.Message): Int? = unused()
internal fun World.proofAnchor(anchor: Anchor?): ProofAnchor? = unused()
internal fun Execution.checkPatience(index: Int, def: InteractionDef, anchor: ProofAnchor?) {
    if (def.resolve == Resolution.PATIENCE || anchor != null) unused()
}
internal fun Execution.present(input: Input.Present): String? = unused()
internal fun Execution.submit(input: Input.Submit): String? = unused()
internal fun Execution.act(target: studio.script.model.ir.Target): String? = unused()
internal fun Execution.acceptPin(pin: PinId): String? = unused()
internal fun Execution.fill(input: Input.Fill): String? = unused()
internal fun Execution.save(input: Input.SavePin): String? = unused()
internal fun Execution.drop(input: Input.DropPin): String? = unused()
internal fun Execution.hint(input: Input.Hint): String? = unused()
internal fun Execution.pickProof(index: Int, option: OptionDef): String? = unused()
internal fun Execution.offerActionPin(index: Int): Unit = unused()
internal fun Execution.historyLines(remaining: Int, sent: Op.Say?): Int = unused()
internal fun Execution.exhaust(index: Int, anchor: ProofAnchor): Unit = unused()
internal fun Execution.enter(context: Ctx, next: Cursor): Unit = unused()
internal fun Execution.system(op: Op.Sys): Unit = unused()
internal fun Execution.narrate(op: Op.Narrate, next: Cursor): Unit = unused()
internal fun Execution.scene(op: Op.Scene): Unit = unused()
internal fun Execution.grantPin(op: Op.Grant): Unit = unused()

KOTLIN
sed -n '/^internal fun EpisodePack.choiceDirection(/,/^}/p' "$vm/ResolveTool.kt" >> "$out/Support.kt"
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
# No compiler or lowering runs. Supply explicit synthetic sources to Coverage.
cat > "$out/Lowered.kt" <<'KOTLIN'
package studio.script.compiler.lower
import studio.kernel.SourceRef
import studio.script.model.ir.EpisodePack
class Sources(val refs: List<SourceRef>)
class LoweredEpisode(val pack: EpisodePack, val sources: Sources)
KOTLIN
