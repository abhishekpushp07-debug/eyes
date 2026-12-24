package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.choiceDirection
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** A visible prompt, public metadata and revealed sources. Option-to-target assignments stay in the VM. */
public class ArgumentView internal constructor(
    public val fields: JsonObject,
    public val images: PersistentMap<String, JsonObject>,
    public val lengths: PersistentSet<Int>,
    public val evidence: PersistentList<Pair<Target, String>>,
    art: ComparisonArt,
) {
    public val development: Boolean = art.development
    public val placeholders: Boolean = art.placeholders
}

internal class ComparisonArt(
    val development: Boolean,
    val placeholders: Boolean,
)

public fun SessionState.argumentView(request: InteractionView): ArgumentView? {
    val prompt = interaction ?: return null
    val pack = view.pack ?: return null
    if (prompt != request || !acceptsArgument(prompt)) return null
    val choice = pack.choiceDirection(prompt.index) ?: return null
    val fields = JsonObject(choice.filterKeys { it in PUBLIC_FIELDS })
    val compare = prompt.tool == "compare"
    if (compare && fields["form"] == null) return null
    val images = if (compare) pack.comparisonImages(fields) else emptyMap()
    val placeholders =
        images.keys.any { name ->
            pack.header.assetRefs.none { it.id == name && !it.placeholder }
        }
    val lengths = pack.slotCounts(prompt.index)
    if (lengths.isEmpty()) return null
    val sources = if (images.isEmpty()) evidence(pack) else emptyList()
    return ArgumentView(
        fields,
        images.toPersistentMap(),
        lengths.toPersistentSet(),
        sources.toPersistentList(),
        ComparisonArt(!pack.header.release, placeholders),
    )
}

private fun SessionState.acceptsArgument(prompt: InteractionView): Boolean =
    status == SessionStatus.PLAYING && director.mode == DirectorMode.IDLE && !director.locked &&
        director.gate == null && prompt.present == Presentation.TOOL && prompt.tool in TOOLS

private fun EpisodePack.slotCounts(index: Int): Set<Int> =
    interactions[index]
        .options
        .flatMap { option ->
            option.targets.mapNotNull { target ->
                val item = (target as? Target.Against)?.target ?: target
                when (item) {
                    is Target.Pick -> null
                    is Target.Sequence -> item.items.size
                    else -> SINGLE
                }
            }
        }.toSet()

private fun EpisodePack.comparisonImages(choice: JsonObject): Map<String, JsonObject> {
    val names = listOf("earlier", "later").mapNotNull { (choice[it] as? JsonPrimitive)?.content }
    return buildMap {
        for ((key, art) in direction) {
            if (!key.startsWith("art.")) continue
            for (entry in (art["assets"] as? JsonArray).orEmpty()) {
                val name = (entry as? JsonPrimitive)?.content ?: continue
                if (name in names) put(name, art)
            }
        }
    }
}

private fun SessionState.evidence(pack: EpisodePack): List<Pair<Target, String>> =
    buildList {
        addAll(pinSources(pack))
        for (thread in view.raw.cast.threads) {
            val rows = view.items(OpContext.InThread(thread.id))
            if (rows.isEmpty()) continue
            add(Target.Thread(thread.id) to thread.title)
            for (row in rows) {
                if (row is Item.Bubble) {
                    val text = row.searchableText()
                    add(Target.Message(thread.id, text) to (thread.title + " · " + text))
                }
            }
        }
    }

private fun SessionState.pinSources(pack: EpisodePack): List<Pair<Target, String>> =
    buildList {
        for ((id, pin) in view.raw.inventory.pins) {
            val def = pack.pins.firstOrNull { it.id == id }
            if (def == null || pin.grantedSeq <= view.revealed) add(Target.Pin(id) to (def?.title ?: id.value))
        }
    }

private val TOOLS = setOf("compare", "cross")
private const val SINGLE = 1
private val PUBLIC_FIELDS = setOf("form", "earlier", "later", "tapOn", "claim", "reference", "kinds", "missLimit")
