package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.edit.heldBefore
import studio.engine.edit.readable
import studio.engine.edit.saying
import studio.engine.edit.standing
import studio.engine.files.RevealedFiles
import studio.engine.phone.conversationsInHand
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.engine.vm.choiceDirection
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

public typealias ArgumentView = InteractionView.ArgumentView

internal class ComparisonArt(
    val development: Boolean,
    val placeholders: Boolean,
)

internal fun SessionState.visibleArgumentView(
    request: InteractionView,
    files: RevealedFiles?,
): ArgumentView? {
    val prompt = request.takeIf { question(it.index) == it && acceptsArgument(it) } ?: return null
    val pack = view.pack ?: return null
    val compare = prompt.tool == COMPARE
    val fields = pack.publicFields(prompt.index, compare) ?: return null
    val images = if (compare) pack.comparisonImages(fields) else emptyMap()
    val placeholders =
        images.keys.any { name ->
            pack.header.assetRefs.none { it.id == name && !it.placeholder }
        }
    val lengths = pack.slotCounts(prompt.index)
    if (lengths.isEmpty()) return null
    val sources = if (images.isEmpty()) evidence(pack, files) else emptyList()
    return ArgumentView(
        fields,
        images.toPersistentMap(),
        lengths.toPersistentSet(),
        sources.toPersistentList(),
        ComparisonArt(!pack.header.release, placeholders),
    )
}

private fun EpisodePack.publicFields(
    index: Int,
    compare: Boolean,
): JsonObject? {
    val choice = choiceDirection(index) ?: return null
    val visible = JsonObject(choice.filterKeys { it in PUBLIC_FIELDS })
    return visible.takeUnless { compare && it["form"] == null }
}

private fun SessionState.acceptsArgument(prompt: InteractionView): Boolean =
    status == SessionStatus.PLAYING && director.mode == DirectorMode.IDLE && !director.locked &&
        director.gate == null && prompt.present == Presentation.TOOL && prompt.tool in ToolKinds.argued

private fun EpisodePack.slotCounts(index: Int): Set<Int> =
    interactions[index]
        .options
        .flatMap { option ->
            option.targets.flatMap { target ->
                when (val item = (target as? Target.Against)?.target ?: target) {
                    is Target.Pick -> emptyList()
                    is Target.Sequence -> listOf(item.items.size)
                    is SetOf -> (item.enough..item.items.size).toList()
                    else -> listOf(SINGLE)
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

private fun SessionState.evidence(
    pack: EpisodePack,
    files: RevealedFiles?,
): List<Pair<Target, String>> =
    buildList {
        addAll(pinSources(pack))
        val before = heldBefore()
        for ((thread, rows) in view.sources(before.keys)) {
            val kept = before[thread.id].orEmpty()
            val ordinary = files?.ordinarySeed(thread) == true
            if ((rows + kept).none { ordinary || it.seq >= FIRST_ARGUMENT_ROW }) continue
            val name = sourceLabel(thread.id) ?: continue
            add(Target.Thread(thread.id) to name)
            addAll(rows.pieces(thread.id, name, ordinary) { view.saying(thread.id, it) })
            addAll(kept.pieces(thread.id, name, ordinary) { it })
        }
    }

/** What a chat says now. A call is a source only by words that somebody kept, or that he [kept] himself. */
private fun RevealedWorld.sources(kept: Set<ThreadId>): List<Pair<ThreadDef, List<Item>>> =
    conversationsInHand
        .filter { it.kind != ThreadKind.ARCHIVE }
        .map { it to standing(it.id) }
        .filter { (thread, rows) ->
            thread.kind != ThreadKind.CALL || thread.id in kept || rows.any { it is Item.Bubble }
        }

/** Each message as a piece that he can hand in. It names the [line] that says these words. */
private fun List<Item>.pieces(
    id: ThreadId,
    name: String,
    includeSeeds: Boolean,
    line: (Int) -> Int,
): List<Pair<Target, String>> =
    filterIsInstance<Item.Bubble>()
        .filter { includeSeeds || it.seq >= FIRST_ARGUMENT_ROW }
        .map { Target.Message(id, it.visibleFragment(), line(it.seq)) to (name + " · " + it.label()) }

private fun SessionState.pinSources(pack: EpisodePack): List<Pair<Target, String>> =
    visiblePins().held.map { id ->
        val title = pack.pins.firstOrNull { it.id == id }?.title
        Target.Pin(id) to (title ?: id.value)
    }

private const val COMPARE = "compare"
private const val SINGLE = 1
private val PUBLIC_FIELDS = setOf("form", "earlier", "later", "tapOn", "claim", "reference", "kinds", "missLimit")

/** A hidden transcript is not a label or fragment that the player may collect. */
internal fun Item.Bubble.visibleFragment(): String {
    val transcript = (body as? Body.Media)?.transcript ?: return searchableText()
    return searchableText().removeSuffix(transcript).trim()
}

/** The hour tells two voice notes of the same length apart for him too. */
private fun Item.Bubble.label(): String {
    val hour = at?.clock?.format().takeIf { (body as? Body.Media)?.transcript != null }
    return listOfNotNull(visibleFragment(), hour).joinToString(" · ")
}

/** What he has kept so far, whether somebody asks for it or not. */
public val SessionState.heldPins: PersistentList<PinId> get() = visiblePins().held.toPersistentList()

/** The question for which he may go through his phone. */
public val SessionState.roaming: InteractionView?
    get() = listOfNotNull(interaction, window).firstOrNull { it.roams }

/** Recheck both the current question and the exact reveal. Archive grants are scoped to a session. */
internal fun TitleSession.visibleArgumentMessage(
    frame: SessionState,
    thread: ThreadId,
    seq: Int,
): Target.Message? {
    val prompt = frame.roaming ?: return null
    if (state.value !== frame || !frame.acceptsArgument(prompt)) return null
    val row = frame.view.readable(OpContext.InThread(thread), seq) ?: return null
    val fragment =
        if (row.seq < FIRST_ARGUMENT_ROW) {
            archiveFragment(frame, thread, row)
        } else {
            row.visibleFragment().takeUnless {
                frame.view.raw.cast.threads.any {
                    it.id == thread &&
                        it.kind == ThreadKind.ARCHIVE
                }
            }
        }
    return fragment?.let { Target.Message(thread, it, frame.view.saying(thread, row.seq)) }
}

internal const val FIRST_ARGUMENT_ROW = 0

/** A comparison answers on its own papers. Every other argument hands in pieces, each checked at the press. */
internal val InteractionView.handsInPieces: Boolean get() = tool in ToolKinds.argued && tool != COMPARE

/** A claim, its shape and each attached item must still be visible at the explicit board press. */
internal fun TitleSession.visibleCrossSubmission(
    frame: SessionState,
    input: Input.Submit,
): Boolean {
    if (input.saved || input.seq != null || input.episode != null) return false
    val prompt = frame.question(input.interaction)?.takeIf { it.handsInPieces } ?: return false
    val board = argumentView(frame, prompt) ?: return false
    val items = board.submittedItems(input.target) ?: return false
    if (items.size !in board.lengths) return false
    return containsSources(frame, board, items)
}

/** The [parts] that he may hand in now, each asked by itself with the rule for the whole. A tool that takes no pieces has a rule of its own. */
internal fun TitleSession.partsAtHand(
    frame: SessionState,
    parts: List<Target>,
): List<Target> {
    val prompt = frame.interaction?.takeIf { it.handsInPieces } ?: return parts
    val board = argumentView(frame, prompt) ?: return emptyList()
    return parts.filter { containsSources(frame, board, listOf(it)) }
}

private fun TitleSession.containsSources(
    frame: SessionState,
    board: ArgumentView,
    items: List<Target>,
): Boolean {
    val sources = board.evidence.mapTo(mutableSetOf()) { it.first }
    if (items.all { it.liesIn(sources) }) return state.value === frame
    for (file in argumentFiles(frame)) {
        sources.add(Target.File(file.file.id))
        file.passages.mapTo(sources) { it.first }
    }
    return state.value === frame && items.all { it.liesIn(sources) }
}

/** A phrase or a panel is as visible as the thing it belongs to. A message that names no row is any with these words. */
private fun Target.liesIn(sources: Set<Target>): Boolean =
    this in sources || (this as? Target.Message)?.isAnyOf(sources) == true ||
        parts().let { inside -> inside.isNotEmpty() && inside.all { it.liesIn(sources) } }

private fun Target.Message.isAnyOf(sources: Set<Target>): Boolean =
    row == null && sources.any { (it as? Target.Message)?.copy(row = null) == this }

private fun ArgumentView.submittedItems(answer: Target): List<Target>? {
    val claims = fields["claim"] as? JsonArray
    val target =
        if (claims.isNullOrEmpty()) {
            answer
        } else {
            val choice = answer as? Target.Against ?: return null
            if (claims.none { (it as? JsonObject)?.get("id") == JsonPrimitive(choice.claim.value) }) return null
            choice.target
        }
    return when (target) {
        is SetOf -> target.items.toList()
        is Target.Sequence -> target.items.takeUnless { target.openTail || it.size <= SINGLE }
        else -> listOf(target)
    }
}
